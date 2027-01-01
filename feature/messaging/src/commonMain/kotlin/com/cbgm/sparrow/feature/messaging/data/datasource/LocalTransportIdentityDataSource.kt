package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.feature.messaging.domain.model.LocalIdentityUnavailableException
import com.cbgm.sparrow.feature.messaging.domain.model.LocalTransportIdentity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first

/** The device identity handed to the network, in memory only. Until it is handed over the first time, readers wait. */
internal class LocalTransportIdentityDataSource {
    private val state = MutableStateFlow<State>(State.NotHandedOver)

    fun set(identity: LocalTransportIdentity?) {
        state.value = identity?.let(State::Present) ?: State.Missing
    }

    /** Suspends until the handed-over identity carries [phoneNumber] (the identity hands a changed number over itself). */
    suspend fun awaitPhoneNumber(phoneNumber: String) {
        state.first { value -> value is State.Present && value.identity.phoneNumber == phoneNumber }
    }

    /** Fails with [LocalIdentityUnavailableException] while the device has no identity. */
    suspend fun require(): LocalTransportIdentity =
        when (val current = state.first { value -> value != State.NotHandedOver }) {
            is State.Present -> current.identity
            else -> throw LocalIdentityUnavailableException()
        }

    private sealed interface State {
        data object NotHandedOver : State

        data object Missing : State

        data class Present(
            val identity: LocalTransportIdentity
        ) : State
    }
}
