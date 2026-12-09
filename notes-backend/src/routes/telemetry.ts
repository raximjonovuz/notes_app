import { Env } from '../types';
import { errorResponse, getClientIp, getUserId, jsonResponse } from '../utils';
import { checkRateLimit } from '../rate_limit';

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

    return jsonResponse({
        ok: true,
        install_id: installId,
        session_id: sessionId,
        duration_sec: finalDuration,
        authenticated: resolvedUserId !== null,
    });
}

/* ------------------------------------------------------------------ */
/* Admin Authentication Guard                                         */
/* ------------------------------------------------------------------ */

function constantTimeEquals(a: string, b: string): boolean {
    if (a.length !== b.length) return false;
    let diff = 0;
    for (let i = 0; i < a.length; i++) {
        diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
    }
    return diff === 0;
}

export async function verifyAdminAccess(
    request: Request,
    env: Env
): Promise<{ authorized: true; adminEmail: string } | { authorized: false; status: number; message: string }> {
    // 1. Check X-Admin-Key header if ADMIN_SECRET is configured
    const headerKey = request.headers.get('X-Admin-Key')?.trim() || '';
    if (env.ADMIN_SECRET && env.ADMIN_SECRET.trim().length >= 8 && headerKey) {
        if (constantTimeEquals(headerKey, env.ADMIN_SECRET.trim())) {
            return { authorized: true, adminEmail: 'admin-key@notes.raximjonov.uz' };
        }
    }

    // 2. Check Bearer JWT token
    const userId = await getUserId(request, env);
    if (!userId) {
        return { authorized: false, status: 401, message: 'Admin panelga kirish uchun tizimga kiring yoki Admin Key kiriting' };
    }

    const user = await env.DB
        .prepare('SELECT id, email FROM users WHERE id = ?')
        .bind(userId)
        .first<{ id: number; email: string }>();

    if (!user) {
        return { authorized: false, status: 401, message: 'Foydalanuvchi topilmadi' };
    }

    const email = user.email.trim().toLowerCase();
    const defaultAdminEmails = ['raximjonozod1727@gmail.com', 'support@raximjonov.uz'];
    const configuredEmails = (env.ADMIN_EMAILS || '')
        .split(',')
        .map(e => e.trim().toLowerCase())
        .filter(Boolean);

    const allowedEmails = configuredEmails.length > 0 ? configuredEmails : defaultAdminEmails;

    if (allowedEmails.includes(email)) {
        return { authorized: true, adminEmail: user.email };
    }

    return {
        authorized: false,
        status: 403,
        message: `Sizning hisobingiz (${user.email}) admin huquqiga ega emas`,
    };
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

    const url = new URL(request.url);
    const rawDays = parseInt(url.searchParams.get('days') || '14', 10);
    const days = [7, 14, 30, 60, 90].includes(rawDays) ? rawDays : 14;

    const now = Date.now();
    const todayBucket = toDayBucket(now);
    const fiveMinAgo = now - 5 * 60 * 1000;
    const sevenDaysAgoBucket = toDayBucket(now - 6 * 24 * 60 * 60 * 1000);
    const thirtyDaysAgoBucket = toDayBucket(now - 29 * 24 * 60 * 60 * 1000);
    const rangeStartBucket = toDayBucket(now - (days - 1) * 24 * 60 * 60 * 1000);

    // 1. Overall counts
    const [
        usersCountRow,
        devicesSummaryRow,
        onlineNowRow,
        dauRow,
        wauRow,
        mauRow,
        todayUsageRow,
        weekUsageRow,
        notesSummaryRow,
        imagesSummaryRow,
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
            'SELECT COUNT(*) AS cnt FROM device_installs WHERE last_seen_at >= ?'
        ).bind(fiveMinAgo).first<{ cnt: number }>(),
        env.DB.prepare(
            `SELECT
                COUNT(DISTINCT install_id) AS total,
                COUNT(DISTINCT CASE WHEN user_id IS NOT NULL THEN install_id END) AS registered,
                COUNT(DISTINCT CASE WHEN user_id IS NULL THEN install_id END) AS anonymous,
                COUNT(DISTINCT user_id) AS active_users
             FROM usage_sessions
             WHERE day_bucket = ?`
        ).bind(todayBucket).first<{ total: number; registered: number; anonymous: number; active_users: number }>(),
        env.DB.prepare(
            `SELECT
                COUNT(DISTINCT install_id) AS total,
                COUNT(DISTINCT CASE WHEN user_id IS NOT NULL THEN install_id END) AS registered,
                COUNT(DISTINCT CASE WHEN user_id IS NULL THEN install_id END) AS anonymous,
                COUNT(DISTINCT user_id) AS active_users
             FROM usage_sessions
             WHERE day_bucket >= ?`
        ).bind(sevenDaysAgoBucket).first<{ total: number; registered: number; anonymous: number; active_users: number }>(),
        env.DB.prepare(
            `SELECT
                COUNT(DISTINCT install_id) AS total,
                COUNT(DISTINCT CASE WHEN user_id IS NOT NULL THEN install_id END) AS registered,
                COUNT(DISTINCT CASE WHEN user_id IS NULL THEN install_id END) AS anonymous,
                COUNT(DISTINCT user_id) AS active_users
             FROM usage_sessions
             WHERE day_bucket >= ?`
        ).bind(thirtyDaysAgoBucket).first<{ total: number; registered: number; anonymous: number; active_users: number }>(),
        env.DB.prepare(
            `SELECT
                COUNT(*) AS sessions_count,
                COALESCE(SUM(duration_sec), 0) AS duration_sec
             FROM usage_sessions
             WHERE day_bucket = ?`
        ).bind(todayBucket).first<{ sessions_count: number; duration_sec: number }>(),
        env.DB.prepare(
            `SELECT
                COUNT(*) AS sessions_count,
                COALESCE(SUM(duration_sec), 0) AS duration_sec
             FROM usage_sessions
             WHERE day_bucket >= ?`
        ).bind(sevenDaysAgoBucket).first<{ sessions_count: number; duration_sec: number }>(),
        env.DB.prepare(
            'SELECT COUNT(*) AS cnt FROM notes WHERE deleted_at IS NULL AND is_trashed = 0'
        ).first<{ cnt: number }>(),
        env.DB.prepare(
            'SELECT COUNT(*) AS cnt, COALESCE(SUM(size_bytes), 0) AS total_bytes FROM images'
        ).first<{ cnt: number; total_bytes: number }>(),
    ]);

    // 2. Daily series for the selected `days` window
    const dailyRowsRes = await env.DB
        .prepare(
            `SELECT
                day_bucket,
                COUNT(DISTINCT install_id) AS active_devices,
                COUNT(DISTINCT CASE WHEN user_id IS NOT NULL THEN install_id END) AS authenticated_devices,
                COUNT(DISTINCT CASE WHEN user_id IS NULL THEN install_id END) AS anonymous_devices,
                COUNT(DISTINCT user_id) AS active_users,
                COUNT(*) AS sessions_count,
                COALESCE(SUM(duration_sec), 0) AS total_duration_sec
             FROM usage_sessions
             WHERE day_bucket >= ?
             GROUP BY day_bucket
             ORDER BY day_bucket ASC`
        )
        .bind(rangeStartBucket)
        .all<{
            day_bucket: string;
            active_devices: number;
            authenticated_devices: number;
            anonymous_devices: number;
            active_users: number;
            sessions_count: number;
            total_duration_sec: number;
        }>();

    // New devices per day
    const rangeStartMs = now - (days - 1) * 24 * 60 * 60 * 1000;
    const newDevicesRes = await env.DB
        .prepare('SELECT first_seen_at FROM device_installs WHERE first_seen_at >= ?')
        .bind(rangeStartMs - 24 * 60 * 60 * 1000)
        .all<{ first_seen_at: number }>();

    const newUsersRes = await env.DB
        .prepare('SELECT created_at FROM users WHERE created_at >= ?')
        .bind(rangeStartMs - 24 * 60 * 60 * 1000)
        .all<{ created_at: number }>();

    const newDevicesByDay = new Map<string, number>();
    for (const r of (newDevicesRes.results || [])) {
        const b = toDayBucket(r.first_seen_at);
        newDevicesByDay.set(b, (newDevicesByDay.get(b) || 0) + 1);
    }

    const newUsersByDay = new Map<string, number>();
    for (const r of (newUsersRes.results || [])) {
        const b = toDayBucket(r.created_at);
        newUsersByDay.set(b, (newUsersByDay.get(b) || 0) + 1);
    }

    const dailyMap = new Map<string, any>();
    for (const r of (dailyRowsRes.results || [])) {
        dailyMap.set(r.day_bucket, r);
    }

    const dailySeries = [];
    for (let i = days - 1; i >= 0; i--) {
        const dayTs = now - i * 24 * 60 * 60 * 1000;
        const bucket = toDayBucket(dayTs);
        const row = dailyMap.get(bucket);
        dailySeries.push({
            date: bucket,
            active_devices: row?.active_devices ?? 0,
            authenticated_devices: row?.authenticated_devices ?? 0,
            anonymous_devices: row?.anonymous_devices ?? 0,
            active_users: row?.active_users ?? 0,
            sessions_count: row?.sessions_count ?? 0,
            total_duration_sec: row?.total_duration_sec ?? 0,
            new_devices: newDevicesByDay.get(bucket) ?? 0,
            new_users: newUsersByDay.get(bucket) ?? 0,
        });
    }

    // 3. Weekly reports (last 8 weeks)
    const eightWeeksAgoBucket = toDayBucket(now - 55 * 24 * 60 * 60 * 1000);
    const allRecentSessionsRes = await env.DB
        .prepare(
            `SELECT install_id, user_id, duration_sec, day_bucket
             FROM usage_sessions
             WHERE day_bucket >= ?`
        )
        .bind(eightWeeksAgoBucket)
        .all<{ install_id: string; user_id: number | null; duration_sec: number; day_bucket: string }>();

    const recentSessionsList = allRecentSessionsRes.results || [];
    const weeklySeries = [];
    for (let w = 7; w >= 0; w--) {
        const endTs = now - w * 7 * 24 * 60 * 60 * 1000;
        const startTs = endTs - 6 * 24 * 60 * 60 * 1000;
        const startBucket = toDayBucket(startTs);
        const endBucket = toDayBucket(endTs);

        const devicesSet = new Set<string>();
        const authDevicesSet = new Set<string>();
        const anonDevicesSet = new Set<string>();
        const usersSet = new Set<number>();
        let sessionsCount = 0;
        let durationSec = 0;

        for (const s of recentSessionsList) {
            if (s.day_bucket >= startBucket && s.day_bucket <= endBucket) {
                sessionsCount++;
                durationSec += s.duration_sec || 0;
                devicesSet.add(s.install_id);
                if (s.user_id !== null) {
                    authDevicesSet.add(s.install_id);
                    usersSet.add(s.user_id);
                } else {
                    anonDevicesSet.add(s.install_id);
                }
            }
        }

        weeklySeries.push({
            week_start: startBucket,
            week_end: endBucket,
            label: `${startBucket.slice(5)} — ${endBucket.slice(5)}`,
            active_devices: devicesSet.size,
            authenticated_devices: authDevicesSet.size,
            anonymous_devices: anonDevicesSet.size,
            active_users: usersSet.size,
            sessions_count: sessionsCount,
            total_duration_sec: durationSec,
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

    // 5. Registered Users table (with aggregated devices, sessions, usage time, notes count, storage)
    const [usersRes, userDevicesRes, userNotesRes, userImagesRes] = await Promise.all([
        env.DB.prepare(
            `SELECT id, email, created_at
             FROM users
             ORDER BY created_at DESC
             LIMIT 200`
        ).all<{ id: number; email: string; created_at: number }>(),
        env.DB.prepare(
            `SELECT
                install_id, user_id, platform, device_model, os_version, app_version,
                locale, first_seen_at, last_seen_at, total_sessions, total_duration_sec
             FROM device_installs
             ORDER BY last_seen_at DESC
             LIMIT 300`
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

    const usersTable = (usersRes.results || []).map(u => {
        const uDevices = devicesByUser.get(u.id) || [];
        const noteStats = notesByUser.get(u.id) || { notes_count: 0, last_note_at: 0 };
        const imgStats = imagesByUser.get(u.id) || { images_count: 0, storage_bytes: 0 };

        const lastDeviceSeen = uDevices.reduce((max, d) => Math.max(max, d.last_seen_at), 0);
        const lastSeenAt = Math.max(lastDeviceSeen, noteStats.last_note_at, u.created_at);
        const totalSessions = uDevices.reduce((sum, d) => sum + (d.total_sessions || 0), 0);
        const totalDurationSec = uDevices.reduce((sum, d) => sum + (d.total_duration_sec || 0), 0);

        return {
            id: u.id,
            email: u.email,
            created_at: u.created_at,
            last_seen_at: lastSeenAt,
            is_online: lastDeviceSeen >= fiveMinAgo,
            total_sessions: totalSessions,
            total_duration_sec: totalDurationSec,
            devices_count: uDevices.length,
            devices: uDevices.map(d => ({
                install_id: d.install_id,
                platform: d.platform,
                device_model: d.device_model,
                os_version: d.os_version,
                app_version: d.app_version,
                last_seen_at: d.last_seen_at,
                total_duration_sec: d.total_duration_sec,
                total_sessions: d.total_sessions,
            })),
            notes_count: noteStats.notes_count,
            images_count: imgStats.images_count,
            storage_bytes: imgStats.storage_bytes,
        };
    });

    // Sort users by most recently active first
    usersTable.sort((a, b) => b.last_seen_at - a.last_seen_at);

    // 6. All Devices table (including both Registered and Anonymous devices!)
    const devicesTable = allDevices.map(d => ({
        install_id: d.install_id,
        user_id: d.user_id,
        user_email: d.user_id ? (userEmailMap.get(d.user_id) || `User #${d.user_id}`) : null,
        is_anonymous: d.user_id === null,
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

    return jsonResponse({
        admin_email: auth.adminEmail,
        generated_at: now,
        timezone: 'Asia/Tashkent (UTC+5)',
        days_window: days,
        summary: {
            total_users: usersCountRow?.cnt ?? 0,
            total_devices: devicesSummaryRow?.total_devices ?? 0,
            registered_devices: devicesSummaryRow?.registered_devices ?? 0,
            anonymous_devices: devicesSummaryRow?.anonymous_devices ?? 0,
            online_now_devices: onlineNowRow?.cnt ?? 0,
            dau: {
                total: dauRow?.total ?? 0,
                registered: dauRow?.registered ?? 0,
                anonymous: dauRow?.anonymous ?? 0,
                active_users: dauRow?.active_users ?? 0,
            },
            wau: {
                total: wauRow?.total ?? 0,
                registered: wauRow?.registered ?? 0,
                anonymous: wauRow?.anonymous ?? 0,
                active_users: wauRow?.active_users ?? 0,
            },
            mau: {
                total: mauRow?.total ?? 0,
                registered: mauRow?.registered ?? 0,
                anonymous: mauRow?.anonymous ?? 0,
                active_users: mauRow?.active_users ?? 0,
            },
            today_sessions: todayUsageRow?.sessions_count ?? 0,
            today_duration_sec: todayUsageRow?.duration_sec ?? 0,
            week_sessions: weekUsageRow?.sessions_count ?? 0,
            week_duration_sec: weekUsageRow?.duration_sec ?? 0,
            total_sessions: totalSessions,
            total_duration_sec: totalDurationSec,
            avg_session_duration_sec: avgSessionDurationSec,
            total_notes: notesSummaryRow?.cnt ?? 0,
            total_images: imagesSummaryRow?.cnt ?? 0,
            total_image_bytes: imagesSummaryRow?.total_bytes ?? 0,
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
