package com.cbgm.sparrow.feature.chats.presentation.common.controller

import com.cbgm.sparrow.core.util.logging.SparrowLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * What went wrong in a conversation. The user reads only [text], a plain translated sentence; the technical failure
 * goes to Logcat and the developer error log.
 */
class ConversationErrors(
    tag: String,
    private val scope: CoroutineScope
) {
    private val logger = SparrowLog.withTag(tag)
    private val _messages = MutableStateFlow<String?>(null)
    val messages: StateFlow<String?> = _messages.asStateFlow()

    fun report(text: StringResource, failure: Throwable? = null) {
        if (failure != null) logger.error(failure) { failure.message ?: failure::class.simpleName.orEmpty() }
        scope.launch { _messages.value = getString(text) }
    }

    fun inform(text: StringResource, vararg formatArgs: Any) {
        scope.launch { _messages.value = getString(text, *formatArgs) }
    }

    fun clear() {
        _messages.value = null
    }
}
