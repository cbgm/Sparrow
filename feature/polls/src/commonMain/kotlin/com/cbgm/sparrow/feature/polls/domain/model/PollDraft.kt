package com.cbgm.sparrow.feature.polls.domain.model

import com.cbgm.sparrow.feature.media.domain.model.VisualMediaSelection

/** A poll being created in a group and not sent yet; it survives leaving the screen and closing the app. */
data class PollDraft(
    val groupId: String,
    val question: String,
    val description: String,
    /** As typed, empty options included. */
    val options: List<String>,
    val media: List<VisualMediaSelection>,
    val expiryEnabled: Boolean,
    val expiryMinutes: String,
    val allowMultipleSelection: Boolean,
    val allowVoteChange: Boolean,
    val isAnonymous: Boolean,
    val updatedAtEpochMilliseconds: Long = 0L
) {
    /** Settings alone are no draft: without a question, description, option or picture there is nothing to keep. */
    val isEmpty: Boolean
        get() = question.isBlank() && description.isBlank() && options.all(String::isBlank) && media.isEmpty()
}

/** A poll draft as it is opened again: pictures whose copy is gone are left out and counted. */
data class RestoredPollDraft(
    val draft: PollDraft,
    val missingPictureCount: Int
)
