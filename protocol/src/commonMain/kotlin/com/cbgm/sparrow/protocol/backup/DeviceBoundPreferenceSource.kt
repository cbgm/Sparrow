package com.cbgm.sparrow.protocol.backup

/**
 * Settings a module stores encrypted with this device's key store. A backup leaves them out: another phone cannot
 * read them. Implemented by each module that has such settings.
 */
interface DeviceBoundPreferenceSource {
    /** Keys starting with one of these prefixes stay out of the backup. */
    val keyPrefixes: Set<String>
}
