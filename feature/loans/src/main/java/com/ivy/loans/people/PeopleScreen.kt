package com.ivy.loans.people

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.data.model.LoanType
import com.ivy.design.l0_system.Green
import com.ivy.design.l0_system.Orange
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.navigation.PeopleScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.LocalAppHaptics
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.haptics.perform
import java.util.UUID

@Composable
fun PeopleScreen(@Suppress("UNUSED_PARAMETER") screen: PeopleScreen) {
    val viewModel: PeopleViewModel = viewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    PeopleUi(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
        onOpenLoan = { nav.navigateTo(LoanDetailsScreen(loanId = it)) },
    )
}

@Composable
fun PeopleUi(
    state: PeopleState,
    onEvent: (PeopleEvent) -> Unit,
    onBack: () -> Unit,
    onOpenLoan: (UUID) -> Unit,
) {
    val haptics = LocalAppHaptics.current
    val dispatch: (PeopleEvent) -> Unit = remember(onEvent, haptics) {
        { event ->
            haptics.perform(
                when (event) {
                    PeopleEvent.ToggleShowSettled -> HapticKind.TICK
                    is PeopleEvent.TogglePerson -> HapticKind.CLICK
                }
            )
            onEvent(event)
        }
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(UI.colors.pure)
            .systemBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.people),
                    style = UI.typo.h2.style(fontWeight = FontWeight.ExtraBold)
                )
                TextButton(onClick = hapticOnClick(HapticKind.CLICK, onBack)) {
                    Text(stringResource(R.string.people_back))
                }
            }
        }

        item { SummaryHeader(state) }

        if (state.settledCount > 0) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.people_show_settled, state.settledCount),
                        style = UI.typo.b2.style(fontWeight = FontWeight.SemiBold)
                    )
                    Switch(
                        checked = state.showSettled,
                        onCheckedChange = { dispatch(PeopleEvent.ToggleShowSettled) }
                    )
                }
            }
        }

        if (!state.loading && state.people.isEmpty()) {
            item {
                Text(
                    text = if (state.totalPeople == 0) {
                        stringResource(R.string.people_empty)
                    } else {
                        stringResource(R.string.people_all_settled)
                    },
                    style = UI.typo.b1.style(color = UI.colors.gray)
                )
            }
        }

        items(state.people, key = { it.key }) { person ->
            PersonCard(person = person, onEvent = dispatch, onOpenLoan = onOpenLoan)
        }
    }
}

@Composable
private fun SummaryHeader(state: PeopleState) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SummaryTile(
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.people_owed_to_you),
            amount = state.owedToYou,
            color = Green,
        )
        SummaryTile(
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.people_you_owe),
            amount = state.youOwe,
            color = Orange,
        )
    }
}

@Composable
private fun SummaryTile(
    label: String,
    amount: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .padding(16.dp)
    ) {
        Text(text = label, style = UI.typo.c.style(color = UI.colors.gray, fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.height(4.dp))
        Text(text = amount, style = UI.typo.b1.style(color = color, fontWeight = FontWeight.ExtraBold))
    }
}

@Composable
private fun PersonCard(
    person: PersonUi,
    onEvent: (PeopleEvent) -> Unit,
    onOpenLoan: (UUID) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onEvent(PeopleEvent.TogglePerson(person.key)) }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = person.name,
                style = UI.typo.b1.style(fontWeight = FontWeight.ExtraBold)
            )
            Text(
                text = when (person.status) {
                    PersonStatus.OWES_YOU -> stringResource(R.string.people_owes_you, person.amount)
                    PersonStatus.YOU_OWE -> stringResource(R.string.people_you_owe_amount, person.amount)
                    PersonStatus.SETTLED -> stringResource(R.string.people_settled)
                },
                style = UI.typo.b2.style(
                    fontWeight = FontWeight.Bold,
                    color = when (person.status) {
                        PersonStatus.OWES_YOU -> Green
                        PersonStatus.YOU_OWE -> Orange
                        PersonStatus.SETTLED -> UI.colors.gray
                    }
                )
            )
            Text(
                modifier = Modifier.padding(start = 8.dp),
                text = if (person.expanded) "▴" else "▾",
                style = UI.typo.b2.style(color = UI.colors.gray)
            )
        }

        if (person.expanded) {
            person.loans.forEach { loan ->
                LoanSection(loan = loan, onOpenLoan = onOpenLoan)
            }
        }
    }
}

@Composable
private fun LoanSection(
    loan: PersonLoanUi,
    onOpenLoan: (UUID) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = loan.note ?: when (loan.type) {
                LoanType.LEND -> stringResource(R.string.people_lend)
                LoanType.BORROW -> stringResource(R.string.people_borrow)
            },
            style = UI.typo.b2.style(fontWeight = FontWeight.ExtraBold)
        )
        Text(
            text = stringResource(R.string.people_loan_progress, loan.paid, loan.total, loan.remaining),
            style = UI.typo.c.style(color = UI.colors.gray)
        )
        Spacer(Modifier.height(4.dp))
        Text(text = stringResource(R.string.people_history), style = UI.typo.c.style(fontWeight = FontWeight.Bold))
        loan.history.forEach { entry ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.dateTime,
                        style = UI.typo.c.style(color = UI.colors.gray)
                    )
                    val label = listOfNotNull(
                        entry.note,
                        stringResource(R.string.people_interest).takeIf { entry.isInterest },
                    ).joinToString(" · ")
                    if (label.isNotEmpty()) {
                        Text(text = label, style = UI.typo.c.style())
                    }
                }
                Text(
                    text = (if (entry.isIncrease) "+" else "−") + entry.amount,
                    style = UI.typo.b2.style(fontWeight = FontWeight.SemiBold)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = hapticOnClick(HapticKind.CLICK) { onOpenLoan(loan.loanId) }
        ) {
            Text(stringResource(R.string.people_open_loan))
        }
    }
}
