import { useState, useRef, useEffect } from 'react';
import { AuthProvider, useAuth } from './context/AuthContext';
import { NotesProvider, useNotes } from './context/NotesContext';
import { ThemeProvider } from './context/ThemeContext';
import { LanguageProvider, useLanguage } from './context/LanguageContext';
import { Header } from './components/Header';
import { Sidebar } from './components/Sidebar';
import { CreateNoteBar } from './components/CreateNoteBar';
import { NoteCard } from './components/NoteCard';
import { NoteEditModal } from './components/NoteEditModal';
import { SettingsModal } from './components/SettingsModal';
import { AuthEntryScreen } from './components/AuthEntryScreen';
import { AdminDashboard } from './components/AdminDashboard';
import { LoginModal } from './components/LoginModal';
import { api } from './services/api';
import { webSessionTracker } from './services/telemetry';
import type { Note } from './types/note';
import { StickyNote, Star, Trash2 } from 'lucide-react';

function NotesDashboard({ onOpenAdmin }: { onOpenAdmin: () => void }) {
  const { openLoginModal } = useAuth();
  const { filteredNotes, pinnedNotes, otherNotes, activeFilter, viewMode, syncError } = useNotes();
  const { t } = useLanguage();

  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [editingNote, setEditingNote] = useState<Note | null>(null);
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const [showExitToast, setShowExitToast] = useState(false);

  const sidebarOpenRef = useRef(sidebarOpen);
  sidebarOpenRef.current = sidebarOpen;
  const editingNoteRef = useRef(editingNote);
  editingNoteRef.current = editingNote;
  const isSettingsOpenRef = useRef(isSettingsOpen);
  isSettingsOpenRef.current = isSettingsOpen;
  const lastBackPressRef = useRef<number>(0);

  // Double-tap back button to exit web app (Android / PWA behavior)
  useEffect(() => {
    window.history.pushState({ app: 'notes' }, '');

    const handlePopState = () => {
      // 1. If note modal is open, close it first
      if (editingNoteRef.current) {
        setEditingNote(null);
        window.history.pushState({ app: 'notes' }, '');
        return;
      }
      // 2. If settings modal is open, close it
      if (isSettingsOpenRef.current) {
        setIsSettingsOpen(false);
        window.history.pushState({ app: 'notes' }, '');
        return;
      }
      // 3. If sidebar is open, close it
      if (sidebarOpenRef.current) {
        setSidebarOpen(false);
        window.history.pushState({ app: 'notes' }, '');
        return;
      }

      // 4. Double back to exit
      const now = Date.now();
      if (now - lastBackPressRef.current < 2000) {
        // Second press within 2s -> Allow back exit
        window.history.back();
      } else {
        lastBackPressRef.current = now;
        window.history.pushState({ app: 'notes' }, '');
        setShowExitToast(true);
        setTimeout(() => setShowExitToast(false), 2000);
      }
    };

    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, []);

  const gridClass =
    viewMode === 'grid'
      ? 'columns-2 sm:columns-2 md:columns-3 lg:columns-4 xl:columns-5 2xl:columns-6 gap-2 sm:gap-4'
      : 'flex flex-col gap-2 sm:gap-3 max-w-[600px] mx-auto';

  return (
    <div className="min-h-screen bg-white dark:bg-[#202124] text-[#202124] dark:text-[#e8eaed] flex flex-col transition-colors">
      <Header
        onToggleSidebar={() => setSidebarOpen(!sidebarOpen)}
        onOpenLogin={openLoginModal}
        onOpenSettings={() => setIsSettingsOpen(true)}
        onOpenAdmin={onOpenAdmin}
      />

      <div className="flex-1 flex w-full">
        <Sidebar
          isOpen={sidebarOpen}
          onCloseMobile={() => setSidebarOpen(false)}
        />

        <main className="flex-1 px-2 sm:px-8 py-2 overflow-x-hidden flex flex-col items-center">
          {/* Create Note Bar (Google Keep style) */}
          {activeFilter === 'all' && <CreateNoteBar />}

          {/* Sync Error Notice if any */}
          {syncError && (
            <div className="w-full max-w-[600px] mb-4 p-2.5 rounded-lg bg-red-50 dark:bg-red-950/40 border border-red-200 dark:border-red-900 text-red-700 dark:text-red-300 text-xs text-center">
              {syncError}
            </div>
          )}

          {/* Trash banner (compact) */}
          {activeFilter === 'trash' && (
            <div className="w-full max-w-[600px] mb-4 py-2 px-4 rounded-lg bg-gray-100 dark:bg-[#303134] text-center text-xs text-[#5f6368] dark:text-[#9aa0a6] select-none">
              {t.trashBanner}
            </div>
          )}

          {/* Notes Content */}
          <div className="w-full max-w-[1500px] mt-2">
            {filteredNotes.length === 0 ? (
              // Empty State - Google Keep 1:1 style
              <div className="py-28 flex flex-col items-center justify-center text-[#80868b] dark:text-[#9aa0a6] select-none text-center">
                <div className="mb-5 text-[#dadce0] dark:text-[#5f6368]">
                  {activeFilter === 'favorites' ? (
                    <Star className="w-24 h-24 stroke-[1]" />
                  ) : activeFilter === 'trash' ? (
                    <Trash2 className="w-24 h-24 stroke-[1]" />
                  ) : (
                    <StickyNote className="w-24 h-24 stroke-[1]" />
                  )}
                </div>
                <p className="text-base font-normal tracking-wide text-[#5f6368] dark:text-[#9aa0a6]">
                  {activeFilter === 'favorites'
                    ? t.emptyFavorites
                    : activeFilter === 'trash'
                    ? t.emptyTrash
                    : t.emptyNotes}
                </p>
              </div>
            ) : (
              <div className="flex flex-col gap-4 sm:gap-6">
                {/* Pinned notes section */}
                {activeFilter === 'all' && pinnedNotes.length > 0 && (
                  <div>
                    <h4 className="text-[11px] font-medium uppercase tracking-wider text-[#5f6368] dark:text-[#9aa0a6] mb-2 px-2 select-none">
                      {t.pinnedSection}
                    </h4>
                    <div className={gridClass}>
                      {pinnedNotes.map((note) => (
                        <NoteCard
                          key={note.id}
                          note={note}
                          onEdit={(n) => setEditingNote(n)}
                        />
                      ))}
                    </div>
                  </div>
                )}

                {/* Other notes section */}
                <div>
                  {activeFilter === 'all' && pinnedNotes.length > 0 && (
                    <h4 className="text-[11px] font-medium uppercase tracking-wider text-[#5f6368] dark:text-[#9aa0a6] mb-2 px-2 select-none">
                      {t.othersSection}
                    </h4>
                  )}
                  <div className={gridClass}>
                    {(activeFilter === 'all' ? otherNotes : filteredNotes).map((note) => (
                      <NoteCard
                        key={note.id}
                        note={note}
                        onEdit={(n) => setEditingNote(n)}
                      />
                    ))}
                  </div>
                </div>
              </div>
            )}
          </div>
        </main>
      </div>

      {/* Edit Note Modal */}
      <NoteEditModal
        note={editingNote}
        onClose={() => setEditingNote(null)}
      />

      {/* Settings Modal */}
      <SettingsModal
        isOpen={isSettingsOpen}
        onClose={() => setIsSettingsOpen(false)}
      />

      {/* Double back exit toast */}
      {showExitToast && (
        <div className="fixed bottom-8 left-1/2 -translate-x-1/2 z-50 bg-[#1B4332] text-white text-xs sm:text-sm font-medium px-4 py-2.5 rounded-full shadow-2xl border border-[#74C69D]/40 animate-in fade-in slide-in-from-bottom-2 duration-150 flex items-center gap-2 pointer-events-none select-none">
          <span>{t.pressBackAgainToExit}</span>
        </div>
      )}
    </div>
  );
}

function MainRoot() {
  const { isLoading, isAuthenticated, user } = useAuth();
  const [isAdminRoute, setIsAdminRoute] = useState<boolean>(() => {
    if (typeof window === 'undefined') return false;
    return window.location.pathname === '/admin' || window.location.hash === '#admin';
  });

  // Start Web session telemetry (tracks both anonymous & logged-in sessions)
  useEffect(() => {
    webSessionTracker.start((payload) => api.sendTelemetrySession(payload));
  }, []);

  useEffect(() => {
    if (user) {
      webSessionTracker.notifyAuthChanged((payload) => api.sendTelemetrySession(payload));
    }
  }, [user]);

  useEffect(() => {
    const syncRoute = () => {
      setIsAdminRoute(
        window.location.pathname === '/admin' || window.location.hash === '#admin'
      );
    };
    window.addEventListener('popstate', syncRoute);
    window.addEventListener('hashchange', syncRoute);
    return () => {
      window.removeEventListener('popstate', syncRoute);
      window.removeEventListener('hashchange', syncRoute);
    };
  }, []);

  const openAdmin = () => {
    window.history.pushState({ page: 'admin' }, '', '/admin');
    setIsAdminRoute(true);
  };

  const closeAdmin = () => {
    window.history.pushState({ page: 'notes' }, '', '/');
    setIsAdminRoute(false);
  };

  if (isLoading) {
    return (
      <div className="min-h-screen w-full bg-white dark:bg-[#202124] flex items-center justify-center">
        <div className="w-8 h-8 rounded-full border-2 border-[#2D6A4F] border-t-transparent animate-spin" />
      </div>
    );
  }

  if (isAdminRoute) {
    return (
      <>
        <AdminDashboard onBackToApp={closeAdmin} />
        <LoginModal />
      </>
    );
  }

  // Strictly block entry if not logged in with Google (No guest mode)
  if (!isAuthenticated || !user) {
    return <AuthEntryScreen />;
  }

  return <NotesDashboard onOpenAdmin={openAdmin} />;
}

export default function App() {
  return (
    <LanguageProvider>
      <ThemeProvider>
        <AuthProvider>
          <NotesProvider>
            <MainRoot />
          </NotesProvider>
        </AuthProvider>
      </ThemeProvider>
    </LanguageProvider>
  );
}
