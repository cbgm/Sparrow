package com.cbgm.sparrow.feature.voice.data.datasource

import okio.FileSystem
import okio.Path.Companion.toPath

/** The audio files of voice messages on this device, read through the app's (encrypted) file system. */
internal class VoiceMessageFileDataSource(
    private val fileSystem: FileSystem
) {
    fun read(localFilePath: String): ByteArray {
        require(localFilePath.isNotBlank()) { "Voice message file path must not be blank" }
        val path = localFilePath.toPath()
        check(fileSystem.exists(path)) { "Voice message file does not exist" }
        return fileSystem.read(path) { readByteArray() }
    }
}
