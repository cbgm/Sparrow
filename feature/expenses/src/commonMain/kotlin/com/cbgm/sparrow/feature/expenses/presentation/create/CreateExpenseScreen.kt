package com.cbgm.sparrow.feature.expenses.presentation.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowLazyScaffold
import com.cbgm.sparrow.core.ui.component.SparrowSectionLabel
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.component.screenHorizontalPadding
import com.cbgm.sparrow.core.ui.component.screenListPadding
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.expenses.presentation.create.component.ExpenseDraftCard
import com.cbgm.sparrow.feature.expenses.presentation.create.model.CreateExpenseUiEvent
import com.cbgm.sparrow.feature.expenses.presentation.create.model.CreateExpenseUiState
import com.cbgm.sparrow.feature.expenses.presentation.create.model.ExpenseCategoryUi
import com.cbgm.sparrow.feature.expenses.presentation.create.model.ExpenseDraftUi
import com.cbgm.sparrow.feature.expenses.presentation.create.model.ExpenseParticipantUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_back
import com.cbgm.sparrow.resources.feature_expenses_add_multiple
import com.cbgm.sparrow.resources.feature_expenses_edit
import com.cbgm.sparrow.resources.feature_expenses_queued
import com.cbgm.sparrow.resources.feature_expenses_save
import com.cbgm.sparrow.resources.feature_expenses_send_all
import org.jetbrains.compose.resources.stringResource

@Composable
fun CreateExpenseScreen(
    uiState: CreateExpenseUiState,
    onUiEvent: (CreateExpenseUiEvent) -> Unit,
    onScanReceipt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    SparrowLazyScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { containerColor ->
            TopBar(
                uiState = uiState,
                onUiEvent = onUiEvent,
                containerColor = containerColor,
                focusManager = focusManager
            )
        }
    ) { innerPadding, listState ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = screenListPadding(innerPadding),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
        ) {
            item(key = "editor") {
                ExpenseDraftCard(
                    draft = uiState.draft,
                    participants = uiState.participants,
                    currencies = uiState.currencies,
                    enabled = !uiState.isLoading && !uiState.isSending,
                    canAddExpense = !uiState.isLoading && !uiState.isSending && !uiState.isEditing,
                    onUiEvent = onUiEvent,
                    onScanReceipt = {
                        focusManager.clearFocus()
                        onScanReceipt()
                    }
                )
            }
            if (uiState.queued.isNotEmpty()) {
                item(key = "queued-title") {
                    CategoryExpenseDivider(
                        queuedSize = uiState.queued.size
                    )
                }
                items(uiState.queued.size, key = { "queued-$it" }) { index ->
                    ExpenseQueuedItem(
                        draft = uiState.queued[index],
                        number = index + 1,
                        participants = uiState.participants,
                        enabled = !uiState.isSending,
                        onDelete = { onUiEvent(CreateExpenseUiEvent.RemoveQueuedClicked(index)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryExpenseDivider(
    queuedSize: Int
) {
    SparrowSectionLabel(
        text = stringResource(
            Res.string.feature_expenses_queued,
            queuedSize
        ),
        modifier = Modifier.padding(screenHorizontalPadding()).padding(top = MaterialTheme.spacing.medium)
    )
}

@Composable
private fun TopBar(
    uiState: CreateExpenseUiState = CreateExpenseUiState(),
    onUiEvent: (CreateExpenseUiEvent) -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.background,
    focusManager: FocusManager
) {
    SparrowTopBar(
        containerColor = containerColor,
        title = {
            Text(
                stringResource(
                    if (uiState.isEditing) Res.string.feature_expenses_edit else Res.string.feature_expenses_add_multiple
                )
            )
        },
        navigationIcon = {
            IconButton(onClick = { onUiEvent(CreateExpenseUiEvent.BackClicked) }) {
                Icon(
                    SparrowIcons.ArrowBack,
                    contentDescription = stringResource(Res.string.base_back)
                )
            }
        },
        actions = {
            if (uiState.isSending) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(MaterialTheme.spacing.small)
                        .size(Dimens.Payment.loadingIndicatorSize.div(2)),
                    strokeWidth = Dimens.Base.progressIndicatorStrokeWidth,
                    color = MaterialTheme.colorScheme.onBackground
                )
            } else {
                IconButton(
                    onClick = {
                        focusManager.clearFocus()
                        onUiEvent(CreateExpenseUiEvent.SendClicked)
                    },
                    enabled = uiState.canSend
                ) {
                    Icon(
                        SparrowIcons.Check,
                        contentDescription = stringResource(
                            if (uiState.isEditing) Res.string.feature_expenses_save else Res.string.feature_expenses_send_all
                        )
                    )
                }
            }
        }
    )
}

@Preview
@Composable
private fun CreateExpenseScreenPreview() {
    SparrowTheme {
        CreateExpenseScreen(
            uiState = CreateExpenseUiState(
                boardId = "board",
                isLoading = false,
                participants = listOf(
                    ExpenseParticipantUi("one", "Chris", true),
                    ExpenseParticipantUi("two", "Alex"),
                    ExpenseParticipantUi("three", "Mia")
                ),
                draft = ExpenseDraftUi(
                    "Dinner at Bella Italia",
                    "48.50",
                    "one",
                    setOf("one", "two", "three"),
                    ExpenseCategoryUi.FOOD
                ),
                queued = listOf(
                    ExpenseDraftUi(
                        "Drinks",
                        "23.00",
                        "two",
                        setOf("one", "two", "three"),
                        ExpenseCategoryUi.FOOD
                    ),
                    ExpenseDraftUi(
                        "Taxi",
                        "15.00",
                        "one",
                        setOf("one", "two"),
                        ExpenseCategoryUi.TRANSPORT
                    )
                )
            ),
            onUiEvent = {},
            onScanReceipt = {}
        )
    }
}
