package com.cbgm.sparrow.feature.media.device

import coil3.ImageLoader
import coil3.SingletonImageLoader
import okio.FileSystem

/**
 * Makes every image and video frame Coil loads from a file go through [fileSystem], which decrypts Sparrow's
 * encrypted private files. Video frames use its random-access file handles; there is no disk cache.
 */
fun installEncryptedImageLoader(fileSystem: FileSystem) {
    SingletonImageLoader.setSafe { context ->
        ImageLoader.Builder(context)
            .fileSystem(fileSystem)
            // Decoded images are never written to a disk cache in plain form.
            .diskCache(null)
            .build()
    }
}
