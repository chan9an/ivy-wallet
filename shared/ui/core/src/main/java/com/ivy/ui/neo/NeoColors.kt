package com.ivy.ui.neo

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Neo-Hardware color tokens (DESIGN.md §1.1). Screens use these only — never hex literals.
 * `onDark*` are the fixed colors used on the always-dark hero card, dock and slide track.
 */
@Immutable
data class NeoColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surface2: Color,
    val field: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val text: Color,
    val muted: Color,
    val faint: Color,
    val dotOff: Color,
    val inflow: Color,
    val outflow: Color,
    val sageDot: Color,
    val hero: Color,
    val dock: Color,
    val dockLine: Color,
    val track: Color,
    val signal: Color,
    val signalInk: Color,
    val onSignal: Color,
    val signalWash: Color,
    /** Rocker switch knob. */
    val knob: Color,
    /** Unselected lit columns in [com.ivy.ui.neo.components.DotMatrixColumns]. */
    val chartColumn: Color,
    val inflowRowTint: Color,
    val outflowRowTint: Color,
    val onDarkText: Color,
    val onDarkMuted: Color,
    val onDarkHairline: Color,
    val onDarkInflow: Color,
    val onDarkOutflow: Color,
)

private val Signal = Color(0xFFF2542D)
private val OnDarkText = Color(0xFFF2F1EC)
private val OnDarkMuted = Color(0xFF9C9A92)
private val OnDarkHairline = Color(0xFF2A2B30)
private val OnDarkInflow = Color(0xFF8FC1A0)
private val OnDarkOutflow = Color(0xFFE5906F)

val NeoDarkColors = NeoColors(
    isDark = true,
    canvas = Color(0xFF0B0B0D),
    surface = Color(0xFF151619),
    surface2 = Color(0xFF1B1C20),
    field = Color(0xFF0F1012),
    hairline = Color(0xFF262830),
    hairlineStrong = Color(0xFF3A3C44),
    text = Color(0xFFF2F1EC),
    muted = Color(0xFF8A8C94),
    faint = Color(0xFF34363D),
    dotOff = Color(0xFF23252B),
    inflow = Color(0xFF8FC1A0),
    outflow = Color(0xFFE5906F),
    sageDot = Color(0xFF8FC1A0),
    hero = Color(0xFF151619),
    dock = Color(0xFF151619),
    dockLine = Color(0xFF2A2C33),
    track = Color(0xFF0B0B0D),
    signal = Signal,
    signalInk = Signal,
    onSignal = Color(0xFF121214),
    signalWash = Signal.copy(alpha = 0.12f),
    knob = Color(0xFF2A2C32),
    chartColumn = Color(0xFFC9C8C2),
    inflowRowTint = Color(0xFF8FC1A0).copy(alpha = 0.06f),
    outflowRowTint = Color(0xFFE5906F).copy(alpha = 0.045f),
    onDarkText = OnDarkText,
    onDarkMuted = OnDarkMuted,
    onDarkHairline = OnDarkHairline,
    onDarkInflow = OnDarkInflow,
    onDarkOutflow = OnDarkOutflow,
)

val NeoLightColors = NeoColors(
    isDark = false,
    canvas = Color(0xFFF4F3EF),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF7F6F2),
    field = Color(0xFFEEEDE7),
    hairline = Color(0xFFE4E2DA),
    hairlineStrong = Color(0xFFC9C6BC),
    text = Color(0xFF121214),
    muted = Color(0xFF66645D),
    faint = Color(0xFFDCD9D0),
    dotOff = Color(0xFFE9E7E0),
    inflow = Color(0xFF3D7A52),
    outflow = Color(0xFFA9472B),
    sageDot = Color(0xFF6E9C7C),
    hero = Color(0xFF121214),
    dock = Color(0xFF121214),
    dockLine = Color(0xFF121214),
    track = Color(0xFF121214),
    signal = Signal,
    signalInk = Color(0xFFB83C1B),
    onSignal = Color(0xFF121214),
    signalWash = Signal.copy(alpha = 0.10f),
    knob = Color(0xFFFFFFFF),
    chartColumn = Color(0xFF3A3B40),
    inflowRowTint = Color(0xFF3D7A52).copy(alpha = 0.05f),
    outflowRowTint = Color(0xFFA9472B).copy(alpha = 0.035f),
    onDarkText = OnDarkText,
    onDarkMuted = OnDarkMuted,
    onDarkHairline = OnDarkHairline,
    onDarkInflow = OnDarkInflow,
    onDarkOutflow = OnDarkOutflow,
)

private val FaceFF1F2024 = Color(0xFF1F2024)
private val FaceFF131417 = Color(0xFF131417)
private val FaceFF0E0F11 = Color(0xFF0E0F11)
private val FaceFF2A2C33 = Color(0xFF2A2C33)
private val Face1FFFFFFF = Color(0x1FFFFFFF)
private val FaceFFCFCCC3 = Color(0xFFCFCCC3)
private val FaceFFECEAE4 = Color(0xFFECEAE4)
private val FaceFFC2BFB5 = Color(0xFFC2BFB5)
private val FaceFFB5B2A8 = Color(0xFFB5B2A8)
private val Face99FFFFFF = Color(0x99FFFFFF)
private val FaceFF121214 = Color(0xFF121214)
private val FaceFF55534C = Color(0xFF55534C)
private val FaceFF3A3C42 = Color(0xFF3A3C42)
private val FaceFF26282D = Color(0xFF26282D)
private val FaceFF45474E = Color(0xFF45474E)
private val Face26FFFFFF = Color(0x26FFFFFF)

/** Card faces for [com.ivy.ui.neo.components.CardDeck] (DESIGN.md §2.10): gradient stops, edge and ink. */
enum class NeoCardFace(
    val stops: List<Color>,
    val edge: Color,
    val highlight: Color,
    val ink: Color,
    val inkMuted: Color,
) {
    OBSIDIAN(
        stops = listOf(FaceFF1F2024, FaceFF131417, FaceFF0E0F11),
        edge = FaceFF2A2C33,
        highlight = Face1FFFFFFF,
        ink = OnDarkText,
        inkMuted = OnDarkMuted,
    ),
    TITANIUM(
        stops = listOf(FaceFFCFCCC3, FaceFFECEAE4, FaceFFC2BFB5),
        edge = FaceFFB5B2A8,
        highlight = Face99FFFFFF,
        ink = FaceFF121214,
        inkMuted = FaceFF55534C,
    ),
    GRAPHITE(
        stops = listOf(FaceFF3A3C42, FaceFF26282D),
        edge = FaceFF45474E,
        highlight = Face26FFFFFF,
        ink = OnDarkText,
        inkMuted = OnDarkMuted,
    ),
}
