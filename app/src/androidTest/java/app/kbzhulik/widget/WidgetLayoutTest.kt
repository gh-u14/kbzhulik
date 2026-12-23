package app.kbzhulik.widget

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import app.kbzhulik.R
import app.kbzhulik.domain.*
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class WidgetLayoutTest {
    @Test fun remoteViewsFitCompactAndWideCells() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val goals = mapOf(NutrientMetric.Protein to GoalCondition(GoalMode.Minimum, lower = 100.0))
        val date = LocalDate.of(2026, 12, 23)
        fun spec(dp: Int) = View.MeasureSpec.makeMeasureSpec(
            (context.resources.displayMetrics.density * dp).roundToInt(), View.MeasureSpec.EXACTLY,
        )
        instrumentation.runOnMainSync {
            val parent = FrameLayout(context)
            for (totals in listOf(Nutrients.Zero, Nutrients(123456.0, 123.4, 56.7, 987.6))) {
                val views = context.todayViews(date, widgetMetrics(totals, goals))
                val root = views.apply(context, parent)
                for ((width, height) in listOf(180 to 40, 240 to 64)) {
                    root.measure(spec(width), spec(height))
                    root.layout(0, 0, root.measuredWidth, root.measuredHeight)
                    assertTrue(root.findViewById<View>(R.id.widget_root).hasOnClickListeners())
                    assertTrue(root.findViewById<View>(R.id.widget_add).hasOnClickListeners())
                    assertEquals("23.12", root.findViewById<TextView>(R.id.widget_date).text.toString())
                    val columns = root.findViewById<ViewGroup>(R.id.widget_metrics)
                    assertEquals(4, columns.childCount)
                    repeat(4) { i ->
                        val column = columns.getChildAt(i)
                        val value = column.findViewById<TextView>(R.id.widget_value)
                        val label = column.findViewById<TextView>(R.id.widget_label)
                        assertTrue(value.width > 0 && value.bottom <= label.top)
                        assertTrue(label.bottom <= column.height)
                        assertTrue(value.paint.measureText(value.text.toString()) <= value.width + 1)
                        val bars = listOf(R.id.widget_top, R.id.widget_center, R.id.widget_bottom)
                        assertEquals(if (i == 1) 1 else 0, bars.count { column.findViewById<View>(it).visibility == View.VISIBLE })
                    }
                }
            }
        }
    }
}
