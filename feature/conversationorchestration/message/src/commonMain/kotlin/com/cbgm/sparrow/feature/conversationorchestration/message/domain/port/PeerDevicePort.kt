package com.cbgm.sparrow.feature.conversationorchestration.message.domain.port

/** Lets message workflows notice a contact who installed Sparrow anew, without depending on the lifecycle module. */
interface PeerDevicePort {
    /**
     * True when the contact's phone number belongs to another device now and a new invitation to it was started; the
     * message then waits for the new authorization. False when nothing changed or it cannot be told right now.
     */
    suspend fun reconnectIfOnNewDevice(contactId: String): Result<Boolean>
}
