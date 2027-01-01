package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.crypto.hash.Sha256CryptoHash
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class MailboxCreationWorkDataSourceTest {
    private val hash = Sha256CryptoHash()

    @Test
    fun theSolvedWorkStartsWithTheAskedZeroBits() =
        runTest {
            val work = MailboxCreationWorkDataSource(hash, bits = 12, now = { 1_234L }).solve()

            val digest = hash.sha256("sparrow-mailbox-work-v1|${work.stamp}|1234|${work.nonce}".encodeToByteArray())
            assertEquals(0, digest[0].toInt())
            assertEquals(0, digest[1].toInt() and 0xF0)
            assertEquals(1_234L, work.createdAtEpochMilliseconds)
        }

    @Test
    fun everyMailboxGetsItsOwnStamp() =
        runTest {
            val solver = MailboxCreationWorkDataSource(hash, bits = 4)

            assertNotEquals(solver.solve().stamp, solver.solve().stamp)
            assertTrue(solver.solve().stamp.length in 16..64)
        }
}
