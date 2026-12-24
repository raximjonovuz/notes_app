import { Env } from '../types';
import { errorResponse, getClientIp, getUserId, jsonResponse } from '../utils';
import { checkRateLimit } from '../rate_limit';
import { verifyAdminAccess } from '../admin_auth';
import { ensureVoiceTables, getVoiceSettings } from './voice';

export { verifyAdminAccess };

const TELEMETRY_RATE_LIMIT_PER_MIN = 30;
const RETENTION_MS = 1000 * 60 * 60 * 24 * 90; // 90 days (Google Play & GDPR data minimization)
const TASHKENT_OFFSET_MS = 5 * 60 * 60 * 1000; // UTC+5 for daily/weekly report buckets
const MAX_SESSION_DURATION_SEC = 12 * 60 * 60; // Cap single session at 12 hours to prevent bogus clock skew

let schemaEnsured = false;

/**
 * Self-healing schema guard so telemetry/admin routes still work even if
 * `0007_telemetry_and_admin.sql` has not yet been applied manually.
 */
export async function ensureTelemetryTables(env: Env): Promise<void> {
    if (schemaEnsured) return;
    await env.DB.batch([
        env.DB.prepare(
            `CREATE TABLE IF NOT EXISTS device_installs (
                install_id TEXT PRIMARY KEY,
                user_id INTEGER,
                platform TEXT NOT NULL DEFAULT 'unknown',
                device_model TEXT NOT NULL DEFAULT 'Unknown',
                os_version TEXT NOT NULL DEFAULT '',
                app_version TEXT NOT NULL DEFAULT '',
                locale TEXT NOT NULL DEFAULT '',
                first_seen_at INTEGER NOT NULL,
                last_seen_at INTEGER NOT NULL,
                total_sessions INTEGER NOT NULL DEFAULT 0,
                total_duration_sec INTEGER NOT NULL DEFAULT 0
            )`
        ),
        // An install has a row here once its app version reports milestones.
        env.DB.prepare(
            `CREATE TABLE IF NOT EXISTS install_milestones (
                install_id TEXT PRIMARY KEY,
                first_note_at INTEGER
            )`
        ),
        env.DB.prepare(
            `CREATE INDEX IF NOT EXISTS idx_device_installs_user ON device_installs(user_id)`
        ),
        env.DB.prepare(
            `CREATE INDEX IF NOT EXISTS idx_device_installs_last_seen ON device_installs(last_seen_at DESC)`
        ),
        env.DB.prepare(
            `CREATE TABLE IF NOT EXISTS usage_sessions (
                session_id TEXT PRIMARY KEY,
                install_id TEXT NOT NULL,
                user_id INTEGER,
                platform TEXT NOT NULL DEFAULT 'unknown',
                device_model TEXT NOT NULL DEFAULT 'Unknown',
                os_version TEXT NOT NULL DEFAULT '',
                app_version TEXT NOT NULL DEFAULT '',
                started_at INTEGER NOT NULL,
                ended_at INTEGER NOT NULL,
                duration_sec INTEGER NOT NULL DEFAULT 0,
                day_bucket TEXT NOT NULL
            )`
        ),
        env.DB.prepare(
            `CREATE INDEX IF NOT EXISTS idx_usage_sessions_day ON usage_sessions(day_bucket)`
        ),
        env.DB.prepare(
            `CREATE INDEX IF NOT EXISTS idx_usage_sessions_install ON usage_sessions(install_id, started_at DESC)`
        ),
        env.DB.prepare(
            `CREATE INDEX IF NOT EXISTS idx_usage_sessions_user ON usage_sessions(user_id, started_at DESC)`
        ),
        env.DB.prepare(
            `CREATE INDEX IF NOT EXISTS idx_usage_sessions_ended ON usage_sessions(ended_at DESC)`
        ),
    ]);
    schemaEnsured = true;
}

/**
 * Convert an epoch-ms timestamp to a 'YYYY-MM-DD' date bucket in UTC+5 (Tashkent).
 */
export function toDayBucket(tsMs: number): string {
    return new Date(tsMs + TASHKENT_OFFSET_MS).toISOString().slice(0, 10);
}

function cleanText(val: unknown, maxLen: number, fallback = ''): string {
    if (typeof val !== 'string') return fallback;
    const trimmed = val.trim().replace(/[\u0000-\u001F\u007F]/g, '');
    return trimmed ? trimmed.slice(0, maxLen) : fallback;
}

