import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import type { NoteColorKey } from '../types/note';

export type WebLanguage = 'uz' | 'ru' | 'en';

export const LANGUAGE_OPTIONS: Array<{ code: WebLanguage; shortLabel: string; nativeName: string }> = [
  { code: 'uz', shortLabel: 'UZ', nativeName: "O'zbekcha" },
  { code: 'ru', shortLabel: 'RU', nativeName: 'Русский' },
  { code: 'en', shortLabel: 'EN', nativeName: 'English' },
];

export interface WebTranslations {
  // Auth / Login
  splashTagline: string;
  welcomeTitle: string;
  welcomeBody: string;
  connectingToGoogle: string;
  encryptedAndPrivate: string;
  privacyNotice: string;
  loginModalSubtitle: string;
  loginModalHeading: string;
  loginModalBody: string;
  connectingShort: string;
  encryptedDataBadge: string;
  googleTokenError: string;
  sessionExpiredError: string;
  inactivityLogoutError: string;
  googleLoginFailedError: string;

  // Header & Sidebar
  mainMenu: string;
  searchPlaceholder: string;
  syncingTooltip: string;
  lastSyncPrefix: string;
  refreshTooltip: string;
  listViewTooltip: string;
  gridViewTooltip: string;
  settingsTitle: string;
  enableLightTheme: string;
  enableDarkTheme: string;
  adminPanel: string;
  syncedBadge: string;
  logOut: string;
  signIn: string;
  navNotes: string;
  navFavorites: string;
  navTrash: string;
  lockedNotes: string;

  // Dashboard
  trashBanner: string;
  emptyFavorites: string;
  emptyTrash: string;
  emptyNotes: string;
  pinnedSection: string;
  othersSection: string;
  pressBackAgainToExit: string;
  syncErrorFallback: string;
  savedOfflineNotice: string;

  // Create & Edit Note
  takeNotePlaceholder: string;
  newChecklistTooltip: string;
  drawTooltip: string;
  addImageTooltip: string;
  titlePlaceholder: string;
  pinTooltip: string;
  unpinTooltip: string;
  addChecklistItemPlaceholder: string;
  chooseColorTooltip: string;
  plainTextModeTooltip: string;
  checklistModeTooltip: string;
  closeButton: string;
  favoriteTooltip: string;
  unfavoriteTooltip: string;
  moveToTrashTooltip: string;
  imageUploadError: (msg: string) => string;

  // Note Card
  moreChecklistItems: (count: number) => string;
  changeColorTooltip: string;
  restoreTooltip: string;
  restoreButton: string;
  deletePermanentlyTooltip: string;
  deletePermanentlyConfirm: string;
  deleteButton: string;

  // Settings Modal
  languageLabel: string;
  themeLabel: string;
  themeLight: string;
  themeDark: string;
  themeSystem: string;
  moveCheckedToBottomLabel: string;
  secureCacheTitle: string;
  activeAccountSessionInfo: (email: string) => string;
  encryptedStorageNotice: string;
  cancelButton: string;
  deleteAccountButton: string;
  deleteAccountConfirm: (email: string) => string;
  deleteAccountFailed: string;
  saveButton: string;

  // Color Palette Labels
  colors: Record<NoteColorKey, string>;
}

