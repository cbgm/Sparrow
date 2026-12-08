package com.cbgm.sparrow.feature.applock.domain.model

/** What a pattern drawn on the lock screen leads to. */
enum class AppLockUnlockResult {
    UNLOCKED,

    /** The wipe pattern was drawn. */
    WIPE,

    /** A wrong pattern; the failed-attempt limit is not reached. */
    NO_MATCH,

    /** A wrong pattern that reached the failed-attempt limit. */
    LIMIT_REACHED
}
