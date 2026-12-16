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
} from 'lucide-react';
import { api } from '../services/api';
import { getStoredAdminKey, setStoredAdminKey } from '../services/telemetry';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';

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
        `Kunlik hisobot,${d.date},Jami: ${d.active_devices} (Accountli: ${d.authenticated_devices} / Anonim: ${d.anonymous_devices}),all,Active Users: ${d.active_users},New Devices: ${d.new_devices},${d.sessions_count},${d.total_duration_sec},${d.date}`
      );
    }

    for (const dev of data.devices || []) {
      rows.push(
        `Qurilma,${dev.install_id},${dev.user_email || 'Anonim'},${dev.platform},"${(dev.device_model || '').replace(/"/g, '""')}","${(dev.os_version || '').replace(/"/g, '""')}",${dev.total_sessions},${dev.total_duration_sec},${new Date(dev.last_seen_at).toISOString()}`
      );
    }

    const csvContent = '\uFEFF' + rows.join('\n');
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

  // Max values for scaling SVG charts
  const maxDailyDevices = useMemo(
    () => Math.max(1, ...dailySeries.map((d) => d.active_devices || 0)),
    [dailySeries]
  );
  const maxDailyDurationMin = useMemo(
    () => Math.max(1, ...dailySeries.map((d) => Math.ceil((d.total_duration_sec || 0) / 60))),
    [dailySeries]
  );
  const maxWeeklyDevices = useMemo(
    () => Math.max(1, ...weeklySeries.map((w) => w.active_devices || 0)),
    [weeklySeries]
  );

  return (
    <div className="min-h-screen bg-[#f8fafc] dark:bg-[#16171a] text-[#1e293b] dark:text-[#e8eaed] flex flex-col">
      {/* Top Navbar */}
      <header className="sticky top-0 z-40 bg-white/95 dark:bg-[#202124]/95 backdrop-blur-md border-b border-gray-200 dark:border-[#3c4043] px-3 sm:px-6 py-3 flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <button
            onClick={onBackToApp}
            className="p-2 rounded-xl hover:bg-gray-100 dark:hover:bg-white/10 text-[#5f6368] dark:text-[#e8eaed] flex items-center gap-1.5 text-sm font-medium transition-colors cursor-pointer"
            title="Qaydlarga qaytish"
          >
            <ArrowLeft className="w-4 h-4" />
            <span className="hidden sm:inline">Qaydlarga qaytish</span>
          </button>

          <div className="h-5 w-[1px] bg-gray-200 dark:bg-[#3c4043]" />

          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-xl bg-gradient-to-br from-[#1B4332] to-[#2D6A4F] text-white flex items-center justify-center shadow-sm">
              <BarChart3 className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h1 className="text-base sm:text-lg font-bold tracking-tight text-gray-900 dark:text-white">
                  Notes Admin Panel
                </h1>
                <span className="hidden md:inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-medium bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300 border border-emerald-200 dark:border-emerald-800">
                  <ShieldCheck className="w-3 h-3" />
                  Google Play Compliant
                </span>
              </div>
              <p className="text-[11px] text-gray-500 dark:text-gray-400">
                Kunlik va haftalik faollik, qurilmalar hamda foydalanish vaqti tahlili
              </p>
            </div>
          </div>
        </div>

        {/* Right Controls */}
        <div className="flex items-center gap-2 flex-wrap">
          {summary && (
            <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-800/70 text-xs font-medium text-emerald-800 dark:text-emerald-300">
              <span className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse" />
              <span>Hozir faol: {summary.online_now_devices} ta qurilma</span>
            </div>
          )}

          {/* Period Selector */}
          <div className="flex items-center bg-gray-100 dark:bg-[#303134] p-0.5 rounded-xl border border-gray-200 dark:border-[#3c4043]">
            {[7, 14, 30, 90].map((d) => (
              <button
                key={d}
                onClick={() => setDays(d)}
                className={`px-2.5 py-1 rounded-lg text-xs font-medium transition-all cursor-pointer ${
                  days === d
                    ? 'bg-white dark:bg-[#1B4332] text-[#1B4332] dark:text-white shadow-xs'
                    : 'text-gray-600 dark:text-gray-300 hover:text-gray-900'
                }`}
              >
                {d} kun
              </button>
            ))}
          </div>

          {data && (
            <button
              onClick={handleExportCsv}
              className="px-3 py-1.5 rounded-xl bg-white dark:bg-[#303134] hover:bg-gray-50 dark:hover:bg-[#3c4043] border border-gray-200 dark:border-[#5f6368] text-xs font-medium flex items-center gap-1.5 transition-colors cursor-pointer"
              title="Hisobotni CSV formatda yuklab olish"
            >
              <Download className="w-3.5 h-3.5" />
              <span className="hidden sm:inline">CSV Hisobot</span>
            </button>
          )}

          <button
            onClick={() => setShowKeyForm(!showKeyForm)}
            className="p-2 rounded-xl bg-white dark:bg-[#303134] hover:bg-gray-50 dark:hover:bg-[#3c4043] border border-gray-200 dark:border-[#5f6368] text-gray-600 dark:text-gray-300 transition-colors cursor-pointer"
            title="Admin kalit sozlamasi"
          >
            <KeyRound className="w-4 h-4" />
          </button>

          <button
            onClick={() => fetchDashboard(days)}
            disabled={loading}
            className="p-2 rounded-xl bg-[#2D6A4F] hover:bg-[#1B4332] text-white transition-colors cursor-pointer disabled:opacity-60"
            title="Yangilash"
          >
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
          </button>

          <button
            onClick={toggleTheme}
            className="px-2.5 py-1.5 rounded-xl bg-white dark:bg-[#303134] border border-gray-200 dark:border-[#5f6368] text-xs cursor-pointer"
          >
            {isDark ? '☀️' : '🌙'}
          </button>
        </div>
      </header>

      {/* Optional Admin Secret Key input bar */}
      {showKeyForm && (
        <div className="bg-amber-50/90 dark:bg-amber-950/30 border-b border-amber-200 dark:border-amber-800/60 px-4 py-3">
          <form onSubmit={handleSaveAdminKey} className="max-w-3xl mx-auto flex flex-wrap items-center gap-2">
            <KeyRound className="w-4 h-4 text-amber-600 dark:text-amber-400 shrink-0" />
            <span className="text-xs font-medium text-amber-900 dark:text-amber-200">
              Maxsus Admin Key (ixtiyoriy, agar serverda ADMIN_SECRET o'rnatilgan bo'lsa):
            </span>
            <input
              type="password"
              value={keyInput}
              onChange={(e) => setKeyInput(e.target.value)}
              placeholder="X-Admin-Key kiriting..."
              className="flex-1 min-w-[200px] px-3 py-1.5 text-xs rounded-lg bg-white dark:bg-[#202124] border border-amber-300 dark:border-amber-700 focus:outline-none"
            />
            <button
              type="submit"
              className="px-3 py-1.5 rounded-lg bg-[#2D6A4F] text-white text-xs font-medium cursor-pointer"
            >
              Saqlash va tekshirish
            </button>
          </form>
        </div>
      )}

      {/* Error / Unauthorized State */}
      {error && (
        <div className="max-w-xl mx-auto my-12 p-6 rounded-2xl bg-white dark:bg-[#202124] border border-red-200 dark:border-red-900/60 shadow-lg text-center">
          <div className="w-12 h-12 rounded-2xl bg-red-100 dark:bg-red-950/60 text-red-600 dark:text-red-400 flex items-center justify-center mx-auto mb-4">
            <Lock className="w-6 h-6" />
          </div>
          <h2 className="text-lg font-bold text-gray-900 dark:text-white mb-2">
            Admin Panelga kirish cheklangan
          </h2>
          <p className="text-sm text-gray-600 dark:text-gray-300 mb-5">{error}</p>

          <div className="flex flex-col sm:flex-row items-center justify-center gap-3">
            {!isAuthenticated && (
              <button
                onClick={openLoginModal}
                className="px-4 py-2 rounded-xl bg-[#2D6A4F] hover:bg-[#1B4332] text-white text-sm font-medium cursor-pointer"
              >
                Google orqali kirish
              </button>
            )}
            <button
              onClick={() => setShowKeyForm(true)}
              className="px-4 py-2 rounded-xl bg-gray-100 dark:bg-[#303134] hover:bg-gray-200 text-sm font-medium cursor-pointer"
            >
              Admin Key kiritish
            </button>
            <button
              onClick={onBackToApp}
              className="px-4 py-2 rounded-xl border border-gray-300 dark:border-[#5f6368] text-sm font-medium cursor-pointer"
            >
              Orqaga qaytish
            </button>
          </div>
        </div>
      )}

      {/* Loading skeleton */}
      {loading && !data && !error && (
        <div className="flex-1 flex flex-col items-center justify-center py-24 gap-3">
          <div className="w-10 h-10 rounded-full border-3 border-[#2D6A4F] border-t-transparent animate-spin" />
          <p className="text-sm text-gray-500 dark:text-gray-400">
            Statistika va hisobotlar yuklanmoqda...
          </p>
        </div>
      )}

      {/* Main Dashboard Content */}
      {data && summary && (
        <main className="flex-1 max-w-[1440px] w-full mx-auto px-3 sm:px-6 py-5 space-y-6">
          {/* Navigation Tabs */}
          <div className="flex items-center gap-1.5 overflow-x-auto pb-1 border-b border-gray-200 dark:border-[#3c4043]">
            {[
              { id: 'overview', label: 'Umumiy & Diagrammalar', icon: BarChart3 },
              { id: 'reports', label: 'Kunlik va Haftalik Hisobot', icon: Calendar },
              { id: 'users', label: `Accountlar (${summary.total_users})`, icon: Users },
              { id: 'devices', label: `Qurilmalar (${summary.total_devices})`, icon: Smartphone },
              { id: 'sessions', label: 'Kirishlar Tarixi (Log)', icon: Activity },
            ].map((tab) => {
              const Icon = tab.icon;
              const active = activeTab === tab.id;
              return (
                <button
                  key={tab.id}
                  onClick={() => setActiveTab(tab.id as AdminTab)}
                  className={`px-4 py-2.5 rounded-t-xl text-xs sm:text-sm font-semibold flex items-center gap-2 whitespace-nowrap transition-all cursor-pointer border-b-2 ${
                    active
                      ? 'border-[#2D6A4F] dark:border-[#74C69D] text-[#1B4332] dark:text-[#74C69D] bg-emerald-50/60 dark:bg-emerald-950/20'
                      : 'border-transparent text-gray-600 dark:text-gray-400 hover:text-gray-900 dark:hover:text-gray-200 hover:bg-gray-100/60 dark:hover:bg-white/5'
                  }`}
                >
                  <Icon className="w-4 h-4" />
                  <span>{tab.label}</span>
                </button>
              );
            })}
          </div>

          {/* Top 6 KPI Summary Cards (Always visible on Overview & Reports) */}
          {(activeTab === 'overview' || activeTab === 'reports') && (
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-3.5">
              {/* 1. Total Devices (Registered + Anonymous) */}
              <div className="p-4 rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs">
                <div className="flex items-center justify-between mb-2">
                  <span className="text-xs font-medium text-gray-500 dark:text-gray-400">
                    Jami Qurilmalar
                  </span>
                  <div className="w-8 h-8 rounded-xl bg-emerald-100 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300 flex items-center justify-center">
                    <Smartphone className="w-4 h-4" />
                  </div>
                </div>
                <div className="text-2xl font-bold text-gray-900 dark:text-white">
                  {summary.total_devices}
                </div>
                <div className="mt-2 flex items-center gap-2 text-[11px]">
                  <span className="px-1.5 py-0.5 rounded bg-emerald-50 dark:bg-emerald-950/50 text-emerald-700 dark:text-emerald-300 font-medium">
                    Accountli: {summary.registered_devices}
                  </span>
                  <span className="px-1.5 py-0.5 rounded bg-amber-50 dark:bg-amber-950/50 text-amber-700 dark:text-amber-300 font-medium">
                    Anonim: {summary.anonymous_devices}
                  </span>
                </div>
              </div>

              {/* 2. Today's Active Devices (DAU) */}
              <div className="p-4 rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs">
                <div className="flex items-center justify-between mb-2">
                  <span className="text-xs font-medium text-gray-500 dark:text-gray-400">
                    Bugun Kirganlar (DAU)
                  </span>
                  <div className="w-8 h-8 rounded-xl bg-blue-100 dark:bg-blue-950/60 text-blue-700 dark:text-blue-300 flex items-center justify-center">
                    <Activity className="w-4 h-4" />
                  </div>
                </div>
                <div className="text-2xl font-bold text-gray-900 dark:text-white">
                  {summary.dau.total} <span className="text-xs font-normal text-gray-500">qurilma</span>
                </div>
                <div className="mt-2 text-[11px] text-gray-500 dark:text-gray-400">
                  Account: <b className="text-gray-800 dark:text-gray-200">{summary.dau.registered}</b> · Anonim:{' '}
                  <b className="text-amber-600 dark:text-amber-400">{summary.dau.anonymous}</b> ({summary.today_sessions} sessiya)
                </div>
              </div>

              {/* 3. Weekly Active Devices (WAU) */}
              <div className="p-4 rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs">
                <div className="flex items-center justify-between mb-2">
                  <span className="text-xs font-medium text-gray-500 dark:text-gray-400">
                    Haftalik Faollar (7 kun)
                  </span>
                  <div className="w-8 h-8 rounded-xl bg-purple-100 dark:bg-purple-950/60 text-purple-700 dark:text-purple-300 flex items-center justify-center">
                    <TrendingUp className="w-4 h-4" />
                  </div>
                </div>
                <div className="text-2xl font-bold text-gray-900 dark:text-white">
                  {summary.wau.total} <span className="text-xs font-normal text-gray-500">qurilma</span>
                </div>
                <div className="mt-2 text-[11px] text-gray-500 dark:text-gray-400">
                  Account: <b className="text-gray-800 dark:text-gray-200">{summary.wau.registered}</b> · Anonim:{' '}
                  <b className="text-amber-600 dark:text-amber-400">{summary.wau.anonymous}</b> (30 kunda: {summary.mau.total})
                </div>
              </div>

              {/* 4. Registered Users (Accounts) */}
              <div className="p-4 rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs">
                <div className="flex items-center justify-between mb-2">
                  <span className="text-xs font-medium text-gray-500 dark:text-gray-400">
                    Ro'yxatdan O'tganlar
                  </span>
                  <div className="w-8 h-8 rounded-xl bg-teal-100 dark:bg-teal-950/60 text-teal-700 dark:text-teal-300 flex items-center justify-center">
                    <Users className="w-4 h-4" />
                  </div>
                </div>
                <div className="text-2xl font-bold text-gray-900 dark:text-white">
                  {summary.total_users} <span className="text-xs font-normal text-gray-500">account</span>
                </div>
                <div className="mt-2 text-[11px] text-gray-500 dark:text-gray-400">
                  Bugun faol: <b>{summary.dau.active_users}</b> · Haftada: <b>{summary.wau.active_users}</b>
                </div>
              </div>

              {/* 5. Today & Weekly Usage Duration */}
              <div className="p-4 rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs">
                <div className="flex items-center justify-between mb-2">
                  <span className="text-xs font-medium text-gray-500 dark:text-gray-400">
                    Bugungi Foydalanish Vaqti
                  </span>
                  <div className="w-8 h-8 rounded-xl bg-amber-100 dark:bg-amber-950/60 text-amber-700 dark:text-amber-300 flex items-center justify-center">
                    <Clock className="w-4 h-4" />
                  </div>
                </div>
                <div className="text-xl font-bold text-gray-900 dark:text-white truncate">
                  {formatDuration(summary.today_duration_sec)}
                </div>
                <div className="mt-2 text-[11px] text-gray-500 dark:text-gray-400">
                  7 kunda: <b>{formatDuration(summary.week_duration_sec)}</b>
                </div>
              </div>

              {/* 6. Total Usage & Average Session */}
              <div className="p-4 rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs">
                <div className="flex items-center justify-between mb-2">
                  <span className="text-xs font-medium text-gray-500 dark:text-gray-400">
                    O'rtacha Sessiya / Jami
                  </span>
                  <div className="w-8 h-8 rounded-xl bg-indigo-100 dark:bg-indigo-950/60 text-indigo-700 dark:text-indigo-300 flex items-center justify-center">
                    <Layers className="w-4 h-4" />
                  </div>
                </div>
                <div className="text-xl font-bold text-gray-900 dark:text-white truncate">
                  {formatDuration(summary.avg_session_duration_sec)}
                </div>
                <div className="mt-2 text-[11px] text-gray-500 dark:text-gray-400">
                  Jami: <b>{formatDuration(summary.total_duration_sec)}</b> ({summary.total_sessions} kirish)
                </div>
              </div>
            </div>
          )}

          {/* ================================================================ */}
          {/* TAB 1: OVERVIEW & DIAGRAMS                                       */}
          {/* ================================================================ */}
          {activeTab === 'overview' && (
            <div className="space-y-6">
              {/* Row 1: Daily Active Devices Chart & Daily Usage Time Chart */}
              <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
                {/* Chart 1: Daily Active Devices (Account vs Anonymous Stacked Bars) */}
                <div className="p-5 rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs flex flex-col justify-between">
                  <div>
                    <div className="flex flex-wrap items-center justify-between gap-2 mb-4">
                      <div>
                        <h3 className="text-sm font-bold text-gray-900 dark:text-white">
                          Kunlik Kirgan Qurilmalar Diagrammasi ({days} kun)
                        </h3>
                        <p className="text-xs text-gray-500 dark:text-gray-400">
                          Har kuni nechta accountli va anonim qurilma foydalangani
                        </p>
                      </div>
                      <div className="flex items-center gap-3 text-xs">
                        <span className="flex items-center gap-1.5">
                          <span className="w-2.5 h-2.5 rounded-xs bg-[#2D6A4F]" />
                          <span>Accountli</span>
                        </span>
                        <span className="flex items-center gap-1.5">
                          <span className="w-2.5 h-2.5 rounded-xs bg-[#F59E0B]" />
                          <span>Anonim</span>
                        </span>
                      </div>
                    </div>

                    {/* Bar Chart Container */}
                    <div className="h-56 flex items-end gap-1.5 sm:gap-2 pt-6 pb-2 px-1 border-b border-gray-100 dark:border-[#303134]">
                      {dailySeries.map((d) => {
                        const total = d.active_devices || 0;
                        const authCount = d.authenticated_devices || 0;
                        const anonCount = d.anonymous_devices || 0;
                        const heightPct = total > 0 ? Math.max(8, Math.round((total / maxDailyDevices) * 100)) : 3;
                        const authPct = total > 0 ? Math.round((authCount / total) * 100) : 0;
                        const anonPct = 100 - authPct;

                        return (
                          <div
                            key={d.date}
                            className="flex-1 flex flex-col items-center group relative h-full justify-end"
                          >
                            {/* Hover Tooltip */}
                            <div className="opacity-0 group-hover:opacity-100 pointer-events-none transition-opacity absolute -top-2 z-20 bg-gray-900 text-white text-[10px] rounded-lg px-2.5 py-1.5 whitespace-nowrap shadow-xl">
                              <div className="font-bold">{d.date}</div>
                              <div>Jami: {total} ta qurilma</div>
                              <div className="text-emerald-300">Accountli: {authCount}</div>
                              <div className="text-amber-300">Anonim: {anonCount}</div>
                              <div>Vaqt: {formatDuration(d.total_duration_sec)}</div>
                            </div>

                            {/* Count label on top of bar */}
                            {total > 0 && (
                              <span className="text-[10px] font-semibold text-gray-600 dark:text-gray-300 mb-1">
                                {total}
                              </span>
                            )}

                            {/* Stacked Bar */}
                            <div
                              style={{ height: `${heightPct}%` }}
                              className={`w-full max-w-[32px] rounded-t-md overflow-hidden flex flex-col justify-end transition-all ${
                                total === 0 ? 'bg-gray-200 dark:bg-[#303134]' : ''
                              }`}
                            >
                              {anonCount > 0 && (
                                <div
                                  style={{ height: `${anonPct}%` }}
                                  className="w-full bg-[#F59E0B] transition-all"
                                />
                              )}
                              {authCount > 0 && (
                                <div
                                  style={{ height: `${authPct}%` }}
                                  className="w-full bg-[#2D6A4F] dark:bg-[#52B788] transition-all"
                                />
                              )}
                            </div>
                          </div>
                        );
                      })}
                    </div>

                    {/* X-axis Date Labels */}
                    <div className="flex items-center gap-1.5 sm:gap-2 mt-2 px-1">
                      {dailySeries.map((d, idx) => {
                        const showLabel =
                          dailySeries.length <= 14 || idx % Math.ceil(dailySeries.length / 10) === 0 || idx === dailySeries.length - 1;
                        return (
                          <div key={d.date} className="flex-1 text-center">
                            <span className="text-[10px] text-gray-500 dark:text-gray-400">
                              {showLabel ? d.date.slice(5) : ''}
                            </span>
                          </div>
                        );
                      })}
                    </div>
                  </div>
                </div>

                {/* Chart 2: Daily Usage Duration (Minutes) */}
                <div className="p-5 rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs flex flex-col justify-between">
                  <div>
                    <div className="flex flex-wrap items-center justify-between gap-2 mb-4">
                      <div>
                        <h3 className="text-sm font-bold text-gray-900 dark:text-white">
                          Kunlik Foydalanish Vaqti Diagrammasi ({days} kun)
                        </h3>
                        <p className="text-xs text-gray-500 dark:text-gray-400">
                          Foydalanuvchilar har kuni jami qancha vaqt ilovada bo'lgani
                        </p>
                      </div>
                      <span className="text-xs font-semibold text-blue-600 dark:text-blue-400">
                        7 kunlik jami: {formatDuration(summary.week_duration_sec)}
                      </span>
                    </div>

                    <div className="h-56 flex items-end gap-1.5 sm:gap-2 pt-6 pb-2 px-1 border-b border-gray-100 dark:border-[#303134]">
                      {dailySeries.map((d) => {
                        const mins = Math.round((d.total_duration_sec || 0) / 60);
                        const sec = d.total_duration_sec || 0;
                        const heightPct =
                          sec > 0
                            ? Math.max(10, Math.round((Math.ceil(sec / 60) / maxDailyDurationMin) * 100))
                            : 3;

                        return (
                          <div
                            key={d.date}
                            className="flex-1 flex flex-col items-center group relative h-full justify-end"
                          >
                            <div className="opacity-0 group-hover:opacity-100 pointer-events-none transition-opacity absolute -top-2 z-20 bg-gray-900 text-white text-[10px] rounded-lg px-2.5 py-1.5 whitespace-nowrap shadow-xl">
                              <div className="font-bold">{d.date}</div>
                              <div>Jami vaqt: {formatDuration(sec)}</div>
                              <div>Sessiyalar: {d.sessions_count} ta</div>
                              <div>Yangi qurilmalar: +{d.new_devices}</div>
                            </div>

                            {sec > 0 && (
                              <span className="text-[10px] font-semibold text-blue-600 dark:text-blue-400 mb-1">
                                {mins > 0 ? `${mins}d` : `${sec}s`}
                              </span>
                            )}

                            <div
                              style={{ height: `${heightPct}%` }}
                              className={`w-full max-w-[32px] rounded-t-md transition-all ${
                                sec > 0
                                  ? 'bg-gradient-to-t from-blue-600 to-sky-400 dark:from-blue-500 dark:to-cyan-300'
                                  : 'bg-gray-200 dark:bg-[#303134]'
                              }`}
                            />
                          </div>
                        );
                      })}
                    </div>

                    <div className="flex items-center gap-1.5 sm:gap-2 mt-2 px-1">
                      {dailySeries.map((d, idx) => {
                        const showLabel =
                          dailySeries.length <= 14 || idx % Math.ceil(dailySeries.length / 10) === 0 || idx === dailySeries.length - 1;
                        return (
                          <div key={d.date} className="flex-1 text-center">
                            <span className="text-[10px] text-gray-500 dark:text-gray-400">
                              {showLabel ? d.date.slice(5) : ''}
                            </span>
                          </div>
                        );
                      })}
                    </div>
                  </div>
                </div>
              </div>

              {/* Row 2: Weekly Diagram & Platform / Anonymous vs Account Breakdown */}
              <div className="grid grid-cols-1 lg:grid-cols-3 gap-5">
                {/* Weekly Report Diagram (Last 8 weeks) */}
                <div className="p-5 rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs">
                  <h3 className="text-sm font-bold text-gray-900 dark:text-white mb-1">
                    Haftalik Dinamika (Oxirgi 8 hafta)
                  </h3>
                  <p className="text-xs text-gray-500 dark:text-gray-400 mb-4">
                    Har haftada nechta qurilma kirgani va qancha vaqt ishlagani
                  </p>

                  <div className="space-y-3">
                    {weeklySeries.slice(-6).map((w) => {
                      const pct = Math.min(100, Math.round((w.active_devices / maxWeeklyDevices) * 100));
                      return (
                        <div key={w.week_start} className="space-y-1">
                          <div className="flex items-center justify-between text-xs">
                            <span className="font-medium text-gray-700 dark:text-gray-300">
                              {w.label}
                            </span>
                            <span className="text-gray-600 dark:text-gray-400">
                              <b>{w.active_devices}</b> qurilma · <b>{formatDuration(w.total_duration_sec)}</b>
                            </span>
                          </div>
                          <div className="w-full h-2.5 rounded-full bg-gray-100 dark:bg-[#303134] overflow-hidden">
                            <div
                              style={{ width: `${Math.max(w.active_devices > 0 ? 6 : 0, pct)}%` }}
                              className="h-full rounded-full bg-gradient-to-r from-[#1B4332] to-[#52B788]"
                            />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </div>

                {/* Platform & Account vs Anonymous Breakdown */}
                <div className="p-5 rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs space-y-5">
                  <div>
                    <h3 className="text-sm font-bold text-gray-900 dark:text-white mb-1">
                      Accountli va Anonim Qurilmalar Nisbati
                    </h3>
                    <p className="text-xs text-gray-500 dark:text-gray-400 mb-3">
                      Login qilganlar va login qilmasdan (anonim) ishlatayotganlar
                    </p>

                    {(() => {
                      const total = Math.max(1, summary.total_devices);
                      const regPct = Math.round((summary.registered_devices / total) * 100);
                      const anonPct = 100 - regPct;
                      return (
                        <div className="space-y-2">
                          <div className="h-4 w-full rounded-full bg-gray-100 dark:bg-[#303134] overflow-hidden flex">
                            <div
                              style={{ width: `${regPct}%` }}
                              className="bg-[#2D6A4F] h-full transition-all"
                              title={`Accountli: ${summary.registered_devices}`}
                            />
                            <div
                              style={{ width: `${anonPct}%` }}
                              className="bg-amber-500 h-full transition-all"
                              title={`Anonim: ${summary.anonymous_devices}`}
                            />
                          </div>
                          <div className="flex items-center justify-between text-xs">
                            <span className="flex items-center gap-1.5 text-emerald-700 dark:text-emerald-300 font-medium">
                              <UserCheck className="w-3.5 h-3.5" />
                              Accountli: {summary.registered_devices} ta ({regPct}%)
                            </span>
                            <span className="flex items-center gap-1.5 text-amber-600 dark:text-amber-400 font-medium">
                              <UserX className="w-3.5 h-3.5" />
                              Anonim: {summary.anonymous_devices} ta ({anonPct}%)
                            </span>
                          </div>
                        </div>
                      );
                    })()}
                  </div>

                  <div className="pt-3 border-t border-gray-100 dark:border-[#303134]">
                    <h4 className="text-xs font-bold uppercase tracking-wider text-gray-500 dark:text-gray-400 mb-3">
                      Platformalar bo'yicha (Android / Web)
                    </h4>
                    <div className="space-y-2.5">
                      {(data.breakdowns?.platforms || []).length === 0 ? (
                        <p className="text-xs text-gray-400">Hali qurilmalar qayd etilmagan</p>
                      ) : (
                        (data.breakdowns?.platforms || []).map((p: any) => (
                          <div
                            key={p.platform}
                            className="flex items-center justify-between p-2.5 rounded-xl bg-gray-50 dark:bg-[#28292c]"
                          >
                            <div className="flex items-center gap-2.5">
                              {p.platform === 'android' ? (
                                <Smartphone className="w-4 h-4 text-emerald-600" />
                              ) : (
                                <Globe className="w-4 h-4 text-blue-500" />
                              )}
                              <div>
                                <div className="text-xs font-bold capitalize text-gray-900 dark:text-white">
                                  {p.platform}
                                </div>
                                <div className="text-[11px] text-gray-500">
                                  Accountli: {p.registered_count} · Anonim: {p.anonymous_count}
                                </div>
                              </div>
                            </div>
                            <div className="text-right">
                              <div className="text-xs font-bold text-gray-900 dark:text-white">
                                {p.devices_count} ta qurilma
                              </div>
                              <div className="text-[11px] text-gray-500">
                                {formatDuration(p.total_duration_sec)}
                              </div>
                            </div>
                          </div>
                        ))
                      )}
                    </div>
                  </div>
                </div>

                {/* Top Device Models & Cloud Storage Metrics */}
                <div className="p-5 rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs flex flex-col justify-between">
                  <div>
                    <h3 className="text-sm font-bold text-gray-900 dark:text-white mb-1">
                      Top Qurilma Modellari
                    </h3>
                    <p className="text-xs text-gray-500 dark:text-gray-400 mb-3">
                      Qaysi telefon va brauzerlardan eng ko'p kirilgan
                    </p>

                    <div className="space-y-2 max-h-52 overflow-y-auto pr-1">
                      {(data.breakdowns?.top_models || []).length === 0 ? (
                        <p className="text-xs text-gray-400 py-4">Ma'lumot yo'q</p>
                      ) : (
                        (data.breakdowns?.top_models || []).map((m: any, idx: number) => (
                          <div
                            key={`${m.device_model}-${idx}`}
                            className="flex items-center justify-between text-xs py-1.5 border-b border-gray-100 dark:border-[#303134] last:border-0"
                          >
                            <div className="flex items-center gap-2 truncate pr-2">
                              <span className="w-5 h-5 rounded-full bg-gray-100 dark:bg-[#303134] text-gray-600 dark:text-gray-300 flex items-center justify-center text-[10px] font-bold shrink-0">
                                {idx + 1}
                              </span>
                              <span className="font-medium text-gray-800 dark:text-gray-200 truncate">
                                {m.device_model}
                              </span>
                            </div>
                            <div className="text-right shrink-0">
                              <span className="font-bold text-gray-900 dark:text-white">
                                {m.devices_count} ta
                              </span>
                              <span className="text-[11px] text-gray-400 ml-1.5">
                                ({formatDuration(m.total_duration_sec)})
                              </span>
                            </div>
                          </div>
                        ))
                      )}
                    </div>
                  </div>

                  {/* Cloud Notes & Images Storage Summary (No private content!) */}
                  <div className="mt-4 pt-3 border-t border-gray-100 dark:border-[#303134] grid grid-cols-2 gap-2.5">
                    <div className="p-2.5 rounded-xl bg-gray-50 dark:bg-[#28292c] flex items-center gap-2.5">
                      <FileText className="w-4 h-4 text-[#2D6A4F] shrink-0" />
                      <div>
                        <div className="text-[11px] text-gray-500">Jami Qaydlar</div>
                        <div className="text-sm font-bold text-gray-900 dark:text-white">
                          {summary.total_notes} ta
                        </div>
                      </div>
                    </div>
                    <div className="p-2.5 rounded-xl bg-gray-50 dark:bg-[#28292c] flex items-center gap-2.5">
                      <HardDrive className="w-4 h-4 text-blue-500 shrink-0" />
                      <div>
                        <div className="text-[11px] text-gray-500">Rasmlar Hajmi</div>
                        <div className="text-sm font-bold text-gray-900 dark:text-white">
                          {formatBytes(summary.total_image_bytes)} ({summary.total_images})
                        </div>
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* ================================================================ */}
          {/* TAB 2: DAILY & WEEKLY REPORTS                                    */}
          {/* ================================================================ */}
          {activeTab === 'reports' && (
            <div className="space-y-6">
              {/* Weekly Report Table */}
              <div className="rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs overflow-hidden">
                <div className="p-4 sm:p-5 border-b border-gray-200 dark:border-[#3c4043] flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h3 className="text-base font-bold text-gray-900 dark:text-white">
                      Haftalik Hisobot (Oxirgi 8 hafta)
                    </h3>
                    <p className="text-xs text-gray-500 dark:text-gray-400">
                      Har hafta kirgan qurilmalar (accountli va anonim), sessiyalar soni va jami foydalanish vaqti
                    </p>
                  </div>
                </div>
                <div className="overflow-x-auto">
                  <table className="w-full text-left border-collapse text-xs sm:text-sm">
                    <thead>
                      <tr className="bg-gray-50 dark:bg-[#28292c] text-gray-500 dark:text-gray-400 text-xs uppercase">
                        <th className="py-3 px-4 font-semibold">Hafta oralig'i</th>
                        <th className="py-3 px-4 font-semibold">Jami faol qurilma</th>
                        <th className="py-3 px-4 font-semibold">Accountli qurilma</th>
                        <th className="py-3 px-4 font-semibold">Anonim qurilma</th>
                        <th className="py-3 px-4 font-semibold">Faol Accountlar</th>
                        <th className="py-3 px-4 font-semibold">Kirishlar (Sessiya)</th>
                        <th className="py-3 px-4 font-semibold">Jami foydalanish vaqti</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100 dark:divide-[#303134]">
                      {[...weeklySeries].reverse().map((w, idx) => (
                        <tr
                          key={w.week_start}
                          className="hover:bg-gray-50/80 dark:hover:bg-white/5 transition-colors"
                        >
                          <td className="py-3 px-4 font-medium text-gray-900 dark:text-white">
                            {w.week_start} — {w.week_end}
                            {idx === 0 && (
                              <span className="ml-2 px-2 py-0.5 text-[10px] rounded-full bg-emerald-100 dark:bg-emerald-950 text-emerald-700 dark:text-emerald-300 font-semibold">
                                Joriy hafta
                              </span>
                            )}
                          </td>
                          <td className="py-3 px-4 font-bold text-gray-900 dark:text-white">
                            {w.active_devices} ta
                          </td>
                          <td className="py-3 px-4 text-emerald-700 dark:text-emerald-400 font-medium">
                            {w.authenticated_devices} ta
                          </td>
                          <td className="py-3 px-4 text-amber-600 dark:text-amber-400 font-medium">
                            {w.anonymous_devices} ta
                          </td>
                          <td className="py-3 px-4">{w.active_users} ta</td>
                          <td className="py-3 px-4">{w.sessions_count} marta</td>
                          <td className="py-3 px-4 font-semibold text-blue-600 dark:text-blue-400">
                            {formatDuration(w.total_duration_sec)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>

              {/* Daily Report Table */}
              <div className="rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs overflow-hidden">
                <div className="p-4 sm:p-5 border-b border-gray-200 dark:border-[#3c4043] flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h3 className="text-base font-bold text-gray-900 dark:text-white">
                      Kunlik Batafsil Hisobot (Oxirgi {days} kun)
                    </h3>
                    <p className="text-xs text-gray-500 dark:text-gray-400">
                      Toshkent vaqti (UTC+5) bo'yicha har kunlik kirishlar va foydalanish davomiyligi
                    </p>
                  </div>
                </div>
                <div className="overflow-x-auto">
                  <table className="w-full text-left border-collapse text-xs sm:text-sm">
                    <thead>
                      <tr className="bg-gray-50 dark:bg-[#28292c] text-gray-500 dark:text-gray-400 text-xs uppercase">
                        <th className="py-3 px-4 font-semibold">Sana</th>
                        <th className="py-3 px-4 font-semibold">Jami Qurilma</th>
                        <th className="py-3 px-4 font-semibold">Accountli</th>
                        <th className="py-3 px-4 font-semibold">Anonim</th>
                        <th className="py-3 px-4 font-semibold">Yangi Qurilma</th>
                        <th className="py-3 px-4 font-semibold">Yangi Account</th>
                        <th className="py-3 px-4 font-semibold">Sessiyalar</th>
                        <th className="py-3 px-4 font-semibold">Foydalanish Vaqti</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100 dark:divide-[#303134]">
                      {[...dailySeries].reverse().map((d, idx) => (
                        <tr
                          key={d.date}
                          className="hover:bg-gray-50/80 dark:hover:bg-white/5 transition-colors"
                        >
                          <td className="py-3 px-4 font-medium text-gray-900 dark:text-white">
                            {d.date}
                            {idx === 0 && (
                              <span className="ml-2 px-2 py-0.5 text-[10px] rounded-full bg-blue-100 dark:bg-blue-950 text-blue-700 dark:text-blue-300 font-semibold">
                                Bugun
                              </span>
                            )}
                          </td>
                          <td className="py-3 px-4 font-bold">{d.active_devices} ta</td>
                          <td className="py-3 px-4 text-emerald-700 dark:text-emerald-400 font-medium">
                            {d.authenticated_devices} ta
                          </td>
                          <td className="py-3 px-4 text-amber-600 dark:text-amber-400 font-medium">
                            {d.anonymous_devices} ta
                          </td>
                          <td className="py-3 px-4">
                            {d.new_devices > 0 ? (
                              <span className="text-emerald-600 font-semibold">+{d.new_devices}</span>
                            ) : (
                              '0'
                            )}
                          </td>
                          <td className="py-3 px-4">
                            {d.new_users > 0 ? (
                              <span className="text-teal-600 font-semibold">+{d.new_users}</span>
                            ) : (
                              '0'
                            )}
                          </td>
                          <td className="py-3 px-4">{d.sessions_count} marta</td>
                          <td className="py-3 px-4 font-semibold text-blue-600 dark:text-blue-400">
                            {formatDuration(d.total_duration_sec)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          )}

          {/* ================================================================ */}
          {/* TAB 3: REGISTERED ACCOUNTS (USERS)                               */}
          {/* ================================================================ */}
          {activeTab === 'users' && (
            <div className="space-y-4">
              {/* Global Voice AI Settings Card */}
              <div className="rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs p-4 sm:p-5">
                <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
                  <div className="flex items-center gap-2">
                    <div className="w-8 h-8 rounded-xl bg-emerald-100 dark:bg-emerald-950/70 text-emerald-700 dark:text-emerald-300 flex items-center justify-center">
                      <Mic className="w-4 h-4" />
                    </div>
                    <div>
                      <h3 className="text-sm font-bold text-gray-900 dark:text-white">
                        AI Yozish (VoiceLab STT) va Token Limiti Sozlamalari
                      </h3>
                      <p className="text-[11px] text-gray-500 dark:text-gray-400">
                        1 soniya ovoz = 10 token (600 token = 1 daqiqa). Limit faqat Google bilan kirganlarga beriladi.
                      </p>
                    </div>
                  </div>
                  {voiceToast && (
                    <span className="px-2.5 py-1 rounded-lg text-xs font-medium bg-emerald-50 dark:bg-emerald-950 text-emerald-700 dark:text-emerald-300">
                      {voiceToast}
                    </span>
                  )}
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-4 gap-3 items-end">
                  <div>
                    <label className="block text-[11px] font-semibold text-gray-500 dark:text-gray-400 mb-1">
                      Standart Google Limiti (token)
                    </label>
                    <input
                      type="number"
                      min={-1}
                      value={defaultVoiceTokens}
                      onChange={(e) => setDefaultVoiceTokens(e.target.value)}
                      className="w-full px-3 py-2 text-xs rounded-xl bg-gray-100 dark:bg-[#303134] border border-transparent focus:border-[#2D6A4F] focus:outline-none text-gray-900 dark:text-white"
                      placeholder="3000 (-1 = cheksiz)"
                    />
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-gray-500 dark:text-gray-400 mb-1">
                      Yangilanish davri
                    </label>
                    <select
                      value={defaultResetPeriod}
                      onChange={(e) => setDefaultResetPeriod(e.target.value as any)}
                      className="w-full px-3 py-2 text-xs rounded-xl bg-gray-100 dark:bg-[#303134] border border-transparent focus:border-[#2D6A4F] focus:outline-none text-gray-900 dark:text-white"
                    >
                      <option value="monthly">Oylik (Monthly)</option>
                      <option value="daily">Kunlik (Daily)</option>
                      <option value="lifetime">Bir martalik (Lifetime)</option>
                    </select>
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-gray-500 dark:text-gray-400 mb-1">
                      Faol STT Dvijogi
                    </label>
                    <select
                      value={sttProvider}
                      onChange={(e) => setSttProvider(e.target.value as any)}
                      className="w-full px-3 py-2 text-xs rounded-xl bg-gray-100 dark:bg-[#303134] border border-transparent focus:border-[#2D6A4F] focus:outline-none text-gray-900 dark:text-white"
                    >
                      <option value="voicelab_with_fallback">VoiceLab + Bepul AI Fallback</option>
                      <option value="voicelab">Faqat VoiceLab API</option>
                      <option value="free_ai">Faqat Bepul AI (Whisper/Gemini)</option>
                    </select>
                  </div>
                  <button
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
                    className="px-4 py-2 rounded-xl text-xs font-semibold bg-[#1B4332] hover:bg-[#2D6A4F] text-white cursor-pointer disabled:opacity-50 transition-colors"
                  >
                    {savingGlobalVoice ? 'Saqlanmoqda...' : 'Sozlamani saqlash'}
                  </button>
                </div>
              </div>

              <div className="rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs overflow-hidden">
                <div className="p-4 sm:p-5 border-b border-gray-200 dark:border-[#3c4043] flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h3 className="text-base font-bold text-gray-900 dark:text-white">
                      Ro'yxatdan O'tgan Foydalanuvchilar ({filteredUsers.length})
                    </h3>
                    <p className="text-xs text-gray-500 dark:text-gray-400">
                      Qaysi account qachon kirgan, qaysi qurilmadan va AI token limiti boshqaruvi (shaxsiy qaydlar ko'rsatilmaydi)
                    </p>
                  </div>

                  <div className="relative w-full sm:w-72">
                    <Search className="w-4 h-4 text-gray-400 absolute left-3 top-1/2 -translate-y-1/2" />
                    <input
                      type="text"
                      value={userSearch}
                      onChange={(e) => setUserSearch(e.target.value)}
                      placeholder="Email yoki qurilma bo'yicha qidirish..."
                      className="w-full pl-9 pr-3 py-2 text-xs rounded-xl bg-gray-100 dark:bg-[#303134] border border-transparent focus:border-[#2D6A4F] focus:outline-none"
                    />
                  </div>
                </div>

                <div className="overflow-x-auto">
                  <table className="w-full text-left border-collapse text-xs sm:text-sm">
                    <thead>
                      <tr className="bg-gray-50 dark:bg-[#28292c] text-gray-500 dark:text-gray-400 text-xs uppercase">
                        <th className="py-3 px-4 font-semibold">Account (Email)</th>
                        <th className="py-3 px-4 font-semibold">Qurilmalari</th>
                        <th className="py-3 px-4 font-semibold">Oxirgi Faollik</th>
                        <th className="py-3 px-4 font-semibold">Jami Ishlagan Vaqti</th>
                        <th className="py-3 px-4 font-semibold">AI Token Limiti</th>
                        <th className="py-3 px-4 font-semibold">Qaydlar & Joy</th>
                        <th className="py-3 px-4 font-semibold">Ro'yxatdan O'tgan</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100 dark:divide-[#303134]">
                      {filteredUsers.length === 0 ? (
                        <tr>
                          <td colSpan={7} className="py-10 text-center text-gray-400">
                            Foydalanuvchilar topilmadi
                          </td>
                        </tr>
                      ) : (
                        filteredUsers.map((u: any) => (
                          <tr
                            key={u.id}
                            className="hover:bg-gray-50/80 dark:hover:bg-white/5 transition-colors"
                          >
                            <td className="py-3.5 px-4">
                              <div className="flex items-center gap-2.5">
                                <div className="relative">
                                  <div className="w-8 h-8 rounded-full bg-[#1B4332] text-white font-bold text-xs flex items-center justify-center">
                                    {u.email.charAt(0).toUpperCase()}
                                  </div>
                                  {u.is_online && (
                                    <span
                                      className="w-2.5 h-2.5 rounded-full bg-emerald-500 ring-2 ring-white dark:ring-[#202124] absolute -bottom-0.5 -right-0.5"
                                      title="Hozir onlayn"
                                    />
                                  )}
                                </div>
                                <div>
                                  <div className="font-semibold text-gray-900 dark:text-white flex items-center gap-1.5">
                                    <span>{u.email}</span>
                                    {u.is_google_user && (
                                      <span className="px-1.5 py-0.5 rounded text-[10px] font-semibold bg-blue-50 dark:bg-blue-950/60 text-blue-600 dark:text-blue-300">
                                        Google
                                      </span>
                                    )}
                                  </div>
                                  <div className="text-[11px] text-gray-400">ID: #{u.id} · {u.total_sessions} kirish</div>
                                </div>
                              </div>
                            </td>

                            <td className="py-3.5 px-4">
                              {(u.devices || []).length === 0 ? (
                                <span className="text-xs text-gray-400">Telemetriya kutilmoqda</span>
                              ) : (
                                <div className="flex flex-wrap gap-1.5 max-w-xs">
                                  {u.devices.map((d: any) => (
                                    <span
                                      key={d.install_id}
                                      className="inline-flex items-center gap-1 px-2 py-0.5 rounded-lg text-[11px] font-medium bg-gray-100 dark:bg-[#303134] text-gray-800 dark:text-gray-200"
                                      title={`${d.os_version} · Ilova: v${d.app_version} · Vaqt: ${formatDuration(d.total_duration_sec)}`}
                                    >
                                      {d.platform === 'android' ? (
                                        <Smartphone className="w-3 h-3 text-emerald-600" />
                                      ) : (
                                        <Globe className="w-3 h-3 text-blue-500" />
                                      )}
                                      <span>{d.device_model}</span>
                                    </span>
                                  ))}
                                </div>
                              )}
                            </td>

                            <td className="py-3.5 px-4">
                              <div className="font-medium text-gray-900 dark:text-white">
                                {formatRelativeTime(u.last_seen_at)}
                              </div>
                              <div className="text-[11px] text-gray-400">
                                {formatDateTime(u.last_seen_at)}
                              </div>
                            </td>

                            <td className="py-3.5 px-4 font-bold text-blue-600 dark:text-blue-400">
                              {formatDuration(u.total_duration_sec)}
                            </td>

                            <td className="py-3.5 px-4">
                              {u.is_google_user ? (
                                <div className="flex items-center gap-2">
                                  <div>
                                    <div className="text-xs font-semibold text-gray-900 dark:text-white flex items-center gap-1">
                                      <Sparkles className="w-3 h-3 text-amber-500" />
                                      <span>
                                        {u.voice_tokens_used ?? 0} /{' '}
                                        {u.voice_token_limit === -1 ? 'Cheksiz' : u.voice_token_limit ?? 3000}
                                      </span>
                                    </div>
                                    <div className="text-[10px] text-gray-400">
                                      {u.voice_reset_period || 'monthly'}
                                    </div>
                                  </div>
                                  <button
                                    onClick={() => {
                                      setEditingVoiceUser(u);
                                      setUserLimitInput(String(u.voice_token_limit ?? 3000));
                                      setUserPeriodInput((u.voice_reset_period as any) || 'monthly');
                                      setUserResetUsed(false);
                                    }}
                                    className="px-2 py-1 rounded-lg text-[11px] font-medium bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300 hover:bg-emerald-100 cursor-pointer"
                                  >
                                    Limit
                                  </button>
                                </div>
                              ) : (
                                <span className="text-[11px] text-gray-400">Faqat Google uchun</span>
                              )}
                            </td>

                            <td className="py-3.5 px-4">
                              <div className="text-xs font-medium text-gray-900 dark:text-white">
                                {u.notes_count} ta qayd
                              </div>
                              <div className="text-[11px] text-gray-400">
                                {u.images_count} rasm ({formatBytes(u.storage_bytes)})
                              </div>
                            </td>

                            <td className="py-3.5 px-4 text-xs text-gray-500">
                              {formatDateTime(u.created_at)}
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          )}

          {/* ================================================================ */}
          {/* TAB 4: ALL DEVICES (AUTHENTICATED + ANONYMOUS)                   */}
          {/* ================================================================ */}
          {activeTab === 'devices' && (
            <div className="rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs overflow-hidden">
              <div className="p-4 sm:p-5 border-b border-gray-200 dark:border-[#3c4043] flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h3 className="text-base font-bold text-gray-900 dark:text-white">
                    Barcha Qurilmalar ({filteredDevices.length})
                  </h3>
                  <p className="text-xs text-gray-500 dark:text-gray-400">
                    Accountga kirgan va login qilmasdan (anonim) foydalanayotgan barcha qurilmalar ro'yxati
                  </p>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  {/* Auth filter */}
                  <div className="flex items-center bg-gray-100 dark:bg-[#303134] p-0.5 rounded-xl text-xs">
                    {[
                      { id: 'all', label: `Barchasi (${summary.total_devices})` },
                      { id: 'registered', label: `Accountli (${summary.registered_devices})` },
                      { id: 'anonymous', label: `Anonim (${summary.anonymous_devices})` },
                    ].map((f) => (
                      <button
                        key={f.id}
                        onClick={() => setDeviceAuthFilter(f.id as any)}
                        className={`px-2.5 py-1 rounded-lg font-medium cursor-pointer transition-all ${
                          deviceAuthFilter === f.id
                            ? 'bg-white dark:bg-[#1B4332] text-[#1B4332] dark:text-white shadow-xs'
                            : 'text-gray-600 dark:text-gray-300'
                        }`}
                      >
                        {f.label}
                      </button>
                    ))}
                  </div>

                  {/* Platform filter */}
                  <div className="flex items-center bg-gray-100 dark:bg-[#303134] p-0.5 rounded-xl text-xs">
                    {[
                      { id: 'all', label: 'Barcha platforma' },
                      { id: 'android', label: 'Android' },
                      { id: 'web', label: 'Web' },
                    ].map((f) => (
                      <button
                        key={f.id}
                        onClick={() => setDevicePlatformFilter(f.id as any)}
                        className={`px-2.5 py-1 rounded-lg font-medium cursor-pointer transition-all ${
                          devicePlatformFilter === f.id
                            ? 'bg-white dark:bg-[#1B4332] text-[#1B4332] dark:text-white shadow-xs'
                            : 'text-gray-600 dark:text-gray-300'
                        }`}
                      >
                        {f.label}
                      </button>
                    ))}
                  </div>

                  {/* Search */}
                  <div className="relative w-full sm:w-60">
                    <Search className="w-4 h-4 text-gray-400 absolute left-3 top-1/2 -translate-y-1/2" />
                    <input
                      type="text"
                      value={deviceSearch}
                      onChange={(e) => setDeviceSearch(e.target.value)}
                      placeholder="Model, OS yoki email..."
                      className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl bg-gray-100 dark:bg-[#303134] focus:outline-none"
                    />
                  </div>
                </div>
              </div>

              <div className="overflow-x-auto">
                <table className="w-full text-left border-collapse text-xs sm:text-sm">
                  <thead>
                    <tr className="bg-gray-50 dark:bg-[#28292c] text-gray-500 dark:text-gray-400 text-xs uppercase">
                      <th className="py-3 px-4 font-semibold">Qurilma Modeli & Platforma</th>
                      <th className="py-3 px-4 font-semibold">Holati / Account</th>
                      <th className="py-3 px-4 font-semibold">OS & Ilova Versiyasi</th>
                      <th className="py-3 px-4 font-semibold">Oxirgi Kirish</th>
                      <th className="py-3 px-4 font-semibold">Jami Foydalanish Vaqti</th>
                      <th className="py-3 px-4 font-semibold">Sessiyalar</th>
                      <th className="py-3 px-4 font-semibold">Birinchi Kirish</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-100 dark:divide-[#303134]">
                    {filteredDevices.length === 0 ? (
                      <tr>
                        <td colSpan={7} className="py-10 text-center text-gray-400">
                          Mos qurilmalar topilmadi
                        </td>
                      </tr>
                    ) : (
                      filteredDevices.map((d: any) => (
                        <tr
                          key={d.install_id}
                          className="hover:bg-gray-50/80 dark:hover:bg-white/5 transition-colors"
                        >
                          <td className="py-3.5 px-4">
                            <div className="flex items-center gap-2.5">
                              <div className="w-8 h-8 rounded-xl bg-gray-100 dark:bg-[#303134] flex items-center justify-center shrink-0">
                                {d.platform === 'android' ? (
                                  <Smartphone className="w-4 h-4 text-emerald-600" />
                                ) : (
                                  <Globe className="w-4 h-4 text-blue-500" />
                                )}
                              </div>
                              <div>
                                <div className="font-semibold text-gray-900 dark:text-white flex items-center gap-1.5">
                                  <span>{d.device_model}</span>
                                  {d.is_online && (
                                    <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-emerald-100 dark:bg-emerald-950 text-emerald-700 dark:text-emerald-300 font-semibold">
                                      Onlayn
                                    </span>
                                  )}
                                </div>
                                <div className="text-[11px] text-gray-400 font-mono">
                                  ID: {d.install_id.slice(0, 12)}...
                                </div>
                              </div>
                            </div>
                          </td>

                          <td className="py-3.5 px-4">
                            {d.is_anonymous ? (
                              <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-medium bg-amber-50 dark:bg-amber-950/50 text-amber-700 dark:text-amber-300 border border-amber-200 dark:border-amber-800/60">
                                <UserX className="w-3 h-3" />
                                Anonim qurilma
                              </span>
                            ) : (
                              <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-medium bg-emerald-50 dark:bg-emerald-950/50 text-emerald-700 dark:text-emerald-300 border border-emerald-200 dark:border-emerald-800/60">
                                <UserCheck className="w-3 h-3" />
                                {d.user_email}
                              </span>
                            )}
                          </td>

                          <td className="py-3.5 px-4">
                            <div className="text-xs font-medium text-gray-800 dark:text-gray-200">
                              {d.os_version || '—'}
                            </div>
                            <div className="text-[11px] text-gray-400">
                              v{d.app_version || '5.3'} {d.locale ? `· ${d.locale}` : ''}
                            </div>
                          </td>

                          <td className="py-3.5 px-4">
                            <div className="font-medium text-gray-900 dark:text-white">
                              {formatRelativeTime(d.last_seen_at)}
                            </div>
                            <div className="text-[11px] text-gray-400">
                              {formatDateTime(d.last_seen_at)}
                            </div>
                          </td>

                          <td className="py-3.5 px-4 font-bold text-blue-600 dark:text-blue-400">
                            {formatDuration(d.total_duration_sec)}
                          </td>

                          <td className="py-3.5 px-4 font-medium">{d.total_sessions} marta</td>

                          <td className="py-3.5 px-4 text-xs text-gray-500">
                            {formatDateTime(d.first_seen_at)}
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* ================================================================ */}
          {/* TAB 5: RECENT SESSIONS LOG                                       */}
          {/* ================================================================ */}
          {activeTab === 'sessions' && (
            <div className="rounded-2xl bg-white dark:bg-[#202124] border border-gray-200/80 dark:border-[#3c4043] shadow-xs overflow-hidden">
              <div className="p-4 sm:p-5 border-b border-gray-200 dark:border-[#3c4043]">
                <h3 className="text-base font-bold text-gray-900 dark:text-white">
                  Oxirgi Kirishlar Tarixi (Jonli Sessiyalar Logi)
                </h3>
                <p className="text-xs text-gray-500 dark:text-gray-400">
                  Oxirgi 60 ta sessiya: kim, qaysi qurilmadan, qachon kirdi va necha daqiqa/soniya foydalandi
                </p>
              </div>

              <div className="overflow-x-auto">
                <table className="w-full text-left border-collapse text-xs sm:text-sm">
                  <thead>
                    <tr className="bg-gray-50 dark:bg-[#28292c] text-gray-500 dark:text-gray-400 text-xs uppercase">
                      <th className="py-3 px-4 font-semibold">Kirgan Vaqti</th>
                      <th className="py-3 px-4 font-semibold">Account / Anonim</th>
                      <th className="py-3 px-4 font-semibold">Qurilma Modeli</th>
                      <th className="py-3 px-4 font-semibold">OS & Versiya</th>
                      <th className="py-3 px-4 font-semibold">Ishlagan Vaqti</th>
                      <th className="py-3 px-4 font-semibold">Oxirgi Faol Nuqtasi</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-100 dark:divide-[#303134]">
                    {(data.recent_sessions || []).length === 0 ? (
                      <tr>
                        <td colSpan={6} className="py-10 text-center text-gray-400">
                          Hali sessiyalar qayd etilmagan
                        </td>
                      </tr>
                    ) : (
                      (data.recent_sessions || []).map((s: any) => (
                        <tr
                          key={s.session_id}
                          className="hover:bg-gray-50/80 dark:hover:bg-white/5 transition-colors"
                        >
                          <td className="py-3 px-4 font-medium text-gray-900 dark:text-white">
                            {formatDateTime(s.started_at)}
                          </td>
                          <td className="py-3 px-4">
                            {s.user_email ? (
                              <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs font-medium bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300">
                                <CheckCircle2 className="w-3 h-3" />
                                {s.user_email}
                              </span>
                            ) : (
                              <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs font-medium bg-amber-50 dark:bg-amber-950/60 text-amber-700 dark:text-amber-300">
                                <AlertCircle className="w-3 h-3" />
                                Anonim ({s.install_id?.slice(0, 8)})
                              </span>
                            )}
                          </td>
                          <td className="py-3 px-4">
                            <div className="flex items-center gap-1.5 font-medium">
                              {s.platform === 'android' ? (
                                <Smartphone className="w-3.5 h-3.5 text-emerald-600" />
                              ) : (
                                <Globe className="w-3.5 h-3.5 text-blue-500" />
                              )}
                              <span>{s.device_model}</span>
                            </div>
                          </td>
                          <td className="py-3 px-4 text-xs text-gray-500">
                            {s.os_version} · v{s.app_version || '5.3'}
                          </td>
                          <td className="py-3 px-4 font-bold text-blue-600 dark:text-blue-400">
                            {formatDuration(s.duration_sec)}
                          </td>
                          <td className="py-3 px-4 text-xs text-gray-500">
                            {formatRelativeTime(s.ended_at)}
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* Google Play Data Safety & Legal Compliance Footer Banner */}
          <div className="p-4 rounded-2xl bg-emerald-50/70 dark:bg-emerald-950/20 border border-emerald-200/80 dark:border-emerald-900/50 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 text-xs text-emerald-900 dark:text-emerald-200">
            <div className="flex items-start sm:items-center gap-3">
              <ShieldCheck className="w-5 h-5 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5 sm:mt-0" />
              <div>
                <span className="font-bold">Google Play Market va Qonunchilikka Moslik Kafolati:</span>{' '}
                IMEI, MAC-manzil yoki apparat seriya raqamlari yig'ilmaydi (faqat ilovaga xos tasodifiy{' '}
                <code className="px-1 py-0.5 rounded bg-emerald-100 dark:bg-emerald-900/60">install_id</code> UUID ishlatiladi).
                Foydalanuvchilarning shaxsiy qaydlari (note matnlari va rasmlari) Admin Panelda o'qilmaydi.
                Xom sessiya loglari 90 kunda avtomatik tozalanadi.
              </div>
            </div>
            <span className="text-[11px] text-emerald-700 dark:text-emerald-400 shrink-0 font-medium">
              Admin: {data.admin_email}
            </span>
          </div>
        </main>
      )}

      {/* Voice Token Limit Edit Modal */}
      {editingVoiceUser && (
        <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="w-full max-w-md rounded-2xl bg-white dark:bg-[#202124] border border-gray-200 dark:border-[#3c4043] shadow-xl p-5 space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h4 className="text-sm font-bold text-gray-900 dark:text-white">
                  AI Token Limitini Tahrirlash
                </h4>
                <p className="text-xs text-gray-500 dark:text-gray-400">
                  {editingVoiceUser.email} (sarflangan: {editingVoiceUser.voice_tokens_used ?? 0} token)
                </p>
              </div>
              <button
                onClick={() => setEditingVoiceUser(null)}
                className="p-1.5 rounded-lg hover:bg-gray-100 dark:hover:bg-[#303134] cursor-pointer"
              >
                <X className="w-4 h-4 text-gray-500" />
              </button>
            </div>

            <div className="flex flex-wrap gap-1.5">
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
                  onClick={() => setUserLimitInput(preset.val)}
                  className={`px-2.5 py-1 rounded-lg text-[11px] font-medium cursor-pointer border ${
                    userLimitInput === preset.val
                      ? 'bg-[#1B4332] text-white border-[#1B4332]'
                      : 'bg-gray-50 dark:bg-[#303134] text-gray-700 dark:text-gray-200 border-gray-200 dark:border-[#3c4043]'
                  }`}
                >
                  {preset.label}
                </button>
              ))}
            </div>

            <div className="space-y-3">
              <div>
                <label className="block text-[11px] font-semibold text-gray-500 dark:text-gray-400 mb-1">
                  Token limiti (-1 = cheksiz)
                </label>
                <input
                  type="number"
                  min={-1}
                  value={userLimitInput}
                  onChange={(e) => setUserLimitInput(e.target.value)}
                  className="w-full px-3 py-2 text-xs rounded-xl bg-gray-100 dark:bg-[#303134] focus:outline-none text-gray-900 dark:text-white"
                />
              </div>

              <div>
                <label className="block text-[11px] font-semibold text-gray-500 dark:text-gray-400 mb-1">
                  Yangilanish davri
                </label>
                <select
                  value={userPeriodInput}
                  onChange={(e) => setUserPeriodInput(e.target.value as any)}
                  className="w-full px-3 py-2 text-xs rounded-xl bg-gray-100 dark:bg-[#303134] focus:outline-none text-gray-900 dark:text-white"
                >
                  <option value="monthly">Oylik (Monthly)</option>
                  <option value="daily">Kunlik (Daily)</option>
                  <option value="lifetime">Bir martalik (Lifetime)</option>
                </select>
              </div>

              <label className="flex items-center gap-2 text-xs text-gray-700 dark:text-gray-300 cursor-pointer">
                <input
                  type="checkbox"
                  checked={userResetUsed}
                  onChange={(e) => setUserResetUsed(e.target.checked)}
                  className="rounded"
                />
                <span>Sarflangan tokenni 0 ga tushirish</span>
              </label>
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <button
                onClick={() => setEditingVoiceUser(null)}
                className="px-3.5 py-2 rounded-xl text-xs font-medium bg-gray-100 dark:bg-[#303134] text-gray-700 dark:text-gray-300 cursor-pointer"
              >
                Bekor qilish
              </button>
              <button
                disabled={savingUserLimit}
                onClick={async () => {
                  setSavingUserLimit(true);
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
                    alert(err.message || 'Xatolik');
                  } finally {
                    setSavingUserLimit(false);
                  }
                }}
                className="px-4 py-2 rounded-xl text-xs font-semibold bg-[#1B4332] hover:bg-[#2D6A4F] text-white cursor-pointer disabled:opacity-50"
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
