package com.cbgm.sparrow.data.database.security

/** Encrypts Sparrow's private files that are still stored in plain form (from versions before file encryption). */
interface StoredFileEncryption {
    suspend fun encryptExistingFiles()
}
