package com.cbgm.sparrow.feature.chats.presentation.common.history.mapper

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePartSource
import com.cbgm.sparrow.core.base.messagepart.ui.mapper.toMessagePartUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ContactUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ExpenseBoardClosedUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ExpenseBoardUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ExpenseUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.FileUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ImageVideoUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.LocationUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.MessagePartUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.PaymentTransferUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.PollUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.TextUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.isPart
import com.cbgm.sparrow.core.base.messagepart.ui.model.partsOf
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageBubbleUi

internal fun List<MessagePart>.toMessagePartsUi(
    source: MessagePartSource = MessagePartSource.Message
): List<MessagePartUi> = map { part -> part.toMessagePartUi(source) }

internal fun List<MessagePartUi>.standalonePartOrNull(): MessagePartUi? =
    firstOrNull { part -> !part.isPart(TextUi::class) && !part.isPart(ImageVideoUi::class) && !part.isPart(FileUi::class) }

internal fun List<MessagePartUi>.textPartOrNull(): TextUi? = partsOf(TextUi::class).firstOrNull()

internal fun MessageBubbleUi.textOrNull(): String? = parts.textPartOrNull()?.text

internal fun MessageBubbleUi.toMessageAttachmentsUi(): List<MessagePartUi> =
    buildList {
        addAll(parts.partsOf(ImageVideoUi::class))
        parts.partsOf(PollUi::class).forEach { poll -> addAll(poll.images) }
        addAll(parts.partsOf(FileUi::class))
        addAll(parts.partsOf(LocationUi::class))
        addAll(parts.partsOf(ContactUi::class))
    }

internal fun MessageBubbleUi.expenseActivityPartOrNull(): MessagePartUi? =
    parts.firstOrNull { part -> part is PaymentTransferUi || part is ExpenseBoardUi || part is ExpenseBoardClosedUi || part is ExpenseUi }

internal val MessageBubbleUi.activeExpenseBoard: ExpenseBoardUi?
    get() = parts.partsOf(ExpenseBoardUi::class).firstOrNull { it.closedAtEpochMilliseconds == null }
