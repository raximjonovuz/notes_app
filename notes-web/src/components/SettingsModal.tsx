import React, { useState, useEffect } from 'react';
import { X, Sun, Moon, Monitor, Shield, Globe } from 'lucide-react';
import { useTheme } from '../context/ThemeContext';
import type { ThemeMode } from '../context/ThemeContext';
import { useAuth } from '../context/AuthContext';
import { useLanguage, LANGUAGE_OPTIONS } from '../context/LanguageContext';
import type { WebLanguage } from '../context/LanguageContext';

interface SettingsModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export const SettingsModal: React.FC<SettingsModalProps> = ({ isOpen, onClose }) => {
  const { theme, setTheme } = useTheme();
  const { user, isAuthenticated, deleteAccount } = useAuth();
  const [isDeleting, setIsDeleting] = useState(false);
  const { language, setLanguage, t } = useLanguage();

  const [selectedTheme, setSelectedTheme] = useState<ThemeMode>(theme);
  const [selectedLang, setSelectedLang] = useState<WebLanguage>(language);
  const [moveCheckedToBottom, setMoveCheckedToBottom] = useState<boolean>(() => {
    return localStorage.getItem('notes_setting_move_checked') !== 'false';
  });

  useEffect(() => {
    if (isOpen) {
      setSelectedTheme(theme);
      setSelectedLang(language);
    }
  }, [isOpen, theme, language]);

  if (!isOpen) return null;

  const handleLanguagePick = (lang: WebLanguage) => {
    setSelectedLang(lang);
    setLanguage(lang);
  };

  const handleSave = () => {
    setTheme(selectedTheme);
    setLanguage(selectedLang);
    localStorage.setItem('notes_setting_move_checked', String(moveCheckedToBottom));
    onClose();
  };

