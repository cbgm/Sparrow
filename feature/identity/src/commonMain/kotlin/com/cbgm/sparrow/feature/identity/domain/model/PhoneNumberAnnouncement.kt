package com.cbgm.sparrow.feature.identity.domain.model

/** A changed number the contacts were not told yet; [changedAtEpochMilliseconds] tells one change from another. */
data class PhoneNumberAnnouncement(
    val phoneNumber: String,
    val changedAtEpochMilliseconds: Long
)
