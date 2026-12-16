import { Env } from '../types';
import { base64ToUint8Array, errorResponse, jsonResponse } from '../utils';
import { verifyAdminAccess } from '../admin_auth';

export const TOKENS_PER_SECOND = 10;
export const DEFAULT_GOOGLE_VOICE_TOKENS = 6000; // 10 minutes
export const DEFAULT_RESET_PERIOD = 'monthly';
export const DEFAULT_STT_PROVIDER = 'voicelab_with_fallback';
const MAX_AUDIO_BYTES = 10 * 1024 * 1024;
const MAX_AUDIO_SECONDS = 180;
const TASHKENT_OFFSET_MS = 5 * 60 * 60 * 1000;

export type VoiceResetPeriod = 'daily' | 'monthly' | 'lifetime';
export type SttProviderMode = 'voicelab' | 'voicelab_with_fallback' | 'free_ai';
export type AppLang = 'uz' | 'ru' | 'en';

export interface VoiceSettings {
    default_google_voice_tokens: number;
    default_voice_reset_period: VoiceResetPeriod;
    stt_provider: SttProviderMode;
}

let voiceSchemaEnsured = false;

export async function ensureVoiceTables(env: Env): Promise<void> {
    if (voiceSchemaEnsured) return;
    const alterStmts = [
        'ALTER TABLE users ADD COLUMN voice_token_limit INTEGER NOT NULL DEFAULT 6000',
        'ALTER TABLE users ADD COLUMN voice_tokens_used INTEGER NOT NULL DEFAULT 0',
        "ALTER TABLE users ADD COLUMN voice_reset_period TEXT NOT NULL DEFAULT 'monthly'",
        'ALTER TABLE users ADD COLUMN voice_period_start INTEGER NOT NULL DEFAULT 0',
    ];
    for (const sql of alterStmts) {
        try {
            await env.DB.prepare(sql).run();
        } catch {
            // Column already exists or test stub does not implement DDL
        }
    }
    const ddlStmts = [
        `CREATE TABLE IF NOT EXISTS app_settings (
            key TEXT PRIMARY KEY,
            value TEXT NOT NULL
        )`,
        `INSERT OR IGNORE INTO app_settings (key, value) VALUES ('default_google_voice_tokens', '6000')`,
        `INSERT OR IGNORE INTO app_settings (key, value) VALUES ('default_voice_reset_period', 'monthly')`,
        `INSERT OR IGNORE INTO app_settings (key, value) VALUES ('stt_provider', 'voicelab_with_fallback')`,
        `CREATE TABLE IF NOT EXISTS voice_usage_logs (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id INTEGER NOT NULL,
            duration_sec INTEGER NOT NULL,
            tokens_charged INTEGER NOT NULL,
            provider TEXT NOT NULL,
            lang TEXT NOT NULL,
            created_at INTEGER NOT NULL
        )`,
        `CREATE INDEX IF NOT EXISTS idx_voice_usage_user_created ON voice_usage_logs(user_id, created_at DESC)`,
        `CREATE TABLE IF NOT EXISTS audios (
            id TEXT PRIMARY KEY,
            user_id INTEGER NOT NULL,
            note_id TEXT,
            r2_key TEXT NOT NULL UNIQUE,
            content_type TEXT NOT NULL,
            duration_ms INTEGER NOT NULL DEFAULT 0,
            size_bytes INTEGER NOT NULL,
            created_at INTEGER NOT NULL DEFAULT (strftime('%s', 'now') * 1000),
            FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
        )`,
        `CREATE INDEX IF NOT EXISTS idx_audios_user ON audios(user_id)`,
    ];
    for (const sql of ddlStmts) {
        try {
            await env.DB.prepare(sql).run();
        } catch {
            // Test stub or already initialized
        }
    }
    voiceSchemaEnsured = true;
}

export function resetVoiceSchemaFlagForTests(): void {
    voiceSchemaEnsured = false;
}

function toTashkentDate(tsMs: number): Date {
    return new Date(tsMs + TASHKENT_OFFSET_MS);
}

function dayKey(tsMs: number): string {
    return toTashkentDate(tsMs).toISOString().slice(0, 10);
}

