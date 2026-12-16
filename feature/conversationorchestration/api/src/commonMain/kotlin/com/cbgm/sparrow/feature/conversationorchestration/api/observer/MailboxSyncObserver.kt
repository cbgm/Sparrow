package com.cbgm.sparrow.feature.conversationorchestration.api.observer

import kotlinx.coroutines.flow.StateFlow

/**
 * Whether envelopes that waited in the mailboxes are being processed right now, for example the catch-up after the
 * app was closed. Several updates of the same thing (a group's pin) may arrive one after another during it; a screen
 * can hold them back and show only the last ([isSynchronizing] back to false).
 */
interface MailboxSyncObserver {
    val isSynchronizing: StateFlow<Boolean>
}