function isValidId(id: string): boolean {
    return /^[a-zA-Z0-9_-]{8,64}$/.test(id);
}

/**
 * POST /telemetry/session
 *
 * Accepts anonymous or authenticated session heartbeats / end-of-session reports.
 * Privacy & Google Play Data Safety compliance:
 *   - Uses a random app-generated `install_id` (UUID), never IMEI / MAC / hardware serial.
 *   - Does not collect location, contacts, or personal note content.
 *   - Automatically associates `user_id` only if the client sends a valid Bearer JWT.
 */
export async function recordSessionRoute(request: Request, env: Env): Promise<Response> {
    const ip = getClientIp(request);
    const { allowed } = await checkRateLimit(env, `telemetry:${ip}`, TELEMETRY_RATE_LIMIT_PER_MIN);
    if (!allowed) {
        return errorResponse('Too many requests', 429);
    }

    let body: any;
    try {
        body = await request.json();
    } catch {
        return errorResponse('Invalid JSON body', 400);
    }
    if (!body || typeof body !== 'object') {
        return errorResponse('Invalid request body', 400);
    }

    const installId = cleanText(body.install_id, 64);
    const sessionId = cleanText(body.session_id, 64);
    if (!isValidId(installId)) {
        return errorResponse('Invalid install_id', 400);
    }
    if (!isValidId(sessionId)) {
        return errorResponse('Invalid session_id', 400);
    }

    const rawPlatform = cleanText(body.platform, 20, 'unknown').toLowerCase();
    const platform = rawPlatform === 'android' || rawPlatform === 'web' || rawPlatform === 'ios'
        ? rawPlatform
        : 'unknown';
    const deviceModel = cleanText(body.device_model, 80, 'Unknown Device');
    const osVersion = cleanText(body.os_version, 40, '');
    const appVersion = cleanText(body.app_version, 32, '');
    const locale = cleanText(body.locale, 24, '');

    const rawDuration = typeof body.duration_sec === 'number' && Number.isFinite(body.duration_sec)
        ? Math.floor(body.duration_sec)
        : 0;
    const durationSec = Math.max(0, Math.min(MAX_SESSION_DURATION_SEC, rawDuration));

    const now = Date.now();
    const rawStartedAt = typeof body.started_at === 'number' && Number.isFinite(body.started_at)
        ? Math.floor(body.started_at)
        : now - durationSec * 1000;
    // Clamp started_at to reasonable bounds ([now - 24h, now])
    const startedAt = Math.max(now - 24 * 60 * 60 * 1000, Math.min(now, rawStartedAt));
    const endedAt = now;
    const dayBucket = toDayBucket(startedAt);

    // Optional authentication: if the user is logged in, link their userId.
    // If token is invalid/expired, still record the session anonymously rather than failing.
    let userId: number | null = null;
    try {
        userId = await getUserId(request, env);
    } catch {
        userId = null;
    }

    await ensureTelemetryTables(env);

    // Check if this session_id already exists so heartbeats update duration incrementally
    const existingSession = await env.DB
        .prepare('SELECT duration_sec, user_id FROM usage_sessions WHERE session_id = ?')
        .bind(sessionId)
        .first<{ duration_sec: number; user_id: number | null }>();

    const isNewSession = !existingSession;
    const prevDuration = existingSession?.duration_sec ?? 0;
    const finalDuration = Math.max(prevDuration, durationSec);
    const deltaDuration = Math.max(0, finalDuration - prevDuration);
    const resolvedUserId = userId ?? existingSession?.user_id ?? null;

    await env.DB.batch([
        env.DB
            .prepare(
                `INSERT INTO device_installs (
                    install_id, user_id, platform, device_model, os_version,
                    app_version, locale, first_seen_at, last_seen_at,
                    total_sessions, total_duration_sec
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(install_id) DO UPDATE SET
                    user_id = COALESCE(excluded.user_id, device_installs.user_id),
                    platform = excluded.platform,
                    device_model = excluded.device_model,
                    os_version = CASE WHEN excluded.os_version != '' THEN excluded.os_version ELSE device_installs.os_version END,
                    app_version = CASE WHEN excluded.app_version != '' THEN excluded.app_version ELSE device_installs.app_version END,
                    locale = CASE WHEN excluded.locale != '' THEN excluded.locale ELSE device_installs.locale END,
                    last_seen_at = MAX(device_installs.last_seen_at, excluded.last_seen_at),
                    total_sessions = device_installs.total_sessions + ?,
                    total_duration_sec = device_installs.total_duration_sec + ?`
            )
            .bind(
                installId,
                resolvedUserId,
                platform,
                deviceModel,
                osVersion,
                appVersion,
                locale,
                startedAt,
                endedAt,
                isNewSession ? 1 : 0,
                finalDuration,
                isNewSession ? 1 : 0,
                deltaDuration
            ),
        env.DB
            .prepare(
                `INSERT INTO usage_sessions (
                    session_id, install_id, user_id, platform, device_model,
                    os_version, app_version, started_at, ended_at,
                    duration_sec, day_bucket
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(session_id) DO UPDATE SET
                    user_id = COALESCE(excluded.user_id, usage_sessions.user_id),
                    device_model = excluded.device_model,
                    os_version = CASE WHEN excluded.os_version != '' THEN excluded.os_version ELSE usage_sessions.os_version END,
                    app_version = CASE WHEN excluded.app_version != '' THEN excluded.app_version ELSE usage_sessions.app_version END,
                    ended_at = MAX(usage_sessions.ended_at, excluded.ended_at),
                    duration_sec = MAX(usage_sessions.duration_sec, excluded.duration_sec)`
            )
            .bind(
                sessionId,
                installId,
                resolvedUserId,
                platform,
                deviceModel,
                osVersion,
                appVersion,
                startedAt,
                endedAt,
                finalDuration,
                dayBucket
            ),
    ]);

    if (typeof body.has_note === 'boolean') {
        await env.DB
            .prepare(
                `INSERT INTO install_milestones (install_id, first_note_at) VALUES (?, ?)
                 ON CONFLICT(install_id) DO UPDATE SET first_note_at = excluded.first_note_at
                 WHERE install_milestones.first_note_at IS NULL AND excluded.first_note_at IS NOT NULL`
            )
            .bind(installId, body.has_note ? now : null)
            .run();
    }

    return jsonResponse({
        ok: true,
        install_id: installId,
        session_id: sessionId,
        duration_sec: finalDuration,
        authenticated: resolvedUserId !== null,
    });
}

