import { Env } from './types';
import { corsHeaders, errorResponse, getUserId } from './utils';
import { deleteAccountRoute, googleAuthRoute, loginRoute, logoutRoute, meRoute, refreshRoute, registerRoute } from './routes/auth';
import { deleteNote, getNote, listNotes, upsertNote, runRetention } from './routes/notes';
import { cleanupOrphanAudios, deleteFile, handleAudioUpload, handleUpload, serveFile } from './routes/upload';
import { adminDashboardRoute, recordSessionRoute, runTelemetryRetention } from './routes/telemetry';
import { cleanupRateLimits } from './rate_limit';
import {
    adminUpdateUserVoiceLimitRoute,
    adminUpdateVoiceSettingsRoute,
    getVoiceQuotaRoute,
    transcribeVoiceRoute,
} from './routes/voice';

export default {
    async fetch(
        request: Request,
        env: Env,
        _ctx: ExecutionContext
    ): Promise<Response> {
        const url = new URL(request.url);
        const path = url.pathname;
        const method = request.method;

        // Single outer try/catch so server-side misconfiguration (missing
        // JWT_SECRET, etc.) translates to a 500 rather than a 5xx-shaped
        // crash. Routes are awaited: a returned promise would reject outside
        // this block and reach the client as a bare platform error.
        try {
            // CORS preflight
            if (method === 'OPTIONS') {
                return new Response(null, { status: 204, headers: corsHeaders() });
            }

            // Health check
            if (path === '/health' && method === 'GET') {
                return new Response('Notes Backend API — v5.3', {
                    headers: { 'Content-Type': 'text/plain', ...corsHeaders() },
                });
            }

            // Public auth routes
            if (path === '/auth/register' && method === 'POST') {
                return await registerRoute(request, env);
            }
            if (path === '/auth/login' && method === 'POST') {
                return await loginRoute(request, env);
            }
            if (path === '/auth/google' && method === 'POST') {
                return await googleAuthRoute(request, env);
            }

            // Telemetry route (accepts both anonymous and authenticated device sessions)
            if (path === '/telemetry/session' && method === 'POST') {
                return await recordSessionRoute(request, env);
            }

            // Admin dashboard & settings API (authenticates via X-Admin-Key or Admin Bearer JWT)
            if (path === '/admin/dashboard' && method === 'GET') {
                return await adminDashboardRoute(request, env);
            }
            if (path === '/admin/voice-settings' && method === 'PATCH') {
                return await adminUpdateVoiceSettingsRoute(request, env);
            }
            const adminUserVoiceMatch = path.match(/^\/admin\/users\/(\d+)\/voice-limit$/);
            if (adminUserVoiceMatch && method === 'PATCH') {
                return await adminUpdateUserVoiceLimitRoute(request, env, Number(adminUserVoiceMatch[1]));
            }

            // If not an API request, let Cloudflare Workers Static Assets serve it (Web App SPA)
            const isApiRequest =
                path.startsWith('/notes') ||
                path.startsWith('/auth') ||
                path.startsWith('/upload') ||
                path.startsWith('/files') ||
                path.startsWith('/telemetry') ||
                path.startsWith('/ai') ||
                path.startsWith('/admin/');
            if (!isApiRequest && env.ASSETS) {
                return await env.ASSETS.fetch(request);
            }

            // Root fallback if static assets are not bound
            if (path === '/' && method === 'GET') {
                return new Response('Notes Backend API — v5.3', {
                    headers: { 'Content-Type': 'text/plain', ...corsHeaders() },
                });
            }

            // Authenticated routes — bearer token required.
            // V5.3 (BUG 6 fix): /files/<key> was previously a public route and
            // leaked R2 URLs across users. Now everything below this line is
            // gated by getUserId(); serveFile() checks ownership against the
            // images table.
            const userId = await getUserId(request, env);
            if (!userId) {
                return errorResponse('Unauthorized', 401);
            }

            if (path === '/auth/me' && method === 'GET') {
                return await meRoute(userId, env);
            }
            if (path === '/auth/logout' && method === 'POST') {
                return await logoutRoute(userId, env);
            }
            if (path === '/auth/refresh' && method === 'POST') {
                return await refreshRoute(userId, env);
            }
            if (path === '/auth/account' && method === 'DELETE') {
                return await deleteAccountRoute(userId, env);
            }
            if (path === '/notes' && method === 'GET') {
                return await listNotes(request, userId, env);
            }
            if (path === '/notes' && method === 'POST') {
                return await upsertNote(request, userId, env);
            }
            if (path.startsWith('/notes/') && method === 'GET') {
                return await getNote(path, userId, env);
            }
            if (path.startsWith('/notes/') && method === 'DELETE') {
                return await deleteNote(path, userId, env);
            }
            if (path === '/upload' && method === 'POST') {
                return await handleUpload(request, env, userId);
            }
            if (path === '/upload/audio' && method === 'POST') {
                return await handleAudioUpload(request, env, userId);
            }
            if (path === '/ai/quota' && method === 'GET') {
                return await getVoiceQuotaRoute(userId, env);
            }
            if (path === '/ai/transcribe' && method === 'POST') {
                return await transcribeVoiceRoute(request, userId, env);
            }
            if (path.startsWith('/files/') && method === 'GET') {
                return await serveFile(path, userId, env);
            }
            // A8 — explicit file delete. Owner-scoped: 404 for both
            // "no such key" and "key belongs to another user" so
            // cross-user existence is never leaked.
            if (path.startsWith('/files/') && method === 'DELETE') {
                return await deleteFile(path, userId, env);
            }

            if (env.ASSETS && !isApiRequest) {
                return await env.ASSETS.fetch(request);
            }

            return errorResponse('Not Found', 404);
        } catch (e) {
            // Never log secrets — `e` may include user input or config echoes.
            console.error('Unhandled error:', e instanceof Error ? e.message : String(e));
            return errorResponse('Internal server error', 500);
        }
    },

    // A6: scheduled handler — runs daily at 03:00 UTC (see wrangler.toml
    // `[triggers] crons`). Hard-deletes change_log and soft-deleted notes
    // older than the 90-day retention window.
    //
    // We do not block on the promise; `ctx.waitUntil` lets the Worker
    // keep the isolate alive until the job finishes without holding
    // the cron response open.
    async scheduled(
        _event: ScheduledController,
        env: Env,
        ctx: ExecutionContext
    ): Promise<void> {
        ctx.waitUntil((async () => {
            await runRetention(env);
            await runTelemetryRetention(env);
            await cleanupOrphanAudios(env);
            await cleanupRateLimits(env);
            // disabled: images.note_id is never populated; re-enable after binding
        })());
    },
} satisfies ExportedHandler<Env>;
