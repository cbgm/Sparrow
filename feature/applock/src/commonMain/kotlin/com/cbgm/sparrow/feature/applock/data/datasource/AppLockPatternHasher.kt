package com.cbgm.sparrow.feature.applock.data.datasource

import com.cbgm.sparrow.core.crypto.SodiumRuntime
import com.ionspin.kotlin.crypto.pwhash.PasswordHash
import com.ionspin.kotlin.crypto.pwhash.crypto_pwhash_MEMLIMIT_INTERACTIVE
import com.ionspin.kotlin.crypto.pwhash.crypto_pwhash_OPSLIMIT_INTERACTIVE
import com.ionspin.kotlin.crypto.pwhash.crypto_pwhash_argon2id_ALG_ARGON2ID13
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Derives the stored verifier of a pattern; the pattern itself is never stored. */
internal fun interface AppLockPatternHasher {
    /** [encodedPattern]: the pattern length followed by its dot indices. Returns [VERIFIER_SIZE] bytes. */
    suspend fun derive(encodedPattern: ByteArray, salt: ByteArray): ByteArray

    companion object {
        const val SALT_SIZE = 16
        const val VERIFIER_SIZE = 32
    }
}

/** libsodium Argon2id with the interactive limits: slow enough to make guessing offline costly, fast enough to unlock. */
@OptIn(ExperimentalUnsignedTypes::class)
internal class Argon2idAppLockPatternHasher : AppLockPatternHasher {
    override suspend fun derive(encodedPattern: ByteArray, salt: ByteArray): ByteArray =
        withContext(Dispatchers.Default) {
            require(salt.size == AppLockPatternHasher.SALT_SIZE) { "Invalid app-lock pattern salt" }
            SodiumRuntime.initialize().getOrThrow()
            // The library takes the password as text; the hex form keeps every byte value distinct.
            val password = encodedPattern.joinToString(separator = "") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
            PasswordHash.pwhash(
                outputLength = AppLockPatternHasher.VERIFIER_SIZE,
                password = password,
                salt = UByteArray(salt.size) { index -> salt[index].toUByte() },
                opsLimit = crypto_pwhash_OPSLIMIT_INTERACTIVE.toULong(),
                memLimit = crypto_pwhash_MEMLIMIT_INTERACTIVE,
                algorithm = crypto_pwhash_argon2id_ALG_ARGON2ID13
            ).toByteArray()
        }
}
