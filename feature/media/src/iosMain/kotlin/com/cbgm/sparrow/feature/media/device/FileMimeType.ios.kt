package com.cbgm.sparrow.feature.media.device

import platform.UniformTypeIdentifiers.UTType

/** The MIME type iOS knows for the file at [path] by its extension, or application/octet-stream. */
fun mimeTypeOfFile(path: String): String {
    val extension = path.substringAfterLast('/').substringAfterLast('.', missingDelimiterValue = "")
    if (extension.isEmpty()) return DEFAULT_MIME_TYPE
    return UTType.typeWithFilenameExtension(extension)?.preferredMIMEType ?: DEFAULT_MIME_TYPE
}

private const val DEFAULT_MIME_TYPE = "application/octet-stream"
