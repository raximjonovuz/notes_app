import { getStoredToken } from './storage';

const INSTALL_ID_KEY = 'notes_install_id_v1';
const ADMIN_KEY_STORAGE = 'notes_admin_secret_key';

function generateUuid(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

export function getOrCreateInstallId(): string {
  try {
    let id = localStorage.getItem(INSTALL_ID_KEY);
    if (!id || id.length < 8) {
      id = generateUuid();
      localStorage.setItem(INSTALL_ID_KEY, id);
    }
    return id;
  } catch {
    return generateUuid();
  }
}

export function getStoredAdminKey(): string {
  try {
    return localStorage.getItem(ADMIN_KEY_STORAGE) || '';
  } catch {
    return '';
  }
}

export function setStoredAdminKey(key: string): void {
  try {
    if (key) {
      localStorage.setItem(ADMIN_KEY_STORAGE, key);
    } else {
      localStorage.removeItem(ADMIN_KEY_STORAGE);
    }
  } catch {
    // ignore
  }
}

export function detectWebDeviceInfo(): {
  platform: 'web';
  device_model: string;
  os_version: string;
  app_version: string;
  locale: string;
} {
  const ua = typeof navigator !== 'undefined' ? navigator.userAgent : '';
  const locale = typeof navigator !== 'undefined' ? navigator.language || 'uz-UZ' : 'uz-UZ';

  let os = 'Web OS';
  if (/Windows NT 10\.0/i.test(ua)) os = 'Windows 10/11';
  else if (/Windows NT/i.test(ua)) os = 'Windows';
  else if (/Android\s+([0-9.]+)/i.test(ua)) {
    const m = ua.match(/Android\s+([0-9.]+)/i);
    os = `Android ${m ? m[1] : ''}`.trim();
  } else if (/iPhone|iPad|iPod/i.test(ua)) os = 'iOS';
  else if (/Mac OS X/i.test(ua)) os = 'macOS';
  else if (/Linux/i.test(ua)) os = 'Linux';

  let browser = 'Browser';
  if (/Edg\//i.test(ua)) browser = 'Edge';
  else if (/OPR\/|Opera/i.test(ua)) browser = 'Opera';
  else if (/Chrome\//i.test(ua) && !/Edg\//i.test(ua)) browser = 'Chrome';
  else if (/Firefox\//i.test(ua)) browser = 'Firefox';
  else if (/Safari\//i.test(ua) && !/Chrome\//i.test(ua)) browser = 'Safari';

  return {
    platform: 'web',
    device_model: `${browser} (${os})`,
    os_version: os,
    app_version: '5.3-web',
    locale,
  };
}

class WebSessionTracker {
  private sessionId: string = generateUuid();
  private startedAt: number = Date.now();
  private accumulatedMs: number = 0;
  private lastResumeAt: number | null = Date.now();
  private initialized = false;

  public start(sendFn: (payload: {
    install_id: string;
    session_id: string;
    platform: string;
    device_model: string;
    os_version: string;
    app_version: string;
    locale: string;
    started_at: number;
    duration_sec: number;
  }) => Promise<void>) {
    if (this.initialized || typeof window === 'undefined') return;
    this.initialized = true;
    this.startedAt = Date.now();
    this.lastResumeAt = document.visibilityState === 'visible' ? Date.now() : null;

    const flush = () => {
      const now = Date.now();
      if (this.lastResumeAt !== null) {
        this.accumulatedMs += Math.max(0, now - this.lastResumeAt);
        this.lastResumeAt = document.visibilityState === 'visible' ? now : null;
      }
      const durationSec = Math.max(1, Math.round(this.accumulatedMs / 1000));
      const info = detectWebDeviceInfo();
      sendFn({
        install_id: getOrCreateInstallId(),
        session_id: this.sessionId,
        ...info,
        started_at: this.startedAt,
        duration_sec: durationSec,
      }).catch(() => {
        // Silent fail — telemetry must never disrupt user experience
      });
    };

    // Initial ping right after startup (counts anonymous & logged-in visits immediately)
    setTimeout(flush, 800);

    // Periodic heartbeat every 30 seconds while tab is visible
    window.setInterval(() => {
      if (document.visibilityState === 'visible') {
        flush();
      }
    }, 30_000);

    document.addEventListener('visibilitychange', () => {
      if (document.visibilityState === 'hidden') {
        flush();
        this.lastResumeAt = null;
      } else {
        this.lastResumeAt = Date.now();
        flush();
      }
    });

    window.addEventListener('pagehide', () => {
      flush();
    });
  }

  public notifyAuthChanged(sendFn: (payload: any) => Promise<void>) {
    if (!getStoredToken()) return;
    const now = Date.now();
    if (this.lastResumeAt !== null) {
      this.accumulatedMs += Math.max(0, now - this.lastResumeAt);
      this.lastResumeAt = now;
    }
    const durationSec = Math.max(1, Math.round(this.accumulatedMs / 1000));
    const info = detectWebDeviceInfo();
    sendFn({
      install_id: getOrCreateInstallId(),
      session_id: this.sessionId,
      ...info,
      started_at: this.startedAt,
      duration_sec: durationSec,
    }).catch(() => {});
  }
}

export const webSessionTracker = new WebSessionTracker();
