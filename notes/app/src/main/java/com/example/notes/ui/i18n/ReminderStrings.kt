package com.example.notes.ui.i18n

import androidx.compose.runtime.Immutable

/** Reminder texts: picker, list, notification and its channels. */
@Immutable
data class ReminderStrings(
    val title: String,
    val single: String,
    val searchHint: String,
    val emptyHeading: String,
    val emptyBody: String,
    val pickerTitle: String,
    val options: String,
    val alertType: String,
    val notification: String,
    val alarm: String,
    val repeat: String,
    val once: String,
    val daily: String,
    val weekly: String,
    val remove: String,
    val previousMonth: String,
    val nextMonth: String,
    /** "December 2026" above the calendar. */
    val months: List<String>,
    /** "24 December": differs from [months] in Russian. */
    val monthsInDate: List<String>,
    /** Monday first. */
    val weekdays: List<String>,
    val today: String,
    val tomorrow: String,
    val snooze: String,
    val done: String,
    val untitledNote: String,
    val channelNotification: String,
    val channelNotificationDescription: String,
    val channelAlarm: String,
    val channelAlarmDescription: String,
    val inOneHour: String,
    val thisEvening: String,
    val tomorrowMorning: String
)

/** Search texts that were not in [AppStrings] before. */
@Immutable
data class SearchStrings(
    val starred: String,
    val pinned: String,
    val voiceSearch: String,
    val found: (Int) -> String,
    val inNote: String,
    val inNoteHint: String,
    val previous: String,
    val next: String,
    val close: String
)

private val MonthsUz = listOf(
    "Yanvar", "Fevral", "Mart", "Aprel", "May", "Iyun",
    "Iyul", "Avgust", "Sentabr", "Oktabr", "Noyabr", "Dekabr"
)
private val MonthsEn = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)

internal val RemindersUz = ReminderStrings(
    title = "Eslatmalar",
    single = "Eslatma",
    searchHint = "Eslatmalarni qidirish",
    emptyHeading = "Eslatmalar yo'q",
    emptyBody = "Qayd ichidan qo'ng'iroqchani bosib eslatma qo'shing",
    pickerTitle = "Eslatma qo'shish",
    options = "Eslatma sozlamalari",
    alertType = "Ogohlantirish turi",
    notification = "Bildirishnoma",
    alarm = "Budilnik",
    repeat = "Takrorlanish",
    once = "Bir marta",
    daily = "Har kuni",
    weekly = "Har hafta",
    remove = "O'chirish",
    previousMonth = "Oldingi oy",
    nextMonth = "Keyingi oy",
    months = MonthsUz,
    monthsInDate = MonthsUz,
    weekdays = listOf("Du", "Se", "Ch", "Pa", "Ju", "Sh", "Ya"),
    today = "Bugun",
    tomorrow = "Ertaga",
    snooze = "10 daqiqadan keyin",
    done = "Bajarildi",
    untitledNote = "Smart Notes eslatmasi",
    channelNotification = "Eslatmalar (bildirishnoma)",
    channelNotificationDescription = "Qayd uchun belgilangan vaqtda keladigan bildirishnomalar",
    channelAlarm = "Eslatmalar (budilnik)",
    channelAlarmDescription = "Budilnik ovozi bilan chalinadigan muhim eslatmalar",
    inOneHour = "1 soatdan keyin",
    thisEvening = "Bugun 19:00",
    tomorrowMorning = "Ertaga 9:00"
)

internal val RemindersRu = ReminderStrings(
    title = "Напоминания",
    single = "Напоминание",
    searchHint = "Поиск напоминаний",
    emptyHeading = "Напоминаний нет",
    emptyBody = "Откройте заметку и нажмите на колокольчик, чтобы добавить напоминание",
    pickerTitle = "Добавить напоминание",
    options = "Настройки напоминания",
    alertType = "Тип сигнала",
    notification = "Уведомление",
    alarm = "Будильник",
    repeat = "Повтор",
    once = "Один раз",
    daily = "Каждый день",
    weekly = "Каждую неделю",
    remove = "Удалить",
    previousMonth = "Предыдущий месяц",
    nextMonth = "Следующий месяц",
    months = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
    ),
    monthsInDate = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря"
    ),
    weekdays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"),
    today = "Сегодня",
    tomorrow = "Завтра",
    snooze = "Через 10 минут",
    done = "Готово",
    untitledNote = "Напоминание Smart Notes",
    channelNotification = "Напоминания (уведомление)",
    channelNotificationDescription = "Уведомления в назначенное для заметки время",
    channelAlarm = "Напоминания (будильник)",
    channelAlarmDescription = "Важные напоминания со звуком будильника",
    inOneHour = "Через 1 час",
    thisEvening = "Сегодня 19:00",
    tomorrowMorning = "Завтра 9:00"
)

internal val RemindersEn = ReminderStrings(
    title = "Reminders",
    single = "Reminder",
    searchHint = "Search reminders",
    emptyHeading = "No reminders",
    emptyBody = "Open a note and tap the bell to add a reminder",
    pickerTitle = "Add reminder",
    options = "Reminder options",
    alertType = "Alert type",
    notification = "Notification",
    alarm = "Alarm",
    repeat = "Repeat",
    once = "Once",
    daily = "Every day",
    weekly = "Every week",
    remove = "Remove",
    previousMonth = "Previous month",
    nextMonth = "Next month",
    months = MonthsEn,
    monthsInDate = MonthsEn,
    weekdays = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"),
    today = "Today",
    tomorrow = "Tomorrow",
    snooze = "In 10 minutes",
    done = "Done",
    untitledNote = "Smart Notes reminder",
    channelNotification = "Reminders (notification)",
    channelNotificationDescription = "Notifications at the time you set for a note",
    channelAlarm = "Reminders (alarm)",
    channelAlarmDescription = "Important reminders with an alarm sound",
    inOneHour = "In 1 hour",
    thisEvening = "Today 19:00",
    tomorrowMorning = "Tomorrow 9:00"
)

internal val SearchUz = SearchStrings(
    starred = "Saralangan",
    pinned = "Qadalgan",
    voiceSearch = "Ovozli qidiruv",
    found = { "$it ta qayd topildi" },
    inNote = "Qayd ichida qidirish",
    inNoteHint = "Qayd ichida qidirish...",
    previous = "Oldingi",
    next = "Keyingi",
    close = "Yopish"
)

internal val SearchRu = SearchStrings(
    starred = "Избранные",
    pinned = "Закреплённые",
    voiceSearch = "Голосовой поиск",
    found = { "Найдено заметок: $it" },
    inNote = "Поиск в заметке",
    inNoteHint = "Поиск в заметке...",
    previous = "Предыдущее",
    next = "Следующее",
    close = "Закрыть"
)

internal val SearchEn = SearchStrings(
    starred = "Starred",
    pinned = "Pinned",
    voiceSearch = "Voice search",
    found = { if (it == 1) "1 note found" else "$it notes found" },
    inNote = "Search in note",
    inNoteHint = "Search in note...",
    previous = "Previous",
    next = "Next",
    close = "Close"
)
