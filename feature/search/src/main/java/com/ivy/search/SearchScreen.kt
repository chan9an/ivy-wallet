package com.ivy.search

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.design.utils.IvyComponentPreview
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.legacy.ui.component.transaction.TransactionSelectionBar
import com.ivy.legacy.ui.component.transaction.neoTransactions
import com.ivy.legacy.utils.densityScope
import com.ivy.legacy.utils.keyboardOnlyWindowInsets
import com.ivy.legacy.utils.keyboardVisibleState
import com.ivy.navigation.SearchScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoTextField
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.rememberTransactionSelection
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import com.ivy.wallet.ui.theme.modal.DURATION_MODAL_ANIM
import kotlinx.collections.immutable.persistentListOf

@Composable
fun SearchScreen(screen: SearchScreen) {
    val viewModel: SearchViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()
    val nav = navigation()

    SearchUi(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
    )
}

/**
 * Neo-Hardware search: a [NeoTextField] and the matching transactions as tinted rows. Every row names the
 * account it was paid from / received into.
 */
@Composable
private fun SearchUi(
    uiState: SearchState,
    onEvent: (SearchEvent) -> Unit,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    var searchQuery by remember { mutableStateOf(uiState.searchQuery) }
    val selection = rememberTransactionSelection()

    LaunchedEffect(uiState.transactions) {
        // scroll to top when transactions are changed
        listState.animateScrollToItem(index = 0, scrollOffset = 0)
    }

    val emptyStateTitle = stringResource(R.string.no_transactions)
    val emptyStateText = stringResource(R.string.no_transactions_for_query, searchQuery)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
            .systemBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = NeoSpace.X6),
        ) {
            item {
                NeoTopBar(
                    title = stringResource(R.string.neo_search_title),
                    onBack = onBack,
                    modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                )
            }
            item {
                NeoTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onEvent(SearchEvent.Search(it))
                    },
                    placeholder = stringResource(R.string.search_transactions),
                    modifier = Modifier.padding(horizontal = NeoSpace.Screen, vertical = NeoSpace.X2),
                )
            }
            neoTransactions(
                baseData = AppBaseData(
                    baseCurrency = uiState.baseCurrency,
                    accounts = uiState.accounts,
                    categories = uiState.categories
                ),
                upcoming = NoDueSection,
                setUpcomingExpanded = { },
                overdue = NoDueSection,
                setOverdueExpanded = { },
                history = uiState.transactions,
                onPayOrGet = { },
                onSkipTransaction = { },
                onSkipAllTransactions = { },
                emptyStateTitle = emptyStateTitle,
                emptyStateText = emptyStateText,
                selection = selection,
            )

            item {
                val keyboardVisible by keyboardVisibleState()
                val keyboardShownInsetDp by animateDpAsState(
                    targetValue = densityScope {
                        if (keyboardVisible) keyboardOnlyWindowInsets().bottom.toDp() else 0.dp
                    },
                    animationSpec = tween(DURATION_MODAL_ANIM),
                    label = "keyboard inset",
                )

                // add keyboard height margin at the bottom so the list can scroll to the end
                Box(Modifier.height(keyboardShownInsetDp))
            }
        }
        TransactionSelectionBar(selection = selection)
    }
}

/** Search has no planned payments; the shared list wants both sections. */
private val NoDueSection = LegacyDueSection(
    trns = persistentListOf(),
    expanded = false,
    stats = IncomeExpensePair.zero(),
)

@Preview
@Composable
private fun Preview(isDark: Boolean = false) {
    NeoPreviewSurface(dark = isDark) {
        SearchUi(
            uiState = SearchState(
                searchQuery = "",
                transactions = persistentListOf(),
                baseCurrency = "",
                accounts = persistentListOf(),
                categories = persistentListOf(),
                shouldShowAccountSpecificColorInTransactions = false
            ),
            onEvent = {},
            onBack = {},
        )
    }
}

/** For screenshot testing */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchUiTest(isDark: Boolean) {
    IvyComponentPreview(theme = if (isDark) Theme.DARK else Theme.LIGHT) {
        Preview(isDark)
    }
}
