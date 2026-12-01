package com.cbgm.sparrow.core.base.messagepart.data.mapper

import com.cbgm.sparrow.core.base.messagepart.data.model.CONTACT_MIME_TYPE
import com.cbgm.sparrow.core.base.messagepart.data.model.ContactDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ExpenseAllocationDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ExpenseBoardClosedDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ExpenseBoardDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ExpenseConversionDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ExpenseDto
import com.cbgm.sparrow.core.base.messagepart.data.model.FileDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ImageDto
import com.cbgm.sparrow.core.base.messagepart.data.model.LOCATION_MIME_TYPE
import com.cbgm.sparrow.core.base.messagepart.data.model.LocationDto
import com.cbgm.sparrow.core.base.messagepart.data.model.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.data.model.PaymentTransferDto
import com.cbgm.sparrow.core.base.messagepart.data.model.PollDto
import com.cbgm.sparrow.core.base.messagepart.data.model.PollOptionDto
import com.cbgm.sparrow.core.base.messagepart.data.model.TextDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VideoDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VoiceDto
import com.cbgm.sparrow.core.base.messagepart.domain.model.Contact
import com.cbgm.sparrow.core.base.messagepart.domain.model.Expense
import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseAllocation
import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseBoard
import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseBoardClosed
import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseCategory
import com.cbgm.sparrow.core.base.messagepart.domain.model.ExpenseConversion
import com.cbgm.sparrow.core.base.messagepart.domain.model.File
import com.cbgm.sparrow.core.base.messagepart.domain.model.Image
import com.cbgm.sparrow.core.base.messagepart.domain.model.Location
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.PaymentTransfer
import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.core.base.messagepart.domain.model.PollOption
import com.cbgm.sparrow.core.base.messagepart.domain.model.Text
import com.cbgm.sparrow.core.base.messagepart.domain.model.Video
import com.cbgm.sparrow.core.base.messagepart.domain.model.Voice
import java.util.concurrent.ConcurrentHashMap

private val dtoRegistry = ConcurrentHashMap<String, MessagePartDto>()

fun MessagePartDto.toMessagePart(): MessagePart {
    dtoRegistry[id] = this
    return when (this) {
        is PaymentTransferDto -> toPaymentTransfer()
        is TextDto -> toText()
        is ImageDto -> toImage()
        is VideoDto -> toVideo()
        is FileDto -> toFile()
        is VoiceDto -> toVoice()
        is LocationDto -> toLocation()
        is ContactDto -> toContact()
        is PollDto -> toPoll()
        is ExpenseBoardDto -> toExpenseBoard()
        is ExpenseBoardClosedDto -> toExpenseBoardClosed()
        is ExpenseDto -> toExpense()
    }
}

fun MessagePart.toDto(): MessagePartDto {
    val cached = dtoRegistry[id]
    return when (this) {
        is PaymentTransfer -> toPaymentTransferDto()
        is Text -> cached as? TextDto ?: TextDto(id = id, text = text)
        is Image -> (cached as? ImageDto)?.copy(
            mimeType = mimeType,
            byteSize = byteSize,
            width = width,
            height = height,
            fileName = fileName,
            localFilePath = localFilePath,
            thumbnailFilePath = thumbnailFilePath
        ) ?: ImageDto(
            id = id,
            mimeType = mimeType,
            byteSize = byteSize,
            width = width,
            height = height,
            fileName = fileName,
            localFilePath = localFilePath,
            thumbnailFilePath = thumbnailFilePath
        )
        is Video -> (cached as? VideoDto)?.copy(
            mimeType = mimeType,
            byteSize = byteSize,
            fileName = fileName,
            width = width,
            height = height,
            durationMilliseconds = durationMilliseconds,
            localFilePath = localFilePath,
            thumbnailFilePath = thumbnailFilePath
        ) ?: VideoDto(
            id = id,
            mimeType = mimeType,
            byteSize = byteSize,
            fileName = fileName,
            width = width,
            height = height,
            durationMilliseconds = durationMilliseconds,
            localFilePath = localFilePath,
            thumbnailFilePath = thumbnailFilePath
        )
        is File -> (cached as? FileDto)?.copy(
            mimeType = mimeType,
            byteSize = byteSize,
            fileName = fileName,
            localFilePath = localFilePath
        ) ?: FileDto(
            id = id,
            mimeType = mimeType,
            byteSize = byteSize,
            fileName = fileName,
            localFilePath = localFilePath
        )
        is Voice -> (cached as? VoiceDto)?.copy(
            mimeType = mimeType,
            byteSize = byteSize,
            durationMilliseconds = durationMilliseconds,
            localFilePath = localFilePath
        ) ?: VoiceDto(
            id = id,
            mimeType = mimeType,
            byteSize = byteSize,
            durationMilliseconds = durationMilliseconds,
            localFilePath = localFilePath
        )
        is Location -> (cached as? LocationDto)?.let { dto ->
            dto.copy(
                mimeType = LOCATION_MIME_TYPE,
                latitude = latitude ?: dto.latitude,
                longitude = longitude ?: dto.longitude
            )
        } ?: LocationDto(
            id = id,
            mimeType = LOCATION_MIME_TYPE,
            byteSize = 0L,
            latitude = latitude,
            longitude = longitude
        )
        is Contact -> (cached as? ContactDto)?.let { dto ->
            dto.copy(
                mimeType = CONTACT_MIME_TYPE,
                displayName = displayName ?: dto.displayName,
                phoneNumber = phoneNumber ?: dto.phoneNumber
            )
        } ?: ContactDto(
            id = id,
            mimeType = CONTACT_MIME_TYPE,
            byteSize = 0L,
            displayName = displayName,
            phoneNumber = phoneNumber
        )
        is ExpenseBoardClosed -> ExpenseBoardClosedDto(
            id = id,
            boardId = boardId,
            closedAtEpochMilliseconds = closedAtEpochMilliseconds
        )
        is ExpenseBoard -> ExpenseBoardDto(
            id = id,
            currencyCode = currencyCode,
            activatedAtEpochMilliseconds = activatedAtEpochMilliseconds,
            closedAtEpochMilliseconds = closedAtEpochMilliseconds
        )
        is Expense -> ExpenseDto(
            id = id,
            boardId = boardId,
            description = description,
            amountMinor = amountMinor,
            currencyCode = currencyCode,
            paidByMemberId = paidByMemberId,
            allocations = allocations.map { ExpenseAllocationDto(it.memberId, it.amountMinor) },
            occurredAtEpochMilliseconds = occurredAtEpochMilliseconds,
            receipt = receipt?.toDto() as? ImageDto,
            category = category.name,
            editedAtEpochMilliseconds = editedAtEpochMilliseconds,
            deletedAtEpochMilliseconds = deletedAtEpochMilliseconds,
            createdByMemberId = createdByMemberId,
            revisionOf = revisionOf,
            conversion = conversion?.let {
                ExpenseConversionDto(it.originalAmountMinor, it.originalCurrencyCode, it.rate)
            }
        )
        is Poll -> PollDto(
            id = id,
            question = question,
            description = description,
            options = options.map { PollOptionDto(it.id, it.text, it.voterIds) },
            images = images.map { (it.toDto() as? ImageDto) ?: ImageDto(id = it.id, mimeType = it.mimeType, byteSize = it.byteSize) },
            allowMultipleSelection = allowMultipleSelection,
            allowVoteChange = allowVoteChange,
            isAnonymous = isAnonymous,
            expiresAtEpochMilliseconds = expiresAtEpochMilliseconds,
            closedAtEpochMilliseconds = closedAtEpochMilliseconds
        )
    }
}