function monthKey(tsMs: number): string {
    return toTashkentDate(tsMs).toISOString().slice(0, 7);
}

export function normalizeResetPeriod(raw: unknown): VoiceResetPeriod {
    const val = typeof raw === 'string' ? raw.trim().toLowerCase() : '';
    if (val === 'daily' || val === 'monthly' || val === 'lifetime') return val;
    return DEFAULT_RESET_PERIOD;
}

export function normalizeProviderMode(raw: unknown): SttProviderMode {
    const val = typeof raw === 'string' ? raw.trim().toLowerCase() : '';
    if (val === 'voicelab' || val === 'voicelab_with_fallback' || val === 'free_ai') return val;
    return DEFAULT_STT_PROVIDER;
}

export function normalizeAppLang(raw: unknown): AppLang {
    const val = typeof raw === 'string' ? raw.trim().toLowerCase().slice(0, 2) : '';
    if (val === 'ru') return 'ru';
    if (val === 'en') return 'en';
    return 'uz';
}

export async function getVoiceSettings(env: Env): Promise<VoiceSettings> {
    await ensureVoiceTables(env);
    let rows: Array<{ key: string; value: string }> = [];
    try {
        const res = await env.DB.prepare('SELECT key, value FROM app_settings').all<{ key: string; value: string }>();
        rows = res.results || [];
    } catch {
        rows = [];
    }
    const map = new Map<string, string>();
    for (const r of rows) {
        map.set(r.key, r.value);
    }
    const rawDefaultTokens = Number(map.get('default_google_voice_tokens'));
    const defaultTokens = Number.isFinite(rawDefaultTokens) && rawDefaultTokens >= -1
        ? Math.floor(rawDefaultTokens)
        : DEFAULT_GOOGLE_VOICE_TOKENS;
    return {
        default_google_voice_tokens: defaultTokens,
        default_voice_reset_period: normalizeResetPeriod(map.get('default_voice_reset_period')),
        stt_provider: normalizeProviderMode(map.get('stt_provider')),
    };
}

interface UserVoiceRow {
    id: number;
    email: string;
    password_hash: string;
    voice_token_limit?: number | null;
    voice_tokens_used?: number | null;
    voice_reset_period?: string | null;
    voice_period_start?: number | null;
}

export interface ResolvedQuota {
    isGoogleUser: boolean;
    tokenLimit: number;
    tokensUsed: number;
    tokensRemaining: number;
    resetPeriod: VoiceResetPeriod;
    periodStart: number;
    needsPeriodUpdate: boolean;
}

export function computeQuotaState(row: UserVoiceRow, settings: VoiceSettings, now = Date.now()): ResolvedQuota {
    const isGoogleUser = row.password_hash === '!google-oauth';
    const tokenLimit = typeof row.voice_token_limit === 'number'
        ? row.voice_token_limit
        : settings.default_google_voice_tokens;
    const resetPeriod = row.voice_reset_period
        ? normalizeResetPeriod(row.voice_reset_period)
        : settings.default_voice_reset_period;
    let tokensUsed = Math.max(0, Number(row.voice_tokens_used ?? 0));
    let periodStart = Number(row.voice_period_start ?? 0);
    let needsPeriodUpdate = false;

    if (periodStart <= 0) {
        periodStart = now;
        needsPeriodUpdate = true;
    } else if (resetPeriod === 'daily' && dayKey(periodStart) !== dayKey(now)) {
        tokensUsed = 0;
        periodStart = now;
        needsPeriodUpdate = true;
    } else if (resetPeriod === 'monthly' && monthKey(periodStart) !== monthKey(now)) {
        tokensUsed = 0;
        periodStart = now;
        needsPeriodUpdate = true;
    }

    const tokensRemaining = tokenLimit < 0 ? -1 : Math.max(0, tokenLimit - tokensUsed);
    return {
        isGoogleUser,
        tokenLimit,
        tokensUsed,
        tokensRemaining,
        resetPeriod,
        periodStart,
        needsPeriodUpdate,
    };
}

