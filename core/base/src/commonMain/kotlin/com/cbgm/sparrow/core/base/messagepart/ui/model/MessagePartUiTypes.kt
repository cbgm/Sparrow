package com.cbgm.sparrow.core.base.messagepart.ui.model

import kotlin.reflect.KClass

// Parts are picked by KClass.isInstance, not by `is`, `as?` or filterIsInstance: on the iPhone, Kotlin/Native answered
// those inline checks wrongly in other modules (a TextUi passed `is FileUi` and `as? ImageVideoUi` in feature:chats and
// the chat crashed), while the runtime check of the same object was right. isInstance runs that runtime check.

/** True when this part is a [type]. */
fun MessagePartUi.isPart(type: KClass<out MessagePartUi>): Boolean = type.isInstance(this)

/** The parts that are a [type], in their order. */
@Suppress("UNCHECKED_CAST")
fun <T : MessagePartUi> List<MessagePartUi>.partsOf(type: KClass<T>): List<T> =
    filter { part -> type.isInstance(part) } as List<T>
