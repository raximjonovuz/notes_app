import React, { createContext, useContext, useEffect, useState, useCallback, useMemo, useRef } from 'react';
import type { Note, NoteColorKey } from '../types/note';
import { api } from '../services/api';
import { useAuth } from './AuthContext';
import { useLanguage } from './LanguageContext';
import {
  getCachedNotes,
  setCachedNotes,
  getGuestNotes,
  setGuestNotes,
  clearGuestNotes,
  getUnsyncedNotes,
  getPinnedIds,
  setPinnedIds,
} from '../services/storage';

export type NotesFilter = 'all' | 'favorites' | 'trash';
export type ViewMode = 'grid' | 'linear';

interface NotesContextType {
  notes: Note[];
  filteredNotes: Note[];
  pinnedNotes: Note[];
  otherNotes: Note[];
  activeFilter: NotesFilter;
  setActiveFilter: (filter: NotesFilter) => void;
  searchQuery: string;
  setSearchQuery: (query: string) => void;
  viewMode: ViewMode;
  setViewMode: (mode: ViewMode) => void;
  isSyncing: boolean;
  lastSyncTime: Date | null;
  syncError: string | null;
  /** Notes in locked folders; only the app can open them. */
  lockedCount: number;
  addNote: (data: {
    title: string;
    content: string;
    colorKey?: NoteColorKey;
    isFavorite?: boolean;
    isPinned?: boolean;
  }) => Promise<Note>;
  editNote: (id: string, updates: Partial<Note> & { colorKey?: NoteColorKey }) => Promise<void>;
  trashNote: (id: string) => Promise<void>;
  restoreNote: (id: string) => Promise<void>;
  deletePermanent: (id: string) => Promise<void>;
  togglePin: (id: string) => void;
  toggleFavorite: (id: string) => Promise<void>;
  changeColor: (id: string, colorKey: NoteColorKey) => Promise<void>;
  syncNow: () => Promise<void>;
}

const NotesContext = createContext<NotesContextType | undefined>(undefined);

/** One locked note locks its whole folder, as in the app. */
function withoutLocked(notes: Note[]): Note[] {
  const locked = new Set(notes.filter((n) => n.folder && n.is_locked).map((n) => n.folder));
  return locked.size === 0 ? notes : notes.filter((n) => !n.folder || !locked.has(n.folder));
}