/** Length stored in an MP4/M4A file (the `mvhd` box), or null if it has none. */
export function mp4DurationMs(bytes: Uint8Array): number | null {
    const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
    for (let i = 4; i + 32 <= bytes.length; i++) {
        if (bytes[i] !== 0x6d || bytes[i + 1] !== 0x76 || bytes[i + 2] !== 0x68 || bytes[i + 3] !== 0x64) continue;
        const long = bytes[i + 4] === 1;
        if (long && i + 36 > bytes.length) return null;
        const scale = view.getUint32(i + (long ? 24 : 16));
        const units = long ? Number(view.getBigUint64(i + 28)) : view.getUint32(i + 20);
        return scale > 0 ? Math.round((units / scale) * 1000) : null;
    }
    return null;
}

export function detectAudioType(bytes: Uint8Array): { mime: string; ext: string } | null {
    if (!bytes || bytes.length < 4) return null;

    // MP4 / M4A / 3GP: bytes 4..7 == 'ftyp'
    if (
        bytes.length >= 12 &&
        bytes[4] === 0x66 && bytes[5] === 0x74 && bytes[6] === 0x79 && bytes[7] === 0x70
    ) {
        return { mime: 'audio/mp4', ext: 'm4a' };
    }

    // WAV: 'RIFF'....'WAVE'
    if (
        bytes.length >= 12 &&
        bytes[0] === 0x52 && bytes[1] === 0x49 && bytes[2] === 0x46 && bytes[3] === 0x46 &&
        bytes[8] === 0x57 && bytes[9] === 0x41 && bytes[10] === 0x56 && bytes[11] === 0x45
    ) {
        return { mime: 'audio/wav', ext: 'wav' };
    }

    // OGG: 'OggS'
    if (bytes[0] === 0x4F && bytes[1] === 0x67 && bytes[2] === 0x67 && bytes[3] === 0x53) {
        return { mime: 'audio/ogg', ext: 'ogg' };
    }

    // WebM / Matroska: 1A 45 DF A3
    if (bytes[0] === 0x1A && bytes[1] === 0x45 && bytes[2] === 0xDF && bytes[3] === 0xA3) {
        return { mime: 'audio/webm', ext: 'webm' };
    }

    // MP3: 'ID3' or MPEG frame sync
    if (
        (bytes[0] === 0x49 && bytes[1] === 0x44 && bytes[2] === 0x33) ||
        (bytes[0] === 0xFF && (bytes[1] & 0xE0) === 0xE0)
    ) {
        return { mime: 'audio/mpeg', ext: 'mp3' };
    }

    return null;
}

const CYR_TO_LAT: Record<string, string> = {
    'а': 'a', 'б': 'b', 'в': 'v', 'г': 'g', 'д': 'd', 'е': 'e', 'ё': 'yo',
    'ж': 'j', 'з': 'z', 'и': 'i', 'й': 'y', 'к': 'k', 'л': 'l', 'м': 'm',
    'н': 'n', 'о': 'o', 'п': 'p', 'р': 'r', 'с': 's', 'т': 't', 'у': 'u',
    'ф': 'f', 'х': 'x', 'ц': 'ts', 'ч': 'ch', 'ш': 'sh', 'щ': 'sh',
    'ъ': "'", 'ы': 'i', 'ь': '', 'э': 'e', 'ю': 'yu', 'я': 'ya',
    'ў': "o'", 'қ': 'q', 'ғ': "g'", 'ҳ': 'h',
    'А': 'A', 'Б': 'B', 'В': 'V', 'Г': 'G', 'Д': 'D', 'Е': 'E', 'Ё': 'Yo',
    'Ж': 'J', 'З': 'Z', 'И': 'I', 'Й': 'Y', 'К': 'K', 'Л': 'L', 'М': 'M',
    'Н': 'N', 'О': 'O', 'П': 'P', 'Р': 'R', 'С': 'S', 'Т': 'T', 'У': 'U',
    'Ф': 'F', 'Х': 'X', 'Ц': 'Ts', 'Ч': 'Ch', 'Ш': 'Sh', 'Щ': 'Sh',
    'Ъ': "'", 'Ы': 'I', 'Ь': '', 'Э': 'E', 'Ю': 'Yu', 'Я': 'Ya',
    'Ў': "O'", 'Қ': 'Q', 'Ғ': "G'", 'Ҳ': 'H',
};

