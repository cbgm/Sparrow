package com.cbgm.sparrow.feature.conversationorchestration.message.domain.rule

import com.cbgm.sparrow.feature.messaging.domain.model.FileTransferFailedException
import com.cbgm.sparrow.feature.messaging.domain.model.ProtectedRouteMissingException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UnsentMessagePolicyTest {
    @Test
    fun aMessageWaitingForAProtectedRouteOrAnUploadIsKept() {
        assertTrue(UnsentMessagePolicy.keepsMessage(ProtectedRouteMissingException()))
        assertTrue(UnsentMessagePolicy.keepsMessage(IllegalStateException("wrapped", FileTransferFailedException(IllegalStateException("refused")))))
    }

    @Test
    fun aMessageThatCannotBeBuiltIsNotKept() {
        assertFalse(UnsentMessagePolicy.keepsMessage(IllegalArgumentException("Attachment is too large")))
    }
}
