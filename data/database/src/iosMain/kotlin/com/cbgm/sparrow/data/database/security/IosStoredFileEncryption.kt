package com.cbgm.sparrow.data.database.security

/** iOS does not encrypt Sparrow's private files yet (Android: EncryptedFileSystem); nothing to convert. */
class IosStoredFileEncryption : StoredFileEncryption {
    override suspend fun encryptExistingFiles() = Unit
}