export function cyrillicUzToLatin(input: string): string {
    if (!/[а-яА-ЯёЁўЎқҚғҒҳҲ]/.test(input)) return input;
    let out = '';
    for (let i = 0; i < input.length; i++) {
        const ch = input[i];
        if ((ch === 'е' || ch === 'Е') && (i === 0 || /[\s\n.,!?;:("'«-]/.test(input[i - 1]))) {
            out += ch === 'Е' ? 'Ye' : 'ye';
        } else {
            out += CYR_TO_LAT[ch] ?? ch;
        }
    }
    return out;
}

export function normalizeTranscriptForAppLang(raw: string, appLang: AppLang): string {
    const cleaned = raw.replace(/\r\n/g, '\n').replace(/[ \t]+/g, ' ').trim();
    if (!cleaned) return '';
    if (appLang === 'uz') {
        return cyrillicUzToLatin(cleaned);
    }
    return cleaned;
}

function uint8ToBase64(bytes: Uint8Array): string {
    let binary = '';
    const chunkSize = 0x8000;
    for (let i = 0; i < bytes.length; i += chunkSize) {
        const chunk = bytes.subarray(i, i + chunkSize);
        binary += String.fromCharCode(...chunk);
    }
    return btoa(binary);
}

function extractVoiceLabText(payload: any): string | null {
    if (!payload) return null;
    if (typeof payload === 'string' && payload.trim()) return payload.trim();
    if (typeof payload.text === 'string' && payload.text.trim()) return payload.text.trim();
    if (typeof payload.transcript === 'string' && payload.transcript.trim()) return payload.transcript.trim();
    if (typeof payload.data?.text === 'string' && payload.data.text.trim()) return payload.data.text.trim();
    if (typeof payload.result?.text === 'string' && payload.result.text.trim()) return payload.result.text.trim();
    if (Array.isArray(payload.segments) && payload.segments.length > 0) {
        const joined = payload.segments
            .map((s: any) => (typeof s?.text === 'string' ? s.text.trim() : ''))
            .filter(Boolean)
            .join(' ');
        if (joined) return joined;
    }
    return null;
}

async function callVoiceLabStt(
    bytes: Uint8Array,
    mime: string,
    ext: string,
    appLang: AppLang,
    durationMs: number,
    env: Env
): Promise<string> {
    const apiKey = env.VOICELAB_API_KEY?.trim();
    if (!apiKey) {
        throw new Error('VOICELAB_API_KEY is not configured');
    }
    const endpoint = env.VOICELAB_STT_URL?.trim() || 'https://api.voicelab.uz/v1/stt';
    const baseOrigin = new URL(endpoint).origin;
    const form = new FormData();
    form.append('audio', new Blob([bytes], { type: mime }), `voice.${ext}`);
    form.append('language', appLang);
    form.append('include_speakers', 'false');

    const resp = await fetch(endpoint, {
        method: 'POST',
        headers: {
            'Authorization': `Bearer ${apiKey}`,
            'Idempotency-Key': crypto.randomUUID(),
            'X-Audio-Duration-Ms': String(Math.max(500, Math.floor(durationMs))),
        },
        body: form,
    });

    if (!resp.ok) {
        const errBody = await resp.text().catch(() => '');
        throw new Error(`VoiceLab HTTP ${resp.status}: ${errBody.slice(0, 160)}`);
    }

    const data: any = await resp.json().catch(() => null);
    if ((!data?.status || data.status === 'completed')) {
        const immediate = extractVoiceLabText(data);
        if (immediate !== null) return immediate;
    }

    const jobId = data?.id || data?.task_id;
    if (jobId) {
        for (let attempt = 0; attempt < 25; attempt++) {
            await new Promise(resolve => setTimeout(resolve, 1000));
            const pollResp = await fetch(
                `${baseOrigin}/v1/stt/transcriptions/${encodeURIComponent(String(jobId))}`,
                {
                    headers: {
                        'Authorization': `Bearer ${apiKey}`,
                    },
                }
            );
            if (!pollResp.ok) {
                if (pollResp.status === 404 || pollResp.status >= 500) continue;
                const errText = await pollResp.text().catch(() => '');
                throw new Error(`VoiceLab poll HTTP ${pollResp.status}: ${errText.slice(0, 160)}`);
            }
            const retryAfterSec = Number(pollResp.headers.get('Retry-After'));
            if (Number.isFinite(retryAfterSec) && retryAfterSec > 0 && retryAfterSec <= 5) {
                await new Promise(resolve => setTimeout(resolve, retryAfterSec * 1000));
            }
            const pollData: any = await pollResp.json().catch(() => null);
            if (pollData?.status === 'completed') {
                return extractVoiceLabText(pollData) ?? '';
            }
            if (pollData?.status === 'failed' || pollData?.status === 'error') {
                throw new Error(`VoiceLab transcription failed: ${pollData?.error || 'unknown'}`);
            }
        }
        throw new Error('VoiceLab transcription timed out');
    }

    throw new Error('VoiceLab returned empty transcription');
}

async function callGeminiStt(
    audioBase64: string,
    mime: string,
    appLang: AppLang,
    env: Env
): Promise<string> {
    const apiKey = env.GEMINI_API_KEY?.trim();
    if (!apiKey) {
        throw new Error('GEMINI_API_KEY is not configured');
    }

    const prompt = appLang === 'uz'
        ? "Transcribe this audio accurately into Uzbek Latin script. The speaker may use regional Uzbek dialects (sheva) or mix in Russian/English loanwords. Output ONLY the clean transcribed text without quotes or commentary."
        : appLang === 'ru'
        ? "Transcribe this audio accurately into Russian Cyrillic script. Output ONLY the clean transcribed text without quotes or commentary."
        : "Transcribe this audio accurately into English. Output ONLY the clean transcribed text without quotes or commentary.";

    const resp = await fetch(
        `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(apiKey)}`,
        {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                contents: [
                    {
                        parts: [
                            { text: prompt },
                            {
                                inline_data: {
                                    mime_type: mime,
                                    data: audioBase64,
                                },
                            },
                        ],
                    },
                ],
                generationConfig: {
                    temperature: 0.1,
                },
            }),
        }
    );

    if (!resp.ok) {
        const errBody = await resp.text().catch(() => '');
        throw new Error(`Gemini STT HTTP ${resp.status}: ${errBody.slice(0, 160)}`);
    }

    const data: any = await resp.json().catch(() => null);
    const text = data?.candidates?.[0]?.content?.parts?.[0]?.text;
    if (typeof text === 'string' && text.trim()) {
        return text.trim();
    }
    throw new Error('Gemini returned empty transcription');
}

async function callWorkersAiWhisper(
    bytes: Uint8Array,
    audioBase64: string,
    appLang: AppLang,
    env: Env
): Promise<string> {
    if (!env.AI || typeof env.AI.run !== 'function') {
        throw new Error('Cloudflare Workers AI binding is not configured');
    }

    let result: any;
    try {
        result = await env.AI.run('@cf/openai/whisper-large-v3-turbo', {
            audio: audioBase64,
            language: appLang,
        });
    } catch {
        result = await env.AI.run('@cf/openai/whisper-large-v3-turbo', {
            audio: Array.from(bytes),
            language: appLang,
        });
    }

    const text = typeof result?.text === 'string' ? result.text.trim() : '';
    if (!text) {
        throw new Error('Workers AI Whisper returned empty text');
    }
    return text;
}

export async function transcribeWithProviderChain(
    bytes: Uint8Array,
    audioBase64: string,
    mime: string,
    ext: string,
    appLang: AppLang,
    mode: SttProviderMode,
    env: Env,
    durationMs = 1000
): Promise<{ text: string; provider: string }> {
    const errors: string[] = [];

    if (mode !== 'free_ai' && env.VOICELAB_API_KEY?.trim()) {
        try {
            const raw = await callVoiceLabStt(bytes, mime, ext, appLang, durationMs, env);
            return {
                text: normalizeTranscriptForAppLang(raw, appLang),
                provider: 'voicelab',
            };
        } catch (err) {
            errors.push(err instanceof Error ? err.message : String(err));
            if (mode === 'voicelab') {
                throw new Error(`VoiceLab STT xatosi: ${errors[0]}`);
            }
        }
    }

    if (env.GEMINI_API_KEY?.trim()) {
        try {
            const raw = await callGeminiStt(audioBase64, mime, appLang, env);
            return {
                text: normalizeTranscriptForAppLang(raw, appLang),
                provider: 'gemini_fallback',
            };
        } catch (err) {
            errors.push(err instanceof Error ? err.message : String(err));
        }
    }

    if (env.AI) {
        try {
            const raw = await callWorkersAiWhisper(bytes, audioBase64, appLang, env);
            return {
                text: normalizeTranscriptForAppLang(raw, appLang),
                provider: 'workers_ai_whisper',
            };
        } catch (err) {
            errors.push(err instanceof Error ? err.message : String(err));
        }
    }

    throw new Error(
        errors.length > 0
            ? `STT provayderlari ishlamadi: ${errors.join(' | ')}`
            : 'Hech qanday STT provayder sozlanmagan (VOICELAB_API_KEY / AI)'
    );
}

/* ------------------------------------------------------------------ */
/* Temporary test access without sign-in (remove before release)       */
/* ------------------------------------------------------------------ */

export function isVoiceTestRequest(request: Request, env: Env): boolean {
    const key = env.VOICE_TEST_KEY?.trim() ?? '';
    return key.length >= 32 && request.headers.get('X-Voice-Test-Key') === key;
}

export function getVoiceTestQuotaRoute(): Response {
    return jsonResponse({
        is_google_user: true,
        token_limit: -1,
        tokens_used: 0,
        tokens_remaining: -1,
        reset_period: 'monthly',
        tokens_per_second: TOKENS_PER_SECOND,
    });
}

/* ------------------------------------------------------------------ */
/* GET /ai/quota                                                      */
/* ------------------------------------------------------------------ */

export async function getVoiceQuotaRoute(userId: number, env: Env): Promise<Response> {
    await ensureVoiceTables(env);
    const settings = await getVoiceSettings(env);
    const row = await env.DB
        .prepare('SELECT id, email, password_hash, voice_token_limit, voice_tokens_used, voice_reset_period, voice_period_start FROM users WHERE id = ?')
        .bind(userId)
        .first<UserVoiceRow>();

    if (!row) return errorResponse('User not found', 404);

    const quota = computeQuotaState(row, settings);
    if (quota.needsPeriodUpdate) {
        await env.DB
            .prepare('UPDATE users SET voice_tokens_used = ?, voice_period_start = ? WHERE id = ?')
            .bind(quota.tokensUsed, quota.periodStart, userId)
            .run();
    }

    return jsonResponse({
        is_google_user: quota.isGoogleUser,
        token_limit: quota.tokenLimit,
        tokens_used: quota.tokensUsed,
        tokens_remaining: quota.tokensRemaining,
        reset_period: quota.resetPeriod,
        tokens_per_second: TOKENS_PER_SECOND,
    });
}

/* ------------------------------------------------------------------ */
/* POST /ai/transcribe                                                */
/* ------------------------------------------------------------------ */

export async function transcribeVoiceRoute(request: Request, userId: number | null, env: Env): Promise<Response> {
    await ensureVoiceTables(env);
    const settings = await getVoiceSettings(env);

    // userId is null only for the test build, which has no quota of its own.
    let quota: ResolvedQuota | null = null;
    if (userId !== null) {
        const row = await env.DB
            .prepare('SELECT id, email, password_hash, voice_token_limit, voice_tokens_used, voice_reset_period, voice_period_start FROM users WHERE id = ?')
            .bind(userId)
            .first<UserVoiceRow>();

        if (!row) return errorResponse('User not found', 404);

        quota = computeQuotaState(row, settings);
        if (quota.needsPeriodUpdate) {
            await env.DB
                .prepare('UPDATE users SET voice_tokens_used = ?, voice_period_start = ? WHERE id = ?')
                .bind(quota.tokensUsed, quota.periodStart, userId)
                .run();
        }

        if (!quota.isGoogleUser) {
            return jsonResponse(
                {
                    error: "AI yozish faqat Google hisobi bilan kirgan foydalanuvchilar uchun mavjud",
                    code: 'google_account_required',
                },
                403
            );
        }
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

    const audioBase64 = typeof body.audio_base64 === 'string' ? body.audio_base64.trim() : '';
    if (!audioBase64) {
        return errorResponse('Missing audio_base64', 400);
    }

    const appLang = normalizeAppLang(body.app_lang);

    let bytes: Uint8Array;
    try {
        bytes = base64ToUint8Array(audioBase64);
    } catch {
        return errorResponse('Invalid base64 audio data', 400);
    }
    if (bytes.byteLength === 0 || bytes.byteLength > MAX_AUDIO_BYTES) {
        return errorResponse(`Audio size invalid (max ${MAX_AUDIO_BYTES} bytes)`, 413);
    }

    const detected = detectAudioType(bytes);
    if (!detected) {
        return errorResponse('Unsupported audio format: expected M4A/MP4, WAV, OGG, WebM, or MP3', 415);
    }

    // The client's figure alone is not trusted: the file says how long it is.
    const claimedMs = typeof body.duration_ms === 'number' && Number.isFinite(body.duration_ms)
        ? Math.max(1000, Math.floor(body.duration_ms))
        : 1000;
    const rawDurationMs = Math.max(claimedMs, mp4DurationMs(bytes) ?? 0);
    if (rawDurationMs > (MAX_AUDIO_SECONDS + 5) * 1000) {
        return errorResponse(`Recording is longer than ${MAX_AUDIO_SECONDS} seconds`, 413);
    }
    const durationSec = Math.min(MAX_AUDIO_SECONDS, Math.max(1, Math.ceil(rawDurationMs / 1000)));
    const neededTokens = durationSec * TOKENS_PER_SECOND;

    // Reserve before calling the provider, in one statement, so parallel
    // requests cannot spend the same allowance twice.
    if (quota) {
        const reserved = await env.DB
            .prepare(
                'UPDATE users SET voice_tokens_used = voice_tokens_used + ? WHERE id = ? AND (voice_token_limit < 0 OR voice_tokens_used + ? <= voice_token_limit)'
            )
            .bind(neededTokens, userId, neededTokens)
            .run();
        if (!reserved.meta.changes) {
            return jsonResponse(
                {
                    error: 'AI yozish limitingiz tugadi',
                    code: 'quota_exceeded',
                    token_limit: quota.tokenLimit,
                    tokens_used: quota.tokensUsed,
                    tokens_remaining: quota.tokensRemaining,
                    needed_tokens: neededTokens,
                },
                429
            );
        }
    }

    let result: { text: string; provider: string };
    try {
        const cleanBase64 = uint8ToBase64(bytes);
        result = await transcribeWithProviderChain(
            bytes,
            cleanBase64,
            detected.mime,
            detected.ext,
            appLang,
            settings.stt_provider,
            env,
            rawDurationMs
        );
    } catch (err) {
        console.error('STT failed', err instanceof Error ? err.message : String(err));
        if (quota) {
            await env.DB
                .prepare('UPDATE users SET voice_tokens_used = MAX(0, voice_tokens_used - ?) WHERE id = ?')
                .bind(neededTokens, userId)
                .run();
        }
        return jsonResponse({ error: 'Speech recognition is unavailable', code: 'stt_unavailable' }, 502);
    }

    if (!quota) {
        return jsonResponse({
            text: result.text,
            tokens_charged: 0,
            tokens_used: 0,
            tokens_remaining: -1,
            token_limit: -1,
            provider: result.provider,
            app_lang: appLang,
        });
    }

    const newUsed = quota.tokensUsed + neededTokens;
    const now = Date.now();

    try {
        await env.DB
            .prepare(
                'INSERT INTO voice_usage_logs (user_id, duration_sec, tokens_charged, provider, lang, created_at) VALUES (?, ?, ?, ?, ?, ?)'
            )
            .bind(userId, durationSec, neededTokens, result.provider, appLang, now)
            .run();
    } catch {
        // Non-fatal logging failure
    }

    const newRemaining = quota.tokenLimit < 0 ? -1 : Math.max(0, quota.tokenLimit - newUsed);
    return jsonResponse({
        text: result.text,
        tokens_charged: neededTokens,
        tokens_used: newUsed,
        tokens_remaining: newRemaining,
        token_limit: quota.tokenLimit,
        provider: result.provider,
        app_lang: appLang,
    });
}

/* ------------------------------------------------------------------ */
/* Admin routes: user voice limit & global settings                   */
/* ------------------------------------------------------------------ */

export async function adminUpdateUserVoiceLimitRoute(
    request: Request,
    env: Env,
    targetUserId: number
): Promise<Response> {
    const auth = await verifyAdminAccess(request, env);
    if (!auth.authorized) {
        return errorResponse(auth.message, auth.status);
    }
    await ensureVoiceTables(env);

    let body: any;
    try {
        body = await request.json();
    } catch {
        return errorResponse('Invalid JSON body', 400);
    }

    const existing = await env.DB
        .prepare('SELECT id, email, password_hash, voice_token_limit, voice_tokens_used, voice_reset_period, voice_period_start FROM users WHERE id = ?')
        .bind(targetUserId)
        .first<UserVoiceRow>();

    if (!existing) return errorResponse('User not found', 404);

    const rawLimit = body?.voice_token_limit;
    const nextLimit = typeof rawLimit === 'number' && Number.isFinite(rawLimit)
        ? Math.max(-1, Math.floor(rawLimit))
        : (existing.voice_token_limit ?? DEFAULT_GOOGLE_VOICE_TOKENS);

    const nextPeriod = body?.voice_reset_period !== undefined
        ? normalizeResetPeriod(body.voice_reset_period)
        : normalizeResetPeriod(existing.voice_reset_period);

    const resetUsed = body?.reset_used === true;
    const nextUsed = resetUsed ? 0 : Math.max(0, Number(existing.voice_tokens_used ?? 0));
    const nextPeriodStart = resetUsed ? Date.now() : (existing.voice_period_start || Date.now());

    await env.DB
        .prepare(
            'UPDATE users SET voice_token_limit = ?, voice_tokens_used = ?, voice_reset_period = ?, voice_period_start = ? WHERE id = ?'
        )
        .bind(nextLimit, nextUsed, nextPeriod, nextPeriodStart, targetUserId)
        .run();

    return jsonResponse({
        ok: true,
        user_id: targetUserId,
        voice_token_limit: nextLimit,
        voice_tokens_used: nextUsed,
        voice_reset_period: nextPeriod,
    });
}

export async function adminUpdateVoiceSettingsRoute(request: Request, env: Env): Promise<Response> {
    const auth = await verifyAdminAccess(request, env);
    if (!auth.authorized) {
        return errorResponse(auth.message, auth.status);
    }
    await ensureVoiceTables(env);

    let body: any;
    try {
        body = await request.json();
    } catch {
        return errorResponse('Invalid JSON body', 400);
    }

    const current = await getVoiceSettings(env);
    const nextTokens = typeof body?.default_google_voice_tokens === 'number' && Number.isFinite(body.default_google_voice_tokens)
        ? Math.max(-1, Math.floor(body.default_google_voice_tokens))
        : current.default_google_voice_tokens;
    const nextPeriod = body?.default_voice_reset_period !== undefined
        ? normalizeResetPeriod(body.default_voice_reset_period)
        : current.default_voice_reset_period;
    const nextProvider = body?.stt_provider !== undefined
        ? normalizeProviderMode(body.stt_provider)
        : current.stt_provider;

    const entries: Array<[string, string]> = [
        ['default_google_voice_tokens', String(nextTokens)],
        ['default_voice_reset_period', nextPeriod],
        ['stt_provider', nextProvider],
    ];

    for (const [k, v] of entries) {
        await env.DB
            .prepare(
                'INSERT INTO app_settings (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value'
            )
            .bind(k, v)
            .run();
    }

    return jsonResponse({
        ok: true,
        voice_settings: {
            default_google_voice_tokens: nextTokens,
            default_voice_reset_period: nextPeriod,
            stt_provider: nextProvider,
        },
    });
}
