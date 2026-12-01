package com.ivy.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.components.DotMatrixBar
import com.ivy.ui.neo.components.DuePill
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.SquircleAction
import com.ivy.ui.neo.components.StepAmount
import com.ivy.ui.privacy.maskedIfPrivate
import java.math.BigDecimal

/** The four daily actions; Quick Log (formerly AI Paste) is the only one in `signal`. */
@Composable
internal fun HomeQuickActions(
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_quick_actions"),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        SquircleAction(
            icon = R.drawable.home_more_menu_ai_import,
            label = stringResource(R.string.home_quick_ai_paste),
            onClick = { onEvent(HomeEvent.OpenAiPaste) },
            primary = true,
        )
        SquircleAction(
            icon = R.drawable.ic_expense,
            label = stringResource(R.string.home_quick_expense),
            onClick = { onEvent(HomeEvent.AddExpense) },
        )
        SquircleAction(
            icon = R.drawable.home_more_menu_people,
            label = stringResource(R.string.home_quick_splits),
            onClick = { onEvent(HomeEvent.OpenPeople) },
        )
        SquircleAction(
            icon = R.drawable.ic_vue_money_card,
            label = stringResource(R.string.home_quick_credit_cards),
            onClick = { onEvent(HomeEvent.OpenCreditCards) },
        )
    }
}

/** A card's cycle guardrail: 30×3 dot meter, due pill and "₹X left · ₹Y/day for N days". */
@Composable
internal fun HomeCardGuardrail(
    card: HomeCreditCardUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Neo.colors
    NeoCard(
        modifier = modifier
            .clip(NeoShapes.Card)
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onClick))
            .testTag("home_credit_cards_summary"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                NeoLabel(card.name)
                StepAmount(amount = card.outstanding, size = Neo.type.section.fontSize, prefix = card.currencyPrefix)
            }
            if (!card.isOverdue) DuePill(days = card.daysUntilDue.toInt())
        }
        DotMatrixBar(fraction = card.usedFraction)
        Text(text = guardrailLine(card), style = Neo.type.caption.copy(color = colors.muted))
    }
}

@Composable
private fun guardrailLine(card: HomeCreditCardUi): String {
    val left = maskedIfPrivate(card.currencyPrefix + NeoMath.splitAmount(card.left.abs(), decimals = 0).whole)
    return when {
        card.hasCap && card.left.signum() < 0 -> stringResource(R.string.home_guardrail_over, left)
        card.hasCap -> stringResource(
            R.string.home_guardrail_left,
            left,
            maskedIfPrivate(card.currencyPrefix + NeoMath.splitAmount(card.perDay, decimals = 0).whole),
            card.daysLeftInCycle.toInt(),
        )
        else -> stringResource(R.string.home_guardrail_available, left)
    }
}

/** "Owed to you / You owe" from the people ledger. */
@Composable
internal fun HomePeopleTiles(
    people: HomePeopleUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_people_summary"),
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3),
    ) {
        PeopleTile(
            label = stringResource(R.string.people_owed_to_you),
            amount = people.owedToYou,
            prefix = people.currencyPrefix,
            color = Neo.colors.inflow,
            onClick = onClick,
            modifier = Modifier.weight(1f),
        )
        PeopleTile(
            label = stringResource(R.string.people_you_owe),
            amount = people.youOwe,
            prefix = people.currencyPrefix,
            color = Neo.colors.outflow,
            onClick = onClick,
            modifier = Modifier.weight(1f),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PeopleTile(
    label: String,
    amount: BigDecimal,
    prefix: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(NeoShapes.Card)
            .background(Neo.colors.surface, NeoShapes.Card)
            .border(NeoStroke.Hairline, Neo.colors.hairline, NeoShapes.Card)
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onClick))
            .padding(NeoSpace.X4),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X1),
    ) {
        NeoLabel(label)
        StepAmount(amount = amount, size = Neo.type.section.fontSize, color = color, prefix = prefix)
    }
}
