package app.kbzhulik.ui.settings

import app.kbzhulik.domain.Nutrients
import app.kbzhulik.ui.common.forecastTotal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PortionExampleTest {
    @Test
    fun forecastAddsEachPortionOnce() {
        val base = PortionExample.dayBase(true)
        assertEquals(Nutrients(1200.0, 75.0, 40.0, 135.0), base)
        assertEquals(Nutrients(150.0, 12.0, 6.0, 12.0), PortionExample.portion(100))
        assertEquals(Nutrients(1350.0, 87.0, 46.0, 147.0), forecastTotal(base, PortionExample.portion(100)))
        assertEquals(Nutrients(1500.0, 99.0, 52.0, 159.0), forecastTotal(base, PortionExample.portion(200)))
    }

    @Test
    fun hiddenDayShowsOnlyDoublePortion() {
        val base = PortionExample.dayBase(false)
        assertNull(base)
        assertEquals(Nutrients(300.0, 24.0, 12.0, 24.0), forecastTotal(base, PortionExample.portion(200)))
    }
}
