package com.ivy.onboarding.steps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.legacy.IvyWalletPreview
import com.ivy.navigation.navigation
import com.ivy.onboarding.components.OnboardingProgressSlider
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.wallet.ui.theme.components.OnboardingButton

@Composable
fun OnboardingType(
    onStartImport: () -> Unit,
    onStartFresh: () -> Unit,
) {
    val nav = navigation()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = NeoSpace.Screen),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X4),
    ) {
        NeoTopBar(
            title = stringResource(R.string.import_csv_file),
            overline = stringResource(R.string.from_ivy_or_another_app),
            onBack = { nav.onBackPressed() },
        )

        Spacer(Modifier.weight(1f))

        Image(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            painter = painterResource(id = R.drawable.onboarding_illustration_import),
            contentDescription = "import illustration"
        )

        OnboardingProgressSlider(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            selectedStep = 0,
            stepsCount = 4,
        )

        Spacer(Modifier.weight(1f))

        Text(
            text = stringResource(R.string.importing_another_time_warning),
            style = Neo.type.body.copy(color = Neo.colors.muted),
        )

        NeoButton(
            text = stringResource(R.string.import_backup_file),
            onClick = onStartImport,
            primary = false,
            icon = R.drawable.ic_export_csv,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.weight(1f))

        OnboardingButton(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(R.string.start_fresh),
            hasNext = true,
            enabled = true
        ) {
            onStartFresh()
        }

        Spacer(Modifier.height(NeoSpace.X6))
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        OnboardingType(
            onStartImport = {}
        ) {
        }
    }
}
