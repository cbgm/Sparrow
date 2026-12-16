package com.cbgm.sparrow.feature.search.presentation.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowLazyScaffold
import com.cbgm.sparrow.core.ui.component.SparrowSearchField
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.component.screenHorizontalPadding
import com.cbgm.sparrow.core.ui.component.screenListPadding
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.divider
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.search.domain.model.MessageSearchConversationType
import com.cbgm.sparrow.feature.search.presentation.component.SearchResultItem
import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchMode
import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchResultUi
import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchUiEvent
import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_search_exact_only_hint
import com.cbgm.sparrow.resources.feature_search_failed
import com.cbgm.sparrow.resources.feature_search_no_results
import com.cbgm.sparrow.resources.feature_search_placeholder
import com.cbgm.sparrow.resources.feature_search_preparing_hint
import com.cbgm.sparrow.resources.feature_search_semantic_unavailable_hint
import com.cbgm.sparrow.resources.feature_search_start_hint
import com.cbgm.sparrow.resources.feature_search_title
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageSearchScreen(
    uiState: MessageSearchUiState,
    onUiEvent: (MessageSearchUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    SparrowLazyScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { containerColor ->
            TopBar(
                searchQuery = uiState.query,
                containerColor = containerColor,
                onSearchQueryChanged = { query ->
                    onUiEvent(MessageSearchUiEvent.QueryChanged(query))
                },
                mode = uiState.mode,
                isSearching = uiState.isSearching,
                onBack = { onUiEvent(MessageSearchUiEvent.BackClicked) },
                onClearClicked = { onUiEvent(MessageSearchUiEvent.ClearQueryClicked) }
            )
        }
    ) { innerPadding, listState ->
        SearchList(
            uiState = uiState,
            onUiEvent = onUiEvent,
            innerPadding = innerPadding,
            listState = listState
        )
    }
}

@Composable
private fun SearchList(
    uiState: MessageSearchUiState,
    onUiEvent: (MessageSearchUiEvent) -> Unit,
    innerPadding: PaddingValues,
    listState: LazyListState
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = screenListPadding(innerPadding)
    ) {
        when {
            uiState.query.isBlank() ->
                item(key = "start-hint") {
                    SearchMessage(
                        text = stringResource(Res.string.feature_search_start_hint)
                    )
                }

            uiState.searchFailed ->
                item(key = "search-failed") {
                    SearchMessage(
                        text = stringResource(Res.string.feature_search_failed)
                    )
                }

            !uiState.isSearching && uiState.results.isEmpty() ->
                item(key = "no-results") {
                    SearchMessage(
                        text = stringResource(Res.string.feature_search_no_results)
                    )
                }

            else ->
                messageSearchResults(
                    messageSearchResults = uiState.results,
                    onClickMessageResult = { result ->
                        onUiEvent(MessageSearchUiEvent.ResultClicked(result.messageId))
                    }
                )
        }
    }
}

fun LazyListScope.messageSearchResults(
    messageSearchResults: List<MessageSearchResultUi>,
    onClickMessageResult: (result: MessageSearchResultUi) -> Unit
) {
    itemsIndexed(
        items = messageSearchResults,
        key = { _, searchResult -> searchResult.messageId }
    ) { index, searchResult ->

        SearchResultItem(
            result = searchResult,
            onClick = { onClickMessageResult(searchResult) }
        )

        if (index < messageSearchResults.lastIndex) {
            HorizontalDivider(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(screenHorizontalPadding()),
                thickness = Dimens.Base.dividerThickness,
                color = MaterialTheme.colorScheme.divider
            )
        }
    }
}

@Composable
private fun TopBar(
    searchQuery: String,
    containerColor: Color,
    mode: MessageSearchMode,
    isSearching: Boolean,
    onSearchQueryChanged: (String) -> Unit,
    onClearClicked: () -> Unit,
    onBack: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(modifier = Modifier.background(color = containerColor)) {
        SparrowTopBar(
            title = {
                Text(
                    text = stringResource(Res.string.feature_search_title)
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = SparrowIcons.ArrowBack,
                        contentDescription = null
                    )
                }
            }
        )

        Column(
            modifier = Modifier.padding(horizontal = MaterialTheme.spacing.screenPadding)
        ) {
            SparrowSearchField(
                searchQuery = searchQuery,
                focusRequester = focusRequester,
                onSearchQueryChanged = onSearchQueryChanged,
                placeholder = stringResource(Res.string.feature_search_placeholder),
                onClear = onClearClicked
            )

            SearchModeHint(mode = mode)

            if (isSearching) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun SearchModeHint(mode: MessageSearchMode) {
    val text =
        when (mode) {
            MessageSearchMode.HYBRID -> null
            MessageSearchMode.EXACT_ONLY -> stringResource(Res.string.feature_search_exact_only_hint)
            MessageSearchMode.PREPARING_SEMANTIC -> stringResource(Res.string.feature_search_preparing_hint)
            MessageSearchMode.SEMANTIC_UNAVAILABLE -> stringResource(Res.string.feature_search_semantic_unavailable_hint)
        }

    text?.let {
        Text(
            text = it,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        bottom = MaterialTheme.spacing.small,
                        top = MaterialTheme.spacing.micro
                    ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SearchMessage(
    text: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spacing.screenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview
@Composable
private fun MessageSearchScreenPreview() {
    SparrowTheme {
        MessageSearchScreen(
            uiState =
                MessageSearchUiState(
                    query = "server address",
                    results =
                        listOf(
                            MessageSearchResultUi(
                                messageId = "message-1",
                                conversationId = "conversation-1",
                                conversationType = MessageSearchConversationType.GROUP,
                                contactId = null,
                                conversationName = "Development",
                                text = "The new server is running on 192.168.178.60.",
                                timestamp = "20.08.26 01:30"
                            ),
                            MessageSearchResultUi(
                                messageId = "message-2",
                                conversationId = "conversation-2",
                                conversationType = MessageSearchConversationType.DIRECT,
                                contactId = "contact-2",
                                conversationName = "Peter",
                                text = "Use the laptop address instead of the old machine.",
                                timestamp = "19.08.26 22:14"
                            )
                        ),
                    mode = MessageSearchMode.HYBRID
                ),
            onUiEvent = {}
        )
    }
}