// Admin authentication guard is imported & re-exported from ../admin_auth.

/* ------------------------------------------------------------------ */
/* Counting rules                                                     */
/* ------------------------------------------------------------------ */
/*
 * The admin panel counts PEOPLE, not raw device rows:
 *   - people   = distinct accounts + distinct devices that never logged in
 *   - accounts = distinct logged-in accounts      (same account on 2 devices = 1)
 *   - guests   = people without an account        (people = accounts + guests, always)
 *   - devices  = distinct install_id              (shown separately, never mixed in)
 * A device that was used anonymously and later logged in is ONE person (the account),
 * never one "guest" plus one "account".
 */

export interface ActivityRow {
    day_bucket: string;
    install_id: string;
    user_id: number | null;
    sessions_count: number;
    duration_sec: number;
}

interface ActivityStats {
    people: number;
    accounts: number;
    guests: number;
    devices: number;
    sessions_count: number;
    total_duration_sec: number;
}

export function summarizeActivity(rows: ActivityRow[], fromBucket: string, toBucket: string): ActivityStats {
    const people = new Set<string>();
    const accounts = new Set<number>();
    const devices = new Set<string>();
    let sessions = 0;
    let duration = 0;
    for (const r of rows) {
        if (r.day_bucket < fromBucket || r.day_bucket > toBucket) continue;
        devices.add(r.install_id);
        if (r.user_id !== null && r.user_id !== undefined) {
            accounts.add(r.user_id);
            people.add(`u${r.user_id}`);
        } else {
            people.add(`d${r.install_id}`);
        }
        sessions += r.sessions_count || 0;
        duration += r.duration_sec || 0;
    }
    return {
        people: people.size,
        accounts: accounts.size,
        guests: people.size - accounts.size,
        devices: devices.size,
        sessions_count: sessions,
        total_duration_sec: duration,
    };
}

