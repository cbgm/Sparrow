package com.cbgm.sparrow.core.base.messagepart.ui.model

// Image and video parts are found by their concrete classes, not by `is ImageVideoUi`: on iOS, Kotlin/Native answered
// that interface check wrongly (a TextUi passed it, and the chat drew a text message as a picture and crashed).

/** True for an [ImageUi] or a [VideoUi]. */
fun MessagePartUi.isImageOrVideo(): Boolean = this is ImageUi || this is VideoUi

/** The [ImageUi] and [VideoUi] parts, in their order. */
fun List<MessagePartUi>.imageVideoParts(): List<ImageVideoUi> =
    mapNotNull<MessagePartUi, ImageVideoUi> { part ->
        when (part) {
            is ImageUi -> part
            is VideoUi -> part
            else -> null
        }
    }