  const handleDeleteAccount = async () => {
    if (!user || !window.confirm(t.deleteAccountConfirm(user.email))) return;
    setIsDeleting(true);
    try {
      await deleteAccount();
      onClose();
    } catch {
      window.alert(t.deleteAccountFailed);
    } finally {
      setIsDeleting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs select-none animate-in fade-in duration-150">
      <div className="fixed inset-0" onClick={onClose} />

      <div className="relative w-full max-w-md bg-white dark:bg-[#202124] rounded-2xl shadow-2xl border border-gray-200 dark:border-[#5f6368] overflow-hidden z-10 animate-in zoom-in-95 duration-150">
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-gray-100 dark:border-[#3c4043]">
          <h3 className="text-lg font-medium text-[#202124] dark:text-[#e8eaed]">
            {t.settingsTitle}
          </h3>
          <button
            onClick={onClose}
            className="p-1.5 rounded-full hover:bg-gray-100 dark:hover:bg-[#303134] text-gray-500 dark:text-gray-400 cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        <div className="p-6 space-y-6">
          {/* Language Option */}
          <div>
            <label className="flex items-center gap-2 text-sm font-medium text-[#202124] dark:text-[#e8eaed] mb-3">
              <Globe className="w-4 h-4 text-[#2D6A4F] dark:text-[#74C69D]" />
              <span>{t.languageLabel}</span>
            </label>
            <div className="grid grid-cols-3 gap-2">
              {LANGUAGE_OPTIONS.map((opt) => (
                <button
                  key={opt.code}
                  type="button"
                  onClick={() => handleLanguagePick(opt.code)}
                  className={`flex flex-col items-center justify-center gap-1 p-2.5 rounded-xl border text-xs font-medium cursor-pointer transition-all ${
                    selectedLang === opt.code
                      ? 'border-[#2D6A4F] bg-[#D8F3DC]/30 text-[#081C15] dark:text-white'
                      : 'border-gray-200 dark:border-[#3c4043] text-gray-700 dark:text-gray-300 hover:bg-gray-50 dark:hover:bg-[#303134]'
                  }`}
                >
                  <span className="text-[11px] font-bold text-[#2D6A4F] dark:text-[#74C69D]">
                    {opt.shortLabel}
                  </span>
                  <span>{opt.nativeName}</span>
                </button>
              ))}
            </div>
          </div>

          {/* Theme Option */}
          <div className="pt-4 border-t border-gray-100 dark:border-[#3c4043]">
            <label className="block text-sm font-medium text-[#202124] dark:text-[#e8eaed] mb-3">
              {t.themeLabel}
            </label>
            <div className="grid grid-cols-3 gap-2">
              <button
                type="button"
                onClick={() => setSelectedTheme('light')}
                className={`flex flex-col items-center justify-center gap-2 p-3 rounded-xl border text-xs font-medium cursor-pointer transition-all ${
                  selectedTheme === 'light'
                    ? 'border-[#2D6A4F] bg-[#D8F3DC]/30 text-[#081C15] dark:text-white'
                    : 'border-gray-200 dark:border-[#3c4043] text-gray-700 dark:text-gray-300 hover:bg-gray-50 dark:hover:bg-[#303134]'
                }`}
              >
                <Sun className="w-5 h-5 text-amber-500" />
                <span>{t.themeLight}</span>
              </button>

              <button
                type="button"
                onClick={() => setSelectedTheme('dark')}
                className={`flex flex-col items-center justify-center gap-2 p-3 rounded-xl border text-xs font-medium cursor-pointer transition-all ${
                  selectedTheme === 'dark'
                    ? 'border-[#2D6A4F] bg-[#D8F3DC]/30 text-[#081C15] dark:text-white'
                    : 'border-gray-200 dark:border-[#3c4043] text-gray-700 dark:text-gray-300 hover:bg-gray-50 dark:hover:bg-[#303134]'
                }`}
              >
                <Moon className="w-5 h-5 text-[#74C69D]" />
                <span>{t.themeDark}</span>
              </button>

              <button
                type="button"
                onClick={() => setSelectedTheme('system')}
                className={`flex flex-col items-center justify-center gap-2 p-3 rounded-xl border text-xs font-medium cursor-pointer transition-all ${
                  selectedTheme === 'system'
                    ? 'border-[#2D6A4F] bg-[#D8F3DC]/30 text-[#081C15] dark:text-white'
                    : 'border-gray-200 dark:border-[#3c4043] text-gray-700 dark:text-gray-300 hover:bg-gray-50 dark:hover:bg-[#303134]'
                }`}
              >
                <Monitor className="w-5 h-5 text-gray-500" />
                <span>{t.themeSystem}</span>
              </button>
            </div>
          </div>

          {/* Checklist Behavior */}
          <div className="pt-2 border-t border-gray-100 dark:border-[#3c4043]">
            <label className="flex items-center justify-between cursor-pointer gap-3">
              <span className="text-sm text-[#202124] dark:text-[#e8eaed]">
                {t.moveCheckedToBottomLabel}
              </span>
              <input
                type="checkbox"
                checked={moveCheckedToBottom}
                onChange={(e) => setMoveCheckedToBottom(e.target.checked)}
                className="w-4 h-4 text-[#2D6A4F] accent-[#2D6A4F] rounded cursor-pointer shrink-0"
              />
            </label>
          </div>

          {/* Session & Account Info */}
          <div className="pt-2 border-t border-gray-100 dark:border-[#3c4043]">
            <div className="flex items-start gap-3 p-3 bg-gray-50 dark:bg-[#303134] rounded-xl text-xs text-gray-600 dark:text-gray-300">
              <Shield className="w-4 h-4 text-[#2D6A4F] shrink-0 mt-0.5" />
              <div>
                <p className="font-semibold text-gray-800 dark:text-gray-100 mb-0.5">
                  {t.secureCacheTitle}
                </p>
                <p>
                  {isAuthenticated && user
                    ? t.activeAccountSessionInfo(user.email)
                    : t.encryptedStorageNotice}
                </p>
              </div>
            </div>
            {isAuthenticated && user && (
              <button
                type="button"
                onClick={handleDeleteAccount}
                disabled={isDeleting}
                className="mt-3 px-3 py-2 text-sm font-medium text-red-700 dark:text-red-400 hover:bg-red-50 dark:hover:bg-red-950/40 rounded-lg disabled:opacity-50 cursor-pointer"
              >
                {t.deleteAccountButton}
              </button>
            )}
          </div>
        </div>

        {/* Footer */}
        <div className="flex items-center justify-between px-6 py-4 bg-gray-50 dark:bg-[#303134]/50 border-t border-gray-100 dark:border-[#3c4043]">
          <a
            href="https://raximjonov.uz"
            target="_blank"
            rel="noopener noreferrer"
            className="text-[11px] text-[#80868b] dark:text-[#9aa0a6] hover:text-[#2D6A4F] dark:hover:text-[#74C69D] hover:underline transition-colors tracking-wide"
          >
            raximjonov.uz
          </a>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 text-sm font-medium text-gray-700 dark:text-gray-300 hover:bg-gray-200/60 dark:hover:bg-white/10 rounded-lg transition-colors cursor-pointer"
            >
              {t.cancelButton}
            </button>
            <button
              type="button"
              onClick={handleSave}
              className="px-5 py-2 text-sm font-medium text-white bg-[#2D6A4F] hover:bg-[#1B4332] active:scale-95 rounded-lg shadow-xs transition-all cursor-pointer"
            >
              {t.saveButton}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