/**
 * JSON shape for one period. `active_devices` / `authenticated_devices` /
 * `anonymous_devices` / `active_users` are kept as aliases for older clients.
 */
function periodShape(st: ActivityStats) {
    return {
        active_people: st.people,
        active_accounts: st.accounts,
        active_guests: st.guests,
        active_devices: st.devices,
        sessions_count: st.sessions_count,
        total_duration_sec: st.total_duration_sec,
        authenticated_devices: st.accounts,
        anonymous_devices: st.guests,
        active_users: st.accounts,
    };
}

/** Summary card shape (DAU/WAU/MAU). `total/registered/anonymous` are legacy aliases. */
function periodSummary(st: ActivityStats) {
    return {
        people: st.people,
        accounts: st.accounts,
        guests: st.guests,
        devices: st.devices,
        total: st.people,
        registered: st.accounts,
        anonymous: st.guests,
        active_users: st.accounts,
    };
}

/**
 * First steps of people who installed in the last 30 days: how many wrote a
 * note, and how many signed in. Installs of older app versions, which do not
 * report notes, are left out instead of being counted as "wrote nothing".
 */
export async function newInstallFunnel(env: Env, now = Date.now()) {
    const row = await env.DB
        .prepare(
            `SELECT COUNT(*) AS installs,
                    COUNT(m.first_note_at) AS wrote_note,
                    COUNT(d.user_id) AS signed_in
             FROM install_milestones m
             JOIN device_installs d ON d.install_id = m.install_id
             WHERE d.first_seen_at >= ?`
        )
        .bind(now - 30 * 24 * 60 * 60 * 1000)
        .first<{ installs: number; wrote_note: number; signed_in: number }>();
    return row ?? { installs: 0, wrote_note: 0, signed_in: 0 };
}

/* ------------------------------------------------------------------ */
/* GET /admin/dashboard                                               */
/* ------------------------------------------------------------------ */

