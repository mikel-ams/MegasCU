package com.ams.megascu

import com.ams.megascu.ui.components.CalendarCertainty
import com.ams.megascu.ui.components.CalendarEvent
import com.ams.megascu.ui.components.CalendarEventType
import com.ams.megascu.ui.components.calendarEventsInMonth
import com.ams.megascu.ui.components.calendarMonthPositions
import com.ams.megascu.ui.components.calendarMonthSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ExpirationCalendarTest {
    @Test
    fun gridIsStableAcrossMonthLengths() {
        listOf("2026-02", "2028-02", "2026-04", "2026-08").forEach {
            val month = YearMonth.parse(it)
            val grid = calendarMonthPositions(month)
            assertEquals(42, grid.size)
            assertEquals((1..month.lengthOfMonth()).map(month::atDay), grid.filterNotNull())
            assertEquals(month.atDay(1), grid[month.atDay(1).dayOfWeek.value % 7])
            if (month.atDay(1).dayOfWeek.value % 7 > 0) assertNull(grid.first())
        }
    }

    @Test
    fun changingMonthSelectsTodayOrFirstDayAcrossYearBoundary() {
        val today = LocalDate.parse("2026-12-28")
        assertEquals(today, calendarMonthSelection(YearMonth.parse("2026-11"), today))
        assertEquals(today, calendarMonthSelection(YearMonth.parse("2026-12"), today))
        assertEquals(LocalDate.parse("2027-01-01"), calendarMonthSelection(YearMonth.parse("2027-01"), today))
    }

    @Test
    fun projectionsClampToMonthEndWithoutProjectingAmountsOrCertainty() {
        val event = CalendarEvent(
            CalendarEventType.DATA, LocalDate.parse("2026-12-31"), "230 MB", CalendarCertainty.CONFIRMED
        )
        assertEquals(listOf(event), calendarEventsInMonth(listOf(event), YearMonth.parse("2026-12")))
        assertEquals(emptyList<CalendarEvent>(), calendarEventsInMonth(listOf(event), YearMonth.parse("2026-11")))
        listOf("2027-02-28", "2028-02-29", "2028-04-30", "2027-01-31").forEach {
            val expected = LocalDate.parse(it)
            val projected = calendarEventsInMonth(listOf(event), YearMonth.from(expected)).single()
            assertEquals(event.copy(date = expected, amount = "", certainty = CalendarCertainty.ESTIMATED), projected)
        }
    }
}
