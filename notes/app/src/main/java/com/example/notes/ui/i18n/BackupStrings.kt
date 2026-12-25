package com.example.notes.ui.i18n

import androidx.compose.runtime.Immutable

/** Texts of the backup file in the settings. */
@Immutable
data class BackupStrings(
    val title: String,
    val save: String,
    val saveHint: String,
    val restore: String,
    val restoreHint: String,
    val working: String,
    val saved: (Int) -> String,
    val savedPrivacy: String,
    val restored: (Int) -> String,
    val nothingNew: String,
    val alreadyHere: (Int) -> String,
    val missingMedia: (Int) -> String,
    val nothingToSave: String,
    val saveFailed: String,
    val restoreFailed: String,
    val notABackup: String,
    val newerBackup: String,
    val ok: String
)

internal val BackupUz = BackupStrings(
    title = "Zaxira nusxa",
    save = "Faylga saqlash",
    saveHint = "Barcha qaydlar, rasmlar va ovozli yozuvlar bitta faylga",
    restore = "Fayldan tiklash",
    restoreHint = "Saqlangan qaydlarni qaytaradi, telefondagilar o'zgarmaydi",
    working = "Bajarilmoqda, ilovani yopmang...",
    saved = { "$it ta qayd faylga saqlandi." },
    savedPrivacy = "Faylni ishonchli joyda saqlang: uni ochgan odam qaydlaringizni o'qiy oladi.",
    restored = { "$it ta qayd tiklandi." },
    nothingNew = "Yangi qayd qo'shilmadi.",
    alreadyHere = { "$it ta qayd telefonda bor edi, ularga tegilmadi." },
    missingMedia = { "$it ta rasm yoki ovozli yozuvni olib bo'lmadi." },
    nothingToSave = "Saqlash uchun hali qayd yo'q.",
    saveFailed = "Faylga saqlab bo'lmadi. Telefonda joy borligini tekshirib, qayta urinib ko'ring.",
    restoreFailed = "Fayl oxirigacha o'qilmadi. Qayta urinib ko'ring: tiklangan qaydlar ikki marta qo'shilmaydi.",
    notABackup = "Bu Smart Notes zaxira fayli emas yoki fayl buzilgan.",
    newerBackup = "Bu fayl ilovaning yangiroq versiyasida saqlangan. Avval ilovani yangilang.",
    ok = "Tushunarli"
)

internal val BackupRu = BackupStrings(
    title = "Резервная копия",
    save = "Сохранить в файл",
    saveHint = "Все заметки, фото и голосовые записи в одном файле",
    restore = "Восстановить из файла",
    restoreHint = "Вернёт сохранённые заметки, заметки на телефоне не изменятся",
    working = "Выполняется, не закрывайте приложение...",
    saved = { "Сохранено заметок: $it." },
    savedPrivacy = "Храните файл в надёжном месте: тот, кто его откроет, сможет прочитать ваши заметки.",
    restored = { "Восстановлено заметок: $it." },
    nothingNew = "Новых заметок не добавлено.",
    alreadyHere = { "Уже были на телефоне и не изменены: $it." },
    missingMedia = { "Не удалось получить фото или записи: $it." },
    nothingToSave = "Пока нет заметок для сохранения.",
    saveFailed = "Не удалось сохранить файл. Проверьте, есть ли место на телефоне, и попробуйте ещё раз.",
    restoreFailed = "Файл не прочитан до конца. Попробуйте ещё раз: восстановленные заметки не добавятся дважды.",
    notABackup = "Это не резервная копия Smart Notes, или файл повреждён.",
    newerBackup = "Файл сохранён в более новой версии приложения. Сначала обновите приложение.",
    ok = "Понятно"
)

internal val BackupEn = BackupStrings(
    title = "Backup",
    save = "Save to a file",
    saveHint = "All notes, pictures and recordings in one file",
    restore = "Restore from a file",
    restoreHint = "Brings saved notes back, notes on the phone stay as they are",
    working = "Working, do not close the app...",
    saved = { "Notes saved to the file: $it." },
    savedPrivacy = "Keep the file somewhere safe: anyone who opens it can read your notes.",
    restored = { "Notes restored: $it." },
    nothingNew = "No new notes were added.",
    alreadyHere = { "Already on the phone and left as they are: $it." },
    missingMedia = { "Pictures or recordings that could not be read: $it." },
    nothingToSave = "There are no notes to save yet.",
    saveFailed = "The file could not be saved. Check that the phone has free space and try again.",
    restoreFailed = "The file was not read to the end. Try again: restored notes will not be added twice.",
    notABackup = "This is not a Smart Notes backup, or the file is damaged.",
    newerBackup = "This file was saved by a newer version of the app. Update the app first.",
    ok = "OK"
)
