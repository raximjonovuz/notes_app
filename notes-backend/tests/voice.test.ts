import { beforeEach, describe, expect, it } from 'vitest';
import {
    adminUpdateUserVoiceLimitRoute,
    adminUpdateVoiceSettingsRoute,
    cyrillicUzToLatin,
    detectAudioType,
    getVoiceQuotaRoute,
    isVoiceTestRequest,
    mp4DurationMs,
    resetVoiceSchemaFlagForTests,
    transcribeVoiceRoute,
} from '../src/routes/voice';
import { deleteFile, handleAudioUpload, serveFile } from '../src/routes/upload';
import { Env } from '../src/types';

type Row = Record<string, any>;

class VoiceMockD1 {
    tables: Record<string, Row[]> = {
        users: [],
        app_settings: [
            { key: 'default_google_voice_tokens', value: '3000' },
            { key: 'default_voice_reset_period', value: 'monthly' },
            { key: 'stt_provider', value: 'voicelab_with_fallback' },
        ],
        voice_usage_logs: [],
        images: [],
        audios: [],
    };
    nextId = 1;

    seed(table: string, row: Row): Row {
        const copy = { ...row };
        if (copy.id === undefined) copy.id = this.nextId++;
        this.tables[table].push(copy);
        return copy;
    }

    prepare(sql: string) {
        const self = this;
        let bound: any[] = [];
        return {
            bind(...args: any[]) {
                bound = args;
                return this;
            },
            async first<T = Row>(): Promise<T | null> {
                const rows = self.query(sql, bound);
                return (rows[0] as T) ?? null;
            },
            async all<T = Row>(): Promise<{ results: T[] }> {
                return { results: self.query(sql, bound) as T[] };
            },
            async run(): Promise<{ meta: { changes: number } }> {
                const changes = self.exec(sql, bound);
                return { meta: { changes } };
            },
        };
    }

    async batch(stmts: Array<{ run: () => Promise<any> }>) {
        for (const s of stmts) await s.run();
    }

    private query(sql: string, params: any[]): Row[] {
        const s = sql.trim().replace(/\s+/g, ' ');
        if (/^SELECT key, value FROM app_settings$/i.test(s)) {
            return [...this.tables.app_settings];
        }
        if (/FROM users WHERE id = \?$/i.test(s)) {
            return this.tables.users.filter(u => u.id === params[0]);
        }
        if (/FROM images WHERE user_id = \?$/i.test(s)) {
            const rows = this.tables.images.filter(i => i.user_id === params[0]);
            return [{ cnt: rows.length, total: rows.reduce((a, b) => a + (b.size_bytes || 0), 0) }];
        }
        if (/FROM audios WHERE user_id = \?$/i.test(s)) {
            const rows = this.tables.audios.filter(a => a.user_id === params[0]);
            return [{ cnt: rows.length, total: rows.reduce((a, b) => a + (b.size_bytes || 0), 0) }];
        }
        if (/FROM images WHERE r2_key = \? AND user_id = \?/i.test(s)) {
            return this.tables.images.filter(i => i.r2_key === params[0] && i.user_id === params[1]);
        }
        if (/FROM audios WHERE r2_key = \? AND user_id = \?/i.test(s)) {
            return this.tables.audios.filter(a => a.r2_key === params[0] && a.user_id === params[1]);
        }
        return [];
    }