function generateUUID(): string {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) {
    return crypto.randomUUID();
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

export const NotesProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { isAuthenticated, user } = useAuth();
  const { t } = useLanguage();

  // Initialize from cache immediately so UI renders instantly
  const [notes, setNotes] = useState<Note[]>(() => {
    return isAuthenticated ? getCachedNotes() : getGuestNotes();
  });

  const [activeFilter, setActiveFilter] = useState<NotesFilter>('all');
  const [searchQuery, setSearchQuery] = useState<string>('');
  const [viewMode, setViewMode] = useState<ViewMode>(() => {
    const saved = localStorage.getItem('notes_view_mode');
    return (saved === 'linear' ? 'linear' : 'grid') as ViewMode;
  });
  const [isSyncing, setIsSyncing] = useState<boolean>(false);
  const [lastSyncTime, setLastSyncTime] = useState<Date | null>(null);
  const [syncError, setSyncError] = useState<string | null>(null);
  const [lockedCount, setLockedCount] = useState(0);
  const [pinnedIds, setPinnedState] = useState<Set<string>>(getPinnedIds);

  // Always the latest notes, also between a change and the next render. State
  // updaters may run later, so nothing that is sent may be computed in them.
  const notesRef = useRef(notes);
  const commit = useCallback(
    (next: Note[]) => {
      notesRef.current = next;
      setNotes(next);
      if (isAuthenticated) setCachedNotes(next);
      else setGuestNotes(next);
    },
    [isAuthenticated]
  );

  /** Sends one note and takes over what the server answered. */
  const persist = useCallback(
    async (note: Note, textChanged: boolean) => {
      const { note: saved, copy } = await api.saveNote(note, textChanged);
      const current = notesRef.current.find((n) => n.id === note.id);
      let next = notesRef.current;
      if (saved.deleted_at) {
        next = next.filter((n) => n.id !== note.id);
      } else if (current) {
        // Edited again while this was on its way: keep the newer edit, but
        // remember which version it is now based on.
        const merged =
          current.updated_at === note.updated_at
            ? { ...saved, isPinned: current.isPinned }
            : { ...current, change_id: saved.change_id };
        next = next.map((n) => (n.id === note.id ? merged : n));
      }
      if (copy) next = [{ ...copy, isPinned: false }, ...next];
      next = withoutLocked(next);
      commit(next);
    },
    [commit]
  );

  /** Applies a change on screen at once, then sends it. */
  const update = useCallback(
    async (id: string, change: (n: Note) => Note, textChanged: boolean) => {
      const target = notesRef.current.find((n) => n.id === id);
      if (!target) return;
      const now = Date.now();
      const changed = { ...change(target), updated_at: now, client_updated_at: now };
      commit(notesRef.current.map((n) => (n.id === id ? changed : n)));
      if (!isAuthenticated) return;
      try {
        await persist(changed, textChanged);
      } catch (e) {
        console.error('Failed to sync note:', e);
        setSyncError(t.savedOfflineNotice);
      }
    },
    [commit, persist, isAuthenticated, t.savedOfflineNotice]
  );

  const setAndSaveViewMode = (mode: ViewMode) => {
    setViewMode(mode);
    localStorage.setItem('notes_view_mode', mode);
  };

  // Sync from server (with guest note migration)
  const syncNow = useCallback(async () => {
    if (!isAuthenticated) {
      const guest = getGuestNotes();
      const pins = getPinnedIds();
      commit(guest.map((n) => ({ ...n, isPinned: pins.has(n.id) })));
      return;
    }

    setIsSyncing(true);
    setSyncError(null);

    try {
      // 1. Check if there are anonymous/guest notes to migrate
      const guestNotes = getGuestNotes();
      if (guestNotes.length > 0) {
        for (const gn of guestNotes) {
          try {
            await api.saveNote(gn);
          } catch (err) {
            console.warn('Failed to migrate note:', gn.id, err);
          }
        }
        clearGuestNotes();
      }

      // 2. Fetch server notes
      const res = await api.getNotes();
      const pins = getPinnedIds();
      const serverNotes = res.notes || [];

      // 3. Send edits that did not reach the server earlier. Conflicts with
      // newer versions are resolved while sending, so none is dropped here.
      const byId = new Map(serverNotes.map((n) => [n.id, n]));
      for (const pending of Object.values(getUnsyncedNotes())) {
        const { textChanged = true, ...note } = pending;
        try {
          const { note: saved, copy } = await api.saveNote(note, textChanged);
          if (saved.deleted_at) byId.delete(note.id);
          else byId.set(note.id, saved);
          if (copy) byId.set(copy.id, copy);
        } catch {
          byId.set(note.id, note); // still offline: keep showing the edit
        }
      }

      // Anything typed while this sync was running is newer than its result.
      for (const { textChanged: _, ...note } of Object.values(getUnsyncedNotes())) byId.set(note.id, note);

      const open = withoutLocked([...byId.values()]);
      setLockedCount([...byId.values()].filter((n) => n.is_trashed !== 1).length - open.filter((n) => n.is_trashed !== 1).length);
      const merged = open.map((n) => ({
        ...n,
        isPinned: pins.has(n.id),
      }));

      commit(merged);
      setLastSyncTime(new Date());
    } catch (e: any) {
      console.error('Notes sync error:', e);
      setSyncError(e.message || t.syncErrorFallback);
    } finally {
      setIsSyncing(false);
    }
  }, [isAuthenticated, commit, t.syncErrorFallback]);

  // When auth changes, load cache or trigger sync
  useEffect(() => {
    if (isAuthenticated) {
      const cached = getCachedNotes();
      if (cached.length > 0) {
        const pins = getPinnedIds();
        commit(cached.map((n) => ({ ...n, isPinned: pins.has(n.id) })));
      }
    }
    syncNow();
  }, [isAuthenticated, user?.id, syncNow, commit]);

  // A tab left open for hours shows old notes: refresh when the user returns.
  const lastFocusSync = useRef(Date.now());
  useEffect(() => {
    if (!isAuthenticated) return;
    const onVisible = () => {
      if (document.visibilityState !== 'visible' || Date.now() - lastFocusSync.current < 30_000) return;
      lastFocusSync.current = Date.now();
      syncNow();
    };
    document.addEventListener('visibilitychange', onVisible);
    window.addEventListener('online', syncNow);
    return () => {
      document.removeEventListener('visibilitychange', onVisible);
      window.removeEventListener('online', syncNow);
    };
  }, [isAuthenticated, syncNow]);

  // Persist pinned state
  const togglePin = useCallback(
    (id: string) => {
      const next = getPinnedIds();
      if (!next.delete(id)) next.add(id);
      setPinnedIds(next);
      setPinnedState(next);
      commit(notesRef.current.map((n) => (n.id === id ? { ...n, isPinned: next.has(id) } : n)));
    },
    [commit]
  );

  // Add Note
  const addNote = useCallback(
    async ({
      title,
      content,
      colorKey = 'default',
      isFavorite = false,
      isPinned = false,
    }: {
      title: string;
      content: string;
      colorKey?: NoteColorKey;
      isFavorite?: boolean;
      isPinned?: boolean;
    }): Promise<Note> => {
      const now = Date.now();
      const newId = generateUUID();

      const newNote: Note = {
        id: newId,
        title: title.trim(),
        content: content.trim(),
        created_at: now,
        updated_at: now,
        client_updated_at: now,
        change_id: 0,
        deleted_at: null,
        is_favorite: isFavorite ? 1 : 0,
        is_trashed: 0,
        background_color: 0,
        background_color_key: colorKey,
        isPinned,
      };

      if (isPinned) {
        setPinnedState((prev) => {
          const next = new Set(prev);
          next.add(newId);
          setPinnedIds(next);
          return next;
        });
      }

      // Optimistic update
      commit([newNote, ...notesRef.current]);

      if (isAuthenticated) {
        try {
          await persist(newNote, true);
        } catch (e: any) {
          console.error('Failed to sync new note:', e);
          setSyncError(t.savedOfflineNotice);
        }
      }

      return newNote;
    },
    [commit, persist, isAuthenticated, t.savedOfflineNotice]
  );

  // Edit Note
  const editNote = useCallback(
    (id: string, updates: Partial<Note> & { colorKey?: NoteColorKey }) =>
      update(
        id,
        (n) => ({
          ...n,
          ...updates,
          // The server prefers a non-zero numeric colour over the key.
          background_color: updates.colorKey && updates.colorKey !== n.background_color_key ? 0 : n.background_color,
          background_color_key: updates.colorKey || updates.background_color_key || n.background_color_key,
        }),
        updates.title !== undefined || updates.content !== undefined
      ),
    [update]
  );

  const trashNote = useCallback((id: string) => update(id, (n) => ({ ...n, is_trashed: 1 }), false), [update]);
  const restoreNote = useCallback((id: string) => update(id, (n) => ({ ...n, is_trashed: 0 }), false), [update]);

  // Delete Permanently
  const deletePermanent = useCallback(
    async (id: string) => {
      commit(notesRef.current.filter((n) => n.id !== id));

      setPinnedState((prev) => {
        if (!prev.has(id)) return prev;
        const next = new Set(prev);
        next.delete(id);
        setPinnedIds(next);
        return next;
      });

      if (isAuthenticated) {
        try {
          await api.deleteNote(id);
        } catch (e) {
          console.error('Failed to permanently delete note:', e);
        }
      }
    },
    [commit, isAuthenticated]
  );

  const toggleFavorite = useCallback(
    (id: string) => update(id, (n) => ({ ...n, is_favorite: n.is_favorite ? 0 : 1 }), false),
    [update]
  );
  const changeColor = useCallback(
    (id: string, colorKey: NoteColorKey) =>
      update(id, (n) => ({ ...n, background_color: 0, background_color_key: colorKey }), false),
    [update]
  );

  // Filter notes based on active filter and search query
  const filteredNotes = useMemo(() => {
    let result = notes;

    // Filter by tab
    if (activeFilter === 'trash') {
      result = result.filter((n) => n.is_trashed === 1);
    } else {
      result = result.filter((n) => n.is_trashed === 0);
      if (activeFilter === 'favorites') {
        result = result.filter((n) => n.is_favorite === 1);
      }
    }

    // Filter by search query
    if (searchQuery.trim()) {
      const q = searchQuery.toLowerCase().trim();
      result = result.filter(
        (n) => n.title.toLowerCase().includes(q) || n.content.toLowerCase().includes(q)
      );
    }

    return result;
  }, [notes, activeFilter, searchQuery]);

  // Partition into Pinned and Others
  const { pinnedNotes, otherNotes } = useMemo(() => {
    if (activeFilter === 'trash') {
      return { pinnedNotes: [], otherNotes: filteredNotes };
    }
    const pinned: Note[] = [];
    const others: Note[] = [];
    filteredNotes.forEach((n) => {
      if (pinnedIds.has(n.id)) {
        pinned.push(n);
      } else {
        others.push(n);
      }
    });
    return { pinnedNotes: pinned, otherNotes: others };
  }, [filteredNotes, pinnedIds, activeFilter]);

  return (
    <NotesContext.Provider
      value={{
        notes,
        filteredNotes,
        pinnedNotes,
        otherNotes,
        activeFilter,
        setActiveFilter,
        searchQuery,
        setSearchQuery,
        viewMode,
        setViewMode: setAndSaveViewMode,
        isSyncing,
        lastSyncTime,
        syncError,
        lockedCount,
        addNote,
        editNote,
        trashNote,
        restoreNote,
        deletePermanent,
        togglePin,
        toggleFavorite,
        changeColor,
        syncNow,
      }}
    >
      {children}
    </NotesContext.Provider>
  );
};

export const useNotes = () => {
  const context = useContext(NotesContext);
  if (!context) {
    throw new Error('useNotes must be used within a NotesProvider');
  }
  return context;
};
