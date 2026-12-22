package app.kbzhulik.domain

import java.time.Clock
import java.time.DateTimeException
import java.time.LocalDate

/**
 * Календарный день `YYYY-MM-DD` в часовом поясе устройства.
 * Не получать его обрезкой UTC ISO-строки: около полуночи так выбирается соседний день.
 */
object DateKeys {
    private val pattern = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    private val weekdays = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")
    private val shortWeekdays = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")
    private val months = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря",
    )

    fun today(clock: Clock = Clock.systemDefaultZone()): String = format(LocalDate.now(clock))

    fun format(date: LocalDate): String = date.toString()

    fun parse(value: String): LocalDate? {
        if (!pattern.matches(value)) return null
        return try {
            LocalDate.parse(value)
        } catch (_: DateTimeException) {
            null
        }
    }

    fun isValid(value: String): Boolean = parse(value) != null

    fun shift(key: String, days: Int): String {
        val date = requireNotNull(parse(key)) { "Некорректная дата: $key" }
        return format(date.plusDays(days.toLong()))
    }

    /** «Среда, 2 декабря 2026». */
    fun formatLong(key: String): String {
        val date = parse(key) ?: return key
        return "${weekdays[date.dayOfWeek.value - 1]}, ${date.dayOfMonth} ${months[date.monthValue - 1]} ${date.year}"
    }

    /** «чт, 03-12-2026»: день недели и `ДД-ММ-ГГГГ`. Неверный ключ возвращается как есть. */
    fun formatNumeric(key: String): String {
        val date = parse(key) ?: return key
        val day = dayNumber(date)
        val month = date.monthValue.toString().padStart(2, '0')
        return "${shortWeekdays[date.dayOfWeek.value - 1]}, $day-$month-${date.year}"
    }

    /** День месяца `ДД` с ведущим нулём. Неверный ключ возвращается как есть. */
    fun dayOfMonth(key: String): String {
        val date = parse(key) ?: return key
        return dayNumber(date)
    }

    private fun dayNumber(date: LocalDate): String = date.dayOfMonth.toString().padStart(2, '0')

    fun fromEpochDay(epochDay: Long): String = format(LocalDate.ofEpochDay(epochDay))

    fun toEpochDay(key: String): Long? = parse(key)?.toEpochDay()
}
