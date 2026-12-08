package com.cbgm.sparrow.core.crypto

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ByteArraySecurityExtensionsTest {
    @Test
    fun constantTimeEqualsComparesContentsAndLengths() {
        assertTrue(byteArrayOf(1, 2, 3).constantTimeEquals(byteArrayOf(1, 2, 3)))
        assertFalse(byteArrayOf(1, 2, 3).constantTimeEquals(byteArrayOf(1, 2, 4)))
        assertFalse(byteArrayOf(1, 2).constantTimeEquals(byteArrayOf(1, 2, 3)))
    }
}
