package com.cbgm.sparrow.core.packet.messagepart

import com.cbgm.sparrow.core.base.messagepart.data.dto.ExpenseAllocationDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.ExpenseBoardClosedDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.ExpenseBoardDto
import com.cbgm.sparrow.core.base.messagepart.data.dto.ExpenseDto
import com.cbgm.sparrow.core.packet.message.GroupMessageContent
import kotlin.test.Test
import kotlin.test.assertFailsWith

class ExpenseWireValidationTest {
    private val board = ExpenseBoardDto("board", "EUR", 1L)
    private val expense = ExpenseDto(
        "expense",
        "board",
        "Hotel",
        500L,
        "EUR",
        "alex",
        listOf(ExpenseAllocationDto("alex", 250L), ExpenseAllocationDto("ben", 250L)),
        2L
    )

    @Test fun allowsStandaloneGroupExpenses() {
        GroupMessageContent(parts = listOf(board))
        GroupMessageContent(parts = listOf(expense))
        GroupMessageContent(parts = listOf(ExpenseBoardClosedDto("close-1", "board", 3L)))
    }

    @Test fun rejectsExpensesInDirectMessages() {
        assertFailsWith<IllegalArgumentException> { listOf(board).requireValidWireMessageParts() }
        assertFailsWith<IllegalArgumentException> { listOf(expense).requireValidWireMessageParts() }
        assertFailsWith<IllegalArgumentException> { listOf(ExpenseBoardClosedDto("close-1", "board", 3L)).requireValidWireMessageParts() }
    }

    @Test fun rejectsMixedExpenseMessages() {
        assertFailsWith<IllegalArgumentException> { GroupMessageContent(parts = listOf(board, expense)) }
    }
}
