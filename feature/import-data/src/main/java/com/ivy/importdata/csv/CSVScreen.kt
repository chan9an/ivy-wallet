package com.ivy.importdata.csv

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.design.utils.thenIf
import com.ivy.importdata.csvimport.flow.ImportProcessing
import com.ivy.importdata.csvimport.flow.ImportResultUI
import com.ivy.navigation.CSVScreen
import com.ivy.onboarding.viewmodel.OnboardingViewModel
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoTextField
import com.ivy.ui.neo.neoHeading
import kotlin.math.abs

@Composable
fun CSVScreen(
    screen: CSVScreen,
) {
    val viewModel: CSVViewModel = viewModel()
    val state = viewModel.uiState()
    val onboardingViewModel: OnboardingViewModel = viewModel()

    when (val ui = state.uiState) {
        UIState.Idle -> ImportUI(
            state = state,
            launchedFromOnboarding = screen.launchedFromOnboarding,
            onEvent = viewModel::onEvent
        )

        is UIState.Processing -> ImportProcessing(progressPercent = ui.percent)
        is UIState.Result -> ImportResultUI(
            result = ui.importResult,
            isManualCsvImport = true,
            launchedFromOnboarding = screen.launchedFromOnboarding,
            onTryAgain = null,
            onFinish = {
                viewModel.onEvent(
                    CSVEvent.FinishImport(
                        launchedFromOnboarding = screen.launchedFromOnboarding,
                        onboardingViewModel = onboardingViewModel,
                    )
                )
            }
        )
    }
}

@Composable
private fun ImportUI(
    state: CSVState,
    launchedFromOnboarding: Boolean,
    onEvent: (CSVEvent) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
            .systemBarsPadding(),
        contentPadding = PaddingValues(
            horizontal = NeoSpace.X4,
            vertical = NeoSpace.X4,
        )
    ) {
        item(key = "import_btn") {
            Spacer8()
            Spacer8()
            ImportButton(
                onFilePick = {
                    onEvent(CSVEvent.FilePicked(it))
                }
            )
            if (!launchedFromOnboarding) {
                Spacer8()
                Text(
                    text = stringResource(R.string.warning_import_csv_file).trimIndent(),
                    style = Neo.type.caption.copy(color = Neo.colors.outflow, fontWeight = FontWeight.Bold),
                )
            } else {
                Spacer8()
                Spacer8()
                Text(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    text = stringResource(R.string.import_a_csv_file_to_continue),
                    style = Neo.type.bodyMedium.copy(color = Neo.colors.text),
                )
            }
        }
        if (state.csv != null) {
            spacer8()
            csvTable(state.csv)
        }
        if (state.columns != null && state.important != null) {
            importantFields(state.columns, importantFields = state.important, onEvent = onEvent)
        }
        if (state.columns != null && state.transfer != null) {
            transferFields(state.columns, state.transfer, onEvent = onEvent)
        }
        if (state.columns != null && state.optional != null) {
            optionalFields(state.columns, state.optional, onEvent = onEvent)
        }
        continueButton(state.continueEnabled, onEvent)
    }
}

@Composable
private fun ImportButton(
    onFilePick: (Uri) -> Unit,
) {
    val ivyContext = com.ivy.legacy.ivyWalletCtx()
    NeoButton(
        text = stringResource(R.string.import_csv_file),
        onClick = {
            ivyContext.openFile {
                onFilePick(it)
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

fun LazyListScope.spacer8() {
    item {
        Spacer8()
    }
}

@Composable
fun Spacer8(horizontal: Boolean = false) {
    if (horizontal) {
        Spacer(modifier = Modifier.width(8.dp))
    } else {
        Spacer(modifier = Modifier.height(8.dp))
    }
}

private fun LazyListScope.csvTable(
    csv: List<CSVRow>,
) {
    item {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            val visibleRows = remember(csv) { csv.take(10) }
            visibleRows.forEachIndexed { index, row ->
                CSVRow(row = row, header = index == 0, even = index % 2 == 0)
            }
        }
    }
}

@Composable
private fun CSVRow(
    row: CSVRow,
    header: Boolean,
    even: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
    ) {
        row.values.forEach { value ->
            CSVCell(text = value, header = header, even = even)
        }
    }
}

@Composable
private fun CSVCell(
    text: String,
    header: Boolean,
    even: Boolean,
) {
    val colors = Neo.colors
    Text(
        modifier = Modifier
            .width(140.dp)
            .border(NeoStroke.Hairline, colors.hairline)
            .thenIf(even) {
                this.background(colors.surface)
            }
            .padding(all = 4.dp),
        text = text.ifEmpty { " " },
        style = Neo.type.caption.copy(
            color = if (header) colors.text else colors.muted,
            fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
        ),
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
    )
}

private fun <M> LazyListScope.mappingRow(
    columns: CSVRow,
    mapping: ColumnMapping<M>,
    status: MappingStatus,
    onMapTo: (Int, String) -> Unit,
    metadataContent: (@Composable (M) -> Unit)? = null,
) {
    item {
        Spacer8()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = NeoStroke.Hairline,
                    color = when {
                        mapping.required && !status.success -> Neo.colors.outflow
                        status.success -> Neo.colors.inflow
                        else -> Neo.colors.hairline
                    },
                    shape = NeoShapes.Row,
                )
                .padding(NeoSpace.X3)
        ) {
            Text(
                text = mapping.ivyColumn,
                style = Neo.type.section.copy(color = Neo.colors.text),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = mapping.helpInfo, style = Neo.type.caption.copy(color = Neo.colors.muted))
            Spacer8()
            NeoLabel("Choose a matching CSV column:")
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                columns.values.forEachIndexed { index, column ->
                    EnabledButton(
                        text = column,
                        enabled = column == mapping.name
                    ) {
                        onMapTo(index, column)
                    }
                    Spacer(Modifier.width(8.dp))
                }
            }

            if (metadataContent != null) {
                Spacer8()
                metadataContent(mapping.metadata)
            }

            if (status.sampleValues.isNotEmpty()) {
                Spacer8()
                CSVRow(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    row = CSVRow(status.sampleValues),
                    header = false,
                    even = true
                )
            }
        }
    }
}