export async function adminDashboardRoute(request: Request, env: Env): Promise<Response> {
    const auth = await verifyAdminAccess(request, env);
    if (!auth.authorized) {
        return errorResponse(auth.message, auth.status);
    }

    await ensureTelemetryTables(env);
    await ensureVoiceTables(env);
    const voiceSettings = await getVoiceSettings(env);

    const url = new URL(request.url);
    const rawDays = parseInt(url.searchParams.get('days') || '14', 10);
    const days = [7, 14, 30, 60, 90].includes(rawDays) ? rawDays : 14;

    const DAY_MS = 24 * 60 * 60 * 1000;
    const now = Date.now();
    const todayBucket = toDayBucket(now);
    const fiveMinAgo = now - 5 * 60 * 1000;
    const sevenDaysAgoBucket = toDayBucket(now - 6 * DAY_MS);
    const thirtyDaysAgoBucket = toDayBucket(now - 29 * DAY_MS);
    const rangeStartBucket = toDayBucket(now - (days - 1) * DAY_MS);
    const eightWeeksAgoBucket = toDayBucket(now - 55 * DAY_MS);
    const activityFromBucket = rangeStartBucket < eightWeeksAgoBucket ? rangeStartBucket : eightWeeksAgoBucket;
    const rangeStartMs = now - (days - 1) * DAY_MS;

    // Identity of a "person" (the thing the admin actually wants to count):
    //   - an install that is linked to an account  -> that account  ('u<id>')
    //   - an install that never logged in          -> the device    ('d<install_id>')
    // The link is resolved at the install level (device_installs.user_id), so sessions
    // recorded BEFORE the user logged in are attributed to the same account afterwards.
    // This is what stops one device / one account from being counted as two people.
    const PERSON_KEY_SQL = `COALESCE('u' || user_id, 'd' || install_id)`;

    const [
        usersCountRow,
        devicesSummaryRow,
        onlineNowRow,
        totalPeopleRow,
        notesSummaryRow,
        imagesSummaryRow,
        activityRes,
        newPeopleRes,
        newDevicesRes,
        newUsersRes,
    ] = await Promise.all([
        env.DB.prepare('SELECT COUNT(*) AS cnt FROM users').first<{ cnt: number }>(),
        env.DB.prepare(
            `SELECT
                COUNT(*) AS total_devices,
                SUM(CASE WHEN user_id IS NOT NULL THEN 1 ELSE 0 END) AS registered_devices,
                SUM(CASE WHEN user_id IS NULL THEN 1 ELSE 0 END) AS anonymous_devices,
                COALESCE(SUM(total_sessions), 0) AS total_sessions,
                COALESCE(SUM(total_duration_sec), 0) AS total_duration_sec
             FROM device_installs`
        ).first<{
            total_devices: number;
            registered_devices: number;
            anonymous_devices: number;
            total_sessions: number;
            total_duration_sec: number;
        }>(),
        env.DB.prepare(
            `SELECT COUNT(DISTINCT ${PERSON_KEY_SQL}) AS people, COUNT(*) AS devices
             FROM device_installs WHERE last_seen_at >= ?`
        ).bind(fiveMinAgo).first<{ people: number; devices: number }>(),
        env.DB.prepare(
            `SELECT COUNT(DISTINCT ${PERSON_KEY_SQL}) AS people FROM device_installs`
        ).first<{ people: number }>(),
        env.DB.prepare(
            'SELECT COUNT(*) AS cnt FROM notes WHERE deleted_at IS NULL AND is_trashed = 0'
        ).first<{ cnt: number }>(),
        env.DB.prepare(
            'SELECT COUNT(*) AS cnt, COALESCE(SUM(size_bytes), 0) AS total_bytes FROM images'
        ).first<{ cnt: number; total_bytes: number }>(),
        // One row per (day, device, resolved account): small enough to aggregate in memory,
        // and lets DAU / WAU / MAU / daily / weekly all use the exact same counting rules.
        env.DB.prepare(
            `SELECT
                s.day_bucket AS day_bucket,
                s.install_id AS install_id,
                COALESCE(s.user_id, di.user_id) AS user_id,
                COUNT(*) AS sessions_count,
                COALESCE(SUM(s.duration_sec), 0) AS duration_sec
             FROM usage_sessions s
             LEFT JOIN device_installs di ON di.install_id = s.install_id
             WHERE s.day_bucket >= ?
             GROUP BY s.day_bucket, s.install_id, COALESCE(s.user_id, di.user_id)`
        ).bind(activityFromBucket).all<ActivityRow>(),
        // First time each person was ever seen (earliest install of that person).
        env.DB.prepare(
            `SELECT MIN(first_seen_at) AS first_seen_at
             FROM device_installs
             GROUP BY ${PERSON_KEY_SQL}
             HAVING MIN(first_seen_at) >= ?`
        ).bind(rangeStartMs - DAY_MS).all<{ first_seen_at: number }>(),
        env.DB.prepare('SELECT first_seen_at FROM device_installs WHERE first_seen_at >= ?')
            .bind(rangeStartMs - DAY_MS)
            .all<{ first_seen_at: number }>(),
        env.DB.prepare('SELECT created_at FROM users WHERE created_at >= ?')
            .bind(rangeStartMs - DAY_MS)
            .all<{ created_at: number }>(),
    ]);

    const activityRows = activityRes.results || [];
    const dauStats = summarizeActivity(activityRows, todayBucket, todayBucket);
    const wauStats = summarizeActivity(activityRows, sevenDaysAgoBucket, todayBucket);
    const mauStats = summarizeActivity(activityRows, thirtyDaysAgoBucket, todayBucket);

    // 2. Daily series for the selected `days` window
    const countByDay = (values: number[]) => {
        const m = new Map<string, number>();
        for (const v of values) {
            const b = toDayBucket(v);
            m.set(b, (m.get(b) || 0) + 1);
        }
        return m;
    };
    const newPeopleByDay = countByDay((newPeopleRes.results || []).map(r => r.first_seen_at));
    const newDevicesByDay = countByDay((newDevicesRes.results || []).map(r => r.first_seen_at));
    const newUsersByDay = countByDay((newUsersRes.results || []).map(r => r.created_at));

    const dailySeries = [];
    for (let i = days - 1; i >= 0; i--) {
        const bucket = toDayBucket(now - i * DAY_MS);
        const st = summarizeActivity(activityRows, bucket, bucket);
        dailySeries.push({
            date: bucket,
            ...periodShape(st),
            new_people: newPeopleByDay.get(bucket) ?? 0,
            new_devices: newDevicesByDay.get(bucket) ?? 0,
            new_users: newUsersByDay.get(bucket) ?? 0,
        });
    }

    // 3. Weekly reports (last 8 weeks)
    const weeklySeries = [];
    for (let w = 7; w >= 0; w--) {
        const endTs = now - w * 7 * DAY_MS;
        const startTs = endTs - 6 * DAY_MS;
        const startBucket = toDayBucket(startTs);
        const endBucket = toDayBucket(endTs);
        const st = summarizeActivity(activityRows, startBucket, endBucket);
        weeklySeries.push({
            week_start: startBucket,
            week_end: endBucket,
            label: `${startBucket.slice(5)} — ${endBucket.slice(5)}`,
            ...periodShape(st),
        });
    }

    // 4. Platform & Device Model Breakdowns
    const [platformRows, modelRows, osRows] = await Promise.all([
        env.DB.prepare(
            `SELECT
                platform,
                COUNT(*) AS devices_count,
                SUM(CASE WHEN user_id IS NOT NULL THEN 1 ELSE 0 END) AS registered_count,
                SUM(CASE WHEN user_id IS NULL THEN 1 ELSE 0 END) AS anonymous_count,
                COALESCE(SUM(total_sessions), 0) AS total_sessions,
                COALESCE(SUM(total_duration_sec), 0) AS total_duration_sec
             FROM device_installs
             GROUP BY platform
             ORDER BY devices_count DESC`
        ).all<any>(),
        env.DB.prepare(
            `SELECT
                device_model,
                platform,
                COUNT(*) AS devices_count,
                COALESCE(SUM(total_sessions), 0) AS total_sessions,
                COALESCE(SUM(total_duration_sec), 0) AS total_duration_sec
             FROM device_installs
             GROUP BY device_model, platform
             ORDER BY devices_count DESC, total_duration_sec DESC
             LIMIT 12`
        ).all<any>(),
        env.DB.prepare(
            `SELECT
                CASE WHEN os_version = '' THEN 'Unknown' ELSE os_version END AS os_version,
                COUNT(*) AS devices_count
             FROM device_installs
             GROUP BY os_version
             ORDER BY devices_count DESC
             LIMIT 10`
        ).all<any>(),
    ]);

    // 5. Registered Users table (with aggregated devices, sessions, usage time, notes count, storage, voice tokens)
    const [usersRes, userDevicesRes, userNotesRes, userImagesRes] = await Promise.all([
        env.DB.prepare(
            `SELECT id, email, created_at, password_hash, voice_token_limit, voice_tokens_used, voice_reset_period
             FROM users
             ORDER BY created_at DESC
             LIMIT 200`
        ).all<{
            id: number;
            email: string;
            created_at: number;
            password_hash: string;
            voice_token_limit: number | null;
            voice_tokens_used: number | null;
            voice_reset_period: string | null;
        }>(),
        env.DB.prepare(
            `SELECT
                install_id, user_id, platform, device_model, os_version, app_version,
                locale, first_seen_at, last_seen_at, total_sessions, total_duration_sec
             FROM device_installs
             ORDER BY last_seen_at DESC
             LIMIT 1000`
        ).all<{
            install_id: string;
            user_id: number | null;
            platform: string;
            device_model: string;
            os_version: string;
            app_version: string;
            locale: string;
            first_seen_at: number;
            last_seen_at: number;
            total_sessions: number;
            total_duration_sec: number;
        }>(),
        env.DB.prepare(
            `SELECT user_id, COUNT(*) AS notes_count, MAX(client_updated_at) AS last_note_at
             FROM notes
             WHERE deleted_at IS NULL
             GROUP BY user_id`
        ).all<{ user_id: number; notes_count: number; last_note_at: number | null }>(),
        env.DB.prepare(
            `SELECT user_id, COUNT(*) AS images_count, COALESCE(SUM(size_bytes), 0) AS storage_bytes
             FROM images
             GROUP BY user_id`
        ).all<{ user_id: number; images_count: number; storage_bytes: number }>(),
    ]);

    const notesByUser = new Map<number, { notes_count: number; last_note_at: number }>();
    for (const r of (userNotesRes.results || [])) {
        notesByUser.set(r.user_id, { notes_count: r.notes_count, last_note_at: r.last_note_at || 0 });
    }

    const imagesByUser = new Map<number, { images_count: number; storage_bytes: number }>();
    for (const r of (userImagesRes.results || [])) {
        imagesByUser.set(r.user_id, { images_count: r.images_count, storage_bytes: r.storage_bytes });
    }

    const allDevices = userDevicesRes.results || [];
    const devicesByUser = new Map<number, typeof allDevices>();
    for (const d of allDevices) {
        if (d.user_id !== null) {
            const arr = devicesByUser.get(d.user_id) || [];
            arr.push(d);
            devicesByUser.set(d.user_id, arr);
        }
    }

    const userEmailMap = new Map<number, string>();
    for (const u of (usersRes.results || [])) {
        userEmailMap.set(u.id, u.email);
    }

    // A physical device that was reinstalled / had its data cleared gets a NEW install_id,
    // so the same phone shows up several times. Installs of one account with the same
    // platform + model are treated as ONE device (the most recently seen install wins).
    const deviceKey = (d: { platform: string; device_model: string }) => `${d.platform}|${d.device_model}`;

    const usersTable = (usersRes.results || []).map(u => {
        const uInstalls = devicesByUser.get(u.id) || [];
        const noteStats = notesByUser.get(u.id) || { notes_count: 0, last_note_at: 0 };
        const imgStats = imagesByUser.get(u.id) || { images_count: 0, storage_bytes: 0 };

        const lastDeviceSeen = uInstalls.reduce((max, d) => Math.max(max, d.last_seen_at), 0);
        const lastSeenAt = Math.max(lastDeviceSeen, noteStats.last_note_at, u.created_at);
        const totalSessions = uInstalls.reduce((sum, d) => sum + (d.total_sessions || 0), 0);
        const totalDurationSec = uInstalls.reduce((sum, d) => sum + (d.total_duration_sec || 0), 0);

        const grouped = new Map<string, {
            latest: (typeof uInstalls)[number];
            installs: number;
            sessions: number;
            duration: number;
        }>();
        for (const d of uInstalls) {
            const k = deviceKey(d);
            const g = grouped.get(k);
            if (!g) {
                grouped.set(k, { latest: d, installs: 1, sessions: d.total_sessions || 0, duration: d.total_duration_sec || 0 });
            } else {
                g.installs += 1;
                g.sessions += d.total_sessions || 0;
                g.duration += d.total_duration_sec || 0;
                if (d.last_seen_at > g.latest.last_seen_at) g.latest = d;
            }
        }
        const uniqueDevices = [...grouped.values()].sort((a, b) => b.latest.last_seen_at - a.latest.last_seen_at);

        return {
            id: u.id,
            email: u.email,
            created_at: u.created_at,
            last_seen_at: lastSeenAt,
            is_online: lastDeviceSeen >= fiveMinAgo,
            total_sessions: totalSessions,
            total_duration_sec: totalDurationSec,
            devices_count: uniqueDevices.length,
            installs_count: uInstalls.length,
            devices: uniqueDevices.map(g => ({
                install_id: g.latest.install_id,
                platform: g.latest.platform,
                device_model: g.latest.device_model,
                os_version: g.latest.os_version,
                app_version: g.latest.app_version,
                last_seen_at: g.latest.last_seen_at,
                total_duration_sec: g.duration,
                total_sessions: g.sessions,
                installs_count: g.installs,
            })),
            notes_count: noteStats.notes_count,
            images_count: imgStats.images_count,
            storage_bytes: imgStats.storage_bytes,
            is_google_user: u.password_hash === '!google-oauth',
            voice_token_limit: u.voice_token_limit ?? voiceSettings.default_google_voice_tokens,
            voice_tokens_used: u.voice_tokens_used ?? 0,
            voice_reset_period: u.voice_reset_period || voiceSettings.default_voice_reset_period,
        };
    });

    // Sort users by most recently active first
    usersTable.sort((a, b) => b.last_seen_at - a.last_seen_at);

    // 6. All Devices table (including both Registered and Anonymous devices!)
    // `allDevices` is ordered by last_seen_at DESC, so the first install of each
    // (user, platform, model) group is the live one; later ones are stale reinstalls.
    const liveInstallByGroup = new Map<string, string>();
    for (const d of allDevices) {
        if (d.user_id === null) continue;
        const k = `${d.user_id}|${deviceKey(d)}`;
        if (!liveInstallByGroup.has(k)) liveInstallByGroup.set(k, d.install_id);
    }

    const devicesTable = allDevices.slice(0, 500).map(d => ({
        install_id: d.install_id,
        user_id: d.user_id,
        user_email: d.user_id ? (userEmailMap.get(d.user_id) || `User #${d.user_id}`) : null,
        is_anonymous: d.user_id === null,
        is_stale_install: d.user_id !== null && liveInstallByGroup.get(`${d.user_id}|${deviceKey(d)}`) !== d.install_id,
        platform: d.platform,
        device_model: d.device_model,
        os_version: d.os_version,
        app_version: d.app_version,
        locale: d.locale,
        first_seen_at: d.first_seen_at,
        last_seen_at: d.last_seen_at,
        is_online: d.last_seen_at >= fiveMinAgo,
        total_sessions: d.total_sessions,
        total_duration_sec: d.total_duration_sec,
    }));

    // 7. Recent Sessions (Live entry log — last 60 sessions)
    const recentSessionsRows = await env.DB
        .prepare(
            `SELECT
                s.session_id, s.install_id, s.user_id, u.email AS user_email,
                s.platform, s.device_model, s.os_version, s.app_version,
                s.started_at, s.ended_at, s.duration_sec, s.day_bucket
             FROM usage_sessions s
             LEFT JOIN users u ON u.id = s.user_id
             ORDER BY s.ended_at DESC
             LIMIT 60`
        )
        .all<any>();

    const totalSessions = devicesSummaryRow?.total_sessions ?? 0;
    const totalDurationSec = devicesSummaryRow?.total_duration_sec ?? 0;
    const avgSessionDurationSec = totalSessions > 0 ? Math.round(totalDurationSec / totalSessions) : 0;

    const totalVoiceTokensUsed = usersTable.reduce((sum, u) => sum + (u.voice_tokens_used || 0), 0);

    return jsonResponse({
        admin_email: auth.adminEmail,
        generated_at: now,
        timezone: 'Asia/Tashkent (UTC+5)',
        days_window: days,
        voice_settings: voiceSettings,
        summary: {
            total_users: usersCountRow?.cnt ?? 0,
            total_people: totalPeopleRow?.people ?? 0,
            total_voice_tokens_used: totalVoiceTokensUsed,
            total_devices: devicesSummaryRow?.total_devices ?? 0,
            registered_devices: devicesSummaryRow?.registered_devices ?? 0,
            anonymous_devices: devicesSummaryRow?.anonymous_devices ?? 0,
            online_now_people: onlineNowRow?.people ?? 0,
            online_now_devices: onlineNowRow?.devices ?? 0,
            dau: periodSummary(dauStats),
            wau: periodSummary(wauStats),
            mau: periodSummary(mauStats),
            today_sessions: dauStats.sessions_count,
            today_duration_sec: dauStats.total_duration_sec,
            week_sessions: wauStats.sessions_count,
            week_duration_sec: wauStats.total_duration_sec,
            total_sessions: totalSessions,
            total_duration_sec: totalDurationSec,
            avg_session_duration_sec: avgSessionDurationSec,
            total_notes: notesSummaryRow?.cnt ?? 0,
            total_images: imagesSummaryRow?.cnt ?? 0,
            total_image_bytes: imagesSummaryRow?.total_bytes ?? 0,
            new_installs: await newInstallFunnel(env),
        },
        daily_series: dailySeries,
        weekly_series: weeklySeries,
        breakdowns: {
            platforms: platformRows.results || [],
            top_models: modelRows.results || [],
            os_versions: osRows.results || [],
        },
        users: usersTable,
        devices: devicesTable,
        recent_sessions: recentSessionsRows.results || [],
    });
}

/**
 * Daily cron retention cleanup for raw usage_sessions older than 90 days.
 * Keeps aggregated totals in device_installs while purging old session logs
 * to comply with Google Play Data Safety & GDPR data minimization principles.
 */
export async function runTelemetryRetention(env: Env): Promise<{ sessionsDeleted: number }> {
    try {
        await ensureTelemetryTables(env);
        const cutoff = Date.now() - RETENTION_MS;
        const res = await env.DB
            .prepare('DELETE FROM usage_sessions WHERE ended_at < ?')
            .bind(cutoff)
            .run();
        return { sessionsDeleted: (res.meta?.changes as number) ?? 0 };
    } catch {
        return { sessionsDeleted: 0 };
    }
}