private fun TextDto.toText(): Text =
    Text(
        id = id,
        text = text
    )

private fun ImageDto.toImage(): Image =
    Image(
        id = id,
        mimeType = mimeType,
        byteSize = byteSize,
        width = width,
        height = height,
        fileName = fileName,
        localFilePath = localFilePath,
        thumbnailFilePath = thumbnailFilePath
    )

private fun VideoDto.toVideo(): Video =
    Video(
        id = id,
        mimeType = mimeType,
        byteSize = byteSize,
        fileName = fileName,
        width = width,
        height = height,
        durationMilliseconds = durationMilliseconds,
        localFilePath = localFilePath,
        thumbnailFilePath = thumbnailFilePath
    )

private fun FileDto.toFile(): File =
    File(
        id = id,
        mimeType = mimeType,
        byteSize = byteSize,
        fileName = fileName,
        localFilePath = localFilePath
    )

private fun VoiceDto.toVoice(): Voice =
    Voice(
        id = id,
        mimeType = mimeType,
        byteSize = byteSize,
        durationMilliseconds = durationMilliseconds,
        localFilePath = localFilePath
    )

private fun LocationDto.toLocation(): Location =
    if (latitude != null && longitude != null && latitude in -90.0..90.0 && longitude in -180.0..180.0) {
        Location(id = id, latitude = latitude, longitude = longitude)
    } else {
        Location(id = id)
    }

private fun ContactDto.toContact(): Contact =
    Contact(
        id = id,
        displayName = displayName?.takeIf(String::isNotBlank),
        phoneNumber = phoneNumber?.takeIf(String::isNotBlank)
    )

private fun PollDto.toPoll(): Poll =
    Poll(
        id = id,
        question = question,
        description = description,
        options = options.map { PollOption(id = it.id, text = it.text, voterIds = it.voterIds) },
        images = images.map { it.toMessagePart() as Image },
        allowMultipleSelection = allowMultipleSelection,
        allowVoteChange = allowVoteChange,
        isAnonymous = isAnonymous,
        expiresAtEpochMilliseconds = expiresAtEpochMilliseconds,
        closedAtEpochMilliseconds = closedAtEpochMilliseconds
    )

private fun ExpenseBoardDto.toExpenseBoard(): ExpenseBoard =
    ExpenseBoard(
        id = id,
        currencyCode = currencyCode,
        activatedAtEpochMilliseconds = activatedAtEpochMilliseconds,
        closedAtEpochMilliseconds = closedAtEpochMilliseconds
    )

private fun ExpenseBoardClosedDto.toExpenseBoardClosed(): ExpenseBoardClosed =
    ExpenseBoardClosed(
        id = id,
        boardId = boardId,
        closedAtEpochMilliseconds = closedAtEpochMilliseconds
    )

private fun ExpenseDto.toExpense(): Expense =
    Expense(
        id = id,
        boardId = boardId,
        description = description,
        amountMinor = amountMinor,
        currencyCode = currencyCode,
        paidByMemberId = paidByMemberId,
        allocations = allocations.map { ExpenseAllocation(it.memberId, it.amountMinor) },
        occurredAtEpochMilliseconds = occurredAtEpochMilliseconds,
        receipt = receipt?.toMessagePart() as? Image,
        category = ExpenseCategory.entries.firstOrNull { it.name == category } ?: ExpenseCategory.OTHER,
        editedAtEpochMilliseconds = editedAtEpochMilliseconds,
        deletedAtEpochMilliseconds = deletedAtEpochMilliseconds,
        createdByMemberId = createdByMemberId,
        revisionOf = revisionOf,
        conversion = conversion?.let {
            ExpenseConversion(it.originalAmountMinor, it.originalCurrencyCode, it.rate)
        }
    )