const uzTranslations: WebTranslations = {
  splashTagline: 'Fikrlaringizni oson va qulay qayd qiling',
  welcomeTitle: 'Notes ilovasiga xush kelibsiz',
  welcomeBody: "Qaydlaringiz telefon va kompyuter o'rtasida real vaqtda sinxronlanishi uchun Google hisobingiz bilan kiring.",
  connectingToGoogle: 'Google bilan ulanmoqda…',
  encryptedAndPrivate: 'Shaxsiy va xavfsiz shifrlangan',
  privacyNotice: 'Qaydlaringiz faqat sizning hisobingizga tegishli va doimiy zaxiralanadi.',
  loginModalSubtitle: "G'oyalaringiz ishonchli sinxronlanadi",
  loginModalHeading: 'Google orqali kiring',
  loginModalBody: "Barcha qaydlaringiz mobil ilova va web o'rtasida avtomatik sinxronlanadi.",
  connectingShort: 'Ulanmoqda…',
  encryptedDataBadge: "Xavfsiz va shifrlangan ma'lumotlar",
  googleTokenError: 'Google token tasdiqlanmadi',
  sessionExpiredError: 'Sessiya muddati tugadi. Qaytadan kiring.',
  inactivityLogoutError: '3 kunlik faolsizlik sababli tizimdan chiqildi.',
  googleLoginFailedError: 'Google orqali kirishda xatolik yuz berdi.',

  mainMenu: 'Asosiy menyu',
  searchPlaceholder: 'Qidirish...',
  syncingTooltip: 'Sinxronlanmoqda...',
  lastSyncPrefix: 'Oxirgi sinxron',
  refreshTooltip: 'Yangilash',
  listViewTooltip: "Ro'yxat ko'rinishi",
  gridViewTooltip: "Setka ko'rinishi",
  settingsTitle: 'Sozlamalar',
  enableLightTheme: "Yorug' mavzuni yoqish",
  enableDarkTheme: "Qorong'i mavzuni yoqish",
  adminPanel: 'Admin Panel (Statistika)',
  syncedBadge: 'Sinxronlangan',
  logOut: 'Chiqish',
  signIn: 'Kirish',
  navNotes: 'Qaydlar',
  navFavorites: 'Sevimlilar',
  navTrash: 'Chiqindilar qutisi',
  lockedNotes: 'Qulflangan qaydlar: {n}. Ular faqat ilovada ochiladi.',

  trashBanner: "Chiqindilar qutisidagi qaydlar qayta tiklanishi yoki butunlay o'chirilishi mumkin.",
  emptyFavorites: "Sevimli qaydlar yo'q",
  emptyTrash: "Chiqindilar qutisi bo'sh",
  emptyNotes: "Bu yerda qaydlaringiz ko'rinadi",
  pinnedSection: 'QADALGAN',
  othersSection: 'BOSHQALAR',
  pressBackAgainToExit: 'Chiqish uchun yana bir marta bosing',
  syncErrorFallback: 'Sinxronizatsiya xatosi',
  savedOfflineNotice: 'Qayd serverga saqlanmadi (oflayn saqlandi)',

  takeNotePlaceholder: 'Qayd yozish...',
  newChecklistTooltip: "Yangi ro'yxat",
  drawTooltip: 'Rasm chizish',
  addImageTooltip: "Rasm qo'shish",
  titlePlaceholder: 'Sarlavha',
  pinTooltip: 'Tepaga qadash',
  unpinTooltip: 'Qadashni bekor qilish',
  addChecklistItemPlaceholder: "Ro'yxat elementi qo'shish...",
  chooseColorTooltip: 'Rang tanlash',
  plainTextModeTooltip: 'Oddiy matn rejimi',
  checklistModeTooltip: "Ro'yxat rejimi",
  closeButton: 'Yopish',
  favoriteTooltip: 'Sevimli qilish',
  unfavoriteTooltip: 'Sevimlilardan chiqarish',
  moveToTrashTooltip: 'Chiqindiga tashlash',
  imageUploadError: (msg) => `Rasm yuklashda xatolik: ${msg}`,

  moreChecklistItems: (count) => `+${count} ta boshqa element...`,
  changeColorTooltip: "Rangni o'zgartirish",
  restoreTooltip: 'Qayta tiklash',
  restoreButton: 'Tiklash',
  deletePermanentlyTooltip: "Butunlay o'chirish",
  deletePermanentlyConfirm: "Ushbu eslatma butunlay o'chirilsinmi?",
  deleteButton: "O'chirish",

  languageLabel: 'Ilova tili',
  themeLabel: 'Mavzu (Rang rejimi)',
  themeLight: "Yorug'",
  themeDark: "Qorong'i",
  themeSystem: "Tizim bo'yicha",
  moveCheckedToBottomLabel: "Bajarilgan elementlarni ro'yxat oxiriga tushirish",
  secureCacheTitle: 'Xavfsiz kesh va sessiya',
  activeAccountSessionInfo: (email) =>
    `Faol hisob: ${email}. Oxirgi faollikdan keyin 3 kun davomida kirmasangiz, sessiya xavfsizlik uchun tozalanadi.`,
  encryptedStorageNotice: 'Qaydlaringiz xavfsiz shifrlangan holatda saqlanadi.',
  cancelButton: 'Bekor qilish',
  deleteAccountButton: "Hisobni o'chirish",
  deleteAccountConfirm: (email) =>
    `${email} hisobidagi barcha qaydlar, rasmlar va ovozli yozuvlar butunlay o'chadi. Buni qaytarib bo'lmaydi. Davom etasizmi?`,
  deleteAccountFailed: "Hisob o'chirilmadi. Qayta urinib ko'ring.",
  saveButton: 'Saqlash',

  colors: {
    default: 'Standart',
    red: 'Qizil',
    coral: 'Korall',
    orange: "To'q sariq",
    peach: 'Shaftolirang',
    yellow: 'Sariq',
    sand: 'Qumrang',
    mint: 'Yalpizrang',
    green: 'Yashil',
    emerald: 'Zumrad',
    teal: 'Havorang-yashil',
    sky: 'Moviy osmon',
    blue: 'Moviy',
    dark_blue: "To'q ko'k",
    lavender: 'Lavanda',
    purple: 'Binafsharang',
    pink: 'Pushti',
    rose: 'Atirgulrang',
    brown: 'Jigarrang',
    gray: 'Kulrang',
  },
};

