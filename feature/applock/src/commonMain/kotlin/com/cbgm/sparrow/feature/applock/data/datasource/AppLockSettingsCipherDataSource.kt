package com.cbgm.sparrow.feature.applock.data.datasource

internal interface AppLockSettingsCipherDataSource {
    suspend fun encrypt(plaintext: String, associatedData: String): String

    suspend fun decrypt(ciphertext: String, associatedData: String): String

    suspend fun hasKey(): Boolean

    suspend fun deleteKey()
}
