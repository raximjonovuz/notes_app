/**
 * Runs the routes against a real SQLite database (node:sqlite) built from the
 * project's own migrations, so the SQL itself is tested.
 */
import { readdirSync, readFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { beforeEach, describe, expect, it } from 'vitest';
import worker from '../src/index';
import { generateToken } from '../src/auth';
import { cleanupRateLimits } from '../src/rate_limit';
import { newInstallFunnel } from '../src/routes/telemetry';
import { resetVoiceSchemaFlagForTests, transcribeVoiceRoute } from '../src/routes/voice';
import type { Env } from '../src/types';

// vite does not know node:sqlite yet, so load it through require.
const { DatabaseSync } = createRequire(import.meta.url)('node:sqlite');

function openD1() {
    const db = new DatabaseSync(':memory:');
    const dir = new URL('../migrations/', import.meta.url);
    for (const f of readdirSync(dir).sort()) db.exec(readFileSync(new URL(f, dir), 'utf8'));
    const prepare = (sql: string) => {
        let args: any[] = [];
        const st = {
            bind: (...a: any[]) => ((args = a), st),
            first: async () => db.prepare(sql).get(...args) ?? null,
            all: async () => ({ results: db.prepare(sql).all(...args) }),
            run: async () => ({ meta: { changes: Number(db.prepare(sql).run(...args).changes) } }),
        };
        return st;
    };
    return { raw: db, prepare, batch: async (s: any[]) => { const out = []; for (const x of s) out.push(await x.run()); return out; } };
}

const NOTE = 'aaaaaaaa-0000-4000-8000-000000000001';
let d1: ReturnType<typeof openD1>;
let files: Set<string>;
let env: Env;

beforeEach(() => {
    resetVoiceSchemaFlagForTests();
    d1 = openD1();
    files = new Set();
    env = {
        DB: d1,
        IMAGES: { delete: async (k: string | string[]) => [k].flat().forEach((x) => files.delete(x)) },
        JWT_SECRET: 'x'.repeat(40),
        ENV: 'test',
    } as unknown as Env;
    for (const id of [1, 2]) d1.raw.prepare("INSERT INTO users (id, email, password_hash) VALUES (?, ?, '!google-oauth')").run(id, `u${id}@x.uz`);
});

async function call(method: string, path: string, user: number | string, body?: unknown) {
    const token = typeof user === 'number' ? await generateToken(user, env) : user;
    const res = await worker.fetch(
        new Request(`https://n.test${path}`, {
            method,
            headers: { Authorization: `Bearer ${token}` },
            body: body === undefined ? undefined : JSON.stringify(body),
        }),
        env,
        {} as ExecutionContext
    );
    return { status: res.status, body: (await res.json()) as any };
}
const save = (content: string, extra: object = {}, user = 1) => call('POST', '/notes', user, { id: NOTE, title: 't', content, ...extra });

describe('two devices editing one note', () => {
    it('refuses to overwrite a version the client has not seen', async () => {
        const first = (await save('v1', { base_change_id: 0 })).body.note;
        const phone = await save('phone', { base_change_id: first.change_id });
        expect(phone.status).toBe(200);

        const web = await save('web', { base_change_id: first.change_id });
        expect(web.status).toBe(409);
        expect(web.body.note.content).toBe('phone');
        expect((await call('GET', `/notes/${NOTE}`, 1)).body.note.content).toBe('phone');

        expect((await save('merged', { base_change_id: web.body.note.change_id })).status).toBe(200);
    });

    it('also refuses when the other save lands between the check and the write', async () => {
        const first = (await save('v1', { base_change_id: 0 })).body.note;
        const batch = d1.batch;
        d1.batch = async (s) => {
            d1.batch = batch;
            await save('sneaked in');
            return batch(s);
        };
        const late = await save('late', { base_change_id: first.change_id });
        expect(late.status).toBe(409);
        expect(late.body.note.content).toBe('sneaked in');
    });

    it('still accepts old app versions that send no base_change_id', async () => {
        await save('v1');
        expect((await save('v2')).body.note.content).toBe('v2');
    });
});

describe('pin and reminder', () => {
    const AT = 1_900_000_000_000;
    const read = async () => {
        const { is_pinned, reminder_at, reminder_repeat, reminder_alert_mode } = (await call('GET', `/notes/${NOTE}`, 1)).body.note;
        return [is_pinned, reminder_at, reminder_repeat, reminder_alert_mode];
    };
    const full = { is_pinned: 1, reminder_at: AT, reminder_repeat: 'DAILY', reminder_alert_mode: 'ALARM' };

    it('are unknown until an app sends them, then survive saves that do not mention them', async () => {
        await save('v1');
        expect(await read()).toEqual([null, null, null, null]);
        await save('v2', full);
        expect(await read()).toEqual([1, AT, 'DAILY', 'ALARM']);
        // An older app or the website; then a new app that did not change them.
        await save('v3');
        await save('v4', { is_pinned: null, reminder_at: null });
        expect(await read()).toEqual([1, AT, 'DAILY', 'ALARM']);
        for (const path of ['/notes', '/notes?since=0']) {
            expect((await call('GET', path, 1)).body.notes[0]).toMatchObject(full);
        }
    });

    it('can be removed separately', async () => {
        await save('v1', full);
        await save('v2', { is_pinned: 0 });
        expect(await read()).toEqual([0, AT, 'DAILY', 'ALARM']);
        await save('v3', { reminder_at: 0 });
        expect(await read()).toEqual([0, 0, 'NONE', 'SOUND']);
    });

    it('ignores values that make no sense', async () => {
        await save('v1', { reminder_at: -5 });
        await save('v2', { reminder_at: 'soon' });
        await save('v3', { reminder_at: 9e15 });
        expect((await read())[1]).toBe(null);
        await save('v4', { reminder_at: AT, reminder_repeat: 'x', reminder_alert_mode: 7 });
        expect((await read()).slice(1)).toEqual([AT, 'NONE', 'SOUND']);
    });

    it('a deleted note keeps no reminder', async () => {
        await save('v1', full);
        await call('DELETE', `/notes/${NOTE}`, 1);
        expect(d1.raw.prepare('SELECT reminder_at AS r FROM notes').get().r).toBe(null);
    });
});

describe('folder and lock', () => {
    const read = async () => {
        const { folder, is_locked } = (await call('GET', `/notes/${NOTE}`, 1)).body.note;
        return [folder, is_locked];
    };

    it('are unknown until an app sends them, then survive saves that do not mention them', async () => {
        await save('v1');
        expect(await read()).toEqual([null, null]);
        await save('v2', { folder: ' Shaxsiy ', is_locked: 1 });
        expect(await read()).toEqual(['Shaxsiy', 1]);
        await save('v3');
        await save('v4', { folder: null, is_locked: null });
        // The lock alone says nothing: the two travel together.
        await save('v5', { is_locked: 0 });
        expect(await read()).toEqual(['Shaxsiy', 1]);
        for (const path of ['/notes', '/notes?since=0']) {
            expect((await call('GET', path, 1)).body.notes[0]).toMatchObject({ folder: 'Shaxsiy', is_locked: 1 });
        }
    });

    it('a note can be taken out; without a folder there is no lock', async () => {
        await save('v1', { folder: 'Ish', is_locked: 1 });
        await save('v2', { folder: '', is_locked: 1 });
        expect(await read()).toEqual(['', 0]);
    });

    it('a long name is cut and does not stop the save; a deleted note keeps no folder', async () => {
        await save('v1', { folder: 'a'.repeat(200), is_locked: 0 });
        expect((await read())[0]).toBe('a'.repeat(60));
        await call('DELETE', `/notes/${NOTE}`, 1);
        expect(d1.raw.prepare('SELECT folder AS f FROM notes').get().f).toBe(null);
    });
});

describe('session', () => {
    it('refresh returns a working token; an invalid one is refused', async () => {
        const res = await call('POST', '/auth/refresh', 1);
        expect((await call('GET', '/auth/me', res.body.token)).body.user.email).toBe('u1@x.uz');
        expect((await call('POST', '/auth/refresh', 'bad.token.x')).status).toBe(401);
    });
});

describe('DELETE /auth/account', () => {
    it('removes everything of that user, nothing of others, and kills the token', async () => {
        const now = Date.now();
        for (const u of [1, 2]) {
            await call('POST', '/notes', u, { id: NOTE.slice(0, -1) + u, title: 't', content: 'c' });
            for (const [table, key] of [['images', `uploads/${u}/a.jpg`], ['audios', `audios/${u}/a.m4a`]]) {
                d1.raw.prepare(`INSERT INTO ${table} (id, user_id, r2_key, content_type, size_bytes) VALUES (?, ?, ?, 'x', 1)`).run(key, u, key);
                files.add(key);
            }
            d1.raw.prepare('INSERT INTO device_installs (install_id, user_id, first_seen_at, last_seen_at) VALUES (?, ?, ?, ?)').run(`d${u}`, u, now, now);
            d1.raw.prepare("INSERT INTO usage_sessions (session_id, install_id, user_id, started_at, ended_at, day_bucket) VALUES (?, ?, NULL, ?, ?, 'd')").run(`s${u}`, `d${u}`, now, now);
            d1.raw.prepare("INSERT INTO voice_usage_logs (user_id, duration_sec, tokens_charged, provider, lang, created_at) VALUES (?, 1, 1, 'p', 'uz', ?)").run(u, now);
        }
        const token = await generateToken(1, env);
        expect((await call('DELETE', '/auth/account', token)).status).toBe(200);

        for (const t of ['notes', 'change_log', 'images', 'audios', 'device_installs', 'usage_sessions', 'voice_usage_logs', 'users']) {
            expect([t, d1.raw.prepare(`SELECT COUNT(*) AS n FROM ${t}`).get().n]).toEqual([t, 1]);
        }
        expect([...files]).toEqual(['uploads/2/a.jpg', 'audios/2/a.m4a']);
        expect((await call('GET', '/auth/me', token)).status).toBe(401);
    });

    it('keeps the account when files cannot be deleted, so the user can retry', async () => {
        d1.raw.prepare("INSERT INTO images (id, user_id, r2_key, content_type, size_bytes) VALUES ('i', 1, 'k', 'x', 1)").run();
        env.IMAGES.delete = async () => { throw new Error('r2 down'); };
        expect((await call('DELETE', '/auth/account', 1)).status).toBe(500);
        expect((await call('GET', '/auth/me', 1)).status).toBe(200);
    });
});

describe('voice limit', () => {
    const send = (bytes: Uint8Array) =>
        transcribeVoiceRoute(
            new Request('https://n.test/ai/transcribe', {
                method: 'POST',
                body: JSON.stringify({ audio_base64: Buffer.from(bytes).toString('base64'), duration_ms: 1000, app_lang: 'uz' }),
            }),
            1,
            env
        );
    const mp3 = (size: number) => { const b = new Uint8Array(size); b.set([0x49, 0x44, 0x33]); return b; };

    it('a long file that claims one second is refused or charged by its size', async () => {
        env.AI = { run: async () => ({ text: 'salom' }) };
        expect((await send(mp3(2_000_000))).status).toBe(413);
        const minute: any = await (await send(mp3(240_000))).json();
        expect(minute.tokens_charged).toBe(600);
    });

    it('allows ten requests a minute', async () => {
        env.AI = { run: async () => ({ text: 'salom' }) };
        const codes = [];
        for (let i = 0; i < 11; i++) codes.push((await send(mp3(100))).status);
        // A new minute may begin during the loop, so only the total matters there.
        expect(codes.slice(0, 10).every((c) => c === 200)).toBe(true);
        expect(codes[10] === 429 || new Date().getSeconds() < 2).toBe(true);
    });
});

it('old rate-limit rows, which hold IP addresses, are removed', async () => {
    const minute = Math.floor(Date.now() / 60_000);
    d1.raw.prepare("INSERT INTO rate_limits (key, window_start, count) VALUES ('ip', ?, 1), ('ip', ?, 1)").run(minute, minute - 3000);
    await cleanupRateLimits(env);
    expect(d1.raw.prepare('SELECT COUNT(*) AS n FROM rate_limits').get().n).toBe(1);
});

it('new installs: counts first note and sign-in, once each, and skips old app versions', async () => {
    const ping = (install: string, extra: object, token?: string) =>
        worker.fetch(
            new Request('https://n.test/telemetry/session', {
                method: 'POST',
                headers: token ? { Authorization: `Bearer ${token}` } : {},
                body: JSON.stringify({ install_id: install, session_id: `${install}-s`, platform: 'android', duration_sec: 1, ...extra }),
            }),
            env,
            {} as ExecutionContext
        );
    await ping('install-old', {});
    await ping('install-a', { has_note: false });
    await ping('install-b', { has_note: false });
    await ping('install-b', { has_note: true });
    const at = d1.raw.prepare("SELECT first_note_at AS t FROM install_milestones WHERE install_id = 'install-b'").get().t;
    await ping('install-b', { has_note: true }, await generateToken(1, env));
    await ping('install-b', { has_note: false });
    expect(d1.raw.prepare("SELECT first_note_at AS t FROM install_milestones WHERE install_id = 'install-b'").get().t).toBe(at);
    expect({ ...(await newInstallFunnel(env)) }).toEqual({ installs: 2, wrote_note: 1, signed_in: 1 });
});
