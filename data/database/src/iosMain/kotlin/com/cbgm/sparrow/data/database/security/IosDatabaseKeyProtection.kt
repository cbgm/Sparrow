package com.cbgm.sparrow.data.database.security

/**
 * iOS keeps no message database yet, so there is no key to bind or erase: the App Lock works without it. Replace this
 * with a Keychain-backed key when iOS gets its encrypted database.
 */
class IosDatabaseKeyProtection : DatabaseKeyProtection {
    override suspend fun patternKeySalt(): ByteArray? = null

    override suspend fun isUnlocked(): Boolean = true

    override suspend fun unlock(patternKey: ByteArray): Boolean = true

    override suspend fun bindToPattern(patternKey: ByteArray, salt: ByteArray) = Unit

    override suspend fun unbindFromPattern() = Unit

    override suspend fun erase() = Unit
}
