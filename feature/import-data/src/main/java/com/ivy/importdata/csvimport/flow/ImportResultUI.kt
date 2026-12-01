package com.ivy.importdata.csvimport.flow

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.data.backup.ImportResult
import com.ivy.legacy.utils.format
import com.ivy.navigation.CSVScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.wallet.ui.theme.components.OnboardingButton
import kotlinx.collections.immutable.persistentListOf

@SuppressLint("ComposeModifierMissing")
@Composable
fun ImportResultUI(
    result: ImportResult,
    launchedFromOnboarding: Boolean,
    isManualCsvImport: Boolean = false,
    onTryAgain: (() -> Unit)? = null,
    onFinish: () -> Unit,
) {
    val nav = navigation()
    val importSuccess = result.transactionsImported > 0 &&
            result.transactionsImported > result.rowsFound / 2
    val successPercent = if (result.rowsFound > 0) {
        (result.transactionsImported / result.rowsFound.toDouble()) * 100
    } else {
        0.0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = NeoSpace.Screen),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X4),
    ) {
        NeoTopBar(
            title = if (importSuccess) stringResource(R.string.success) else stringResource(R.string.failure),
            onBack = { nav.onBackPressed() },
        )

        SuccessSectionUI(
            result = result,
            successPercent = successPercent,
        )

        FailedSectionUI(
            result = result,
            successPercent = successPercent,
        )

        if (!isManualCsvImport) {
            Text(
                text = stringResource(R.string.csv_import_failed),
                style = Neo.type.body.copy(color = Neo.colors.text),
            )

            NeoButton(
                text = stringResource(id = R.string.manual_csv_import),
                primary = false,
                onClick = {
                    nav.navigateTo(CSVScreen(launchedFromOnboarding = launchedFromOnboarding))
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.weight(1f))

        OnboardingButton(
            Modifier.fillMaxWidth(),
            text = stringResource(R.string.finish),
            hasNext = true,
            enabled = true
        ) {
            onFinish()
        }

        if (onTryAgain != null) {
            NeoButton(
                text = stringResource(R.string.try_again),
                primary = false,
                onClick = onTryAgain,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(NeoSpace.X4))
    }
}

@Composable
private fun SuccessSectionUI(
    result: ImportResult,
    successPercent: Double,
) {
    NeoCard {
        NeoLabel(stringResource(R.string.imported), color = Neo.colors.inflow)
        Text(
            text = "${successPercent.format(2)}%",
            style = Neo.type.display.copy(color = Neo.colors.text),
        )
        Text(
            text = stringResource(R.string.transactions_imported, result.transactionsImported),
            style = Neo.type.body.copy(color = Neo.colors.muted),
        )
        Text(
            text = stringResource(R.string.accounts_imported, result.accountsImported),
            style = Neo.type.body.copy(color = Neo.colors.muted),
        )
        Text(
            text = stringResource(R.string.categories_imported, result.categoriesImported),
            style = Neo.type.body.copy(color = Neo.colors.muted),
        )
    }
}

@Composable
private fun FailedSectionUI(
    result: ImportResult,
    successPercent: Double,
) {
    NeoCard {
        NeoLabel(stringResource(R.string.failed), color = Neo.colors.outflow)
        Text(
            text = "${(100 - successPercent).format(2)}%",
            style = Neo.type.display.copy(color = Neo.colors.text),
        )
        Text(
            text = stringResource(
                R.string.rows_from_csv_not_recognized,
                result.rowsFound - result.transactionsImported
            ),
            style = Neo.type.body.copy(color = Neo.colors.muted),
        )
    }
}

@Preview(device = "id:pixel_3", showBackground = true, showSystemUi = true)
@Composable
private fun Preview() {
    com.ivy.legacy.IvyWalletPreview {
        ImportResultUI(
            result = ImportResult(
                rowsFound = 356,
                transactionsImported = 320,
                accountsImported = 4,
                categoriesImported = 13,
                failedRows = persistentListOf()
            ),
            launchedFromOnboarding = false,
        ) {
        }
    }
}
