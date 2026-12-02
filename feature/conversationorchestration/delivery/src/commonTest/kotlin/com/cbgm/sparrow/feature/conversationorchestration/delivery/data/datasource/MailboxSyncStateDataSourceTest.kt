package com.cbgm.sparrow.feature.conversationorchestration.delivery.data.datasource

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MailboxSyncStateDataSourceTest {
    private val state = MailboxSyncStateDataSource()

    @Test
    fun saysSynchronizingOnlyWhileTheSyncRuns() =
        runTest {
            state.whileSynchronizing { assertTrue(state.isSynchronizing.value) }
            assertFalse(state.isSynchronizing.value)
        }

    @Test
    fun aFailingSyncEndsTheState() =
        runTest {
            assertFailsWith<IllegalStateException> { state.whileSynchronizing { error("node down") } }
            assertFalse(state.isSynchronizing.value)
        }
}