    private exec(sql: string, params: any[]): number {
        const s = sql.trim().replace(/\s+/g, ' ');
        if (/^(ALTER|CREATE|INSERT OR IGNORE)/i.test(s)) {
            return 0;
        }
        if (/^UPDATE users SET voice_tokens_used = \?, voice_period_start = \? WHERE id = \?$/i.test(s)) {
            const u = this.tables.users.find(r => r.id === params[2]);
            if (!u) return 0;
            u.voice_tokens_used = params[0];
            u.voice_period_start = params[1];
            return 1;
        }
        if (/^UPDATE users SET voice_token_limit = \?, voice_tokens_used = \?, voice_reset_period = \?, voice_period_start = \? WHERE id = \?$/i.test(s)) {
            const u = this.tables.users.find(r => r.id === params[4]);
            if (!u) return 0;
            u.voice_token_limit = params[0];
            u.voice_tokens_used = params[1];
            u.voice_reset_period = params[2];
            u.voice_period_start = params[3];
            return 1;
        }
        if (/^UPDATE users SET voice_tokens_used = voice_tokens_used \+ \?/i.test(s)) {
            const u = this.tables.users.find(r => r.id === params[1]);
            const limit = u?.voice_token_limit ?? 3000;
            if (!u || (limit >= 0 && (u.voice_tokens_used ?? 0) + params[2] > limit)) return 0;
            u.voice_tokens_used = (u.voice_tokens_used ?? 0) + params[0];
            return 1;
        }
        if (/^UPDATE users SET voice_tokens_used = MAX/i.test(s)) {
            const u = this.tables.users.find(r => r.id === params[1]);
            if (!u) return 0;
            u.voice_tokens_used = Math.max(0, u.voice_tokens_used - params[0]);
            return 1;
        }
        if (/^INSERT INTO voice_usage_logs/i.test(s)) {
            this.tables.voice_usage_logs.push({
                id: this.nextId++,
                user_id: params[0],
                duration_sec: params[1],
                tokens_charged: params[2],
                provider: params[3],
                lang: params[4],
                created_at: params[5],
            });
            return 1;
        }
        if (/^INSERT INTO app_settings/i.test(s)) {
            const existing = this.tables.app_settings.find(r => r.key === params[0]);
            if (existing) existing.value = params[1];
            else this.tables.app_settings.push({ key: params[0], value: params[1] });
            return 1;
        }
        if (/^INSERT INTO audios/i.test(s)) {
            this.tables.audios.push({
                id: params[0],
                user_id: params[1],
                r2_key: params[2],
                content_type: params[3],
                duration_ms: params[4],
                size_bytes: params[5],
            });
            return 1;
        }
        if (/^DELETE FROM audios WHERE r2_key = \? AND user_id = \?$/i.test(s)) {
            const before = this.tables.audios.length;
            this.tables.audios = this.tables.audios.filter(a => !(a.r2_key === params[0] && a.user_id === params[1]));
            return before - this.tables.audios.length;
        }
        return 0;
    }
}

class VoiceMockR2 {
    store = new Map<string, { bytes: Uint8Array; contentType: string }>();
    async put(key: string, data: Uint8Array, opts?: { httpMetadata?: { contentType?: string } }) {
        this.store.set(key, { bytes: data, contentType: opts?.httpMetadata?.contentType || 'application/octet-stream' });
    }
    async get(key: string) {
        const entry = this.store.get(key);
        if (!entry) return null;
        return {
            body: entry.bytes,
            httpMetadata: { contentType: entry.contentType },
        };
    }
    async delete(key: string) {
        this.store.delete(key);
    }
}

function makeFakeM4aBytes(): Uint8Array {
    // 16-byte valid MP4/M4A 'ftypM4A ' header
    const bytes = new Uint8Array(16);
    bytes[3] = 0x10;
    bytes.set([0x66, 0x74, 0x79, 0x70, 0x4D, 0x34, 0x41, 0x20], 4); // ftypM4A 
    return bytes;
}

function bytesToBase64(bytes: Uint8Array): string {
    return btoa(String.fromCharCode(...bytes));
}

