package com.cbgm.sparrow.feature.polls.data.model

import com.cbgm.sparrow.data.database.entity.PollDraftEntity
import com.cbgm.sparrow.data.database.entity.PollDraftMediaEntity
import com.cbgm.sparrow.data.database.entity.PollDraftOptionEntity

/** A poll draft as stored: the draft row with its options and pictures. */
internal data class StoredPollDraftDto(
    val draft: PollDraftEntity,
    val options: List<PollDraftOptionEntity>,
    val media: List<PollDraftMediaEntity>
)
