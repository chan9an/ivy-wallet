package com.ivy.ui.neo.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoCardFace
import com.ivy.ui.neo.NeoMotion
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.privacy.maskedIfPrivate
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class DeckCard(
    val name: String,
    /** Last four digits, or empty when unknown. */
    val lastDigits: String,
    /** Formatted limit, e.g. "₹2,00,000". */
    val limit: String,
    val face: NeoCardFace,
)

/**
 * A stack of up to three physical cards (DESIGN.md §2.10). The [selected] card is in front (y = 48dp), the
 * next ones peek behind at y = 24dp / 0dp, scaled 0.95 / 0.9. Tapping a card behind selects it.
 */
@Composable
fun CardDeck(
    cards: ImmutableList<DeckCard>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (cards.isEmpty()) return
    BoxWithConstraints(
        modifier = modifier
            .widthIn(max = CardWidth)
            .fillMaxWidth(),
    ) {
        val cardHeight = maxWidth / CardAspect
        Box(Modifier.height(cardHeight + FrontY)) {
            cards.forEachIndexed { index, card ->
                // depth 0 = front, 1 and 2 behind; anything deeper is hidden
                val depth = (index - selected).mod(cards.size)
                if (depth < MaxVisible) {
                    DeckItem(
                        card = card,
                        depth = depth,
                        onClick = { onSelect(index) },
                        modifier = Modifier.zIndex((MaxVisible - depth).toFloat()),
                    )
                }
            }
        }
    }
}

@Composable
private fun DeckItem(card: DeckCard, depth: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val y by animateDpAsState(FrontY - DepthStep * depth, NeoMotion.deck(), label = "deck-y")
    val scale by animateFloatAsState(1f - DepthScale * depth, NeoMotion.deck(), label = "deck-scale")
    val shape = RoundedCornerShape(CardRadius)
    Box(
        modifier = modifier
            .offset(y = y)
            .scale(scale)
            .fillMaxWidth()
            .aspectRatio(CardAspect)
            .clip(shape)
            .background(Brush.linearGradient(card.face.stops))
            .border(NeoStroke.Hairline, card.face.edge, shape)
            .clickable(role = Role.Tab, onClick = hapticOnClick(HapticKind.CLICK, onClick))
            .semantics {
                contentDescription = card.name
                selected = depth == 0
            },
    ) {
        // 1dp top highlight
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = CardRadius)
                .height(NeoStroke.Hairline)
                .background(card.face.highlight),
        )
        CardFaceContent(card)
    }
}

@Composable
private fun CardFaceContent(card: DeckCard) {
    val ink = card.face.ink
    Column(Modifier.fillMaxSize().padding(NeoSpace.X5)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = card.name.uppercase(),
                style = Neo.type.label.copy(color = ink),
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Box(Modifier.size(NotchWidth, NotchHeight).background(Neo.colors.signal, RoundedCornerShape(NotchHeight)))
        }
        Spacer(Modifier.height(NeoSpace.X4))
        Box(
            Modifier
                .size(ChipWidth, ChipHeight)
                .border(NeoStroke.Hairline, card.face.inkMuted, RoundedCornerShape(ChipRadius)),
        )
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.Bottom) {
            if (card.lastDigits.isNotBlank()) {
                Text(
                    text = stringResource(R.string.neo_card_number, card.lastDigits),
                    style = Neo.type.label.copy(color = card.face.inkMuted),
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.neo_limit).uppercase(),
                    style = Neo.type.label.copy(color = card.face.inkMuted),
                )
                Text(text = maskedIfPrivate(card.limit), style = Neo.type.bodyMedium.copy(color = ink))
            }
        }
    }
}

private val CardWidth = 350.dp
private const val CardAspect = 350f / 220f
private val CardRadius = 22.dp
private val FrontY = 48.dp
private val DepthStep = 24.dp
private const val DepthScale = 0.05f
private const val MaxVisible = 3
private val NotchWidth = 22.dp
private val NotchHeight = 6.dp
private val ChipWidth = 36.dp
private val ChipHeight = 26.dp
private val ChipRadius = 5.dp

private val SampleDeck = persistentListOf(
    DeckCard("Millennia", "4821", "₹2,00,000", NeoCardFace.OBSIDIAN),
    DeckCard("Travel Amex", "1009", "₹3,50,000", NeoCardFace.TITANIUM),
    DeckCard("RuPay Select", "", "₹75,000", NeoCardFace.GRAPHITE),
)

@Preview(name = "Deck · dark", widthDp = 380)
@Composable
private fun DeckDarkPreview() {
    NeoPreviewSurface(dark = true) { CardDeck(SampleDeck, selected = 0, onSelect = {}) }
}

@Preview(name = "Deck · light", widthDp = 380)
@Composable
private fun DeckLightPreview() {
    NeoPreviewSurface(dark = false) { CardDeck(SampleDeck, selected = 1, onSelect = {}) }
}
