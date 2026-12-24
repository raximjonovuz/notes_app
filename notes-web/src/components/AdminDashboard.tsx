import React, { useState, useEffect, useCallback, useMemo } from 'react';
import {
  ShieldCheck,
  Users,
  Smartphone,
  Clock,
  Activity,
  RefreshCw,
  ArrowLeft,
  Search,
  Globe,
  Calendar,
  BarChart3,
  Layers,
  UserCheck,
  UserX,
  Download,
  KeyRound,
  Lock,
  FileText,
  HardDrive,
  TrendingUp,
  CheckCircle2,
  AlertCircle,
  Mic,
  Sparkles,
  X,
  Sun,
  Moon,
  Info,
  Trophy,
} from 'lucide-react';
import { api } from '../services/api';
import { getStoredAdminKey, setStoredAdminKey } from '../services/telemetry';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import {
  BarChart,
  Badge,
  Card,
  CardHeader,
  DashboardSkeleton,
  EmptyState,
  FIELD,
  FOCUS_RING,
  Legend,
  MiniStat,
  Segmented,
  SplitBar,
  StatCard,
  TABLE,
  type ChartDatum,
} from './AdminUi';

interface AdminDashboardProps {
  onBackToApp: () => void;
}

type AdminTab = 'overview' | 'reports' | 'users' | 'devices' | 'sessions';

export function formatDuration(seconds: number): string {
  if (!seconds || seconds <= 0) return '0 soniya';
  if (seconds < 60) return `${seconds} s`;
  const hours = Math.floor(seconds / 3600);
  const minutes = Math.floor((seconds % 3600) / 60);
  const secs = seconds % 60;
  if (hours > 0) {
    return minutes > 0 ? `${hours} soat ${minutes} daq` : `${hours} soat`;
  }
  return secs > 0 && minutes < 10 ? `${minutes} daq ${secs} s` : `${minutes} daqiqa`;
}

export function formatBytes(bytes: number): string {
  if (!bytes || bytes <= 0) return '0 KB';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export function formatDateTime(ts: number): string {
  if (!ts || ts <= 0) return '—';
  try {
    const d = new Date(ts);
    return d.toLocaleString('uz-UZ', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
    });
  } catch {
    return new Date(ts).toISOString();
  }
}

export function formatRelativeTime(ts: number): string {
  if (!ts || ts <= 0) return 'Hech qachon';
  const diffSec = Math.floor((Date.now() - ts) / 1000);
  if (diffSec < 60) return 'Hozirgina';
  if (diffSec < 3600) return `${Math.floor(diffSec / 60)} daqiqa oldin`;
  if (diffSec < 86400) return `${Math.floor(diffSec / 3600)} soat oldin`;
  const days = Math.floor(diffSec / 86400);
  if (days === 1) return 'Kecha';
  if (days < 30) return `${days} kun oldin`;
  return formatDateTime(ts);
}

const PERSON_TIP = '1 kishi = 1 account yoki 1 loginsiz qurilma. Bir account bir nechta qurilmadan kirsa ham 1 kishi hisoblanadi.';
const DEVICE_TIP = 'Qurilma alohida sanaladi va kishi sonidan farq qilishi mumkin: bitta account bir nechta qurilmada bo\'lishi mumkin.';

const PERIOD_LABEL: Record<string, string> = {
  monthly: 'oylik',
  daily: 'kunlik',
  lifetime: 'bir martalik',
};

// Chart + text colours for the two kinds of people. Kept in one place for light/dark contrast.
const SEG_ACCOUNT = 'bg-[#2D6A4F] dark:bg-[#52B788]';
const SEG_GUEST = 'bg-amber-600 dark:bg-amber-400';
const TXT_ACCOUNT = 'text-emerald-700 dark:text-emerald-400';
const TXT_GUEST = 'text-amber-700 dark:text-amber-400';
const TXT_TIME = 'text-blue-700 dark:text-blue-300';

const PlatformIcon: React.FC<{ platform: string; className?: string }> = ({ platform, className = 'w-4 h-4' }) =>
  platform === 'android' ? (
    <Smartphone className={`${className} text-emerald-700 dark:text-emerald-400`} aria-label="Android" />
  ) : (
    <Globe className={`${className} text-blue-700 dark:text-blue-400`} aria-label="Web" />
  );

const TableScroll: React.FC<{ label: string; children: React.ReactNode }> = ({ label, children }) => (
  <div
    role="region"
    aria-label={label}
    tabIndex={0}
    className={`${TABLE.wrap} focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-[#2D6A4F] dark:focus-visible:ring-[#52B788]`}
  >
    {children}
  </div>
);

const SearchBox: React.FC<{
  value: string;
  onChange: (v: string) => void;
  placeholder: string;
  className?: string;
}> = ({ value, onChange, placeholder, className = '' }) => (
  <div className={`relative ${className}`}>
    <Search className="w-4 h-4 text-slate-500 dark:text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" aria-hidden="true" />
    <input
      type="search"
      value={value}
      onChange={(e) => onChange(e.target.value)}
      placeholder={placeholder}
      aria-label={placeholder}
      className={`${FIELD} pl-9`}
    />
  </div>
);

