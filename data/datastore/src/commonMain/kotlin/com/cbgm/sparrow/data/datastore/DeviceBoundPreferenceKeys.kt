package com.cbgm.sparrow.data.datastore

/** Preference keys tied to this device's key store, which a backup must leave out. */
interface DeviceBoundPreferenceKeys {
    /** Keys starting with one of these prefixes stay out of the backup. */
    val keyPrefixes: Set<String>
}
