package com.cbgm.sparrow.data.database.security

/**
 * Protection of the database key. While the App Lock is on, the key is bound to a key derived from the unlock
 * pattern: after the app starts, the database stays closed until [unlock] succeeds.
 */
interface DatabaseKeyProtection {
    /** The salt the pattern key must be derived with, or null when the key is not bound to a pattern. */
    suspend fun patternKeySalt(): ByteArray?

    /** True when the database can be opened: the key is not bound to a pattern, or it was unlocked. */
    suspend fun isUnlocked(): Boolean

    /** Opens the bound key with [patternKey]. False when the pattern key does not fit. */
    suspend fun unlock(patternKey: ByteArray): Boolean

    /** Binds the key to [patternKey]; [salt] is stored with it for deriving the pattern key again. */
    suspend fun bindToPattern(patternKey: ByteArray, salt: ByteArray)

    /** Stores the key protected by the platform key store only, so it opens without a pattern. */
    suspend fun unbindFromPattern()

    /** Destroys the key: the encrypted database can never be opened again, even if its file survives. */
    suspend fun erase()
}
