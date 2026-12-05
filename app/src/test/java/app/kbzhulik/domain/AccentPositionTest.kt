package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class AccentPositionTest {
    @Test
    fun `без сохранённого положения или с неизвестным ключом линии по центру`() {
        assertEquals(AccentPosition.Center, AccentPosition.fromKey(null))
        assertEquals(AccentPosition.Center, AccentPosition.fromKey("unknown"))
    }

    @Test
    fun `сохранённые значения прежних версий имеют приоритет`() {
        assertEquals(AccentPosition.Top, AccentPosition.fromKey("top"))
        assertEquals(AccentPosition.Center, AccentPosition.fromKey("center"))
        assertEquals(AccentPosition.Bottom, AccentPosition.fromKey("bottom"))
        assertEquals(AccentPosition.None, AccentPosition.fromKey("none"))
    }
}
