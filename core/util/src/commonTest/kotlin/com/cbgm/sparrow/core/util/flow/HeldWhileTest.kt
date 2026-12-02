package com.cbgm.sparrow.core.util.flow

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class HeldWhileTest {
    @Test
    fun changesWhileBusyShowOnlyTheLastOneWhenBusyEnds() =
        runTest {
            val values = MutableStateFlow(1)
            val busy = MutableStateFlow(false)
            val seen = mutableListOf<Int>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { values.heldWhile(busy).toList(seen) }

            busy.value = true
            values.value = 2
            values.value = 3
            values.value = 4
            busy.value = false
            values.value = 5

            assertEquals(listOf(1, 4, 5), seen)
        }

    @Test
    fun theFirstValuePassesEvenWhileBusy() =
        runTest {
            val busy = MutableStateFlow(true)
            val seen = mutableListOf<Int>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { MutableStateFlow(7).heldWhile(busy).toList(seen) }

            assertEquals(listOf(7), seen)
        }
}
