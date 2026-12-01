package com.ivy.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ivy.budgets.model.DisplayBudget
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.utils.format
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.DotMatrixBar
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoEmptyState
import com.ivy.ui.neo.components.NeoIconButton
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.StepAmount
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType

@Composable
fun BoxWithConstraintsScope.BudgetScreen(screen: BudgetScreen) {
    val viewModel: BudgetViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    UI(
        state = uiState,
        onEvent = viewModel::onEvent
    )
}

@Composable
private fun BoxWithConstraintsScope.UI(
    state: BudgetScreenState,
    onEvent: (BudgetScreenEvent) -> Unit = {}
) {
    val nav = navigation()
    val openModal = { budget: Budget?, autoFocus: Boolean ->
        onEvent(
            BudgetScreenEvent.OnBudgetModalData(
                BudgetModalData(
                    budget = budget,
                    baseCurrency = state.baseCurrency,
                    categories = state.categories,
                    accounts = state.accounts,
                    autoFocusKeyboard = autoFocus
                )
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(NeoSpace.X3),
        ) {
            NeoTopBar(
                title = stringResource(R.string.budgets),
                onBack = { nav.back() },
                modifier = Modifier.padding(horizontal = NeoSpace.Screen),
            ) {
                NeoIconButton(
                    contentDescription = stringResource(R.string.reorder),
                    icon = R.drawable.ic_reorder,
                    onClick = { onEvent(BudgetScreenEvent.OnReorderModalVisible(true)) },
                    modifier = Modifier.testTag("reorder_button"),
                )
            }

            BudgetSummary(
                timeRange = state.timeRange,
                totalRemainingBudgetText = state.totalRemainingBudgetText,
                baseCurrency = state.baseCurrency,
                appBudgetMax = state.appBudgetMax,
                categoryBudgetsTotal = state.categoryBudgetsTotal,
                modifier = Modifier.padding(horizontal = NeoSpace.Screen),
            )

            for (item in state.budgets) {
                BudgetItem(
                    displayBudget = item,
                    baseCurrency = state.baseCurrency,
                    modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                ) {
                    openModal(item.budget, false)
                }
            }

            if (state.budgets.isEmpty()) {
                NeoEmptyState(
                    title = stringResource(R.string.no_budgets),
                    text = stringResource(R.string.no_budgets_text),
                    modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                )
            }

            Spacer(Modifier.height(BottomClearance)) // room above the add button
        }

        NeoButton(
            text = stringResource(R.string.add_budget),
            onClick = { openModal(null, true) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = NeoSpace.X5)
                .testTag("modal_add"),
        )
    }

    ReorderModalSingleType(
        visible = state.reorderModalVisible,
        initialItems = state.budgets,
        dismiss = {
            onEvent(BudgetScreenEvent.OnReorderModalVisible(false))
        },
        onReordered = { onEvent(BudgetScreenEvent.OnReorder(it)) }
    ) { _, item ->
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 24.dp)
                .padding(vertical = 8.dp),
            text = item.budget.name,
            style = Neo.type.section.copy(color = Neo.colors.text)
        )
    }

    BudgetModal(
        modal = state.budgetModalData,
        onCreate = { onEvent(BudgetScreenEvent.OnCreateBudget(it)) },
        onEdit = { onEvent(BudgetScreenEvent.OnEditBudget(it)) },
        onDelete = { onEvent(BudgetScreenEvent.OnDeleteBudget(it)) },
        dismiss = {
            onEvent(BudgetScreenEvent.OnBudgetModalData(null))
        }
    )
}

@Composable
private fun BudgetSummary(
    timeRange: com.ivy.legacy.data.model.FromToTimeRange?,
    totalRemainingBudgetText: String?,
    baseCurrency: String,
    appBudgetMax: Double,
    categoryBudgetsTotal: Double,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NeoSpace.X1)) {
        if (timeRange != null) {
            NeoLabel(timeRange.toDisplay(LocalTimeFormatter.current))
        }

        if (categoryBudgetsTotal > 0 || appBudgetMax > 0) {
            val categoryBudgetText = if (categoryBudgetsTotal > 0) {
                stringResource(
                    R.string.for_categories,
                    categoryBudgetsTotal.format(baseCurrency),
                    baseCurrency
                )
            } else {
                ""
            }

            val appBudgetMaxText = if (appBudgetMax > 0) {
                stringResource(
                    R.string.app_budget,
                    appBudgetMax.format(baseCurrency),
                    baseCurrency
                )
            } else {
                ""
            }

            val hasBothBudgetTypes =
                categoryBudgetText.isNotBlank() && appBudgetMaxText.isNotBlank()
            Text(
                modifier = Modifier.testTag("budgets_info_text"),
                text = if (hasBothBudgetTypes) {
                    stringResource(
                        R.string.budget_info_both,
                        categoryBudgetText,
                        appBudgetMaxText
                    )
                } else {
                    stringResource(R.string.budget_info, categoryBudgetText, appBudgetMaxText)
                },
                style = Neo.type.caption.copy(color = Neo.colors.muted)
            )

            if (totalRemainingBudgetText != null) {
                Text(
                    text = totalRemainingBudgetText,
                    style = Neo.type.caption.copy(color = Neo.colors.muted)
                )
            }
        }
    }
}

@Composable
private fun BudgetItem(
    displayBudget: DisplayBudget,
    baseCurrency: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val budget = displayBudget.budget.amount
    val spent = displayBudget.spentAmount
    val left = budget - spent
    val prefix = NeoMath.currencySymbol(baseCurrency)
    NeoCard(
        modifier = modifier
            .clip(NeoShapes.Card)
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onClick)),
        contentPadding = NeoSpace.X4,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayBudget.budget.name,
                    style = Neo.type.section.copy(color = Neo.colors.text),
                    maxLines = 1,
                )
                NeoLabel(determineBudgetType(displayBudget.budget.parseCategoryIds().size))
            }
            StepAmount(amount = budget.toBigDecimal(), prefix = prefix)
        }

        // spent / budget as a dot-matrix bar; it turns to the heat ramp as the budget fills up
        DotMatrixBar(
            fraction = if (budget > 0) (spent / budget).toFloat() else 0f,
            columns = BarColumns,
            rows = BarRows,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            NeoLabel(stringResource(R.string.budget_spent_label), modifier = Modifier.weight(1f))
            StepAmount(amount = spent.toBigDecimal(), prefix = prefix, color = Neo.colors.outflow)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            NeoLabel(stringResource(R.string.budget_left_label), modifier = Modifier.weight(1f))
            StepAmount(
                amount = left.toBigDecimal(),
                prefix = prefix,
                color = if (left < 0) Neo.colors.outflow else Neo.colors.inflow,
            )
        }
    }
}

private val BottomClearance = 120.dp
private const val BarColumns = 30
private const val BarRows = 2
