import type { Note, User } from '../types/note';
import {
  getStoredToken,
  setStoredToken,
  getStoredUser,
  setStoredUser,
  clearAuthSession,
  updateLastActive,
  setUnsyncedNote,
  getUnsyncedNotes,
} from './storage';

export { getStoredToken, setStoredToken, getStoredUser, setStoredUser };

// Determine base URL:
// In dev: Vite proxies /auth, /notes, /upload to https://notes-backend.raximjonozod1727.workers.dev
// In production or custom domain:
const DEFAULT_PROD_API = 'https://notes-backend.raximjonozod1727.workers.dev';
const API_BASE: string = (() => {
  if (typeof window === 'undefined') return '';
  if (import.meta.env.VITE_API_BASE_URL) {
    return import.meta.env.VITE_API_BASE_URL;
  }
  const hostname = window.location.hostname;
  // If running on custom domain notes.raximjonov.uz or workers.dev, routes are same-origin
  if (hostname === 'notes.raximjonov.uz' || hostname.endsWith('.workers.dev')) {
    return '';
  }
  // If running on localhost in dev, Vite proxy handles relative paths
  if (hostname === 'localhost' || hostname === '127.0.0.1') {
    return '';
  }
  // Otherwise default to the live worker
  return DEFAULT_PROD_API;
})();

/** The note was changed on another device; `server` is its current version. */
class NoteConflictError extends Error {
  server: Note;
  constructor(server: Note) {
    super('Note changed on another device');
    this.server = server;
  }
}

/** What `saveNote` did. `copy` is another device's version, kept as a separate note. */
export interface SaveResult {
  note: Note;
  copy?: Note;
}

// Saves of one note run one after another, each on top of the version the
// previous one produced; otherwise quick edits would conflict with themselves.
const saveQueue = new Map<string, Promise<unknown>>();
const savedChangeId = new Map<string, number>();

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const token = getStoredToken();
  const headers = new Headers(options.headers || {});

  if (token && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  if (!headers.has('Content-Type') && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json');
  }

  const fullUrl = API_BASE ? `${API_BASE}${path}` : path;

  const res = await fetch(fullUrl, {
    ...options,
    headers,
  });

  if (res.status === 401) {
    clearAuthSession();
    window.dispatchEvent(new Event('notes:unauthorized'));
    throw new Error('Sessiya muddati tugadi. Qaytadan kiring.');
  }

  if (!res.ok) {
    let msg = `So'rov xatosi (${res.status})`;
    try {
      const errData = await res.json();
      if (res.status === 409 && errData?.note) throw new NoteConflictError(errData.note);
      if (errData && errData.error) msg = errData.error;
      else if (errData && errData.message) msg = errData.message;
    } catch (e) {
      if (e instanceof NoteConflictError) throw e;
      // not json
    }
    throw new Error(msg);
  }

  // Update session active timestamp on any successful authenticated request
  if (token) {
    updateLastActive();
  }

  return res.json() as Promise<T>;
}

// Note text decides these addresses, so the token may only go to our own servers.
const FILE_ORIGINS = new Set([DEFAULT_PROD_API, 'https://notes.raximjonov.uz']);

export function isOwnFileUrl(url: string): boolean {
  try {
    const parsed = new URL(url, window.location.origin);
    const own =
      parsed.origin === window.location.origin ||
      FILE_ORIGINS.has(parsed.origin) ||
      (API_BASE !== '' && parsed.origin === new URL(API_BASE).origin);
    return own && parsed.pathname.startsWith('/files/');
  } catch {
    return false;
  }
}

export async function fetchProtectedMedia(url: string): Promise<Blob> {
  const token = getStoredToken();
  const sameService = isOwnFileUrl(url);
  const res = await fetch(url, sameService && token ? { headers: { Authorization: `Bearer ${token}` } } : {});
  if (!res.ok) throw new Error(`Media ${res.status}`);
  return res.blob();
}

