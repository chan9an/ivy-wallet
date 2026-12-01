package com.ivy.importdata.csvimport.flow.instructions

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.importdata.csvimport.flow.ImportSteps
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.legacy.utils.drawColoredShadow
import com.ivy.navigation.navigation
import com.ivy.onboarding.components.OnboardingToolbar
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoAttributeRow
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.SplitFlapCounter
import com.ivy.ui.neo.neoHeading
import com.ivy.wallet.ui.theme.components.GradientCutBottom
import com.ivy.wallet.ui.theme.components.IvyIcon
import com.ivy.wallet.ui.theme.components.OnboardingButton

@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.ImportInstructions(
    hasSkip: Boolean,
    importType: ImportType,

    onSkip: () -> Unit,
    onUploadClick: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        stickyHeader {
            val nav = navigation()
            OnboardingToolbar(
                hasSkip = hasSkip,
                onBack = { nav.onBackPressed() },
                onSkip = onSkip
            )
            // onboarding toolbar include paddingBottom 16.dp
        }

        item {
            Text(
                modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                text = neoHeading(stringResource(R.string.how_to_import)),
                style = Neo.type.title.copy(color = Neo.colors.text),
            )

            NeoLabel(
                text = stringResource(R.string.open),
                modifier = Modifier.padding(start = NeoSpace.Screen, top = NeoSpace.X2),
            )

            Spacer(Modifier.height(NeoSpace.X5))

            App(
                importType = importType
            )

            Spacer(Modifier.height(NeoSpace.X5))
        }

        item {
            NeoLabel(
                text = stringResource(R.string.steps),
                modifier = Modifier.padding(start = NeoSpace.Screen, top = NeoSpace.X2, bottom = NeoSpace.X3),
            )

            importType.ImportSteps(onUploadClick = onUploadClick)
        }

        item {
            // last spacer
            Spacer(Modifier.height(96.dp))
        }
    }

    GradientCutBottom(
        height = 96.dp
    )
}

@Composable
fun VideoArticleRow(
    videoUrl: String?,
    articleUrl: String?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        val rootScreen = com.ivy.legacy.rootScreen()

        Spacer(Modifier.width(16.dp))

        if (videoUrl != null) {
            VideoButton(
                modifier = Modifier.weight(1f)
            ) {
                rootScreen.openUrlInBrowser(videoUrl)
            }
        }

        if (videoUrl != null && articleUrl != null) {
            Spacer(Modifier.width(8.dp))
        }

        if (articleUrl != null) {
            ArticleButton(
                modifier = Modifier.weight(1f)
            ) {
                rootScreen.openUrlInBrowser(articleUrl)
            }
        }

        Spacer(Modifier.width(16.dp))
    }
}

@Composable
fun VideoButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    InstructionButton(
        modifier = modifier,
        icon = R.drawable.ic_import_video,
        caption = stringResource(R.string.how_to),
        text = stringResource(R.string.video)
    ) {
        onClick()
    }
}

@Composable
fun ArticleButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    InstructionButton(
        modifier = modifier,
        icon = R.drawable.ic_import_web,
        caption = stringResource(R.string.how_to),
        text = stringResource(R.string.article)
    ) {
        onClick()
    }
}

@Composable
fun InstructionButton(
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int?,
    caption: String,
    text: String,

    onClick: () -> Unit
) {
    NeoAttributeRow(
        title = text,
        icon = icon,
        value = caption.uppercase(),
        valueColor = Neo.colors.muted,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
fun UploadFileStep(
    stepNumber: Int,
    text: String = stringResource(R.string.upload_csv_file),
    btnTitle: String = text,
    onUploadClick: () -> Unit
) {
    StepTitle(
        number = stepNumber,
        title = text
    )

    Spacer(Modifier.height(16.dp))

    OnboardingButton(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NeoSpace.Screen),
        text = btnTitle,
        hasNext = false,
        iconStart = R.drawable.ic_upload
    ) {
        onUploadClick()
    }
}

@Suppress("MultipleEmitters")
@Composable
fun StepTitle(
    number: Int,
    title: String,
    description: String? = null,
) {
    Row(
        modifier = Modifier.padding(horizontal = NeoSpace.Screen),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3),
    ) {
        // the step number on a split-flap cell
        SplitFlapCounter(value = number, minDigits = 1)

        Text(
            modifier = Modifier.weight(1f),
            text = title,
            style = Neo.type.bodyMedium.copy(color = Neo.colors.text),
        )
    }

    if (description != null) {
        Spacer(Modifier.height(NeoSpace.X1))

        Text(
            modifier = Modifier.padding(horizontal = NeoSpace.Screen),
            text = description,
            style = Neo.type.caption.copy(color = Neo.colors.muted),
        )
    }
}

@Composable
private fun App(
    importType: ImportType
) {
    val rootScreen = com.ivy.legacy.rootScreen()

    Row(
        modifier = Modifier
            .padding(horizontal = NeoSpace.Screen)
            .clickable {
                rootScreen.openGooglePlayAppPage(
                    appId = importType.appId()
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        IvyIcon(
            modifier = Modifier
                .drawColoredShadow(importType.color())
                .size(48.dp),
            icon = importType.logo(),
            tint = Color.Unspecified
        )

        Spacer(Modifier.width(16.dp))

        Text(
            text = importType.appName(),
            style = Neo.type.bodyMedium.copy(color = Neo.colors.text)
        )
    }
}

@ExperimentalFoundationApi
@Preview
@Composable
private fun Preview() {
    com.ivy.legacy.IvyWalletPreview {
        ImportInstructions(
            hasSkip = true,
            importType = ImportType.MONEY_MANAGER,
            onSkip = {}
        ) {
        }
    }
}
