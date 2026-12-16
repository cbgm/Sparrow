package com.cbgm.sparrow.feature.share.domain.usecase

import com.cbgm.sparrow.feature.media.domain.model.FileMediaSelection
import com.cbgm.sparrow.feature.media.domain.model.MediaContentType
import com.cbgm.sparrow.feature.media.domain.model.MediaSource
import com.cbgm.sparrow.feature.media.domain.model.StoredMediaSelectionPaths
import com.cbgm.sparrow.feature.media.domain.model.VisualMediaSelection
import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFilesUseCase
import com.cbgm.sparrow.feature.share.data.datasource.PendingShareLocalDataSource
import com.cbgm.sparrow.feature.share.data.repository.PendingShareRepositoryImpl
import com.cbgm.sparrow.feature.share.domain.model.PendingShare
import com.cbgm.sparrow.feature.share.domain.model.SharedContent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PendingShareUseCasesTest {
    private val files = RecordingFiles()
    private val repository = PendingShareRepositoryImpl(PendingShareLocalDataSource())
    private val deleteFiles = DeleteMediaSelectionFilesUseCase(files)

    private val photo =
        VisualMediaSelection(
            id = "photo",
            localFilePath = "photo.bin",
            thumbnailFilePath = "photo-preview.bin",
            byteSize = 10,
            mimeType = "image/jpeg",
            source = MediaSource.GALLERY,
            type = MediaContentType.IMAGE,
            width = 1,
            height = 1
        )
    private val file = FileMediaSelection(id = "file", localFilePath = "file.bin", byteSize = 5, mimeType = "application/pdf", fileName = "a.pdf")
    private val content = SharedContent(text = "hello", media = listOf(photo, file), skippedCount = 0)
    private val share = PendingShare(id = "share", content = content, remainingCount = 0)

    @Test
    fun aPickedChatTakesTheShareAndNoOtherChatDoes() =
        runTest {
            repository.start(share)
            AssignPendingShareUseCase(repository)("chat-1")

            assertNull(ObservePendingShareUseCase(repository)().first())
            assertNull(TakePendingShareUseCase(repository)("chat-2"))
            assertEquals(content, TakePendingShareUseCase(repository)("chat-1"))
            assertNull(TakePendingShareUseCase(repository)("chat-1"))
            assertEquals(emptyList(), files.deleted)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aChatWaitsUntilAllAttachmentsAreCopied() =
        runTest {
            repository.start(share.copy(remainingCount = 1))
            AssignPendingShareUseCase(repository)("chat-1")
            val taken = async { TakePendingShareUseCase(repository)("chat-1") }
            runCurrent()

            repository.update("share") { waiting -> waiting.copy(remainingCount = 0) }

            assertEquals(content, taken.await())
        }

    @Test
    fun closingSendToDeletesTheCopies() =
        runTest {
            repository.start(share)

            DiscardPendingShareUseCase(repository, deleteFiles)()

            assertNull(ObservePendingShareUseCase(repository)().first())
            assertEquals(listOf("photo.bin", "photo-preview.bin", "file.bin"), files.deleted)
        }

    @Test
    fun removingAnAttachmentKeepsTheRest() =
        runTest {
            repository.start(share)

            RemovePendingShareMediaUseCase(repository, deleteFiles)("photo")

            assertEquals(listOf(file), ObservePendingShareUseCase(repository)().first()?.content?.media)
            assertEquals(listOf("photo.bin", "photo-preview.bin"), files.deleted)
        }

    private class RecordingFiles : MediaSelectionFileRepository {
        val deleted = mutableListOf<String>()

        override suspend fun save(
            id: String,
            bytes: ByteArray,
            previewBytes: ByteArray?
        ): Result<StoredMediaSelectionPaths> = error("Not used")

        override suspend fun read(localFilePath: String): Result<ByteArray> = error("Not used")

        override suspend fun delete(localFilePath: String): Result<Unit> {
            deleted += localFilePath
            return Result.success(Unit)
        }

        override suspend fun exists(localFilePath: String): Result<Boolean> = Result.success(true)

        override suspend fun deleteStale(keepPaths: Set<String>): Result<Unit> = Result.success(Unit)
    }
}
