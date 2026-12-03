package app.kbzhulik.data

import kotlin.test.Test
import kotlin.test.assertEquals

class TagColumnTest {
    @Test
    fun `пустая колонка и пустой массив — нет тэгов, список пишется массивом`() {
        assertEquals(emptyList(), TagColumn.decode(""))
        assertEquals(emptyList(), TagColumn.decode("[]"))
        assertEquals("", TagColumn.encode(emptyList()))
        val stored = TagColumn.encode(listOf(" Хлопья ", "хлопья", "каша"))
        assertEquals("""["Хлопья","каша"]""", stored)
        assertEquals(listOf("Хлопья", "каша"), TagColumn.decode(stored))
    }
}