const ruTranslations: WebTranslations = {
  splashTagline: 'Записывайте мысли легко и удобно',
  welcomeTitle: 'Добро пожаловать в Notes',
  welcomeBody: 'Войдите через Google, чтобы синхронизировать заметки между телефоном и компьютером в реальном времени.',
  connectingToGoogle: 'Подключение к Google…',
  encryptedAndPrivate: 'Лично и надёжно зашифровано',
  privacyNotice: 'Ваши заметки принадлежат только вам и надёжно сохраняются в облаке.',
  loginModalSubtitle: 'Ваши идеи надёжно синхронизированы',
  loginModalHeading: 'Вход через Google',
  loginModalBody: 'Все ваши заметки автоматически синхронизируются между приложением и вебом.',
  connectingShort: 'Подключение…',
  encryptedDataBadge: 'Защищённые и зашифрованные данные',
  googleTokenError: 'Не удалось подтвердить токен Google',
  sessionExpiredError: 'Сессия истекла. Войдите снова.',
  inactivityLogoutError: 'Выход выполнен из-за 3 дней неактивности.',
  googleLoginFailedError: 'Ошибка при входе через Google.',

  mainMenu: 'Главное меню',
  searchPlaceholder: 'Поиск...',
  syncingTooltip: 'Синхронизация...',
  lastSyncPrefix: 'Последняя синхр.',
  refreshTooltip: 'Обновить',
  listViewTooltip: 'Список',
  gridViewTooltip: 'Сетка',
  settingsTitle: 'Настройки',
  enableLightTheme: 'Включить светлую тему',
  enableDarkTheme: 'Включить тёмную тему',
  adminPanel: 'Админ-панель (Статистика)',
  syncedBadge: 'Синхронизировано',
  logOut: 'Выйти',
  signIn: 'Войти',
  navNotes: 'Заметки',
  navFavorites: 'Избранное',
  navTrash: 'Корзина',
  lockedNotes: 'Заметок под замком: {n}. Они открываются только в приложении.',

  trashBanner: 'Заметки в корзине можно восстановить или удалить навсегда.',
  emptyFavorites: 'Нет избранных заметок',
  emptyTrash: 'Корзина пуста',
  emptyNotes: 'Здесь появятся ваши заметки',
  pinnedSection: 'ЗАКРЕПЛЁННЫЕ',
  othersSection: 'ДРУГИЕ',
  pressBackAgainToExit: 'Нажмите ещё раз для выхода',
  syncErrorFallback: 'Ошибка синхронизации',
  savedOfflineNotice: 'Заметка сохранена офлайн (нет связи с сервером)',

  takeNotePlaceholder: 'Заметка...',
  newChecklistTooltip: 'Новый список',
  drawTooltip: 'Рисунок',
  addImageTooltip: 'Добавить фото',
  titlePlaceholder: 'Заголовок',
  pinTooltip: 'Закрепить',
  unpinTooltip: 'Открепить',
  addChecklistItemPlaceholder: 'Новый пункт...',
  chooseColorTooltip: 'Выбрать цвет',
  plainTextModeTooltip: 'Обычный текст',
  checklistModeTooltip: 'Режим списка',
  closeButton: 'Закрыть',
  favoriteTooltip: 'В избранное',
  unfavoriteTooltip: 'Убрать из избранного',
  moveToTrashTooltip: 'Удалить в корзину',
  imageUploadError: (msg) => `Ошибка загрузки фото: ${msg}`,

  moreChecklistItems: (count) => `+ ещё ${count}...`,
  changeColorTooltip: 'Изменить цвет',
  restoreTooltip: 'Восстановить',
  restoreButton: 'Восстановить',
  deletePermanentlyTooltip: 'Удалить навсегда',
  deletePermanentlyConfirm: 'Удалить эту заметку навсегда?',
  deleteButton: 'Удалить',

  languageLabel: 'Язык приложения',
  themeLabel: 'Тема оформления',
  themeLight: 'Светлая',
  themeDark: 'Тёмная',
  themeSystem: 'Системная',
  moveCheckedToBottomLabel: 'Перемещать выполненные пункты вниз списка',
  secureCacheTitle: 'Безопасный кэш и сессия',
  activeAccountSessionInfo: (email) =>
    `Активный аккаунт: ${email}. При отсутствии активности в течение 3 дней сессия очищается в целях безопасности.`,
  encryptedStorageNotice: 'Ваши заметки хранятся в зашифрованном виде.',
  cancelButton: 'Отмена',
  deleteAccountButton: 'Удалить аккаунт',
  deleteAccountConfirm: (email) =>
    `Все заметки, фото и голосовые записи аккаунта ${email} будут удалены навсегда. Отменить это нельзя. Продолжить?`,
  deleteAccountFailed: 'Не удалось удалить аккаунт. Попробуйте снова.',
  saveButton: 'Сохранить',

  colors: {
    default: 'Обычный',
    red: 'Красный',
    coral: 'Коралловый',
    orange: 'Оранжевый',
    peach: 'Персиковый',
    yellow: 'Жёлтый',
    sand: 'Песочный',
    mint: 'Мятный',
    green: 'Зелёный',
    emerald: 'Изумрудный',
    teal: 'Бирюзовый',
    sky: 'Небесный',
    blue: 'Голубой',
    dark_blue: 'Тёмно-синий',
    lavender: 'Лавандовый',
    purple: 'Фиолетовый',
    pink: 'Розовый',
    rose: 'Чайная роза',
    brown: 'Коричневый',
    gray: 'Серый',
  },
};