async function postNote(note: Note, extra: Record<string, unknown>): Promise<Note> {
  const now = Date.now();
  const res = await request<{ note: Note }>('/notes', {
    method: 'POST',
    body: JSON.stringify({
      id: note.id,
      title: note.title || '',
      content: note.content || '',
      is_favorite: note.is_favorite ? 1 : 0,
      is_trashed: note.is_trashed ? 1 : 0,
      background_color: note.background_color ?? 0,
      background_color_key: note.background_color_key || 'default',
      updated_at: note.updated_at || now,
      created_at: note.created_at || now,
      ...extra,
    }),
  });
  return res.note;
}

/**
 * Sends the note together with the version it is based on. If another device
 * saved a newer one, nothing is lost: a star or colour change is applied to the
 * newer text, and when both sides changed the text both are kept.
 */
async function sendNote(note: Note, textChanged: boolean): Promise<SaveResult> {
  let mine = note;
  let base = Math.max(note.change_id ?? 0, savedChangeId.get(note.id) ?? 0);
  let copy: Note | undefined;
  for (let attempt = 0; ; attempt++) {
    try {
      const saved = await postNote(mine, { base_change_id: base, undelete: textChanged });
      return { note: saved, copy };
    } catch (e) {
      if (!(e instanceof NoteConflictError) || attempt >= 3) throw e;
      const server = e.server;
      base = server.change_id;
      if (server.deleted_at) {
        if (!textChanged) return { note: server };
      } else if (!textChanged) {
        mine = { ...mine, title: server.title, content: server.content };
      } else if (server.title !== mine.title || server.content !== mine.content) {
        copy = await postNote(
          { ...server, id: crypto.randomUUID() },
          { base_change_id: 0, folder: server.folder, is_locked: server.is_locked }
        );
      }
    }
  }
}

