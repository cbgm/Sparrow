package com.cbgm.sparrow.feature.backup.device

import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class AndroidIdentityOnlyBackupCodecTest {
    private val codec = AndroidIdentityOnlyBackupCodec()
    private val keys = ByteArray(160) { it.toByte() }

    @Test
    fun opensIdentityOnlyBackupsOfOlderVersions() {
        val file = olderVersionBackup(PASSWORD)

        val restored = codec.decrypt(file, PASSWORD.toCharArray())

        assertContentEquals(keys.copyOfRange(0, 32), restored.encryptionPublicKey)
        assertContentEquals(keys.copyOfRange(32, 64), restored.signingPublicKey)
        assertContentEquals(keys.copyOfRange(64, 96), restored.encryptionPrivateKey)
        assertContentEquals(keys.copyOfRange(96, 160), restored.signingPrivateKey)
    }

    @Test
    fun refusesWrongPasswordChangedAndOversizedFiles() {
        val file = olderVersionBackup(PASSWORD)
        assertFailsWith<IllegalArgumentException> { codec.decrypt(file, "incorrect-password".toCharArray()) }

        val json = JSONObject(file.toString(Charsets.UTF_8))
        val ciphertext = json.getString("ciphertext")
        json.put("ciphertext", (if (ciphertext[0] == 'A') "B" else "A") + ciphertext.drop(1))
        assertFailsWith<IllegalArgumentException> { codec.decrypt(json.toString().toByteArray(), PASSWORD.toCharArray()) }

        assertFailsWith<IllegalArgumentException> { codec.decrypt(ByteArray(16_385), PASSWORD.toCharArray()) }
    }

    /** Writes a file the way older versions did, which no longer make them. */
    private fun olderVersionBackup(password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        val saltString = Base64.encodeToString(salt, Base64.NO_WRAP)
        val nonceString = Base64.encodeToString(nonce, Base64.NO_WRAP)
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(
            "sparrow-identity-backup|1|PBKDF2-HMAC-SHA256|$ITERATIONS|$saltString|AES-256-GCM|$nonceString"
                .toByteArray(Charsets.UTF_8)
        )
        return JSONObject().apply {
            put("format", "sparrow-identity-backup")
            put("version", 1)
            put("kdf", "PBKDF2-HMAC-SHA256")
            put("iterations", ITERATIONS)
            put("salt", saltString)
            put("cipher", "AES-256-GCM")
            put("nonce", nonceString)
            put("ciphertext", Base64.encodeToString(cipher.doFinal(keys), Base64.NO_WRAP))
        }.toString(2).toByteArray(Charsets.UTF_8)
    }

    private companion object {
        const val PASSWORD = "long-test-password-123"
        const val ITERATIONS = 310_000
    }
}
