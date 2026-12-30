package com.example.notes.util

import com.example.notes.alarm.NoteAlarmScheduler
import java.util.Calendar
import java.util.TimeZone

/** What was understood from a spoken or typed reminder. */
data class ParsedReminder(
    /** The sentence without the words that gave the time. */
    val task: String,
    /** Null when the sentence names no time. */
    val at: Long?,
    /** The other reading of an hour such as "at five": 05:00 or 17:00. */
    val other: Long? = null,
    /** The named time had already passed today, so tomorrow was taken. */
    val movedToTomorrow: Boolean = false,
    /** Only a day was named, so the hour was chosen here. */
    val assumedHour: Boolean = false,
    /** One of the NoteAlarmScheduler.REPEAT_* rules: "every day", "har oy". */
    val repeat: String = NoteAlarmScheduler.REPEAT_NONE
)

/**
 * Finds the time in a sentence, on the phone, in Uzbek (Latin or Cyrillic),
 * Russian and English. Every word is first turned into a [Token], so that one
 * set of rules serves all three languages.
 */
object ReminderParser {

    private enum class Kind {
        WORD, NUMBER, CLOCK, COMPACT, ORDINAL,
        TODAY, TOMORROW, DAY_AFTER, WEEKDAY, MONTH, NEXT,
        MINUTE, HOUR, DAY, WEEK,
        AFTER, BEFORE_UNIT, AT,
        HALF, QUARTER, PAST, TO, WITHOUT,
        MORNING, NOON, AFTERNOON, EVENING, NIGHT, AM, PM,
        EVERY, DAILY, WEEKLY, MONTHLY, MONTH_UNIT, DATE
    }

    private class Token(
        val kind: Kind,
        val value: Int = 0,
        /** Uzbek "da"/"ga" on a number: "9 da" is a time, "9 ta" is not. */
        val timeSuffix: Boolean = false,
        /** Index of the spoken word this came from. */
        val word: Int = 0,
        val text: String = ""
    )

    fun parse(sentence: String, now: Long, zone: TimeZone = TimeZone.getDefault()): ParsedReminder {
        val words = joinEndings(sentence.trim().split(Regex("\\s+")).filter { it.isNotEmpty() })
        val tokens = tokenize(words)
        val used = HashSet<Int>()
        val found = find(tokens, used, now, zone)
        return found.copy(task = task(words, tokens, used))
    }

    // ── Words ─────────────────────────────────────────────────────────────

    /** The recogniser may write "9 da" apart; the ending belongs to the number. */
    private fun joinEndings(words: List<String>): List<String> {
        val out = ArrayList<String>()
        for (word in words) {
            val bare = word.lowercase().trim { !it.isLetterOrDigit() }
            val previous = out.lastOrNull()
            if (bare in listOf("da", "ga", "да", "га") && previous != null && previous.last().isLetterOrDigit()) {
                out[out.lastIndex] = previous + word
            } else {
                out += word
            }
        }
        return out
    }

    private val apostrophes = Regex("['`´ʹʻʼ‘’′]")

