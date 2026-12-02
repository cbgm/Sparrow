package com.cbgm.sparrow.core.util.flow

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/**
 * The values of this flow, but while [busy] is true only the first one passes; the latest value follows as soon as
 * [busy] turns false. Several quick changes during a catch-up (a mailbox sync) then show as a single change.
 */
fun <T> Flow<T>.heldWhile(busy: Flow<Boolean>): Flow<T> =
    flow {
        var emitted = false
        combine(this@heldWhile, busy) { value, isBusy -> value to isBusy }.collect { (value, isBusy) ->
            if (!emitted || !isBusy) {
                emitted = true
                emit(value)
            }
        }
    }.distinctUntilChanged()