const enTranslations: WebTranslations = {
  splashTagline: 'Capture your thoughts effortlessly',
  welcomeTitle: 'Welcome to Notes',
  welcomeBody: 'Sign in with Google to synchronize your notes across phone and computer in real time.',
  connectingToGoogle: 'Connecting to Google…',
  encryptedAndPrivate: 'Private & Securely Encrypted',
  privacyNotice: 'Your notes belong solely to your account and are continuously backed up.',
  loginModalSubtitle: 'Your ideas, securely synced',
  loginModalHeading: 'Sign in with Google',
  loginModalBody: 'All your notes sync automatically between the mobile app and the web.',
  connectingShort: 'Connecting…',
  encryptedDataBadge: 'Secure & encrypted data',
  googleTokenError: 'Google token verification failed',
  sessionExpiredError: 'Session expired. Please sign in again.',
  inactivityLogoutError: 'Signed out due to 3 days of inactivity.',
  googleLoginFailedError: 'Failed to sign in with Google.',

  mainMenu: 'Main menu',
  searchPlaceholder: 'Search...',
  syncingTooltip: 'Syncing...',
  lastSyncPrefix: 'Last sync',
  refreshTooltip: 'Refresh',
  listViewTooltip: 'List view',
  gridViewTooltip: 'Grid view',
  settingsTitle: 'Settings',
  enableLightTheme: 'Switch to light theme',
  enableDarkTheme: 'Switch to dark theme',
  adminPanel: 'Admin Panel (Analytics)',
  syncedBadge: 'Synced',
  logOut: 'Log out',
  signIn: 'Sign in',
  navNotes: 'Notes',
  navFavorites: 'Favorites',
  navTrash: 'Trash',
  lockedNotes: 'Locked notes: {n}. They open only in the app.',

  trashBanner: 'Notes in Trash can be restored or deleted permanently.',
  emptyFavorites: 'No favorite notes',
  emptyTrash: 'Trash is empty',
  emptyNotes: 'Notes you add appear here',
  pinnedSection: 'PINNED',
  othersSection: 'OTHERS',
  pressBackAgainToExit: 'Press back again to exit',
  syncErrorFallback: 'Sync error',
  savedOfflineNotice: 'Note saved offline (could not reach server)',

  takeNotePlaceholder: 'Take a note...',
  newChecklistTooltip: 'New list',
  drawTooltip: 'New note with drawing',
  addImageTooltip: 'New note with image',
  titlePlaceholder: 'Title',
  pinTooltip: 'Pin note',
  unpinTooltip: 'Unpin note',
  addChecklistItemPlaceholder: 'List item...',
  chooseColorTooltip: 'Background options',
  plainTextModeTooltip: 'Plain text mode',
  checklistModeTooltip: 'Checklist mode',
  closeButton: 'Close',
  favoriteTooltip: 'Add to favorites',
  unfavoriteTooltip: 'Remove from favorites',
  moveToTrashTooltip: 'Move to trash',
  imageUploadError: (msg) => `Image upload failed: ${msg}`,

  moreChecklistItems: (count) => `+${count} more items...`,
  changeColorTooltip: 'Change color',
  restoreTooltip: 'Restore',
  restoreButton: 'Restore',
  deletePermanentlyTooltip: 'Delete forever',
  deletePermanentlyConfirm: 'Delete this note forever?',
  deleteButton: 'Delete',

  languageLabel: 'Language',
  themeLabel: 'Theme',
  themeLight: 'Light',
  themeDark: 'Dark',
  themeSystem: 'System',
  moveCheckedToBottomLabel: 'Move checked items to bottom',
  secureCacheTitle: 'Secure cache & session',
  activeAccountSessionInfo: (email) =>
    `Active account: ${email}. After 3 days of inactivity, the session is cleared for security.`,
  encryptedStorageNotice: 'Your notes are stored securely.',
  cancelButton: 'Cancel',
  deleteAccountButton: 'Delete account',
  deleteAccountConfirm: (email) =>
    `All notes, photos and voice recordings in ${email} will be deleted permanently. This can't be undone. Continue?`,
  deleteAccountFailed: 'The account was not deleted. Please try again.',
  saveButton: 'Save',

  colors: {
    default: 'Default',
    red: 'Red',
    coral: 'Coral',
    orange: 'Orange',
    peach: 'Peach',
    yellow: 'Yellow',
    sand: 'Sand',
    mint: 'Mint',
    green: 'Green',
    emerald: 'Emerald',
    teal: 'Teal',
    sky: 'Sky',
    blue: 'Blue',
    dark_blue: 'Dark blue',
    lavender: 'Lavender',
    purple: 'Purple',
    pink: 'Pink',
    rose: 'Rose',
    brown: 'Brown',
    gray: 'Gray',
  },
};