    private val cyrillicToLatin = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'ғ' to "g", 'д' to "d", 'е' to "e", 'ё' to "yo",
        'ж' to "j", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'қ' to "q", 'л' to "l", 'м' to "m",
        'н' to "n", 'о' to "o", 'ў' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u",
        'ф' to "f", 'х' to "x", 'ҳ' to "h", 'ц' to "ts", 'ч' to "ch", 'ш' to "sh", 'щ' to "sh", 'ъ' to "",
        'ы' to "i", 'ь' to "", 'э' to "e", 'ю' to "yu", 'я' to "ya"
    )

    private fun entries(kind: Kind, vararg words: String) = words.map { it to listOf(Token(kind)) }
    private fun numbered(kind: Kind, vararg words: Pair<String, Int>) =
        words.map { (word, value) -> word to listOf(Token(kind, value)) }

    /** Russian and English, matched as said. */
    private val lexicon: Map<String, List<Token>> = buildMap {
        putAll(entries(Kind.TODAY, "сегодня", "today"))
        putAll(entries(Kind.TOMORROW, "завтра", "tomorrow"))
        putAll(entries(Kind.DAY_AFTER, "послезавтра"))
        putAll(entries(Kind.MINUTE, "минута", "минуту", "минуты", "минут", "мин", "minute", "minutes", "min", "mins"))
        putAll(entries(Kind.HOUR, "час", "часа", "часов", "часу", "hour", "hours", "oclock"))
        putAll(entries(Kind.DAY, "день", "дня", "дней", "day", "days"))
        putAll(entries(Kind.WEEK, "неделя", "неделю", "недели", "недель", "week", "weeks"))
        putAll(entries(Kind.AFTER, "через", "in", "after"))
        putAll(entries(Kind.AT, "в", "во", "на", "к", "at"))
        putAll(entries(Kind.NEXT, "следующий", "следующую", "следующее", "next"))
        putAll(entries(Kind.HALF, "пол", "половина", "половине", "половину", "half"))
        putAll(entries(Kind.QUARTER, "четверть", "четверти", "quarter"))
        putAll(entries(Kind.PAST, "past"))
        putAll(entries(Kind.TO, "to"))
        putAll(entries(Kind.WITHOUT, "без"))
        putAll(entries(Kind.MORNING, "утра", "утром", "morning"))
        putAll(entries(Kind.NOON, "обед", "обеда", "обеде", "полдень", "noon", "lunch"))
        putAll(entries(Kind.AFTERNOON, "днем", "днём", "afternoon"))
        putAll(entries(Kind.EVENING, "вечера", "вечером", "вечер", "evening", "tonight"))
        putAll(entries(Kind.NIGHT, "ночи", "ночью", "night"))
        putAll(entries(Kind.AM, "am", "a.m"))
        putAll(entries(Kind.PM, "pm", "p.m"))
        putAll(entries(Kind.EVERY, "каждый", "каждую", "каждое", "каждые", "every", "each"))
        putAll(entries(Kind.DAILY, "ежедневно", "daily"))
        putAll(entries(Kind.WEEKLY, "еженедельно"))
        putAll(entries(Kind.MONTHLY, "ежемесячно"))
        putAll(entries(Kind.MONTH_UNIT, "месяц", "месяца", "месяце", "month"))
        putAll(entries(Kind.DATE, "число", "числа"))
        put("полчаса", listOf(Token(Kind.HALF), Token(Kind.HOUR)))
        put("полтора", listOf(Token(Kind.NUMBER, 1), Token(Kind.HALF)))

        putAll(
            numbered(
                Kind.NUMBER,
                "ноль" to 0, "один" to 1, "одну" to 1, "одна" to 1, "два" to 2, "две" to 2, "три" to 3,
                "четыре" to 4, "пять" to 5, "шесть" to 6, "семь" to 7, "восемь" to 8, "девять" to 9,
                "десять" to 10, "одиннадцать" to 11, "двенадцать" to 12, "тринадцать" to 13,
                "четырнадцать" to 14, "пятнадцать" to 15, "шестнадцать" to 16, "семнадцать" to 17,
                "восемнадцать" to 18, "девятнадцать" to 19, "двадцать" to 20, "тридцать" to 30,
                "сорок" to 40, "пятьдесят" to 50,
                "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7,
                "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12, "fifteen" to 15,
                "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50
            )
        )
        putAll(
            numbered(
                Kind.ORDINAL,
                "первого" to 1, "второго" to 2, "третьего" to 3, "четвертого" to 4, "четвёртого" to 4,
                "пятого" to 5, "шестого" to 6, "седьмого" to 7, "восьмого" to 8, "девятого" to 9,
                "десятого" to 10, "одиннадцатого" to 11, "двенадцатого" to 12, "пятнадцатого" to 15,
                "двадцатого" to 20, "двадцать пятого" to 25, "первое" to 1
            )
        )
        putAll(
            numbered(
                Kind.WEEKDAY,
                "понедельник" to Calendar.MONDAY, "вторник" to Calendar.TUESDAY, "среду" to Calendar.WEDNESDAY,
                "среда" to Calendar.WEDNESDAY, "четверг" to Calendar.THURSDAY, "пятницу" to Calendar.FRIDAY,
                "пятница" to Calendar.FRIDAY, "субботу" to Calendar.SATURDAY, "суббота" to Calendar.SATURDAY,
                "воскресенье" to Calendar.SUNDAY,
                "monday" to Calendar.MONDAY, "tuesday" to Calendar.TUESDAY, "wednesday" to Calendar.WEDNESDAY,
                "thursday" to Calendar.THURSDAY, "friday" to Calendar.FRIDAY, "saturday" to Calendar.SATURDAY,
                "sunday" to Calendar.SUNDAY
            )
        )
        val months = listOf(
            listOf("января", "january"), listOf("февраля", "february"), listOf("марта", "march"),
            listOf("апреля", "april"), listOf("мая", "may"), listOf("июня", "june"), listOf("июля", "july"),
            listOf("августа", "august"), listOf("сентября", "september"), listOf("октября", "october"),
            listOf("ноября", "november"), listOf("декабря", "december")
        )
        months.forEachIndexed { index, names -> names.forEach { put(it, listOf(Token(Kind.MONTH, index))) } }
    }

    private val uzNumbers = mapOf(
        "bir" to 1, "ikki" to 2, "uch" to 3, "tort" to 4, "besh" to 5, "olti" to 6, "yetti" to 7,
        "sakkiz" to 8, "toqqiz" to 9, "on" to 10, "yigirma" to 20, "ottiz" to 30, "qirq" to 40, "ellik" to 50,
        "onbir" to 11, "onikki" to 12
    )

    private val uzMonths = listOf(
        "yanvar", "fevral", "mart", "aprel", "may", "iyun", "iyul", "avgust",
        "sentabr", "oktabr", "noyabr", "dekabr"
    )

    private val uzWeekdays = mapOf(
        "dushanba" to Calendar.MONDAY, "seshanba" to Calendar.TUESDAY, "chorshanba" to Calendar.WEDNESDAY,
        "payshanba" to Calendar.THURSDAY, "juma" to Calendar.FRIDAY, "shanba" to Calendar.SATURDAY,
        "yakshanba" to Calendar.SUNDAY
    )

    private val uzCaseEndings = listOf("larida", "larda", "lari", "dan", "da", "ga", "ni", "si", "i")

    /** Uzbek, matched on the Latin spelling without apostrophes. */
    private fun uzbek(word: String): List<Token>? {
        fun one(kind: Kind, value: Int = 0, suffix: Boolean = false) = listOf(Token(kind, value, suffix))
        when (word) {
            "bugun", "bugunga" -> return one(Kind.TODAY)
            "ertaga", "erta" -> return one(Kind.TOMORROW)
            "indin", "indinga" -> return one(Kind.DAY_AFTER)
            "keyingi", "kelasi" -> return one(Kind.NEXT)
            "keyin", "song" -> return one(Kind.BEFORE_UNIT)
            "yarim", "yarimda", "yarimga" -> return one(Kind.HALF, suffix = word != "yarim")
            "chorak" -> return one(Kind.QUARTER)
            "kam" -> return one(Kind.WITHOUT)
            "ertalab", "ertalabki", "tongda", "sahar", "saharda" -> return one(Kind.MORNING)
            "tushda", "tushlikda", "peshin", "peshinda" -> return one(Kind.NOON)
            "tushdan" -> return one(Kind.AFTERNOON)
            "kechqurun", "kechki", "kechda", "oqshom", "oqshomda" -> return one(Kind.EVENING)
            "kechasi", "tunda", "tungi" -> return one(Kind.NIGHT)
            "soat", "soatlar", "soatda", "soatdan" -> return one(Kind.HOUR)
            "daqiqa", "daqiqadan", "daqiqada", "minut", "minutdan", "minutda" -> return one(Kind.MINUTE)
            "kun", "kundan", "kuni" -> return one(Kind.DAY)
            "hafta", "haftadan", "haftada" -> return one(Kind.WEEK)
            "har" -> return one(Kind.EVERY)
            "oy", "oyda", "oyning" -> return one(Kind.MONTH_UNIT)
            "sana", "sanada", "sanasi", "sanasida", "sanaga", "sanasiga" -> return one(Kind.DATE)
        }
        // Weekdays and months carry endings: "jumada", "yanvarda".
        val stems = listOf(word) + uzCaseEndings.filter { word.endsWith(it) }.map { word.removeSuffix(it) }
        stems.firstNotNullOfOrNull { uzWeekdays[it] }?.let { return one(Kind.WEEKDAY, it) }
        stems.firstOrNull { it in uzMonths }?.let { return one(Kind.MONTH, uzMonths.indexOf(it)) }
        // Numbers: "toqqiz", "toqqizda", "beshinchi", "onlarda".
        uzNumbers[word]?.let { return one(Kind.NUMBER, it) }
        for (ending in listOf("inchida", "nchida", "inchi", "nchi")) {
            uzNumbers[word.removeSuffix(ending)]?.takeIf { word.endsWith(ending) }
                ?.let { return one(Kind.ORDINAL, it) }
        }
        for (ending in listOf("larda", "da", "ga")) {
            uzNumbers[word.removeSuffix(ending)]?.takeIf { word.endsWith(ending) }
                ?.let { return one(Kind.NUMBER, it, suffix = true) }
        }
        return null
    }

    /** "9u35da", "9 u 35" without spaces: nine thirty-five. */
    private val hourU = Regex("""^(\d{1,2})(u|yu|у|ю)(\d{2})(-?(da|ga|да|га))?$""")
    /** The recogniser writes "9:35" as "935". */
    private val compact = Regex("""^(\d{1,2})(\d{2})(-?(da|ga|да|га))?$""")
    private val clock = Regex("""^(\d{1,2})[:.](\d{2})(-?(da|ga|да|га))?$""")
    private val digits = Regex("""^(\d{1,2})(-?(da|ga|да|га|larda))?$""")
    private val ordinalDigits = Regex("""^(\d{1,2})-?(inchi|nchi|chi|инчи|нчи|st|nd|rd|th|го|е)(da|да)?$""")
    private val dayMonth = Regex("""^(\d{1,2})-(.+)$""")
    private val gluedAmPm = Regex("""^(\d{1,2})(am|pm)$""")

    private fun tokenize(words: List<String>): List<Token> {
        val out = ArrayList<Token>()
        words.forEachIndexed { index, raw ->
            val word = raw.lowercase().replace(apostrophes, "")
                .trim { !it.isLetterOrDigit() }
            // "on" is English before a day or a month, and Uzbek "o'n" (ten) otherwise.
            val next = words.getOrNull(index + 1)?.lowercase()?.trim { !it.isLetterOrDigit() }
            val englishOn = raw.lowercase() == "on" &&
                lexicon[next]?.first()?.kind.let { it == Kind.WEEKDAY || it == Kind.MONTH }
            for (token in if (englishOn) listOf(Token(Kind.AT)) else read(word)) {
                out += Token(token.kind, token.value, token.timeSuffix, index, word)
            }
        }
        return out
    }

    private fun read(word: String): List<Token> {
        fun one(kind: Kind, value: Int = 0, suffix: Boolean = false) = listOf(Token(kind, value, suffix))
        hourU.matchEntire(word)?.let {
            val hour = it.groupValues[1].toInt()
            val minute = it.groupValues[3].toInt()
            if (hour > 23 || minute > 59) return one(Kind.WORD)
            return one(Kind.CLOCK, hour * 60 + minute)
        }
        compact.matchEntire(word)?.let {
            val hour = it.groupValues[1].toInt()
            val minute = it.groupValues[2].toInt()
            if (hour > 23 || minute > 59) return one(Kind.WORD)
            // Also a price or a quantity, so it needs "soat" or "ertalab" before it, or "da" after it.
            return one(Kind.COMPACT, hour * 60 + minute, suffix = it.groupValues[3].isNotEmpty())
        }
        clock.matchEntire(word)?.let {
            val hour = it.groupValues[1].toInt()
            val minute = it.groupValues[2].toInt()
            if (hour > 23 || minute > 59) return one(Kind.WORD)
            // A leading zero ("09:00") settles which half of the day is meant.
            return one(Kind.CLOCK, hour * 60 + minute, suffix = it.groupValues[1].startsWith("0"))
        }
        digits.matchEntire(word)?.let {
            return one(Kind.NUMBER, it.groupValues[1].toInt(), it.groupValues[2].isNotEmpty())
        }
        gluedAmPm.matchEntire(word)?.let {
            return listOf(
                Token(Kind.NUMBER, it.groupValues[1].toInt()),
                Token(if (it.groupValues[2] == "am") Kind.AM else Kind.PM)
            )
        }
        ordinalDigits.matchEntire(word)?.let { return one(Kind.ORDINAL, it.groupValues[1].toInt()) }
        // "1-yanvarda"
        dayMonth.matchEntire(word)?.let {
            val month = read(it.groupValues[2])
            if (month.single().kind == Kind.MONTH || month.single().kind == Kind.DATE) {
                return listOf(Token(Kind.NUMBER, it.groupValues[1].toInt())) + month
            }
        }
        lexicon[word]?.let { return it }
        val latin = buildString { word.forEach { append(cyrillicToLatin[it] ?: it.toString()) } }
        return uzbek(latin) ?: one(Kind.WORD)
    }

    // ── Rules ─────────────────────────────────────────────────────────────

    private class Time(val hour: Int, val minute: Int, val ambiguous: Boolean)

    private fun find(tokens: List<Token>, used: MutableSet<Int>, now: Long, zone: TimeZone): ParsedReminder {
        fun at(i: Int) = tokens.getOrNull(i)
        fun kind(i: Int) = at(i)?.kind
        fun take(from: Int, to: Int) {
            for (i in from..to) at(i)?.let { used += it.word }
        }

        /** A number that may be two words: "yigirma besh", "on bir da". */
        fun number(i: Int): Pair<Token, Int>? {
            val first = at(i)?.takeIf { it.kind == Kind.NUMBER || it.kind == Kind.ORDINAL } ?: return null
            val second = at(i + 1)
            val joins = first.kind == Kind.NUMBER && !first.timeSuffix && first.value in listOf(10, 20, 30, 40, 50) &&
                second != null && (second.kind == Kind.NUMBER || second.kind == Kind.ORDINAL) &&
                second.value in 1..9 && second.word != first.word
            return if (joins) {
                Token(second!!.kind, first.value + second.value, second.timeSuffix, second.word) to i + 1
            } else {
                first to i
            }
        }

        val calendar = Calendar.getInstance(zone).apply {
            timeInMillis = now
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = calendar.timeInMillis

        // 0. "har oy", "каждый день", "every monday".
        var repeat = NoteAlarmScheduler.REPEAT_NONE
        for (index in tokens.indices) {
            when (tokens[index].kind) {
                Kind.DAILY -> repeat = NoteAlarmScheduler.REPEAT_DAILY
                Kind.WEEKLY -> repeat = NoteAlarmScheduler.REPEAT_WEEKLY
                Kind.MONTHLY -> repeat = NoteAlarmScheduler.REPEAT_MONTHLY
                Kind.EVERY -> when (kind(index + 1)) {
                    Kind.DAY -> repeat = NoteAlarmScheduler.REPEAT_DAILY
                    Kind.WEEK -> repeat = NoteAlarmScheduler.REPEAT_WEEKLY
                    Kind.MONTH_UNIT -> repeat = NoteAlarmScheduler.REPEAT_MONTHLY
                    // The weekday and the part of the day stay, to be read below.
                    Kind.WEEKDAY -> {
                        repeat = NoteAlarmScheduler.REPEAT_WEEKLY
                        take(index, index)
                        continue
                    }
                    Kind.MORNING, Kind.EVENING, Kind.NIGHT -> {
                        repeat = NoteAlarmScheduler.REPEAT_DAILY
                        take(index, index)
                        continue
                    }
                    else -> continue
                }
                else -> continue
            }
            take(index, if (tokens[index].kind == Kind.EVERY) index + 1 else index)
        }

        // 1. "2 soatdan keyin", "через 2 часа", "in 2 hours".
        var shiftMinutes = 0
        var shiftDays = 0
        var i = 0
        while (i < tokens.size) {
            val prefix = kind(i) == Kind.AFTER
            var j = if (prefix) i + 1 else i
            var count = 0.0
            var counted = false
            number(j)?.let { (token, end) ->
                count = token.value.toDouble()
                j = end + 1
                counted = true
            }
            if (kind(j) == Kind.HALF) {
                count += 0.5
                j++
                counted = true
            }
            // "in half an hour", "in an hour"
            while (at(j)?.text in listOf("a", "an")) j++
            val unit = kind(j)
            val isUnit = unit == Kind.MINUTE || unit == Kind.HOUR || unit == Kind.DAY || unit == Kind.WEEK
            val suffixAfter = kind(j + 1) == Kind.BEFORE_UNIT
            if (isUnit && (prefix || (suffixAfter && counted))) {
                if (!counted) count = 1.0
                when (unit) {
                    Kind.MINUTE -> shiftMinutes += count.toInt()
                    Kind.HOUR -> shiftMinutes += (count * 60).toInt()
                    Kind.DAY -> shiftDays += count.toInt()
                    else -> shiftDays += count.toInt() * 7
                }
                val end = if (suffixAfter) j + 1 else j
                take(i, end)
                i = end + 1
            } else {
                i++
            }
        }
        if (shiftMinutes > 0) {
            calendar.add(Calendar.MINUTE, shiftMinutes)
            calendar.add(Calendar.DAY_OF_YEAR, shiftDays)
            return ParsedReminder("", calendar.timeInMillis, repeat = ruleFor(repeat, calendar))
        }

        // 2. The day.
        var dayGiven = false
        var todayNamed = false
        var weekdayNamed = false
        var dateNamed = false
        fun free(index: Int) = at(index)?.let { it.word !in used } == true

        for (index in tokens.indices) {
            if (!free(index)) continue
            val token = tokens[index]
            when (token.kind) {
                Kind.TODAY -> {
                    todayNamed = true
                    dayGiven = true
                }
                Kind.TOMORROW -> {
                    // "day after tomorrow"
                    val after = kind(index - 1) == Kind.AFTER && kind(index - 2) == Kind.DAY
                    shiftDays += if (after) 2 else 1
                    if (after) take(index - 2, index - 1)
                    dayGiven = true
                }
                Kind.DAY_AFTER -> {
                    shiftDays += 2
                    dayGiven = true
                }
                Kind.WEEKDAY -> {
                    var ahead = (token.value - calendar.get(Calendar.DAY_OF_WEEK) + 7) % 7
                    if (kind(index - 1) == Kind.NEXT) {
                        if (ahead == 0) ahead = 7
                        take(index - 1, index - 1)
                    }
                    shiftDays += ahead
                    weekdayNamed = true
                    dayGiven = true
                    // "juma kuni"
                    if (kind(index + 1) == Kind.DAY) take(index + 1, index + 1)
                    if (kind(index - 1) == Kind.AT) take(index - 1, index - 1)
                }
                Kind.MONTH -> {
                    // "15 yanvar", "on beshinchi yanvarda", "january 15"
                    var day: Int? = null
                    var from = index
                    var to = index
                    val before = at(index - 1)
                    if (before != null && (before.kind == Kind.NUMBER || before.kind == Kind.ORDINAL)) {
                        day = before.value
                        from = index - 1
                        val tens = at(index - 2)
                        if (tens?.kind == Kind.NUMBER && tens.value in listOf(10, 20, 30) && before.value < 10) {
                            day += tens.value
                            from = index - 2
                        }
                    } else {
                        number(index + 1)?.let { (n, end) ->
                            day = n.value
                            to = end
                        }
                    }
                    val wanted = day ?: continue
                    val date = (calendar.clone() as Calendar).apply {
                        set(Calendar.DAY_OF_MONTH, 1)
                        set(Calendar.MONTH, token.value)
                    }
                    if (wanted !in 1..date.getActualMaximum(Calendar.DAY_OF_MONTH)) continue
                    calendar.set(Calendar.DAY_OF_MONTH, 1)
                    calendar.set(Calendar.MONTH, token.value)
                    calendar.set(Calendar.DAY_OF_MONTH, wanted)
                    dateNamed = true
                    dayGiven = true
                    take(from, to)
                    if (kind(from - 1) == Kind.AT) take(from - 1, from - 1)
                }
                else -> continue
            }
            if (token.kind != Kind.MONTH) take(index, index)
        }

        // "5-sanada", "5 числа", "every month on the 5th".
        var monthDay: Int? = null
        fun setMonthDay(day: Int) {
            calendar.set(Calendar.DAY_OF_MONTH, minOf(day, calendar.getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        if (!dateNamed) {
            for (index in tokens.indices) {
                val token = tokens[index]
                val marked = token.kind == Kind.DATE
                val ordinal = token.kind == Kind.ORDINAL && repeat == NoteAlarmScheduler.REPEAT_MONTHLY &&
                    kind(index + 1) != Kind.DATE
                if (!(marked && free(index)) && !(ordinal && free(index))) continue
                val last = if (marked) index - 1 else index
                val number = at(last)?.takeIf { it.kind == Kind.NUMBER || it.kind == Kind.ORDINAL } ?: continue
                var day = number.value
                var from = last
                val tens = at(last - 1)
                if (tens?.kind == Kind.NUMBER && tens.value in listOf(10, 20, 30) && day < 10 &&
                    tens.word != number.word
                ) {
                    day += tens.value
                    from = last - 1
                }
                if (day !in 1..31) continue
                take(from, index)
                while (kind(from - 1) == Kind.AT || at(from - 1)?.text in listOf("the", "on")) {
                    from--
                    take(from, from)
                }
                var nextMonth = false
                if (kind(from - 1) == Kind.MONTH_UNIT) {
                    take(from - 1, from - 1)
                    if (kind(from - 2) == Kind.NEXT) {
                        take(from - 2, from - 2)
                        nextMonth = true
                    }
                }
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                if (nextMonth) calendar.add(Calendar.MONTH, 1)
                // A month too short for it is skipped, unless this repeats every month.
                if (repeat != NoteAlarmScheduler.REPEAT_MONTHLY &&
                    day > calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
                ) {
                    calendar.add(Calendar.MONTH, 1)
                }
                setMonthDay(day)
                monthDay = day
                dayGiven = true
                break
            }
        }

        // 3. The part of the day.
        var part: Kind? = null
        // Marked used only after the hour is read: "6pm" is one word.
        val partWords = HashSet<Int>()
        fun takePart(from: Int, to: Int = from) {
            for (j in from..to) at(j)?.let { partWords += it.word }
        }
        for (index in tokens.indices) {
            val k = tokens[index].kind
            if (k == Kind.MORNING || k == Kind.NOON || k == Kind.AFTERNOON || k == Kind.EVENING ||
                k == Kind.NIGHT || k == Kind.AM || k == Kind.PM
            ) {
                part = k
                takePart(index, index)
                // "tushdan keyin", "in the evening", "this evening"
                if (kind(index + 1) == Kind.BEFORE_UNIT) takePart(index + 1, index + 1)
                if (at(index - 1)?.text in listOf("the", "this")) {
                    takePart(index - 1, index - 1)
                    if (kind(index - 2) == Kind.AFTER || kind(index - 2) == Kind.AT) takePart(index - 2, index - 2)
                }
            }
        }

        // 4. The hour.
        val time = hour(tokens, used, ::number, part)
        used += partWords

        if (time == null && part == null && !dayGiven && shiftDays == 0) {
            return ParsedReminder("", null, repeat = ruleFor(repeat, calendar))
        }

        calendar.add(Calendar.DAY_OF_YEAR, shiftDays)

        var hour: Int
        var minute = 0
        var ambiguous = false
        var assumed = false
        if (time != null) {
            hour = time.hour
            minute = time.minute
            ambiguous = time.ambiguous && part == null
            when (part) {
                Kind.AFTERNOON, Kind.NOON, Kind.EVENING, Kind.PM -> if (hour in 1..11) hour += 12
                Kind.NIGHT -> if (hour in 6..11) hour += 12 else if (hour == 12) hour = 0
                Kind.MORNING, Kind.AM -> if (hour == 12) hour = 0
                else -> Unit
            }
        } else {
            hour = when (part) {
                Kind.NOON -> 13
                Kind.AFTERNOON -> 15
                Kind.EVENING, Kind.PM -> 19
                Kind.NIGHT -> 22
                else -> 9
            }
            assumed = true
        }

        fun millis(h: Int): Long = (calendar.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, minute)
        }.timeInMillis

        var other: Int? = null
        if (ambiguous && hour in 1..12) {
            val morning = hour % 12
            val evening = morning + 12
            val noDay = !dayGiven && shiftDays == 0
            hour = if (noDay || todayNamed) {
                // The nearest of the two that is still ahead.
                listOf(morning, evening).firstOrNull { millis(it) > start }
                    ?: if (hour in 7..11) morning else evening
            } else {
                if (hour in 7..11) morning else evening
            }
            other = if (hour == morning) evening else morning
        }

        var result = millis(hour)
        var moved = false
        if (result <= start) {
            moved = true
            when {
                dateNamed -> {
                    calendar.add(Calendar.YEAR, 1)
                    moved = false
                }
                weekdayNamed -> {
                    calendar.add(Calendar.DAY_OF_YEAR, 7)
                    moved = false
                }
                monthDay != null -> {
                    calendar.set(Calendar.DAY_OF_MONTH, 1)
                    calendar.add(Calendar.MONTH, 1)
                    monthDay?.let { setMonthDay(it) }
                    moved = false
                }
                else -> calendar.add(Calendar.DAY_OF_YEAR, 1)
            }
            result = millis(hour)
        }
        val otherMillis = other?.let { millis(it) }?.takeIf { it > start }
        return ParsedReminder("", result, otherMillis, moved, assumed, ruleFor(repeat, calendar, monthDay))
    }

    private fun ruleFor(repeat: String, calendar: Calendar, monthDay: Int? = null): String =
        if (repeat == NoteAlarmScheduler.REPEAT_MONTHLY) {
            NoteAlarmScheduler.monthly(monthDay ?: calendar.get(Calendar.DAY_OF_MONTH))
        } else {
            repeat
        }

    private fun hour(
        tokens: List<Token>,
        used: MutableSet<Int>,
        number: (Int) -> Pair<Token, Int>?,
        part: Kind?
    ): Time? {
        fun at(i: Int) = tokens.getOrNull(i)?.takeIf { it.word !in used }
        fun kind(i: Int) = at(i)?.kind
        fun take(from: Int, to: Int) {
            for (i in from..to) tokens.getOrNull(i)?.let { used += it.word }
        }

        /** Words around the hour that belong to it: "soat", "в", "at". */
        fun takeLead(i: Int) {
            var j = i - 1
            while (kind(j) == Kind.AT || kind(j) == Kind.HOUR) {
                take(j, j)
                j--
            }
        }

        fun time(hour: Int, minute: Int, from: Int, to: Int, exact: Boolean = false): Time {
            take(from, to)
            takeLead(from)
            return Time(hour, minute, ambiguous = !exact && hour in 1..12)
        }

        for (i in tokens.indices) {
            val token = at(i) ?: continue
            when (token.kind) {
                Kind.CLOCK -> return time(token.value / 60, token.value % 60, i, i, exact = token.timeSuffix)

                Kind.COMPACT -> {
                    val lead = kind(i - 1)
                    val afterPart = lead == Kind.MORNING || lead == Kind.EVENING || lead == Kind.NIGHT
                    if (token.timeSuffix || afterPart || lead == Kind.AT || lead == Kind.HOUR) {
                        // "soat 935 ta": a misheard "da".
                        val end = if (tokens.getOrNull(i + 1)?.text in listOf("ta", "та")) i + 1 else i
                        return time(token.value / 60, token.value % 60, i, end)
                    }
                }

                // "half past five", "quarter past five", "quarter to six"
                Kind.HALF, Kind.QUARTER -> {
                    val minutes = if (token.kind == Kind.HALF) 30 else 15
                    val link = kind(i + 1)
                    if (link == Kind.PAST || link == Kind.TO) {
                        val (n, end) = number(i + 2) ?: continue
                        if (n.value !in 1..12) continue
                        return if (link == Kind.PAST) {
                            time(n.value, minutes, i, end)
                        } else {
                            time(if (n.value == 1) 12 else n.value - 1, 60 - minutes, i, end)
                        }
                    }
                    // "в половине девятого" is 8:30
                    val next = at(i + 1)
                    if (token.kind == Kind.HALF && next?.kind == Kind.ORDINAL && next.value in 1..12) {
                        return time(if (next.value == 1) 12 else next.value - 1, 30, i, i + 1)
                    }
                    // "chorak kam o'nda" is 9:45
                    if (token.kind == Kind.QUARTER && kind(i + 1) == Kind.WITHOUT) {
                        val (n, end) = number(i + 2) ?: continue
                        if (n.value !in 1..12) continue
                        return time(if (n.value == 1) 12 else n.value - 1, 45, i, end)
                    }
                }

                // "без четверти девять" is 8:45
                Kind.WITHOUT -> {
                    if (kind(i + 1) == Kind.QUARTER) {
                        val (n, end) = number(i + 2) ?: continue
                        if (n.value !in 1..12) continue
                        return time(if (n.value == 1) 12 else n.value - 1, 45, i, end)
                    }
                }

                Kind.NUMBER -> {
                    val (n, end) = number(i) ?: continue
                    if (n.value > 23) continue
                    // "sakkiz yarimda" is 8:30
                    if (kind(end + 1) == Kind.HALF) return time(n.value, 30, i, end + 1)

                    var last = end
                    var minute = 0
                    var suffix = n.timeSuffix
                    var hourWordAfter = false
                    if (kind(last + 1) == Kind.HOUR && kind(last + 2) != Kind.BEFORE_UNIT) {
                        last++
                        hourWordAfter = true
                    }
                    number(last + 1)?.let { (m, mEnd) ->
                        val saidAsMinutes = kind(mEnd + 1) == Kind.MINUTE
                        if (!suffix && m.value in 0..59 && (m.value >= 10 || saidAsMinutes)) {
                            minute = m.value
                            suffix = m.timeSuffix
                            last = if (saidAsMinutes) mEnd + 1 else mEnd
                        }
                    }
                    val lead = kind(i - 1)
                    val partNear = part != null && (tokens.getOrNull(i - 1)?.kind == part ||
                        tokens.getOrNull(last + 1)?.kind == part)
                    // A bare number is a time only when something says so.
                    if (suffix || hourWordAfter || partNear || lead == Kind.AT || lead == Kind.HOUR) {
                        return time(n.value, minute, i, last)
                    }
                }

                // "в час дня"
                Kind.HOUR -> if (kind(i - 1) == Kind.AT && number(i + 1) == null) return time(1, 0, i, i)

                else -> continue
            }
        }
        return null
    }

    // ── What is left ──────────────────────────────────────────────────────

    private val requestWords = setOf(
        "eslat", "eslatgin", "eslating", "eslatib", "qoy", "qoying", "qoygin", "menga",
        "эслат", "эслатиб", "қўй", "менга",
        "напомни", "напомните", "напомнить", "мне",
        "remind"
    )

    private fun task(words: List<String>, tokens: List<Token>, used: Set<Int>): String {
        val asked = words.indices.filter { i ->
            words[i].lowercase().replace(apostrophes, "").trim { !it.isLetterOrDigit() } in requestWords
        }.toSet()
        // "remind me to call" keeps only "call".
        val english = asked.flatMap { i ->
            val next = words.getOrNull(i + 1)?.lowercase()
            val after = words.getOrNull(i + 2)?.lowercase()
            if (words[i].lowercase() == "remind" && next == "me") {
                if (after == "to") listOf(i + 1, i + 2) else listOf(i + 1)
            } else emptyList()
        }
        val kept = words.indices.filter { it !in used && it !in asked && it !in english }
        return kept.joinToString(" ") { words[it] }
            .trim { !it.isLetterOrDigit() && it != ')' && it != '"' }
            .replaceFirstChar { it.uppercase() }
    }
}