fun LazyListScope.sectionDivider(text: String) {
    item {
        Spacer(modifier = Modifier.height(24.dp))
        Text(text = neoHeading(text), style = Neo.type.section.copy(color = Neo.colors.text))
        Text(
            text = """
                Match the CSV column with the appropriate Ivy type.
                If the parsing is successful the border will turn green.
            """.trimIndent(),
            style = Neo.type.caption.copy(color = Neo.colors.muted)
        )
        Spacer8()
    }
}

// region Important
fun LazyListScope.importantFields(
    columns: CSVRow,
    importantFields: ImportantFields,
    onEvent: (CSVEvent) -> Unit,
) {
    sectionDivider("Important")
    mappingRow(
        columns = columns,
        mapping = importantFields.amount,
        status = importantFields.amountStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapAmount(
                    index,
                    name
                )
            )
        },
        metadataContent = { multiplier ->
            AmountMetadata(multiplier = multiplier, onMetaChange = {
                onEvent(CSVEvent.AmountMultiplier(it))
            })
        }
    )
    mappingRow(
        columns = columns,
        mapping = importantFields.type,
        status = importantFields.typeStatus,
        onMapTo = { index, name -> onEvent(CSVEvent.MapType(index, name)) },
        metadataContent = {
            TypeMetadata(metadata = it, onEvent = onEvent)
        }
    )
    mappingRow(
        columns = columns,
        mapping = importantFields.date,
        status = importantFields.dateStatus,
        onMapTo = { index, name -> onEvent(CSVEvent.MapDate(index, name)) },
        metadataContent = {
            DateMetadataUI(metadata = it, onEvent = onEvent)
        }
    )
    mappingRow(
        columns = columns,
        mapping = importantFields.account,
        status = importantFields.accountStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapAccount(
                    index,
                    name
                )
            )
        },
    )
    mappingRow(
        columns = columns,
        mapping = importantFields.accountCurrency,
        status = importantFields.accountCurrencyStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapAccountCurrency(
                    index,
                    name
                )
            )
        },
    )
}

@Composable
private fun AmountMetadata(
    multiplier: Int,
    onMetaChange: (Int) -> Unit,
) {
    NeoLabel("Multiplier")
    Row(verticalAlignment = Alignment.CenterVertically) {
        NeoButton(
            text = "/10",
            primary = false,
            height = 40.dp,
            onClick = {
                onMetaChange(
                    when {
                        multiplier < 0 -> multiplier * 10
                        multiplier == 1 -> -10
                        else -> multiplier / 10
                    }
                )
            },
        )
        Spacer8(horizontal = true)
        Text(
            text = when {
                multiplier < 0 -> "/${abs(multiplier)}"
                multiplier > 1 -> "*${abs(multiplier)}"
                else -> "None"
            },
            style = Neo.type.bodyMedium.copy(color = Neo.colors.signalInk),
        )
        Spacer8(horizontal = true)
        NeoButton(
            text = "*10",
            primary = false,
            height = 40.dp,
            onClick = {
                onMetaChange(
                    when {
                        multiplier == -10 -> 1
                        multiplier == -1 -> 10
                        multiplier > 0 -> multiplier * 10
                        else -> multiplier / 10
                    }
                )
            },
        )
    }
}

