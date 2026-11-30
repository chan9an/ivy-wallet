package com.ivy.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.components.HeroVeilSquares
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.PrivacyEyeButton
import com.ivy.ui.neo.components.StepAmount
import com.ivy.ui.neo.neoHeading
import java.math.BigDecimal
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Mono date + mixed-weight greeting, and the month selector (tap = choose period, swipe = previous/next).
 * The right edge is left free for the More menu button, which the legacy menu draws on top.
 */
@Composable
internal fun NeoHomeHeader(
    name: String,
    period: TimePeriod,
    onChoosePeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onPreviousPeriod: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = LocalTimeProvider.current.localNow()
    val greeting = stringResource(
        when (now.hour) {
            in 0 until NoonHour -> R.string.home_greeting_morning
            in NoonHour until EveningHour -> R.string.home_greeting_afternoon
            else -> R.string.home_greeting_evening
        }
    )
    val periodLabel = period.toDisplayShort(
        startDateOfMonth = ivyWalletCtx().startDayOfMonth,
        timeConverter = LocalTimeConverter.current,
        timeProvider = LocalTimeProvider.current,
        timeFormatter = LocalTimeFormatter.current,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = NeoSpace.X4, bottom = NeoSpace.X4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            NeoLabel(now.format(HeaderDate))
            Text(
                text = neoHeading(
                    if (name.isBlank()) greeting else stringResource(R.string.home_greeting_name, greeting, name)
                ),
                style = Neo.type.title.copy(color = Neo.colors.text),
                maxLines = 1,
                modifier = Modifier.testTag("home_greeting_text"),
            )
        }
        Box(
            modifier = Modifier
                .heightIn(min = NeoStroke.MinTouch)
                .clip(NeoShapes.Pill)
                .horizontalSwipeListener(
                    sensitivity = PeriodSwipeSensitivity,
                    state = rememberSwipeListenerState(),
                    onSwipeLeft = onNextPeriod,
                    onSwipeRight = onPreviousPeriod,
                )
                .clickable(
                    onClickLabel = stringResource(R.string.home_choose_period),
                    role = Role.Button,
                    onClick = hapticOnClick(HapticKind.CLICK, onChoosePeriod),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = periodLabel.uppercase(),
                style = Neo.type.label.copy(color = Neo.colors.text),
                modifier = Modifier
                    .border(NeoStroke.Hairline, Neo.colors.hairline, NeoShapes.Pill)
                    .padding(horizontal = NeoSpace.X3, vertical = NeoSpace.X2),
            )
        }
        // the legacy More menu draws its 40dp button here
        Spacer(Modifier.width(MoreMenuSlot))
    }
}

/** The always-dark hero: net balance + privacy eye, and this period's money in / out. */
@Suppress("LongParameterList")
@Composable
internal fun NeoHeroCard(
    currency: String,
    balance: BigDecimal,
    income: BigDecimal,
    expenses: BigDecimal,
    veiled: Boolean,
    hideIncome: Boolean,
    onToggleVeil: () -> Unit,
    onBalanceClick: () -> Unit,
    onIncomeClick: () -> Unit,
    onExpensesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Neo.colors
    val prefix = NeoMath.currencySymbol(currency)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(NeoShapes.Hero)
            .background(colors.hero, NeoShapes.Hero)
            .border(NeoStroke.Hairline, colors.onDarkHairline, NeoShapes.Hero)
            .padding(NeoSpace.X5),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X3),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NeoLabel(
                stringResource(R.string.home_net_balance),
                color = colors.onDarkMuted,
                modifier = Modifier.weight(1f)
            )
            PrivacyEyeButton(veiled = veiled, onToggle = onToggleVeil)
        }
        StepAmount(
            amount = balance,
            size = Neo.type.display.fontSize,
            color = colors.onDarkText,
            decimalsColor = colors.onDarkMuted,
            prefix = prefix,
            veiled = veiled,
            veilSquares = HeroVeilSquares,
            modifier = Modifier
                .clip(NeoShapes.Field)
                .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onBalanceClick))
                .testTag("home_balance"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
            FlowCell(
                label = stringResource(R.string.home_in),
                amount = income,
                prefix = prefix,
                color = colors.onDarkInflow,
                veiled = veiled || hideIncome,
                onClick = onIncomeClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_card_income"),
            )
            FlowCell(
                label = stringResource(R.string.home_out),
                amount = expenses,
                prefix = prefix,
                color = colors.onDarkOutflow,
                veiled = veiled,
                onClick = onExpensesClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_card_expense"),
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun FlowCell(
    label: String,
    amount: BigDecimal,
    prefix: String,
    color: Color,
    veiled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(NeoShapes.Row)
            .border(NeoStroke.Hairline, Neo.colors.onDarkHairline, NeoShapes.Row)
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onClick))
            .heightIn(min = NeoStroke.MinTouch)
            .padding(horizontal = NeoSpace.X3, vertical = NeoSpace.X2),
    ) {
        NeoLabel(label, color = Neo.colors.onDarkMuted)
        StepAmount(
            amount = amount,
            color = color,
            decimalsColor = Neo.colors.onDarkMuted,
            prefix = prefix,
            veiled = veiled,
        )
    }
}

private const val NoonHour = 12
private const val EveningHour = 17
private const val PeriodSwipeSensitivity = 75
private val MoreMenuSlot = 52.dp
private val HeaderDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE · d MMM", Locale.getDefault())