export const AdminDashboard: React.FC<AdminDashboardProps> = ({ onBackToApp }) => {
  const { user, isAuthenticated, openLoginModal } = useAuth();
  const { isDark, toggleTheme } = useTheme();

  const [days, setDays] = useState<number>(14);
  const [activeTab, setActiveTab] = useState<AdminTab>('overview');
  const [data, setData] = useState<any | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [adminKey, setAdminKey] = useState<string>(getStoredAdminKey());
  const [keyInput, setKeyInput] = useState<string>(getStoredAdminKey());
  const [showKeyForm, setShowKeyForm] = useState<boolean>(false);

  // Filters for Users & Devices tabs
  const [userSearch, setUserSearch] = useState<string>('');
  const [deviceSearch, setDeviceSearch] = useState<string>('');
  const [deviceAuthFilter, setDeviceAuthFilter] = useState<'all' | 'registered' | 'anonymous'>('all');
  const [devicePlatformFilter, setDevicePlatformFilter] = useState<'all' | 'android' | 'web'>('all');

  // Voice AI Token & STT Settings state
  const [defaultVoiceTokens, setDefaultVoiceTokens] = useState<string>('3000');
  const [defaultResetPeriod, setDefaultResetPeriod] = useState<'daily' | 'monthly' | 'lifetime'>('monthly');
  const [sttProvider, setSttProvider] = useState<'voicelab' | 'voicelab_with_fallback' | 'free_ai'>('voicelab_with_fallback');
  const [savingGlobalVoice, setSavingGlobalVoice] = useState<boolean>(false);
  const [voiceToast, setVoiceToast] = useState<string | null>(null);

  const [editingVoiceUser, setEditingVoiceUser] = useState<any | null>(null);
  const [userLimitInput, setUserLimitInput] = useState<string>('3000');
  const [userPeriodInput, setUserPeriodInput] = useState<'daily' | 'monthly' | 'lifetime'>('monthly');
  const [userResetUsed, setUserResetUsed] = useState<boolean>(false);
  const [savingUserLimit, setSavingUserLimit] = useState<boolean>(false);
  const [userLimitError, setUserLimitError] = useState<string | null>(null);

  const fetchDashboard = useCallback(
    async (selectedDays: number, keyOverride?: string) => {
      setLoading(true);
      setError(null);
      try {
        const keyToUse = keyOverride !== undefined ? keyOverride : adminKey;
        const res = await api.getAdminDashboard(selectedDays, keyToUse);
        setData(res);
        if (res?.voice_settings) {
          setDefaultVoiceTokens(String(res.voice_settings.default_google_voice_tokens ?? 3000));
          setDefaultResetPeriod(res.voice_settings.default_voice_reset_period || 'monthly');
          setSttProvider(res.voice_settings.stt_provider || 'voicelab_with_fallback');
        }
      } catch (e: any) {
        setError(e.message || "Admin ma'lumotlarini yuklashda xatolik yuz berdi");
      } finally {
        setLoading(false);
      }
    },
    [adminKey]
  );

  useEffect(() => {
    fetchDashboard(days);
  }, [days, fetchDashboard, user]);

  // Auto-refresh every 60 seconds when tab is visible
  useEffect(() => {
    const id = window.setInterval(() => {
      if (document.visibilityState === 'visible' && !error) {
        api.getAdminDashboard(days, adminKey).then(setData).catch(() => {});
      }
    }, 60_000);
    return () => clearInterval(id);
  }, [days, adminKey, error]);

  // Close the limit dialog with Escape
  useEffect(() => {
    if (!editingVoiceUser) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setEditingVoiceUser(null);
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [editingVoiceUser]);

  const handleSaveAdminKey = (e: React.FormEvent) => {
    e.preventDefault();
    const cleaned = keyInput.trim();
    setStoredAdminKey(cleaned);
    setAdminKey(cleaned);
    setShowKeyForm(false);
    fetchDashboard(days, cleaned);
  };

  const handleExportCsv = () => {
    if (!data) return;
    const rows: string[] = [];
    rows.push('Tur,Sana/ID,Account/Email,Platforma,Qurilma modeli,OS versiyasi,Sessiyalar soni,Foydalanish vaqti (soniya),Oxirgi faollik');

    for (const d of data.daily_series || []) {
      rows.push(
        `Kunlik hisobot,${d.date},Jami kishi: ${d.active_people} (Accountli: ${d.active_accounts} / Mehmon: ${d.active_guests}),all,Qurilmalar: ${d.active_devices},Yangi odamlar: ${d.new_people},${d.sessions_count},${d.total_duration_sec},${d.date}`
      );
    }

    for (const dev of data.devices || []) {
      rows.push(
        `Qurilma,${dev.install_id},${dev.user_email || 'Anonim'},${dev.platform},"${(dev.device_model || '').replace(/"/g, '""')}","${(dev.os_version || '').replace(/"/g, '""')}",${dev.total_sessions},${dev.total_duration_sec},${new Date(dev.last_seen_at).toISOString()}`
      );
    }

    const csvContent = '﻿' + rows.join('\n');
    const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `notes-admin-hisobot-${new Date().toISOString().slice(0, 10)}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const filteredUsers = useMemo(() => {
    if (!data?.users) return [];
    const q = userSearch.trim().toLowerCase();
    if (!q) return data.users;
    return data.users.filter(
      (u: any) =>
        u.email.toLowerCase().includes(q) ||
        String(u.id).includes(q) ||
        (u.devices || []).some(
          (d: any) =>
            (d.device_model || '').toLowerCase().includes(q) ||
            (d.platform || '').toLowerCase().includes(q)
        )
    );
  }, [data, userSearch]);

  const filteredDevices = useMemo(() => {
    if (!data?.devices) return [];
    const q = deviceSearch.trim().toLowerCase();
    return data.devices.filter((d: any) => {
      if (deviceAuthFilter === 'registered' && d.is_anonymous) return false;
      if (deviceAuthFilter === 'anonymous' && !d.is_anonymous) return false;
      if (devicePlatformFilter !== 'all' && d.platform !== devicePlatformFilter) return false;
      if (!q) return true;
      return (
        (d.device_model || '').toLowerCase().includes(q) ||
        (d.user_email || 'anonim').toLowerCase().includes(q) ||
        (d.os_version || '').toLowerCase().includes(q) ||
        (d.install_id || '').toLowerCase().includes(q)
      );
    });
  }, [data, deviceSearch, deviceAuthFilter, devicePlatformFilter]);

  const summary = data?.summary;
  const dailySeries: any[] = data?.daily_series || [];
  const weeklySeries: any[] = data?.weekly_series || [];

  const maxWeeklyDevices = useMemo(
    () => Math.max(1, ...weeklySeries.map((w) => w.active_people || 0)),
    [weeklySeries]
  );

  // Chart 1: people per day (accounts + guests, stacked)
  const peopleChart: ChartDatum[] = useMemo(
    () =>
      dailySeries.map((d) => {
        const total = d.active_people || 0;
        const acc = d.active_accounts || 0;
        const guests = d.active_guests || 0;
        return {
          key: d.date,
          xLabel: String(d.date).slice(5),
          total,
          topLabel: String(total),
          segments: [
            { value: acc, className: SEG_ACCOUNT },
            { value: guests, className: SEG_GUEST },
          ],
          ariaLabel: `${d.date}: jami ${total} kishi, ${acc} account, ${guests} mehmon, ${d.active_devices || 0} qurilma`,
          tooltip: (
            <div className="space-y-0.5">
              <div className="font-semibold">{d.date}</div>
              <div>
                Jami: <b>{total}</b> kishi
              </div>
              <div className="flex items-center gap-1.5">
                <span className={`w-2 h-2 rounded-sm ${SEG_ACCOUNT}`} /> Account: <b>{acc}</b>
              </div>
              <div className="flex items-center gap-1.5">
                <span className={`w-2 h-2 rounded-sm ${SEG_GUEST}`} /> Mehmon: <b>{guests}</b>
              </div>
              <div className="opacity-80 pt-0.5">
                {d.active_devices || 0} qurilma · {formatDuration(d.total_duration_sec)}
              </div>
            </div>
          ),
        };
      }),
    [dailySeries]
  );

  // Chart 2: usage minutes per day
  const durationChart: ChartDatum[] = useMemo(
    () =>
      dailySeries.map((d) => {
        const sec = d.total_duration_sec || 0;
        const mins = Math.round(sec / 60);
        return {
          key: d.date,
          xLabel: String(d.date).slice(5),
          total: sec / 60,
          topLabel: mins > 0 ? `${mins}d` : `${sec}s`,
          segments: [{ value: sec / 60, className: 'bg-blue-600 dark:bg-sky-400' }],
          ariaLabel: `${d.date}: ${formatDuration(sec)}, ${d.sessions_count || 0} sessiya`,
          tooltip: (
            <div className="space-y-0.5">
              <div className="font-semibold">{d.date}</div>
              <div>
                Jami vaqt: <b>{formatDuration(sec)}</b>
              </div>
              <div>Sessiyalar: {d.sessions_count} ta</div>
              <div>Yangi odamlar: +{d.new_people}</div>
            </div>
          ),
        };
      }),
    [dailySeries]
  );

  const tabs: { id: AdminTab; label: string; icon: React.ComponentType<{ className?: string }> }[] = summary
    ? [
        { id: 'overview', label: 'Umumiy & Diagrammalar', icon: BarChart3 },
        { id: 'reports', label: 'Kunlik va Haftalik Hisobot', icon: Calendar },
        { id: 'users', label: `Accountlar (${summary.total_users})`, icon: Users },
        { id: 'devices', label: `Qurilmalar (${summary.total_devices})`, icon: Smartphone },
        { id: 'sessions', label: 'Kirishlar Tarixi (Log)', icon: Activity },
      ]
    : [];

  const onTabKeyDown = (e: React.KeyboardEvent, idx: number) => {
    let next = -1;
    if (e.key === 'ArrowRight') next = (idx + 1) % tabs.length;
    else if (e.key === 'ArrowLeft') next = (idx - 1 + tabs.length) % tabs.length;
    else if (e.key === 'Home') next = 0;
    else if (e.key === 'End') next = tabs.length - 1;
    if (next >= 0) {
      e.preventDefault();
      const id = tabs[next].id;
      setActiveTab(id);
      document.getElementById(`admin-tab-${id}`)?.focus();
    }
  };

  const headerBtn = `p-2 min-w-9 min-h-9 inline-flex items-center justify-center rounded-xl bg-white dark:bg-[#303134] hover:bg-slate-50 dark:hover:bg-[#3c4043] border border-slate-200 dark:border-[#4a4d51] text-slate-700 dark:text-slate-200 motion-safe:transition-colors cursor-pointer ${FOCUS_RING}`;

  return (
    <div className="min-h-screen bg-slate-50 dark:bg-[#16171a] text-slate-800 dark:text-[#e8eaed] flex flex-col">
      {/* Top Navbar */}
      <header className="sticky top-0 z-40 bg-white/95 dark:bg-[#202124]/95 backdrop-blur-md border-b border-slate-200 dark:border-[#3c4043] px-3 sm:px-6 py-3 flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3 min-w-0">
          <button
            type="button"
            onClick={onBackToApp}
            className={`p-2 min-h-9 rounded-xl hover:bg-slate-100 dark:hover:bg-white/10 text-slate-700 dark:text-slate-200 flex items-center gap-1.5 text-sm font-medium motion-safe:transition-colors cursor-pointer ${FOCUS_RING}`}
            aria-label="Qaydlarga qaytish"
            title="Qaydlarga qaytish"
          >
            <ArrowLeft className="w-4 h-4" />
            <span className="hidden sm:inline">Qaydlarga qaytish</span>
          </button>

          <div className="h-5 w-px bg-slate-200 dark:bg-[#3c4043]" aria-hidden="true" />

          <div className="flex items-center gap-2.5 min-w-0">
            <div className="w-9 h-9 rounded-xl bg-gradient-to-br from-[#1B4332] to-[#2D6A4F] text-white flex items-center justify-center shadow-sm shrink-0">
              <BarChart3 className="w-5 h-5" aria-hidden="true" />
            </div>
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <h1 className="text-base sm:text-lg font-bold tracking-tight text-slate-900 dark:text-white truncate">
                  Notes Admin Panel
                </h1>
                <span className="hidden lg:inline-flex">
                  <Badge tone="emerald" icon={ShieldCheck}>
                    Google Play Compliant
                  </Badge>
                </span>
              </div>
              <p className="hidden sm:block text-xs text-slate-500 dark:text-slate-400 truncate">
                Kunlik va haftalik faollik, qurilmalar hamda foydalanish vaqti tahlili
              </p>
            </div>
          </div>
        </div>

        {/* Right Controls */}
        <div className="flex items-center gap-2 flex-wrap">
          {summary && (
            <div
              role="status"
              className="flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-emerald-50 dark:bg-emerald-900/30 border border-emerald-200 dark:border-emerald-800/70 text-xs font-medium text-emerald-800 dark:text-emerald-300"
            >
              <span className="w-2 h-2 rounded-full bg-emerald-600 dark:bg-emerald-400 motion-safe:animate-pulse" aria-hidden="true" />
              <span>
                Hozir faol: {summary.online_now_people} kishi
                {summary.online_now_devices !== summary.online_now_people && ` (${summary.online_now_devices} qurilma)`}
              </span>
            </div>
          )}

          <Segmented
            ariaLabel="Davr"
            value={days}
            onChange={setDays}
            options={[7, 14, 30, 90].map((d) => ({ id: d, label: `${d} kun` }))}
          />

          {data && (
            <button
              type="button"
              onClick={handleExportCsv}
              className={`${headerBtn} px-3 gap-1.5 text-xs font-medium`}
              aria-label="Hisobotni CSV formatda yuklab olish"
              title="Hisobotni CSV formatda yuklab olish"
            >
              <Download className="w-4 h-4" />
              <span className="hidden sm:inline">CSV Hisobot</span>
            </button>
          )}

          <button
            type="button"
            onClick={() => setShowKeyForm(!showKeyForm)}
            className={headerBtn}
            aria-label="Admin kalit sozlamasi"
            aria-expanded={showKeyForm}
            title="Admin kalit sozlamasi"
          >
            <KeyRound className="w-4 h-4" />
          </button>

          <button
            type="button"
            onClick={() => fetchDashboard(days)}
            disabled={loading}
            className={`p-2 min-w-9 min-h-9 inline-flex items-center justify-center rounded-xl bg-[#2D6A4F] hover:bg-[#1B4332] text-white motion-safe:transition-colors cursor-pointer disabled:opacity-60 disabled:cursor-not-allowed ${FOCUS_RING}`}
            aria-label="Yangilash"
            title="Yangilash"
          >
            <RefreshCw className={`w-4 h-4 ${loading ? 'motion-safe:animate-spin' : ''}`} />
          </button>

          <button
            type="button"
            onClick={toggleTheme}
            className={headerBtn}
            aria-label={isDark ? "Yorug' rejimga o'tish" : "Qorong'i rejimga o'tish"}
            title={isDark ? "Yorug' rejim" : "Qorong'i rejim"}
          >
            {isDark ? <Sun className="w-4 h-4" /> : <Moon className="w-4 h-4" />}
          </button>
        </div>
      </header>

      {/* Optional Admin Secret Key input bar */}
      {showKeyForm && (
        <div className="bg-amber-50 dark:bg-amber-900/20 border-b border-amber-200 dark:border-amber-800/60 px-4 py-3">
          <form onSubmit={handleSaveAdminKey} className="max-w-3xl mx-auto flex flex-wrap items-center gap-2">
            <KeyRound className="w-4 h-4 text-amber-700 dark:text-amber-400 shrink-0" aria-hidden="true" />
            <label htmlFor="admin-key-input" className="text-xs font-medium text-amber-900 dark:text-amber-200">
              Maxsus Admin Key (ixtiyoriy, agar serverda ADMIN_SECRET o'rnatilgan bo'lsa):
            </label>
            <input
              id="admin-key-input"
              type="password"
              value={keyInput}
              onChange={(e) => setKeyInput(e.target.value)}
              placeholder="X-Admin-Key kiriting..."
              className={`${FIELD} flex-1 min-w-[200px] w-auto! bg-white! dark:bg-[#202124]! border-amber-300! dark:border-amber-700!`}
            />
            <button
              type="submit"
              className={`px-3.5 py-2 rounded-xl bg-[#2D6A4F] hover:bg-[#1B4332] text-white text-xs font-semibold cursor-pointer motion-safe:transition-colors ${FOCUS_RING}`}
            >
              Saqlash va tekshirish
            </button>
          </form>
        </div>
      )}

      {/* Error / Unauthorized State */}
      {error && (
        <div
          role="alert"
          className="w-[calc(100%-1.5rem)] max-w-xl mx-auto my-10 sm:my-14 p-6 rounded-2xl bg-white dark:bg-[#202124] border border-red-200 dark:border-red-900/60 shadow-lg text-center"
        >
          <div className="w-12 h-12 rounded-2xl bg-red-100 dark:bg-red-900/30 text-red-700 dark:text-red-400 flex items-center justify-center mx-auto mb-4">
            <Lock className="w-6 h-6" aria-hidden="true" />
          </div>
          <h2 className="text-lg font-bold text-slate-900 dark:text-white mb-2">
            Admin Panelga kirish cheklangan
          </h2>
          <p className="text-sm text-slate-600 dark:text-slate-300 mb-5">{error}</p>

          <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-center gap-2.5">
            {!isAuthenticated && (
              <button
                type="button"
                onClick={openLoginModal}
                className={`px-4 py-2.5 rounded-xl bg-[#2D6A4F] hover:bg-[#1B4332] text-white text-sm font-medium cursor-pointer ${FOCUS_RING}`}
              >
                Google orqali kirish
              </button>
            )}
            <button
              type="button"
              onClick={() => fetchDashboard(days)}
              disabled={loading}
              className={`px-4 py-2.5 rounded-xl bg-slate-100 dark:bg-[#303134] hover:bg-slate-200 dark:hover:bg-[#3c4043] text-slate-800 dark:text-slate-100 text-sm font-medium cursor-pointer disabled:opacity-60 inline-flex items-center justify-center gap-1.5 ${FOCUS_RING}`}
            >
              <RefreshCw className={`w-4 h-4 ${loading ? 'motion-safe:animate-spin' : ''}`} aria-hidden="true" />
              Qayta urinish
            </button>
            <button
              type="button"
              onClick={() => setShowKeyForm(true)}
              className={`px-4 py-2.5 rounded-xl bg-slate-100 dark:bg-[#303134] hover:bg-slate-200 dark:hover:bg-[#3c4043] text-slate-800 dark:text-slate-100 text-sm font-medium cursor-pointer ${FOCUS_RING}`}
            >
              Admin Key kiritish
            </button>
            <button
              type="button"
              onClick={onBackToApp}
              className={`px-4 py-2.5 rounded-xl border border-slate-300 dark:border-[#5f6368] text-slate-800 dark:text-slate-100 text-sm font-medium cursor-pointer hover:bg-slate-50 dark:hover:bg-white/5 ${FOCUS_RING}`}
            >
              Orqaga qaytish
            </button>
          </div>
        </div>
      )}

      {/* Loading skeleton */}
      {loading && !data && !error && <DashboardSkeleton />}

      {/* Main Dashboard Content */}
      {data && summary && (
        <main className="flex-1 max-w-[1440px] w-full mx-auto px-3 sm:px-6 py-5 space-y-6" aria-busy={loading}>
          {/* Navigation Tabs */}
          <div
            role="tablist"
            aria-label="Admin bo'limlari"
            className="flex items-center gap-1 overflow-x-auto border-b border-slate-200 dark:border-[#3c4043]"
          >
            {tabs.map((tab, idx) => {
              const Icon = tab.icon;
              const active = activeTab === tab.id;
              return (
                <button
                  key={tab.id}
                  type="button"
                  role="tab"
                  id={`admin-tab-${tab.id}`}
                  aria-selected={active}
                  aria-controls={`admin-panel-${tab.id}`}
                  tabIndex={active ? 0 : -1}
                  onClick={() => setActiveTab(tab.id)}
                  onKeyDown={(e) => onTabKeyDown(e, idx)}
                  className={`px-4 py-3 min-h-11 rounded-t-xl text-sm font-semibold flex items-center gap-2 whitespace-nowrap motion-safe:transition-colors cursor-pointer border-b-2 -mb-px focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-[#2D6A4F] dark:focus-visible:ring-[#52B788] ${
                    active
                      ? 'border-[#2D6A4F] dark:border-[#74C69D] text-[#1B4332] dark:text-[#74C69D] bg-emerald-50 dark:bg-emerald-900/20'
                      : 'border-transparent text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-slate-100 hover:bg-slate-100 dark:hover:bg-white/5'
                  }`}
                >
                  <Icon className="w-4 h-4" />
                  <span>{tab.label}</span>
                </button>
              );
            })}
          </div>

          <div
            role="tabpanel"
            id={`admin-panel-${activeTab}`}
            aria-labelledby={`admin-tab-${activeTab}`}
            className="space-y-6 focus-visible:outline-none"
          >
            {/* Primary KPI row (Overview & Reports) */}
            {(activeTab === 'overview' || activeTab === 'reports') && (
              <section aria-label="Asosiy ko'rsatkichlar" className="space-y-3">
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-5 gap-4">
                  <StatCard
                    label="Bugun kirganlar"
                    icon={Activity}
                    tone="emerald"
                    value={summary.dau.people}
                    unit="kishi"
                    tip={PERSON_TIP}
                  >
                    <SplitBar
                      parts={[
                        { value: summary.dau.accounts, className: SEG_ACCOUNT, label: 'Account' },
                        { value: summary.dau.guests, className: SEG_GUEST, label: 'Mehmon' },
                      ]}
                    />
                    <div>
                      Account: <b className={TXT_ACCOUNT}>{summary.dau.accounts}</b> · Mehmon:{' '}
                      <b className={TXT_GUEST}>{summary.dau.guests}</b>
                    </div>
                    <div className="text-slate-500 dark:text-slate-400">
                      {summary.dau.devices} qurilma · {summary.today_sessions} sessiya
                    </div>
                  </StatCard>

                  <StatCard
                    label="Haftalik faollar (7 kun)"
                    icon={TrendingUp}
                    tone="blue"
                    value={summary.wau.people}
                    unit="kishi"
                    tip={PERSON_TIP}
                  >
                    <SplitBar
                      parts={[
                        { value: summary.wau.accounts, className: SEG_ACCOUNT, label: 'Account' },
                        { value: summary.wau.guests, className: SEG_GUEST, label: 'Mehmon' },
                      ]}
                    />
                    <div>
                      Account: <b className={TXT_ACCOUNT}>{summary.wau.accounts}</b> · Mehmon:{' '}
                      <b className={TXT_GUEST}>{summary.wau.guests}</b>
                    </div>
                    <div className="text-slate-500 dark:text-slate-400">{summary.wau.devices} qurilma</div>
                  </StatCard>

                  <StatCard
                    label="Oylik faollar (30 kun)"
                    icon={Calendar}
                    tone="violet"
                    value={summary.mau.people}
                    unit="kishi"
                    tip={PERSON_TIP}
                  >
                    <SplitBar
                      parts={[
                        { value: summary.mau.accounts, className: SEG_ACCOUNT, label: 'Account' },
                        { value: summary.mau.guests, className: SEG_GUEST, label: 'Mehmon' },
                      ]}
                    />
                    <div>
                      Account: <b className={TXT_ACCOUNT}>{summary.mau.accounts}</b> · Mehmon:{' '}
                      <b className={TXT_GUEST}>{summary.mau.guests}</b>
                    </div>
                    <div className="text-slate-500 dark:text-slate-400">{summary.mau.devices} qurilma</div>
                  </StatCard>

                  <StatCard
                    label="Jami foydalanuvchi"
                    icon={Users}
                    tone="teal"
                    value={summary.total_people}
                    unit="kishi"
                    tip={PERSON_TIP}
                  >
                    <SplitBar
                      parts={[
                        { value: summary.total_users, className: SEG_ACCOUNT, label: 'Account' },
                        { value: summary.anonymous_devices, className: SEG_GUEST, label: 'Mehmon' },
                      ]}
                    />
                    <div>
                      Account: <b className={TXT_ACCOUNT}>{summary.total_users}</b> · Mehmon:{' '}
                      <b className={TXT_GUEST}>{summary.anonymous_devices}</b>
                    </div>
                    <div className="text-slate-500 dark:text-slate-400">{summary.total_devices} qurilma</div>
                  </StatCard>

                  <StatCard
                    label="Foydalanish vaqti"
                    icon={Clock}
                    tone="amber"
                    value={formatDuration(summary.today_duration_sec)}
                    valueClass="text-2xl"
                    tip="Bugun barcha foydalanuvchilar ilovada bo'lgan umumiy vaqt."
                  >
                    <div>
                      Bugun · 7 kunda: <b className={TXT_TIME}>{formatDuration(summary.week_duration_sec)}</b>
                    </div>
                    <div className="text-slate-500 dark:text-slate-400">
                      O'rtacha sessiya: {formatDuration(summary.avg_session_duration_sec)}
                    </div>
                  </StatCard>
                </div>

                {/* People vs devices explainer */}
                <div className="rounded-xl border border-emerald-200 dark:border-emerald-900/60 bg-emerald-50 dark:bg-emerald-900/15 px-4 py-3 flex flex-wrap items-center gap-x-5 gap-y-2 text-xs text-emerald-900 dark:text-emerald-100">
                  <span className="flex items-center gap-2 font-semibold">
                    <Info className="w-4 h-4 shrink-0" aria-hidden="true" />
                    Qanday sanaladi?
                  </span>
                  <span>
                    <b>1 kishi</b> = 1 account yoki 1 loginsiz qurilma. Bir account ikki qurilmadan kirsa ham{' '}
                    <b>1 kishi</b>.
                  </span>
                  <span>
                    <b>Qurilmalar</b> alohida ko'rsatiladi, kishi soniga qo'shilmaydi.
                  </span>
                  <Legend
                    items={[
                      { label: 'Account', swatch: SEG_ACCOUNT },
                      { label: 'Mehmon (loginsiz)', swatch: SEG_GUEST },
                    ]}
                  />
                </div>
              </section>
            )}

            {/* ================================================================ */}
            {/* TAB 1: OVERVIEW & DIAGRAMS                                       */}
            {/* ================================================================ */}
            {activeTab === 'overview' && (
              <div className="space-y-6">
                {/* Secondary metrics */}
                <section aria-label="Qo'shimcha ko'rsatkichlar" className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-3">
                  <MiniStat
                    label="Hozir faol"
                    icon={Activity}
                    tone="emerald"
                    value={`${summary.online_now_people} kishi`}
                    sub={`${summary.online_now_devices} qurilma`}
                  />
                  <MiniStat
                    label="Accountlar"
                    icon={UserCheck}
                    tone="teal"
                    value={`${summary.total_users} ta`}
                    sub={`Bugun ${summary.dau.accounts} · Hafta ${summary.wau.accounts} · Oy ${summary.mau.accounts}`}
                    tip="Google yoki email orqali ro'yxatdan o'tgan foydalanuvchilar."
                  />
                  <MiniStat
                    label="Mehmonlar"
                    icon={UserX}
                    tone="amber"
                    value={`${summary.anonymous_devices} ta`}
                    sub={`Bugun ${summary.dau.guests} · Hafta ${summary.wau.guests} · Oy ${summary.mau.guests}`}
                    tip="Login qilmagan qurilmalar. Har bir loginsiz qurilma 1 kishi hisoblanadi."
                  />
                  {summary.new_installs && (
                    <MiniStat
                      label="Yangi o'rnatishlar (30 kun)"
                      icon={UserCheck}
                      tone="emerald"
                      value={`${summary.new_installs.installs} ta`}
                      sub={`Qayd yozdi ${summary.new_installs.wrote_note} · Hisobga kirdi ${summary.new_installs.signed_in}`}
                      tip="Oxirgi 30 kunda birinchi marta ochilgan ilovalar. Faqat buni o'lchaydigan yangi ilova versiyalari sanaladi."
                    />
                  )}
                  <MiniStat
                    label="Qurilmalar"
                    icon={Smartphone}
                    tone="slate"
                    value={`${summary.total_devices} ta`}
                    sub={`Bugun ${summary.dau.devices} · Hafta ${summary.wau.devices} · Oy ${summary.mau.devices}`}
                    tip={DEVICE_TIP}
                  />
                  <MiniStat
                    label="O'rtacha sessiya"
                    icon={Layers}
                    tone="violet"
                    value={formatDuration(summary.avg_session_duration_sec)}
                    sub={`${summary.total_sessions} kirish`}
                  />
                  <MiniStat
                    label="Jami vaqt"
                    icon={Clock}
                    tone="blue"
                    value={formatDuration(summary.total_duration_sec)}
                    sub="Barcha vaqt davomida"
                  />
                </section>

                {/* Row 1: people chart & usage-time chart */}
                <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
                  <Card className="p-4 sm:p-5">
                    <CardHeader
                      title={`Kunlik kirgan odamlar (${days} kun)`}
                      tip={PERSON_TIP}
                      subtitle="Har kuni nechta kishi kirgani (bir kishi = bir marta, necha marta kirmasin)"
                      right={
                        <Legend
                          items={[
                            { label: 'Account', swatch: SEG_ACCOUNT },
                            { label: 'Mehmon (loginsiz)', swatch: SEG_GUEST },
                          ]}
                        />
                      }
                    />
                    <BarChart
                      data={peopleChart}
                      emptyTitle="Bu davrda faollik yo'q"
                      emptyText="Tanlangan kunlarda hech kim kirmagan. Boshqa davrni tanlab ko'ring."
                    />
                  </Card>

                  <Card className="p-4 sm:p-5">
                    <CardHeader
                      title={`Kunlik foydalanish vaqti (${days} kun)`}
                      subtitle="Foydalanuvchilar har kuni jami qancha vaqt ilovada bo'lgani (daqiqada)"
                      right={
                        <Badge tone="blue" icon={Clock}>
                          7 kunlik jami: {formatDuration(summary.week_duration_sec)}
                        </Badge>
                      }
                    />
                    <BarChart
                      data={durationChart}
                      formatTick={(v) => (v >= 60 ? `${+(v / 60).toFixed(1)} soat` : `${v} d`)}
                      emptyTitle="Bu davrda vaqt qayd etilmagan"
                      emptyText="Sessiyalar bo'lganda bu yerda kunlik vaqt ko'rinadi."
                    />
                  </Card>
                </div>

                {/* Row 2: weekly, devices split + platforms, top models + storage */}
                <div className="grid grid-cols-1 lg:grid-cols-3 gap-5">
                  <Card className="p-4 sm:p-5">
                    <CardHeader
                      title="Haftalik dinamika (oxirgi 8 hafta)"
                      subtitle="Har haftada nechta kishi kirgani va qancha vaqt ishlagani"
                    />
                    {weeklySeries.length === 0 ? (
                      <EmptyState compact title="Haftalik ma'lumot yo'q" />
                    ) : (
                      <ul className="space-y-3.5">
                        {weeklySeries.map((w) => (
                          <li key={w.week_start} className="space-y-1.5">
                            <div className="flex items-center justify-between gap-2 text-xs">
                              <span className="font-medium text-slate-800 dark:text-slate-200">{w.label}</span>
                              <span className="text-slate-600 dark:text-slate-300 tabular-nums">
                                <b>{w.active_people}</b> kishi · <b>{formatDuration(w.total_duration_sec)}</b>
                              </span>
                            </div>
                            <SplitBar
                              height="h-2.5"
                              scaleMax={maxWeeklyDevices}
                              parts={[
                                { value: w.active_accounts || 0, className: SEG_ACCOUNT, label: 'Account' },
                                { value: w.active_guests || 0, className: SEG_GUEST, label: 'Mehmon' },
                              ]}
                            />
                          </li>
                        ))}
                      </ul>
                    )}
                    <div className="mt-4">
                      <Legend
                        items={[
                          { label: 'Account', swatch: SEG_ACCOUNT },
                          { label: 'Mehmon', swatch: SEG_GUEST },
                        ]}
                      />
                    </div>
                  </Card>

                  <Card className="p-4 sm:p-5 space-y-5">
                    <div>
                      <CardHeader
                        title="Accountli va mehmon qurilmalar"
                        tip={DEVICE_TIP}
                        subtitle="Bu yerda birlik qurilma (kishi emas): login qilganlar va loginsiz ishlatayotganlar"
                      />
                      {summary.total_devices === 0 ? (
                        <EmptyState compact icon={Smartphone} title="Hali qurilmalar qayd etilmagan" />
                      ) : (
                        (() => {
                          const total = Math.max(1, summary.total_devices);
                          const regPct = Math.round((summary.registered_devices / total) * 100);
                          const anonPct = 100 - regPct;
                          return (
                            <div className="space-y-3">
                              <SplitBar
                                height="h-3.5"
                                parts={[
                                  { value: summary.registered_devices, className: SEG_ACCOUNT, label: 'Accountli' },
                                  { value: summary.anonymous_devices, className: SEG_GUEST, label: 'Anonim' },
                                ]}
                              />
                              <div className="flex flex-wrap items-center justify-between gap-2">
                                <Badge tone="emerald" icon={UserCheck}>
                                  Accountli: {summary.registered_devices} ta ({regPct}%)
                                </Badge>
                                <Badge tone="amber" icon={UserX}>
                                  Anonim: {summary.anonymous_devices} ta ({anonPct}%)
                                </Badge>
                              </div>
                            </div>
                          );
                        })()
                      )}
                    </div>

                    <div className="pt-4 border-t border-slate-100 dark:border-[#2c2d30]">
                      <h4 className="text-xs font-semibold uppercase tracking-wide text-slate-600 dark:text-slate-300 mb-3">
                        Platformalar bo'yicha (Android / Web)
                      </h4>
                      {(data.breakdowns?.platforms || []).length === 0 ? (
                        <EmptyState compact icon={Globe} title="Hali qurilmalar qayd etilmagan" />
                      ) : (
                        <ul className="space-y-2.5">
                          {(data.breakdowns?.platforms || []).map((p: any) => (
                            <li
                              key={p.platform}
                              className="flex items-center justify-between gap-3 p-3 rounded-xl bg-slate-50 dark:bg-[#28292c] border border-slate-100 dark:border-[#2c2d30]"
                            >
                              <div className="flex items-center gap-2.5 min-w-0">
                                <PlatformIcon platform={p.platform} />
                                <div className="min-w-0">
                                  <div className="text-sm font-semibold capitalize text-slate-900 dark:text-white">
                                    {p.platform}
                                  </div>
                                  <div className={TABLE.muted}>
                                    Accountli: {p.registered_count} · Anonim: {p.anonymous_count}
                                  </div>
                                </div>
                              </div>
                              <div className="text-right shrink-0">
                                <div className="text-sm font-semibold text-slate-900 dark:text-white tabular-nums">
                                  {p.devices_count} ta qurilma
                                </div>
                                <div className={TABLE.muted}>{formatDuration(p.total_duration_sec)}</div>
                              </div>
                            </li>
                          ))}
                        </ul>
                      )}
                    </div>
                  </Card>

                  <Card className="p-4 sm:p-5 flex flex-col">
                    <CardHeader
                      title="Top qurilma modellari"
                      subtitle="Qaysi telefon va brauzerlardan eng ko'p kirilgan"
                      icon={Trophy}
                    />
                    <div className="flex-1">
                      {(data.breakdowns?.top_models || []).length === 0 ? (
                        <EmptyState compact icon={Smartphone} title="Ma'lumot yo'q" />
                      ) : (
                        <ol className="max-h-60 overflow-y-auto pr-1 divide-y divide-slate-100 dark:divide-[#2c2d30]">
                          {(data.breakdowns?.top_models || []).map((m: any, idx: number) => (
                            <li key={`${m.device_model}-${idx}`} className="flex items-center justify-between gap-2 text-sm py-2">
                              <div className="flex items-center gap-2.5 min-w-0">
                                <span className="w-6 h-6 rounded-full bg-slate-100 dark:bg-[#303134] text-slate-700 dark:text-slate-300 flex items-center justify-center text-[11px] font-bold shrink-0 tabular-nums">
                                  {idx + 1}
                                </span>
                                <span className="font-medium text-slate-800 dark:text-slate-200 truncate">
                                  {m.device_model}
                                </span>
                              </div>
                              <div className="text-right shrink-0 tabular-nums">
                                <span className="font-semibold text-slate-900 dark:text-white">{m.devices_count} ta</span>
                                <span className="text-xs text-slate-500 dark:text-slate-400 ml-1.5">
                                  ({formatDuration(m.total_duration_sec)})
                                </span>
                              </div>
                            </li>
                          ))}
                        </ol>
                      )}
                    </div>

                    {/* Cloud Notes & Images Storage Summary (No private content!) */}
                    <div className="mt-4 pt-4 border-t border-slate-100 dark:border-[#2c2d30] grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                      <MiniStat
                        label="Jami qaydlar"
                        icon={FileText}
                        tone="emerald"
                        value={`${summary.total_notes} ta`}
                      />
                      <MiniStat
                        label="Rasmlar hajmi"
                        icon={HardDrive}
                        tone="blue"
                        value={formatBytes(summary.total_image_bytes)}
                        sub={`${summary.total_images} ta rasm`}
                      />
                    </div>
                  </Card>
                </div>
              </div>
            )}

            {/* ================================================================ */}
            {/* TAB 2: DAILY & WEEKLY REPORTS                                    */}
            {/* ================================================================ */}
            {activeTab === 'reports' && (
              <div className="space-y-6">
                {/* Weekly Report Table */}
                <Card className="overflow-hidden">
                  <CardHeader
                    bordered
                    title="Haftalik hisobot (oxirgi 8 hafta)"
                    subtitle="Har hafta kirgan noyob odamlar (accountli va mehmon), ularning qurilmalari, sessiyalar soni va foydalanish vaqti"
                  />
                  <TableScroll label="Haftalik hisobot jadvali">
                    <table className={TABLE.table}>
                      <thead>
                        <tr>
                          <th scope="col" className={TABLE.th}>Hafta oralig'i</th>
                          <th scope="col" className={TABLE.th} title={PERSON_TIP}>Jami kishi</th>
                          <th scope="col" className={TABLE.th}>Accountli</th>
                          <th scope="col" className={TABLE.th}>Mehmon</th>
                          <th scope="col" className={TABLE.th} title={DEVICE_TIP}>Qurilmalar</th>
                          <th scope="col" className={TABLE.th}>Kirishlar (Sessiya)</th>
                          <th scope="col" className={TABLE.th}>Jami foydalanish vaqti</th>
                        </tr>
                      </thead>
                      <tbody>
                        {weeklySeries.length === 0 ? (
                          <tr>
                            <td colSpan={7}>
                              <EmptyState compact title="Haftalik ma'lumot yo'q" />
                            </td>
                          </tr>
                        ) : (
                          [...weeklySeries].reverse().map((w, idx) => (
                            <tr key={w.week_start} className={TABLE.tr}>
                              <td className={`${TABLE.td} font-medium text-slate-900 dark:text-white whitespace-nowrap`}>
                                {w.week_start} — {w.week_end}
                                {idx === 0 && (
                                  <Badge tone="emerald" className="ml-2">
                                    Joriy hafta
                                  </Badge>
                                )}
                              </td>
                              <td className={`${TABLE.td} font-bold text-slate-900 dark:text-white tabular-nums`}>
                                {w.active_people} ta
                              </td>
                              <td className={`${TABLE.td} ${TXT_ACCOUNT} font-medium tabular-nums`}>
                                {w.active_accounts} ta
                              </td>
                              <td className={`${TABLE.td} ${TXT_GUEST} font-medium tabular-nums`}>
                                {w.active_guests} ta
                              </td>
                              <td className={`${TABLE.td} tabular-nums`}>{w.active_devices} ta</td>
                              <td className={`${TABLE.td} tabular-nums`}>{w.sessions_count} marta</td>
                              <td className={`${TABLE.td} font-semibold ${TXT_TIME} whitespace-nowrap`}>
                                {formatDuration(w.total_duration_sec)}
                              </td>
                            </tr>
                          ))
                        )}
                      </tbody>
                    </table>
                  </TableScroll>
                </Card>

                {/* Daily Report Table */}
                <Card className="overflow-hidden">
                  <CardHeader
                    bordered
                    title={`Kunlik batafsil hisobot (oxirgi ${days} kun)`}
                    subtitle="Toshkent vaqti (UTC+5) bo'yicha har kunlik kirishlar va foydalanish davomiyligi"
                  />
                  <TableScroll label="Kunlik hisobot jadvali">
                    <table className={TABLE.table}>
                      <thead>
                        <tr>
                          <th scope="col" className={TABLE.th}>Sana</th>
                          <th scope="col" className={TABLE.th} title={PERSON_TIP}>Jami Kishi</th>
                          <th scope="col" className={TABLE.th}>Accountli</th>
                          <th scope="col" className={TABLE.th}>Mehmon</th>
                          <th scope="col" className={TABLE.th} title={DEVICE_TIP}>Qurilmalar</th>
                          <th scope="col" className={TABLE.th}>Yangi Odam</th>
                          <th scope="col" className={TABLE.th}>Yangi Account</th>
                          <th scope="col" className={TABLE.th}>Sessiyalar</th>
                          <th scope="col" className={TABLE.th}>Foydalanish Vaqti</th>
                        </tr>
                      </thead>
                      <tbody>
                        {dailySeries.length === 0 ? (
                          <tr>
                            <td colSpan={9}>
                              <EmptyState compact title="Kunlik ma'lumot yo'q" />
                            </td>
                          </tr>
                        ) : (
                          [...dailySeries].reverse().map((d, idx) => (
                            <tr key={d.date} className={TABLE.tr}>
                              <td className={`${TABLE.td} font-medium text-slate-900 dark:text-white whitespace-nowrap`}>
                                {d.date}
                                {idx === 0 && (
                                  <Badge tone="blue" className="ml-2">
                                    Bugun
                                  </Badge>
                                )}
                              </td>
                              <td className={`${TABLE.td} font-bold text-slate-900 dark:text-white tabular-nums`}>
                                {d.active_people} ta
                              </td>
                              <td className={`${TABLE.td} ${TXT_ACCOUNT} font-medium tabular-nums`}>
                                {d.active_accounts} ta
                              </td>
                              <td className={`${TABLE.td} ${TXT_GUEST} font-medium tabular-nums`}>
                                {d.active_guests} ta
                              </td>
                              <td className={`${TABLE.td} tabular-nums`}>{d.active_devices} ta</td>
                              <td className={`${TABLE.td} tabular-nums`}>
                                {d.new_people > 0 ? (
                                  <span className="text-emerald-700 dark:text-emerald-400 font-semibold">+{d.new_people}</span>
                                ) : (
                                  <span className="text-slate-500 dark:text-slate-400">0</span>
                                )}
                              </td>
                              <td className={`${TABLE.td} tabular-nums`}>
                                {d.new_users > 0 ? (
                                  <span className="text-teal-700 dark:text-teal-400 font-semibold">+{d.new_users}</span>
                                ) : (
                                  <span className="text-slate-500 dark:text-slate-400">0</span>
                                )}
                              </td>
                              <td className={`${TABLE.td} tabular-nums`}>{d.sessions_count} marta</td>
                              <td className={`${TABLE.td} font-semibold ${TXT_TIME} whitespace-nowrap`}>
                                {formatDuration(d.total_duration_sec)}
                              </td>
                            </tr>
                          ))
                        )}
                      </tbody>
                    </table>
                  </TableScroll>
                </Card>
              </div>
            )}

            {/* ================================================================ */}
            {/* TAB 3: REGISTERED ACCOUNTS (USERS)                               */}
            {/* ================================================================ */}
            {activeTab === 'users' && (
              <div className="space-y-5">
                {/* Global Voice AI Settings Card */}
                <Card className="p-4 sm:p-5">
                  <CardHeader
                    icon={Mic}
                    title="AI Yozish (VoiceLab STT) va Token Limiti Sozlamalari"
                    subtitle="1 soniya ovoz = 10 token (600 token = 1 daqiqa). Limit faqat Google bilan kirganlarga beriladi."
                    right={
                      voiceToast ? (
                        <span
                          role="status"
                          className={`px-3 py-1.5 rounded-lg text-xs font-medium border ${
                            voiceToast === 'Saqlandi!'
                              ? 'bg-emerald-50 dark:bg-emerald-900/30 text-emerald-800 dark:text-emerald-300 border-emerald-200 dark:border-emerald-800/70'
                              : 'bg-red-50 dark:bg-red-900/30 text-red-800 dark:text-red-300 border-red-200 dark:border-red-800/70'
                          }`}
                        >
                          {voiceToast}
                        </span>
                      ) : undefined
                    }
                  />

                  <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 items-end">
                    <div>
                      <label htmlFor="voice-default-tokens" className="block text-xs font-semibold text-slate-600 dark:text-slate-300 mb-1.5">
                        Standart Google Limiti (token)
                      </label>
                      <input
                        id="voice-default-tokens"
                        type="number"
                        min={-1}
                        value={defaultVoiceTokens}
                        onChange={(e) => setDefaultVoiceTokens(e.target.value)}
                        className={FIELD}
                        placeholder="3000 (-1 = cheksiz)"
                      />
                    </div>
                    <div>
                      <label htmlFor="voice-default-period" className="block text-xs font-semibold text-slate-600 dark:text-slate-300 mb-1.5">
                        Yangilanish davri
                      </label>
                      <select
                        id="voice-default-period"
                        value={defaultResetPeriod}
                        onChange={(e) => setDefaultResetPeriod(e.target.value as any)}
                        className={FIELD}
                      >
                        <option value="monthly">Oylik (Monthly)</option>
                        <option value="daily">Kunlik (Daily)</option>
                        <option value="lifetime">Bir martalik (Lifetime)</option>
                      </select>
                    </div>
                    <div>
                      <label htmlFor="voice-stt-provider" className="block text-xs font-semibold text-slate-600 dark:text-slate-300 mb-1.5">
                        Faol STT Dvijogi
                      </label>
                      <select
                        id="voice-stt-provider"
                        value={sttProvider}
                        onChange={(e) => setSttProvider(e.target.value as any)}
                        className={FIELD}
                      >
                        <option value="voicelab_with_fallback">VoiceLab + Bepul AI Fallback</option>
                        <option value="voicelab">Faqat VoiceLab API</option>
                        <option value="free_ai">Faqat Bepul AI (Whisper/Gemini)</option>
                      </select>
                    </div>
                    <button
                      type="button"
                      disabled={savingGlobalVoice}
                      onClick={async () => {
                        setSavingGlobalVoice(true);
                        setVoiceToast(null);
                        try {
                          const parsed = parseInt(defaultVoiceTokens, 10);
                          await api.updateVoiceSettings(
                            {
                              default_google_voice_tokens: Number.isFinite(parsed) ? parsed : 3000,
                              default_voice_reset_period: defaultResetPeriod,
                              stt_provider: sttProvider,
                            },
                            adminKey
                          );
                          setVoiceToast('Saqlandi!');
                          fetchDashboard(days);
                        } catch (err: any) {
                          setVoiceToast(err.message || 'Xatolik');
                        } finally {
                          setSavingGlobalVoice(false);
                        }
                      }}
                      className={`px-4 py-2.5 min-h-10 rounded-xl text-sm font-semibold bg-[#1B4332] hover:bg-[#2D6A4F] text-white cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed motion-safe:transition-colors ${FOCUS_RING}`}
                    >
                      {savingGlobalVoice ? 'Saqlanmoqda...' : 'Sozlamani saqlash'}
                    </button>
                  </div>
                </Card>

                <Card className="overflow-hidden">
                  <CardHeader
                    bordered
                    title={`Ro'yxatdan o'tgan foydalanuvchilar (${filteredUsers.length})`}
                    subtitle="Qaysi account qachon kirgan, qaysi qurilmadan va AI token limiti boshqaruvi (shaxsiy qaydlar ko'rsatilmaydi)"
                    right={
                      <SearchBox
                        value={userSearch}
                        onChange={setUserSearch}
                        placeholder="Email yoki qurilma bo'yicha qidirish..."
                        className="w-full sm:w-72"
                      />
                    }
                  />

                  <TableScroll label="Foydalanuvchilar jadvali">
                    <table className={TABLE.table}>
                      <thead>
                        <tr>
                          <th scope="col" className={TABLE.th}>Account (Email)</th>
                          <th scope="col" className={TABLE.th}>Qurilmalari</th>
                          <th scope="col" className={TABLE.th}>Oxirgi Faollik</th>
                          <th scope="col" className={TABLE.th}>Jami Ishlagan Vaqti</th>
                          <th scope="col" className={TABLE.th}>AI Token Limiti</th>
                          <th scope="col" className={TABLE.th}>Qaydlar & Joy</th>
                          <th scope="col" className={TABLE.th}>Ro'yxatdan O'tgan</th>
                        </tr>
                      </thead>
                      <tbody>
                        {filteredUsers.length === 0 ? (
                          <tr>
                            <td colSpan={7}>
                              <EmptyState
                                icon={Users}
                                title="Foydalanuvchilar topilmadi"
                                text={userSearch ? "Qidiruv so'zini o'zgartirib ko'ring." : undefined}
                              />
                            </td>
                          </tr>
                        ) : (
                          filteredUsers.map((u: any) => {
                            const limit = u.voice_token_limit ?? 3000;
                            const used = u.voice_tokens_used ?? 0;
                            const usedPct = limit > 0 ? Math.min(100, Math.round((used / limit) * 100)) : 0;
                            return (
                              <tr key={u.id} className={TABLE.tr}>
                                <td className={TABLE.td}>
                                  <div className="flex items-center gap-2.5">
                                    <div className="relative shrink-0">
                                      <div className="w-9 h-9 rounded-full bg-[#1B4332] text-white font-bold text-sm flex items-center justify-center" aria-hidden="true">
                                        {u.email.charAt(0).toUpperCase()}
                                      </div>
                                      {u.is_online && (
                                        <span
                                          className="w-3 h-3 rounded-full bg-emerald-500 ring-2 ring-white dark:ring-[#202124] absolute -bottom-0.5 -right-0.5"
                                          title="Hozir onlayn"
                                          role="img"
                                          aria-label="Hozir onlayn"
                                        />
                                      )}
                                    </div>
                                    <div className="min-w-0">
                                      <div className="font-semibold text-slate-900 dark:text-white flex items-center gap-1.5">
                                        <span className="break-all">{u.email}</span>
                                        {u.is_google_user && <Badge tone="blue">Google</Badge>}
                                      </div>
                                      <div className={TABLE.muted}>
                                        ID: #{u.id} · {u.total_sessions} kirish
                                      </div>
                                    </div>
                                  </div>
                                </td>

                                <td className={TABLE.td}>
                                  {(u.devices || []).length === 0 ? (
                                    <span className={TABLE.muted}>Telemetriya kutilmoqda</span>
                                  ) : (
                                    <div className="flex flex-wrap gap-1.5 max-w-xs">
                                      {u.devices.map((d: any) => (
                                        <span
                                          key={d.install_id}
                                          className="inline-flex items-center gap-1 px-2 py-0.5 rounded-lg text-[11px] font-medium bg-slate-100 dark:bg-[#303134] text-slate-800 dark:text-slate-200 border border-slate-200 dark:border-[#4a4d51]"
                                          title={`${d.os_version} · Ilova: v${d.app_version} · Vaqt: ${formatDuration(d.total_duration_sec)}`}
                                        >
                                          <PlatformIcon platform={d.platform} className="w-3 h-3" />
                                          <span>{d.device_model}</span>
                                          {d.installs_count > 1 && (
                                            <span
                                              className="text-slate-500 dark:text-slate-400"
                                              title="Qayta o'rnatilgan / ma'lumot tozalangan"
                                            >
                                              ×{d.installs_count}
                                            </span>
                                          )}
                                        </span>
                                      ))}
                                    </div>
                                  )}
                                </td>

                                <td className={`${TABLE.td} whitespace-nowrap`}>
                                  <div className="font-medium text-slate-900 dark:text-white">
                                    {formatRelativeTime(u.last_seen_at)}
                                  </div>
                                  <div className={TABLE.muted}>{formatDateTime(u.last_seen_at)}</div>
                                </td>

                                <td className={`${TABLE.td} font-bold ${TXT_TIME} whitespace-nowrap`}>
                                  {formatDuration(u.total_duration_sec)}
                                </td>

                                <td className={TABLE.td}>
                                  {u.is_google_user ? (
                                    <div className="flex items-center gap-3">
                                      <div className="min-w-[110px]">
                                        <div className="text-xs font-semibold text-slate-900 dark:text-white flex items-center gap-1 tabular-nums">
                                          <Sparkles className="w-3 h-3 text-amber-600 dark:text-amber-400" aria-hidden="true" />
                                          <span>
                                            {used} / {u.voice_token_limit === -1 ? 'Cheksiz' : limit}
                                          </span>
                                        </div>
                                        {limit > 0 && (
                                          <div
                                            className="mt-1 h-1.5 w-full rounded-full bg-slate-200 dark:bg-[#3c4043] overflow-hidden"
                                            role="img"
                                            aria-label={`Token ishlatilgan: ${usedPct}%`}
                                          >
                                            <div
                                              className={`h-full rounded-full ${usedPct >= 90 ? 'bg-red-600 dark:bg-red-400' : 'bg-[#2D6A4F] dark:bg-[#52B788]'}`}
                                              style={{ width: `${usedPct}%` }}
                                            />
                                          </div>
                                        )}
                                        <div className={`${TABLE.muted} mt-0.5`}>
                                          {PERIOD_LABEL[u.voice_reset_period || 'monthly'] || u.voice_reset_period}
                                        </div>
                                      </div>
                                      <button
                                        type="button"
                                        onClick={() => {
                                          setEditingVoiceUser(u);
                                          setUserLimitInput(String(u.voice_token_limit ?? 3000));
                                          setUserPeriodInput((u.voice_reset_period as any) || 'monthly');
                                          setUserResetUsed(false);
                                          setUserLimitError(null);
                                        }}
                                        aria-label={`${u.email} uchun token limitini tahrirlash`}
                                        className={`px-3 py-1.5 min-h-8 rounded-lg text-xs font-semibold bg-emerald-50 dark:bg-emerald-900/30 text-emerald-800 dark:text-emerald-300 border border-emerald-200 dark:border-emerald-800/70 hover:bg-emerald-100 dark:hover:bg-emerald-900/50 cursor-pointer ${FOCUS_RING}`}
                                      >
                                        Limit
                                      </button>
                                    </div>
                                  ) : (
                                    <span className={TABLE.muted}>Faqat Google uchun</span>
                                  )}
                                </td>

                                <td className={`${TABLE.td} whitespace-nowrap`}>
                                  <div className="text-sm font-medium text-slate-900 dark:text-white">
                                    {u.notes_count} ta qayd
                                  </div>
                                  <div className={TABLE.muted}>
                                    {u.images_count} rasm ({formatBytes(u.storage_bytes)})
                                  </div>
                                </td>

                                <td className={`${TABLE.td} text-xs text-slate-500 dark:text-slate-400 whitespace-nowrap`}>
                                  {formatDateTime(u.created_at)}
                                </td>
                              </tr>
                            );
                          })
                        )}
                      </tbody>
                    </table>
                  </TableScroll>
                </Card>
              </div>
            )}

            {/* ================================================================ */}
            {/* TAB 4: ALL DEVICES (AUTHENTICATED + ANONYMOUS)                   */}
            {/* ================================================================ */}
            {activeTab === 'devices' && (
              <Card className="overflow-hidden">
                <CardHeader
                  bordered
                  title={`Barcha qurilmalar (${filteredDevices.length})`}
                  tip={DEVICE_TIP}
                  subtitle="Accountga kirgan va login qilmasdan (anonim) foydalanayotgan barcha qurilmalar ro'yxati"
                />
                <div className="px-4 sm:px-5 py-3 border-b border-slate-200 dark:border-[#3c4043] flex flex-wrap items-center gap-2">
                  <Segmented
                    ariaLabel="Holat filtri"
                    value={deviceAuthFilter}
                    onChange={setDeviceAuthFilter}
                    options={[
                      { id: 'all', label: `Barchasi (${summary.total_devices})` },
                      { id: 'registered', label: `Accountli (${summary.registered_devices})` },
                      { id: 'anonymous', label: `Anonim (${summary.anonymous_devices})` },
                    ]}
                  />
                  <Segmented
                    ariaLabel="Platforma filtri"
                    value={devicePlatformFilter}
                    onChange={setDevicePlatformFilter}
                    options={[
                      { id: 'all', label: 'Barcha platforma' },
                      { id: 'android', label: 'Android' },
                      { id: 'web', label: 'Web' },
                    ]}
                  />
                  <SearchBox
                    value={deviceSearch}
                    onChange={setDeviceSearch}
                    placeholder="Model, OS yoki email..."
                    className="w-full sm:w-64 sm:ml-auto"
                  />
                </div>

                <TableScroll label="Qurilmalar jadvali">
                  <table className={TABLE.table}>
                    <thead>
                      <tr>
                        <th scope="col" className={TABLE.th}>Qurilma Modeli & Platforma</th>
                        <th scope="col" className={TABLE.th}>Holati / Account</th>
                        <th scope="col" className={TABLE.th}>OS & Ilova Versiyasi</th>
                        <th scope="col" className={TABLE.th}>Oxirgi Kirish</th>
                        <th scope="col" className={TABLE.th}>Jami Foydalanish Vaqti</th>
                        <th scope="col" className={TABLE.th}>Sessiyalar</th>
                        <th scope="col" className={TABLE.th}>Birinchi Kirish</th>
                      </tr>
                    </thead>
                    <tbody>
                      {filteredDevices.length === 0 ? (
                        <tr>
                          <td colSpan={7}>
                            <EmptyState
                              icon={Smartphone}
                              title="Mos qurilmalar topilmadi"
                              text="Filtr yoki qidiruvni o'zgartirib ko'ring."
                            />
                          </td>
                        </tr>
                      ) : (
                        filteredDevices.map((d: any) => (
                          <tr key={d.install_id} className={TABLE.tr}>
                            <td className={TABLE.td}>
                              <div className="flex items-center gap-2.5">
                                <div className="w-9 h-9 rounded-xl bg-slate-100 dark:bg-[#303134] flex items-center justify-center shrink-0">
                                  <PlatformIcon platform={d.platform} />
                                </div>
                                <div>
                                  <div className="font-semibold text-slate-900 dark:text-white flex flex-wrap items-center gap-1.5">
                                    <span>{d.device_model}</span>
                                    {d.is_online && (
                                      <Badge tone="emerald">
                                        <span className="w-1.5 h-1.5 rounded-full bg-emerald-600 dark:bg-emerald-400" aria-hidden="true" />
                                        Onlayn
                                      </Badge>
                                    )}
                                    {d.is_stale_install && (
                                      <Badge
                                        tone="slate"
                                        title="Shu account shu modelda yangiroq o'rnatishga ega: bu eski o'rnatish (qayta o'rnatilgan yoki ma'lumot tozalangan)"
                                      >
                                        Eski o'rnatish
                                      </Badge>
                                    )}
                                  </div>
                                  <div className={`${TABLE.muted} font-mono`}>
                                    ID: {d.install_id.slice(0, 12)}...
                                  </div>
                                </div>
                              </div>
                            </td>

                            <td className={TABLE.td}>
                              {d.is_anonymous ? (
                                <Badge tone="amber" icon={UserX}>
                                  Anonim qurilma
                                </Badge>
                              ) : (
                                <Badge tone="emerald" icon={UserCheck}>
                                  {d.user_email}
                                </Badge>
                              )}
                            </td>

                            <td className={TABLE.td}>
                              <div className="text-sm font-medium text-slate-800 dark:text-slate-200">
                                {d.os_version || '—'}
                              </div>
                              <div className={TABLE.muted}>
                                v{d.app_version || '5.3'} {d.locale ? `· ${d.locale}` : ''}
                              </div>
                            </td>

                            <td className={`${TABLE.td} whitespace-nowrap`}>
                              <div className="font-medium text-slate-900 dark:text-white">
                                {formatRelativeTime(d.last_seen_at)}
                              </div>
                              <div className={TABLE.muted}>{formatDateTime(d.last_seen_at)}</div>
                            </td>

                            <td className={`${TABLE.td} font-bold ${TXT_TIME} whitespace-nowrap`}>
                              {formatDuration(d.total_duration_sec)}
                            </td>

                            <td className={`${TABLE.td} font-medium tabular-nums whitespace-nowrap`}>
                              {d.total_sessions} marta
                            </td>

                            <td className={`${TABLE.td} text-xs text-slate-500 dark:text-slate-400 whitespace-nowrap`}>
                              {formatDateTime(d.first_seen_at)}
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </TableScroll>
              </Card>
            )}

            {/* ================================================================ */}
            {/* TAB 5: RECENT SESSIONS LOG                                       */}
            {/* ================================================================ */}
            {activeTab === 'sessions' && (
              <Card className="overflow-hidden">
                <CardHeader
                  bordered
                  title="Oxirgi kirishlar tarixi (jonli sessiyalar logi)"
                  subtitle="Oxirgi 60 ta sessiya: kim, qaysi qurilmadan, qachon kirdi va necha daqiqa/soniya foydalandi"
                />

                <TableScroll label="Sessiyalar jadvali">
                  <table className={TABLE.table}>
                    <thead>
                      <tr>
                        <th scope="col" className={TABLE.th}>Kirgan Vaqti</th>
                        <th scope="col" className={TABLE.th}>Account / Anonim</th>
                        <th scope="col" className={TABLE.th}>Qurilma Modeli</th>
                        <th scope="col" className={TABLE.th}>OS & Versiya</th>
                        <th scope="col" className={TABLE.th}>Ishlagan Vaqti</th>
                        <th scope="col" className={TABLE.th}>Oxirgi Faol Nuqtasi</th>
                      </tr>
                    </thead>
                    <tbody>
                      {(data.recent_sessions || []).length === 0 ? (
                        <tr>
                          <td colSpan={6}>
                            <EmptyState icon={Activity} title="Hali sessiyalar qayd etilmagan" />
                          </td>
                        </tr>
                      ) : (
                        (data.recent_sessions || []).map((s: any) => (
                          <tr key={s.session_id} className={TABLE.tr}>
                            <td className={`${TABLE.td} font-medium text-slate-900 dark:text-white whitespace-nowrap`}>
                              {formatDateTime(s.started_at)}
                            </td>
                            <td className={TABLE.td}>
                              {s.user_email ? (
                                <Badge tone="emerald" icon={CheckCircle2}>
                                  {s.user_email}
                                </Badge>
                              ) : (
                                <Badge tone="amber" icon={AlertCircle}>
                                  Anonim ({s.install_id?.slice(0, 8)})
                                </Badge>
                              )}
                            </td>
                            <td className={TABLE.td}>
                              <div className="flex items-center gap-1.5 font-medium">
                                <PlatformIcon platform={s.platform} className="w-3.5 h-3.5" />
                                <span>{s.device_model}</span>
                              </div>
                            </td>
                            <td className={`${TABLE.td} text-xs text-slate-500 dark:text-slate-400 whitespace-nowrap`}>
                              {s.os_version} · v{s.app_version || '5.3'}
                            </td>
                            <td className={`${TABLE.td} font-bold ${TXT_TIME} whitespace-nowrap`}>
                              {formatDuration(s.duration_sec)}
                            </td>
                            <td className={`${TABLE.td} text-xs text-slate-500 dark:text-slate-400 whitespace-nowrap`}>
                              {formatRelativeTime(s.ended_at)}
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </TableScroll>
              </Card>
            )}
          </div>

          {/* Google Play Data Safety & Legal Compliance Footer Banner */}
          <div className="p-4 rounded-2xl bg-emerald-50 dark:bg-emerald-900/15 border border-emerald-200 dark:border-emerald-900/60 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 text-xs text-emerald-900 dark:text-emerald-100 leading-relaxed">
            <div className="flex items-start sm:items-center gap-3">
              <ShieldCheck className="w-5 h-5 text-emerald-700 dark:text-emerald-400 shrink-0 mt-0.5 sm:mt-0" aria-hidden="true" />
              <div>
                <span className="font-bold">Google Play Market va Qonunchilikka Moslik Kafolati:</span>{' '}
                IMEI, MAC-manzil yoki apparat seriya raqamlari yig'ilmaydi (faqat ilovaga xos tasodifiy{' '}
                <code className="px-1 py-0.5 rounded bg-emerald-100 dark:bg-emerald-900/60">install_id</code> UUID ishlatiladi).
                Foydalanuvchilarning shaxsiy qaydlari (note matnlari va rasmlari) Admin Panelda o'qilmaydi.
                Xom sessiya loglari 90 kunda avtomatik tozalanadi.
              </div>
            </div>
            <span className="text-xs text-emerald-800 dark:text-emerald-300 shrink-0 font-medium break-all">
              Admin: {data.admin_email}
            </span>
          </div>
        </main>
      )}

      {/* Voice Token Limit Edit Modal */}
      {editingVoiceUser && (
        <div
          className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-center justify-center p-4"
          onMouseDown={(e) => {
            if (e.target === e.currentTarget) setEditingVoiceUser(null);
          }}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="voice-limit-title"
            className="w-full max-w-md max-h-[90vh] overflow-y-auto rounded-2xl bg-white dark:bg-[#202124] border border-slate-200 dark:border-[#3c4043] shadow-xl p-5 space-y-4"
          >
            <div className="flex items-start justify-between gap-3">
              <div className="min-w-0">
                <h4 id="voice-limit-title" className="text-base font-bold text-slate-900 dark:text-white">
                  AI Token Limitini Tahrirlash
                </h4>
                <p className="text-xs text-slate-500 dark:text-slate-400 break-all">
                  {editingVoiceUser.email} (sarflangan: {editingVoiceUser.voice_tokens_used ?? 0} token)
                </p>
              </div>
              <button
                type="button"
                onClick={() => setEditingVoiceUser(null)}
                aria-label="Oynani yopish"
                className={`p-2 min-w-9 min-h-9 inline-flex items-center justify-center rounded-lg hover:bg-slate-100 dark:hover:bg-[#303134] text-slate-600 dark:text-slate-300 cursor-pointer ${FOCUS_RING}`}
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="flex flex-wrap gap-1.5" role="group" aria-label="Tayyor limitlar">
              {[
                { label: '0 (Bloklash)', val: '0' },
                { label: '1 800 (3 daq)', val: '1800' },
                { label: '3 000 (5 daq)', val: '3000' },
                { label: '6 000 (10 daq)', val: '6000' },
                { label: '18 000 (30 daq)', val: '18000' },
                { label: 'Cheksiz (-1)', val: '-1' },
              ].map((preset) => (
                <button
                  key={preset.val}
                  type="button"
                  aria-pressed={userLimitInput === preset.val}
                  onClick={() => setUserLimitInput(preset.val)}
                  className={`px-3 py-1.5 min-h-8 rounded-lg text-xs font-medium cursor-pointer border motion-safe:transition-colors ${FOCUS_RING} ${
                    userLimitInput === preset.val
                      ? 'bg-[#1B4332] text-white border-[#1B4332]'
                      : 'bg-slate-50 dark:bg-[#303134] text-slate-700 dark:text-slate-200 border-slate-200 dark:border-[#4a4d51] hover:bg-slate-100 dark:hover:bg-[#3c4043]'
                  }`}
                >
                  {preset.label}
                </button>
              ))}
            </div>

            <div className="space-y-3">
              <div>
                <label htmlFor="user-limit-input" className="block text-xs font-semibold text-slate-600 dark:text-slate-300 mb-1.5">
                  Token limiti (-1 = cheksiz)
                </label>
                <input
                  id="user-limit-input"
                  type="number"
                  min={-1}
                  autoFocus
                  value={userLimitInput}
                  onChange={(e) => setUserLimitInput(e.target.value)}
                  className={FIELD}
                />
              </div>

              <div>
                <label htmlFor="user-period-input" className="block text-xs font-semibold text-slate-600 dark:text-slate-300 mb-1.5">
                  Yangilanish davri
                </label>
                <select
                  id="user-period-input"
                  value={userPeriodInput}
                  onChange={(e) => setUserPeriodInput(e.target.value as any)}
                  className={FIELD}
                >
                  <option value="monthly">Oylik (Monthly)</option>
                  <option value="daily">Kunlik (Daily)</option>
                  <option value="lifetime">Bir martalik (Lifetime)</option>
                </select>
              </div>

              <label className="flex items-center gap-2.5 text-sm text-slate-700 dark:text-slate-300 cursor-pointer min-h-8">
                <input
                  type="checkbox"
                  checked={userResetUsed}
                  onChange={(e) => setUserResetUsed(e.target.checked)}
                  className="w-4 h-4 rounded accent-[#2D6A4F]"
                />
                <span>Sarflangan tokenni 0 ga tushirish</span>
              </label>
            </div>

            {userLimitError && (
              <p
                role="alert"
                className="px-3 py-2 rounded-lg text-xs font-medium bg-red-50 dark:bg-red-900/30 text-red-800 dark:text-red-300 border border-red-200 dark:border-red-800/70"
              >
                {userLimitError}
              </p>
            )}

            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setEditingVoiceUser(null)}
                className={`px-4 py-2.5 rounded-xl text-sm font-medium bg-slate-100 dark:bg-[#303134] hover:bg-slate-200 dark:hover:bg-[#3c4043] text-slate-700 dark:text-slate-200 cursor-pointer ${FOCUS_RING}`}
              >
                Bekor qilish
              </button>
              <button
                type="button"
                disabled={savingUserLimit}
                onClick={async () => {
                  setSavingUserLimit(true);
                  setUserLimitError(null);
                  try {
                    const parsed = parseInt(userLimitInput, 10);
                    await api.updateUserVoiceLimit(
                      editingVoiceUser.id,
                      {
                        voice_token_limit: Number.isFinite(parsed) ? parsed : 3000,
                        voice_reset_period: userPeriodInput,
                        reset_used: userResetUsed,
                      },
                      adminKey
                    );
                    setEditingVoiceUser(null);
                    fetchDashboard(days);
                  } catch (err: any) {
                    setUserLimitError(err.message || 'Xatolik');
                  } finally {
                    setSavingUserLimit(false);
                  }
                }}
                className={`px-4 py-2.5 rounded-xl text-sm font-semibold bg-[#1B4332] hover:bg-[#2D6A4F] text-white cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed ${FOCUS_RING}`}
              >
                {savingUserLimit ? 'Saqlanmoqda...' : 'Saqlash'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
