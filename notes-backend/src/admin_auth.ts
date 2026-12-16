import { Env } from './types';
import { getUserId } from './utils';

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
    const headerKey = request.headers.get('X-Admin-Key')?.trim() || '';
    if (env.ADMIN_SECRET && env.ADMIN_SECRET.trim().length >= 8 && headerKey) {
        if (constantTimeEquals(headerKey, env.ADMIN_SECRET.trim())) {
            return { authorized: true, adminEmail: 'admin-key@notes.raximjonov.uz' };
        }
    }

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
