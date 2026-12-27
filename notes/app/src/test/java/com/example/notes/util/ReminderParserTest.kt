package com.example.notes.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class ReminderParserTest {
    private val zone = TimeZone.getTimeZone("Asia/Tashkent")
    private val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply { timeZone = zone }

    /** Saturday. */
    private val now = format.parse("2026-12-26 10:00")!!.time

    private fun parse(sentence: String) = ReminderParser.parse(sentence, now, zone)
    private fun Long?.shown() = this?.let { format.format(it) }

    private fun check(cases: List<Pair<String, String?>>) {
        val wrong = cases.mapNotNull { (sentence, expected) ->
            val actual = parse(sentence).at.shown()
            if (actual == expected) null else "\n  $sentence -> $actual, expected $expected"
        }
        assertTrue(wrong.joinToString(""), wrong.isEmpty())
    }

    @Test
    fun uzbek() = check(
        listOf(
            "ertaga 9 da dori ichishim kerak" to "2026-12-27 09:00",
            "Ertaga soat to'qqizda onamga qo'ng'iroq qilishim kerak" to "2026-12-27 09:00",
            "ertaga soat toqqizda" to "2026-12-27 09:00",
            "эртага соат тўққизда дори ичиш" to "2026-12-27 09:00",
            "9 da" to "2026-12-26 21:00",
            "bugun kechqurun 8 yarimda" to "2026-12-26 20:30",
            "yarim soatdan keyin choy damlash" to "2026-12-26 10:30",
            "Ikki soatdan keyin dori ichaman" to "2026-12-26 12:00",
            "bir yarim soatdan so'ng" to "2026-12-26 11:30",
            "15 daqiqadan keyin" to "2026-12-26 10:15",
            "chorak kam o'nda" to "2026-12-26 21:45",
            "dushanba 14:00 majlis" to "2026-12-28 14:00",
            "Juma kuni kechqurun uchrashuv bor" to "2027-01-01 19:00",
            "1-yanvar 10 da" to "2027-01-01 10:00",
            "O'n beshinchi yanvarda kredit to'lashim kerak" to "2027-01-15 09:00",
            "3 ta non olish 6 da" to "2026-12-26 18:00",
            "ertaga ertalab yetti yarimda yugurish" to "2026-12-27 07:30",
            "ertaga soat o'n bir o'ttizda" to "2026-12-27 11:30",
            "indinga tushda" to "2026-12-28 13:00",
            "3 kundan keyin soat 5 da" to "2026-12-29 17:00",
            "bugun soat 935 ta dori ichishim kerak" to "2026-12-26 21:35",
            "bugun soat 9u35da dori ichishim kerak" to "2026-12-26 21:35",
            "ertaga 935 da" to "2026-12-27 09:35",
            "soat 1430 da majlis" to "2026-12-26 14:30",
            "935 ta non olish" to null,
            "ertaga ertalab 945 dam olish" to "2026-12-27 09:45",
            "1500 so'm berish" to null,
            "9-maktabga borish" to null,
            "onamga gul olish" to null,
            "2 ta olma va 1 kg guruch" to null
        )
    )

    @Test
    fun russian() = check(
        listOf(
            "Завтра в 9 позвонить маме" to "2026-12-27 09:00",
            "Завтра в половине девятого" to "2026-12-27 08:30",
            "через два часа" to "2026-12-26 12:00",
            "через полчаса выключить плиту" to "2026-12-26 10:30",
            "через час" to "2026-12-26 11:00",
            "сегодня в 7 вечера" to "2026-12-26 19:00",
            "без четверти девять" to "2026-12-26 20:45",
            "послезавтра в обед" to "2026-12-28 13:00",
            "в понедельник в 15:30" to "2026-12-28 15:30",
            "15 января оплатить кредит" to "2027-01-15 09:00",
            "Zavtra bozor" to null,
            "купить 2 литра молока" to null
        )
    )

    @Test
    fun english() = check(
        listOf(
            "remind me to call mom tomorrow at 9" to "2026-12-27 09:00",
            "tomorrow at quarter past five" to "2026-12-27 17:15",
            "in 2 hours" to "2026-12-26 12:00",
            "in half an hour" to "2026-12-26 10:30",
            "on friday at 6pm" to "2027-01-01 18:00",
            "today at 11 am" to "2026-12-26 11:00",
            "day after tomorrow in the evening" to "2026-12-28 19:00",
            "january 15th pay rent" to "2027-01-15 09:00",
            "buy 2 eggs" to null
        )
    )

    @Test
    fun taskKeepsTheRestOfTheSentence() {
        assertEquals("Dori ichishim kerak", parse("ertaga 9 da dori ichishim kerak").task)
        assertEquals("Onamga qo'ng'iroq qilish", parse("Ertaga soat to'qqizda onamga qo'ng'iroq qilish").task)
        assertEquals("Позвонить маме", parse("напомни мне завтра в 9 позвонить маме").task)
        assertEquals("Call mom", parse("remind me to call mom tomorrow at 9").task)
        assertEquals("Uchrashuv bor", parse("Juma kuni kechqurun uchrashuv bor").task)
        assertEquals("3 ta non olish", parse("3 ta non olish 6 da").task)
        assertEquals("Dori ichishim kerak", parse("bugun soat 935 ta dori ichishim kerak").task)
    }

    @Test
    fun anHourWithoutAPartOfDayOffersTheOtherReading() {
        val parsed = parse("ertaga 9 da")
        assertEquals("2026-12-27 21:00", parsed.other.shown())
        assertNull(parse("ertaga kechqurun 9 da").other)
        assertNull(parse("ertaga 09:00").other)
        assertNull(parse("ertaga 18:00").other)
    }

    @Test
    fun aPassedTimeMovesToTomorrowAndSaysSo() {
        val parsed = parse("bugun ertalab 8 da")
        assertEquals("2026-12-27 08:00", parsed.at.shown())
        assertTrue(parsed.movedToTomorrow)
    }
}