// region Type Metadata
@Composable
private fun TypeMetadata(
    metadata: TrnTypeMetadata,
    onEvent: (CSVEvent) -> Unit,
) {
    val onTypeMetaEvent = { newMeta: TrnTypeMetadata ->
        onEvent(CSVEvent.TypeMetaChange(newMeta))
    }

    LabelContainsField(
        label = "Income",
        value = metadata.income,
        onValueChange = {
            onTypeMetaEvent(metadata.copy(income = it))
        }
    )
    Spacer8()
    LabelContainsField(
        label = "Expense",
        value = metadata.expense,
        onValueChange = {
            onTypeMetaEvent(metadata.copy(expense = it))
        }
    )
    Spacer8()
    NeoLabel("(optional)")
    LabelContainsField(
        label = "Transfer",
        value = metadata.transfer ?: "",
        onValueChange = {
            onTypeMetaEvent(metadata.copy(transfer = it))
        }
    )
}

@Composable
fun LabelContainsField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = Neo.type.bodyMedium.copy(color = Neo.colors.signalInk))
        Text(text = " contains ", style = Neo.type.caption.copy(color = Neo.colors.muted))
        Spacer8(horizontal = true)
        var textField by remember { mutableStateOf(value) }
        NeoTextField(
            value = textField,
            onValueChange = {
                textField = it
                onValueChange(it)
            },
            modifier = Modifier.weight(1f),
        )
    }
}
// endregion

@Composable
private fun DateMetadataUI(
    metadata: DateMetadata,
    onEvent: (CSVEvent) -> Unit,
) {
    NeoLabel("Which is first in the format?")
    Row {
        EnabledButton(
            enabled = metadata == DateMetadata.DateFirst,
            text = "Date/Day (1,2,3...31)",
            onClick = {
                onEvent(CSVEvent.DataMetaChange(DateMetadata.DateFirst))
            }
        )
        Spacer8(horizontal = true)
        EnabledButton(
            enabled = metadata == DateMetadata.MonthFirst,
            text = "Month (1,2..12 / Jan, Feb..Dec)",
            onClick = {
                onEvent(CSVEvent.DataMetaChange(DateMetadata.MonthFirst))
            }
        )
    }
}

@Composable
private fun EnabledButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    // the chosen column is the filled one
    NeoButton(
        text = text,
        primary = enabled,
        onClick = onClick,
        height = 40.dp,
        haptic = HapticKind.TICK,
    )
}
// endregion

fun LazyListScope.transferFields(
    columns: CSVRow,
    transferFields: TransferFields,
    onEvent: (CSVEvent) -> Unit,
) {
    sectionDivider("Transfer fields")
    mappingRow(
        columns = columns,
        mapping = transferFields.toAccount,
        status = transferFields.toAccountStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapToAccount(
                    index,
                    name
                )
            )
        },
    )
    mappingRow(
        columns = columns,
        mapping = transferFields.toAccountCurrency,
        status = transferFields.toAccountCurrencyStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapToAccountCurrency(
                    index,
                    name
                )
            )
        },
    )
    mappingRow(
        columns = columns,
        mapping = transferFields.toAmount,
        status = transferFields.toAmountStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapToAmount(
                    index,
                    name
                )
            )
        },
        metadataContent = { multiplier ->
            AmountMetadata(
                multiplier = multiplier,
                onMetaChange = {
                    onEvent(CSVEvent.ToAmountMetaChange(it))
                }
            )
        }
    )
}

fun LazyListScope.optionalFields(
    columns: CSVRow,
    optionalFields: OptionalFields,
    onEvent: (CSVEvent) -> Unit,
) {
    sectionDivider("Optional fields")
    mappingRow(
        columns = columns,
        mapping = optionalFields.category,
        status = optionalFields.categoryStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapCategory(
                    index,
                    name
                )
            )
        },
    )
    mappingRow(
        columns = columns,
        mapping = optionalFields.title,
        status = optionalFields.titleStatus,
        onMapTo = { index, name -> onEvent(CSVEvent.MapTitle(index, name)) },
    )
    mappingRow(
        columns = columns,
        mapping = optionalFields.description,
        status = optionalFields.descriptionStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapDescription(
                    index,
                    name
                )
            )
        },
    )
}

private fun LazyListScope.continueButton(
    enabled: Boolean,
    onEvent: (CSVEvent) -> Unit,
) {
    item {
        Spacer8()
        Spacer8()
        NeoButton(
            text = stringResource(R.string.import_csv_continue),
            enabled = enabled,
            onClick = { onEvent(CSVEvent.Continue) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer8()
        Spacer8()
    }
}
