package com.cbgm.sparrow.core.ui.component

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DateRangeSelectionTest {
    @Test
    fun firstTapSetsStartSecondSetsEnd() {
        val selection = DateRangeSelection().tap(10L).tap(15L)
        assertEquals(DateRangeSelection(start = 10L, end = 15L), selection)
    }

    @Test
    fun earlierSecondTapSwapsTheEnds() {
        assertEquals(DateRangeSelection(start = 5L, end = 10L), DateRangeSelection().tap(10L).tap(5L))
    }

    @Test
    fun thirdTapStartsAgain() {
        assertEquals(DateRangeSelection(start = 20L), DateRangeSelection(start = 10L, end = 15L).tap(20L))
    }

    @Test
    fun marksEndsAndDaysBetween() {
        val selection = DateRangeSelection(start = 10L, end = 12L)
        assertEquals(DayState.END, selection.stateOf(10L))
        assertEquals(DayState.BETWEEN, selection.stateOf(11L))
        assertEquals(DayState.END, selection.stateOf(12L))
        assertEquals(DayState.NONE, selection.stateOf(13L))
    }

    @Test
    fun labelsTheRange() {
        assertNull(DateRangeSelection().label())
        assertEquals("01.12.26 – 08.12.26", DateRangeSelection(start = 20_788L, end = 20_795L).label())
        assertEquals("01.12.26", DateRangeSelection(start = 20_788L).label())
    }
}
