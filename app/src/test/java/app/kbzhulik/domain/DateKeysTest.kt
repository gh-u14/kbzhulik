package app.kbzhulik.domain

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DateKeysTest {
    @Test
    fun `сегодня берётся по местному времени, а не по UTC`() {
        // 22:30 UTC первого декабря — в UTC+5 уже второе число.
        val instant = Instant.parse("2026-12-01T22:30:00Z")
        val local = Clock.fixed(instant, ZoneId.of("Asia/Yekaterinburg"))
        val utc = Clock.fixed(instant, ZoneId.of("UTC"))
        assertEquals("2026-12-02", DateKeys.today(local))
        assertEquals("2026-12-01", DateKeys.today(utc))
    }

    @Test
    fun `сдвиг через границы месяца и года`() {
        assertEquals("2026-12-01", DateKeys.shift("2026-11-30", 1))
        assertEquals("2027-01-01", DateKeys.shift("2026-12-31", 1))
        assertEquals("2026-12-31", DateKeys.shift("2027-01-01", -1))
        assertEquals("2024-02-29", DateKeys.shift("2024-02-28", 1))
    }

    @Test
    fun `проверка формата и несуществующих дат`() {
        assertTrue(DateKeys.isValid("2024-02-29"))
        assertFalse(DateKeys.isValid("2026-02-29"))
        assertFalse(DateKeys.isValid("2026-13-01"))
        assertFalse(DateKeys.isValid("2026-1-1"))
        assertFalse(DateKeys.isValid("2026-12-02T00:00:00Z"))
        assertFalse(DateKeys.isValid(""))
        assertNull(DateKeys.parse("вчера"))
    }

    @Test
    fun `длинная дата по-русски`() {
        assertEquals("Среда, 2 декабря 2026", DateKeys.formatLong("2026-12-02"))
        assertEquals("Воскресенье, 1 марта 2026", DateKeys.formatLong("2026-03-01"))
    }

    @Test
    fun `числовая дата дневника с днём недели`() {
        assertEquals("Чт, 03-12-2026", DateKeys.formatNumeric("2026-12-03"))
        assertEquals("Ср, 02-12-2026", DateKeys.formatNumeric("2026-12-02"))
        assertEquals("Вс, 01-03-2026", DateKeys.formatNumeric("2026-03-01"))
        assertEquals("Пн, 09-02-2026", DateKeys.formatNumeric("2026-02-09"))
        assertEquals("Вт, 01-12-2026", DateKeys.formatNumeric("2026-12-01"))
        assertEquals("Пт, 04-12-2026", DateKeys.formatNumeric("2026-12-04"))
        assertEquals("Сб, 05-12-2026", DateKeys.formatNumeric("2026-12-05"))
        assertEquals("вчера", DateKeys.formatNumeric("вчера"))
        assertEquals(DateKeys.formatLong("2026-02-29"), DateKeys.formatNumeric("2026-02-29"))
    }

    @Test
    fun `день месяца с ведущим нулём`() {
        assertEquals("04", DateKeys.dayOfMonth("2026-12-04"))
        assertEquals("15", DateKeys.dayOfMonth("2026-12-15"))
        assertEquals("вчера", DateKeys.dayOfMonth("вчера"))
    }
}
