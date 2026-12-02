package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull

class PinnedPollVoterPolicyTest {
    @Test
    fun sharedVoterNamesTheSigningKeyItWasMadeOf() {
        val key = byteArrayOf(1, 2, 3, 4)
        assertContentEquals(key, PinnedPollVoterPolicy.signingKeyOf(PinnedPollVoterPolicy.voterOf(key)))
    }

    @Test
    fun localVoterIdNamesNoSigningKey() {
        assertNull(PinnedPollVoterPolicy.signingKeyOf("contact-1"))
        assertNull(PinnedPollVoterPolicy.signingKeyOf("member:"))
        assertNull(PinnedPollVoterPolicy.signingKeyOf("member:%%%"))
    }
}
