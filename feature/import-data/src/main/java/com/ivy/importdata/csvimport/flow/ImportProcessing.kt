package com.ivy.importdata.csvimport.flow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.legacy.IvyWalletPreview
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.DotMatrixBar
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.SplitFlapCounter
import com.ivy.ui.neo.neoHeading

@Composable
fun ImportProcessing(
    progressPercent: Int
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
            .systemBarsPadding()
            .padding(horizontal = NeoSpace.Screen),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(80.dp))

        Text(
            text = neoHeading(stringResource(R.string.please_wait)),
            style = Neo.type.title.copy(color = Neo.colors.text),
        )

        Spacer(Modifier.height(NeoSpace.X6))

        // the progress as a split-flap tally
        SplitFlapCounter(
            value = progressPercent.coerceIn(0, MaxPercent),
            minDigits = 3,
            description = "$progressPercent%",
        )

        Spacer(Modifier.weight(1f))

        NeoLabel(stringResource(R.string.importing_the_csv_file))

        Spacer(Modifier.height(NeoSpace.X4))

        DotMatrixBar(
            fraction = progressPercent.coerceIn(0, MaxPercent) / MaxPercent.toFloat(),
            columns = BarColumns,
            rows = 2,
        )

        Spacer(Modifier.height(NeoSpace.X8))
    }
}

private const val MaxPercent = 100
private const val BarColumns = 30



@Preview
@Composable
private fun Preview() {
    com.ivy.legacy.IvyWalletPreview {
        ImportProcessing(
            progressPercent = 49
        )
    }
}
