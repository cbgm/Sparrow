package com.cbgm.sparrow.data.database.security

/** iOS does not encrypt its files yet (no database key to derive the file key from); nothing to convert. */
class IosStoredFileEncryption : StoredFileEncryption {
    override suspend fun encryptExistingFiles() = Unit
}