const TRANSLATIONS: Record<WebLanguage, WebTranslations> = {
  uz: uzTranslations,
  ru: ruTranslations,
  en: enTranslations,
};

function detectInitialLanguage(): WebLanguage {
  if (typeof window === 'undefined') return 'uz';
  const saved = localStorage.getItem('notes_language');
  if (saved === 'uz' || saved === 'ru' || saved === 'en') {
    return saved;
  }
  const browserLangs = navigator.languages?.length ? navigator.languages : [navigator.language || ''];
  for (const raw of browserLangs) {
    const prefix = raw.toLowerCase().slice(0, 2);
    if (prefix === 'uz' || prefix === 'ru' || prefix === 'en') {
      return prefix;
    }
  }
  return 'uz';
}

interface LanguageContextType {
  language: WebLanguage;
  setLanguage: (lang: WebLanguage) => void;
  t: WebTranslations;
  localeTag: string;
}

const LanguageContext = createContext<LanguageContextType | undefined>(undefined);

export const LanguageProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [language, setLanguageState] = useState<WebLanguage>(detectInitialLanguage);

  const setLanguage = useCallback((lang: WebLanguage) => {
    setLanguageState(lang);
    localStorage.setItem('notes_language', lang);
    document.documentElement.lang = lang;
  }, []);

  useEffect(() => {
    document.documentElement.lang = language;
  }, [language]);

  const localeTag = language === 'ru' ? 'ru-RU' : language === 'en' ? 'en-US' : 'uz-UZ';

  return (
    <LanguageContext.Provider
      value={{
        language,
        setLanguage,
        t: TRANSLATIONS[language],
        localeTag,
      }}
    >
      {children}
    </LanguageContext.Provider>
  );
};

export const useLanguage = () => {
  const ctx = useContext(LanguageContext);
  if (!ctx) {
    throw new Error('useLanguage must be used within a LanguageProvider');
  }
  return ctx;
};