export const api = {
  // Swaps the token for a fresh one so an active user is never signed out.
  async refreshToken(): Promise<void> {
    const { token } = await request<{ token: string }>('/auth/refresh', { method: 'POST' });
    setStoredToken(token);
  },

  /** Permanently deletes the account and everything stored for it. */
  async deleteAccount(): Promise<void> {
    await request('/auth/account', { method: 'DELETE' });
    clearAuthSession();
  },

  // Google Auth (Mobile 1:1)
  async loginGoogle(idToken: string): Promise<{ token: string; user: User }> {
    const data = await request<{ token: string; user: User }>('/auth/google', {
      method: 'POST',
      body: JSON.stringify({ id_token: idToken }),
    });
    setStoredToken(data.token);
    setStoredUser(data.user);
    updateLastActive();
    return data;
  },

  // Get current user profile
  async getMe(): Promise<User> {
    const data = await request<{ user: User }>('/auth/me');
    setStoredUser(data.user);
    updateLastActive();
    return data.user;
  },

  // Logout
  async logout(): Promise<void> {
    try {
      await request('/auth/logout', { method: 'POST' });
    } catch {
      // ignore
    } finally {
      clearAuthSession();
    }
  },

  // Notes
  async getNotes(): Promise<{ notes: Note[] }> {
    const notes: Note[] = [];
    for (let offset = 0; ; offset = notes.length) {
      const page = await request<{ notes: Note[]; has_more: boolean }>(
        offset === 0 ? '/notes' : `/notes?offset=${offset}`
      );
      notes.push(...page.notes);
      if (!page.has_more || page.notes.length === 0) return { notes };
    }
  },

  saveNote(note: Note, textChanged = true): Promise<SaveResult> {
    // Remember it first: the page may be closed before the server answers.
    setUnsyncedNote(note.id, { ...note, textChanged });
    const previous = saveQueue.get(note.id) ?? Promise.resolve();
    const run = previous.catch(() => {}).then(async () => {
      const result = await sendNote(note, textChanged);
      savedChangeId.set(note.id, result.note.change_id);
      if (getUnsyncedNotes()[note.id]?.updated_at === note.updated_at) setUnsyncedNote(note.id, null);
      return result;
    });
    saveQueue.set(note.id, run);
    return run;
  },

  async deleteNote(id: string): Promise<{ deleted: string; change_id: number }> {
    setUnsyncedNote(id, null);
    return request(`/notes/${id}`, {
      method: 'DELETE',
    });
  },

  // File Upload (the server expects base64 inside JSON)
  async uploadFile(file: File): Promise<{ r2_key: string; url: string }> {
    const dataUrl = await new Promise<string>((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(reader.result as string);
      reader.onerror = () => reject(reader.error);
      reader.readAsDataURL(file);
    });
    return request('/upload', {
      method: 'POST',
      body: JSON.stringify({
        filename: file.name,
        content_type: file.type,
        data: dataUrl.slice(dataUrl.indexOf(',') + 1),
      }),
    });
  },

  // Telemetry (anonymous or authenticated session heartbeat)
  async sendTelemetrySession(payload: {
    install_id: string;
    session_id: string;
    platform: string;
    device_model: string;
    os_version: string;
    app_version: string;
    locale: string;
    started_at: number;
    duration_sec: number;
  }): Promise<void> {
    const token = getStoredToken();
    const headers: Record<string, string> = {
      'Content-Type': 'application/json',
    };
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }
    const fullUrl = API_BASE ? `${API_BASE}/telemetry/session` : '/telemetry/session';
    await fetch(fullUrl, {
      method: 'POST',
      headers,
      body: JSON.stringify(payload),
      keepalive: true,
    });
  },

  // Admin Dashboard Report
  async getAdminDashboard(days: number = 14, adminKey?: string): Promise<any> {
    const token = getStoredToken();
    const headers: Record<string, string> = {
      'Content-Type': 'application/json',
    };
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }
    if (adminKey && adminKey.trim()) {
      headers['X-Admin-Key'] = adminKey.trim();
    }
    const fullUrl = API_BASE
      ? `${API_BASE}/admin/dashboard?days=${days}`
      : `/admin/dashboard?days=${days}`;
    const res = await fetch(fullUrl, {
      method: 'GET',
      headers,
    });
    if (!res.ok) {
      let msg = `So'rov xatosi (${res.status})`;
      try {
        const err = await res.json();
        if (err?.error) msg = err.error;
      } catch {
        // ignore
      }
      const error = new Error(msg) as Error & { status?: number };
      error.status = res.status;
      throw error;
    }
    return res.json();
  },

  async updateUserVoiceLimit(
    userId: number,
    payload: {
      voice_token_limit: number;
      voice_reset_period: 'daily' | 'monthly' | 'lifetime';
      reset_used?: boolean;
    },
    adminKey?: string
  ): Promise<any> {
    const token = getStoredToken();
    const headers: Record<string, string> = {
      'Content-Type': 'application/json',
    };
    if (token) headers['Authorization'] = `Bearer ${token}`;
    if (adminKey && adminKey.trim()) headers['X-Admin-Key'] = adminKey.trim();

    const fullUrl = API_BASE
      ? `${API_BASE}/admin/users/${userId}/voice-limit`
      : `/admin/users/${userId}/voice-limit`;
    const res = await fetch(fullUrl, {
      method: 'PATCH',
      headers,
      body: JSON.stringify(payload),
    });
    if (!res.ok) {
      let msg = `So'rov xatosi (${res.status})`;
      try {
        const err = await res.json();
        if (err?.error) msg = err.error;
      } catch {
        // ignore
      }
      throw new Error(msg);
    }
    return res.json();
  },

  async updateVoiceSettings(
    payload: {
      default_google_voice_tokens: number;
      default_voice_reset_period: 'daily' | 'monthly' | 'lifetime';
      stt_provider: 'voicelab' | 'voicelab_with_fallback' | 'free_ai';
    },
    adminKey?: string
  ): Promise<any> {
    const token = getStoredToken();
    const headers: Record<string, string> = {
      'Content-Type': 'application/json',
    };
    if (token) headers['Authorization'] = `Bearer ${token}`;
    if (adminKey && adminKey.trim()) headers['X-Admin-Key'] = adminKey.trim();

    const fullUrl = API_BASE ? `${API_BASE}/admin/voice-settings` : `/admin/voice-settings`;
    const res = await fetch(fullUrl, {
      method: 'PATCH',
      headers,
      body: JSON.stringify(payload),
    });
    if (!res.ok) {
      let msg = `So'rov xatosi (${res.status})`;
      try {
        const err = await res.json();
        if (err?.error) msg = err.error;
      } catch {
        // ignore
      }
      throw new Error(msg);
    }
    return res.json();
  },
};
