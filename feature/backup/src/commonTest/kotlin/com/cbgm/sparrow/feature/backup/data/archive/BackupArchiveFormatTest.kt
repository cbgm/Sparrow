package com.cbgm.sparrow.feature.backup.data.archive

import com.cbgm.sparrow.feature.backup.data.archive.BackupArchiveFormat.readEntryBytes
import com.cbgm.sparrow.feature.backup.data.archive.BackupArchiveFormat.readEntryName
import com.cbgm.sparrow.feature.backup.data.archive.BackupArchiveFormat.writeEntry
import okio.Buffer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class BackupArchiveFormatTest {
    @Test
    fun readsEntriesBackInOrder() {
        val large = Random(3).nextBytes(150_000)
        val archive = Buffer()
        archive.writeEntry("manifest", "{}".encodeToByteArray())
        archive.writeEntry("file:group-avatars/a.jpg", Buffer().write(large))
        archive.writeEntry("empty", ByteArray(0))

        assertEquals("manifest", archive.readEntryName())
        assertContentEquals("{}".encodeToByteArray(), archive.readEntryBytes(maxBytes = 1_000))
        assertEquals("file:group-avatars/a.jpg", archive.readEntryName())
        assertContentEquals(large, archive.readEntryBytes(maxBytes = Long.MAX_VALUE))
        assertEquals("empty", archive.readEntryName())
        assertContentEquals(ByteArray(0), archive.readEntryBytes(maxBytes = 0))
        assertNull(archive.readEntryName())
    }

    @Test
    fun refusesEntriesLargerThanAllowed() {
        val archive = Buffer()
        archive.writeEntry("manifest", ByteArray(2_000))

        archive.readEntryName()
        assertFailsWith<IllegalArgumentException> { archive.readEntryBytes(maxBytes = 1_000) }
    }
}