describe('Voice STT, token limits & R2 audio uploads', () => {
    let db: VoiceMockD1;
    let r2: VoiceMockR2;
    let env: Env;

    beforeEach(() => {
        resetVoiceSchemaFlagForTests();
        db = new VoiceMockD1();
        r2 = new VoiceMockR2();
        env = {
            DB: db as unknown as D1Database,
            IMAGES: r2 as unknown as R2Bucket,
            JWT_SECRET: 'test-secret-0123456789abcdef',
            ENV: 'test',
            ADMIN_SECRET: 'super-secret-admin-key',
            AI: {
                async run() {
                    return { text: 'Салом дунё, бугунки учрашув соат учда' };
                },
            },
        };
    });

    it('detects M4A, WAV, OGG, WebM, MP3 magic bytes and rejects bogus data', () => {
        expect(detectAudioType(makeFakeM4aBytes())).toEqual({ mime: 'audio/mp4', ext: 'm4a' });
        const wav = new Uint8Array([0x52, 0x49, 0x46, 0x46, 0, 0, 0, 0, 0x57, 0x41, 0x56, 0x45]);
        expect(detectAudioType(wav)).toEqual({ mime: 'audio/wav', ext: 'wav' });
        expect(detectAudioType(new Uint8Array([0x3C, 0x73, 0x76, 0x67]))).toBeNull();
    });

    it('normalizes Uzbek Cyrillic STT output to Uzbek Latin', () => {
        expect(cyrillicUzToLatin('Салом дунё, ўғил бола қалай')).toBe("Salom dunyo, o'g'il bola qalay");
        expect(cyrillicUzToLatin('Тошкент шаҳри ва ғишт')).toBe("Toshkent shahri va g'isht");
    });

    it('rejects non-Google password accounts on POST /ai/transcribe with 403', async () => {
        const emailUser = db.seed('users', {
            email: 'plain@example.com',
            password_hash: 'pbkdf2:abc',
            voice_token_limit: 3000,
            voice_tokens_used: 0,
            voice_reset_period: 'monthly',
            voice_period_start: Date.now(),
        });

        const req = new Request('https://example.com/ai/transcribe', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                audio_base64: bytesToBase64(makeFakeM4aBytes()),
                duration_ms: 5000,
                app_lang: 'uz',
            }),
        });

        const resp = await transcribeVoiceRoute(req, emailUser.id, env);
        expect(resp.status).toBe(403);
        const body: any = await resp.json();
        expect(body.code).toBe('google_account_required');
    });

    it('transcribes audio for Google user, converts UZ Cyrillic to Latin, and deducts tokens', async () => {
        const googleUser = db.seed('users', {
            email: 'user@gmail.com',
            password_hash: '!google-oauth',
            voice_token_limit: 3000,
            voice_tokens_used: 0,
            voice_reset_period: 'monthly',
            voice_period_start: Date.now(),
        });

        const req = new Request('https://example.com/ai/transcribe', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                audio_base64: bytesToBase64(makeFakeM4aBytes()),
                duration_ms: 12000, // 12 seconds -> 120 tokens
                app_lang: 'uz',
            }),
        });

        const resp = await transcribeVoiceRoute(req, googleUser.id, env);
        expect(resp.status).toBe(200);
        const data: any = await resp.json();
        expect(data.text).toBe('Salom dunyo, bugunki uchrashuv soat uchda');
        expect(data.tokens_charged).toBe(120);
        expect(data.tokens_remaining).toBe(2880);
        expect(data.provider).toBe('workers_ai_whisper');

        const quotaResp = await getVoiceQuotaRoute(googleUser.id, env);
        const quotaData: any = await quotaResp.json();
        expect(quotaData.tokens_used).toBe(120);
        expect(quotaData.tokens_remaining).toBe(2880);
    });

    it('returns 429 quota_exceeded when Google user lacks sufficient tokens', async () => {
        const googleUser = db.seed('users', {
            email: 'user2@gmail.com',
            password_hash: '!google-oauth',
            voice_token_limit: 100,
            voice_tokens_used: 90,
            voice_reset_period: 'monthly',
            voice_period_start: Date.now(),
        });

        const req = new Request('https://example.com/ai/transcribe', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                audio_base64: bytesToBase64(makeFakeM4aBytes()),
                duration_ms: 5000, // needs 50 tokens, only 10 left
                app_lang: 'uz',
            }),
        });

        const resp = await transcribeVoiceRoute(req, googleUser.id, env);
        expect(resp.status).toBe(429);
        const body: any = await resp.json();
        expect(body.code).toBe('quota_exceeded');
    });

    it('allows admin to update user voice limit, reset usage, and update global settings', async () => {
        const googleUser = db.seed('users', {
            email: 'user3@gmail.com',
            password_hash: '!google-oauth',
            voice_token_limit: 3000,
            voice_tokens_used: 500,
            voice_reset_period: 'monthly',
            voice_period_start: Date.now(),
        });

        const patchUserReq = new Request(`https://example.com/admin/users/${googleUser.id}/voice-limit`, {
            method: 'PATCH',
            headers: {
                'Content-Type': 'application/json',
                'X-Admin-Key': 'super-secret-admin-key',
            },
            body: JSON.stringify({
                voice_token_limit: 18000,
                voice_reset_period: 'daily',
                reset_used: true,
            }),
        });

        const res = await adminUpdateUserVoiceLimitRoute(patchUserReq, env, googleUser.id);
        expect(res.status).toBe(200);
        const body: any = await res.json();
        expect(body.voice_token_limit).toBe(18000);
        expect(body.voice_tokens_used).toBe(0);
        expect(body.voice_reset_period).toBe('daily');

        const patchSettingsReq = new Request('https://example.com/admin/voice-settings', {
            method: 'PATCH',
            headers: {
                'Content-Type': 'application/json',
                'X-Admin-Key': 'super-secret-admin-key',
            },
            body: JSON.stringify({
                default_google_voice_tokens: 6000,
                default_voice_reset_period: 'daily',
                stt_provider: 'free_ai',
            }),
        });
        const sRes = await adminUpdateVoiceSettingsRoute(patchSettingsReq, env);
        expect(sRes.status).toBe(200);
        const sBody: any = await sRes.json();
        expect(sBody.voice_settings.default_google_voice_tokens).toBe(6000);
        expect(sBody.voice_settings.stt_provider).toBe('free_ai');
    });

    it('uploads, serves, and deletes R2 audio recordings with owner scoping', async () => {
        const ownerId = 10;
        const otherId = 20;

        const uploadReq = new Request('https://notes.example.com/upload/audio', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                filename: 'voice_1.m4a',
                content_type: 'audio/mp4',
                duration_ms: 8400,
                data: bytesToBase64(makeFakeM4aBytes()),
            }),
        });

        const upRes = await handleAudioUpload(uploadReq, env, ownerId);
        expect(upRes.status).toBe(200);
        const upData: any = await upRes.json();
        expect(upData.r2_key).toMatch(/^audios\/10\//);
        expect(upData.duration_ms).toBe(8400);

        // Other user cannot fetch or delete
        const forbiddenGet = await serveFile(`/files/${upData.r2_key}`, otherId, env);
        expect(forbiddenGet.status).toBe(404);

        const ownerGet = await serveFile(`/files/${upData.r2_key}`, ownerId, env);
        expect(ownerGet.status).toBe(200);
        expect(ownerGet.headers.get('Content-Type')).toBe('audio/mp4');

        const ownerDel = await deleteFile(`/files/${upData.r2_key}`, ownerId, env);
        expect(ownerDel.status).toBe(200);
        expect(r2.store.has(upData.r2_key)).toBe(false);
    });

    it('calls official VoiceLab POST /v1/stt with Idempotency-Key & audio field, then polls until completed', async () => {
        const googleUser = db.seed('users', {
            email: 'voicelab@gmail.com',
            password_hash: '!google-oauth',
            voice_token_limit: 3000,
            voice_tokens_used: 0,
            voice_reset_period: 'monthly',
            voice_period_start: Date.now(),
        });

        const originalFetch = globalThis.fetch;
        let postHeaders: Record<string, string> = {};
        let hasAudioField = false;
        let langField = '';
        let pollCalls = 0;

        globalThis.fetch = (async (input: any, init?: RequestInit) => {
            const url = typeof input === 'string' ? input : input.url;
            if (url === 'https://api.voicelab.uz/v1/stt') {
                const hdrs = new Headers(init?.headers);
                postHeaders = {
                    authorization: hdrs.get('Authorization') || '',
                    idempotencyKey: hdrs.get('Idempotency-Key') || '',
                };
                const form = init?.body as FormData;
                hasAudioField = form.get('audio') !== null;
                langField = String(form.get('language') || '');
                return new Response(
                    JSON.stringify({ id: 'stt_01JTEST', status: 'queued', request_id: 'req_01JTEST' }),
                    { status: 202, headers: { 'Content-Type': 'application/json' } }
                );
            }
            if (url === 'https://api.voicelab.uz/v1/stt/transcriptions/stt_01JTEST') {
                pollCalls++;
                return new Response(
                    JSON.stringify({
                        id: 'stt_01JTEST',
                        status: 'completed',
                        transcript: 'Assalomu alaykum, Xorazmdan salom!',
                        language: 'uz',
                    }),
                    { status: 200, headers: { 'Content-Type': 'application/json' } }
                );
            }
            throw new Error(`Unexpected fetch URL: ${url}`);
        }) as typeof fetch;

        try {
            const vlEnv: Env = {
                ...env,
                VOICELAB_API_KEY: 'vlk_test_key_1234',
            };
            const req = new Request('https://example.com/ai/transcribe', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    audio_base64: bytesToBase64(makeFakeM4aBytes()),
                    duration_ms: 4000,
                    app_lang: 'uz',
                }),
            });
            const resp = await transcribeVoiceRoute(req, googleUser.id, vlEnv);
            expect(resp.status).toBe(200);
            const data: any = await resp.json();
            expect(data.provider).toBe('voicelab');
            expect(data.text).toBe('Assalomu alaykum, Xorazmdan salom!');
            expect(data.tokens_charged).toBe(40);
            expect(postHeaders.authorization).toBe('Bearer vlk_test_key_1234');
            expect(postHeaders.idempotencyKey.length).toBeGreaterThanOrEqual(32);
            expect(hasAudioField).toBe(true);
            expect(langField).toBe('uz');
            expect(pollCalls).toBe(1);
        } finally {
            globalThis.fetch = originalFetch;
        }
    });
});

describe('temporary test access', () => {
    const key = 'k'.repeat(40);
    const req = (value?: string) =>
        new Request('https://x/ai/quota', { headers: value ? { 'X-Voice-Test-Key': value } : {} });

    it('needs a configured key and an exact match', () => {
        expect(isVoiceTestRequest(req(key), { VOICE_TEST_KEY: key } as Env)).toBe(true);
        expect(isVoiceTestRequest(req('wrong'), { VOICE_TEST_KEY: key } as Env)).toBe(false);
        expect(isVoiceTestRequest(req(), { VOICE_TEST_KEY: key } as Env)).toBe(false);
        expect(isVoiceTestRequest(req(''), {} as Env)).toBe(false);
    });
});

describe('recording length', () => {
    it('is read from the MP4 header', () => {
        const bytes = new Uint8Array(48);
        bytes.set([0x6d, 0x76, 0x68, 0x64], 4);
        const view = new DataView(bytes.buffer);
        view.setUint32(20, 1000);
        view.setUint32(24, 42_500);
        expect(mp4DurationMs(bytes)).toBe(42_500);
        expect(mp4DurationMs(new Uint8Array(48))).toBeNull();
    });
});
