package com.ivy.legacy.ui.component.transaction

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.data.model.TransactionId
import com.ivy.data.repository.TransactionRepository
import com.ivy.ui.neo.NeoMotion
import com.ivy.ui.neo.components.NeoSelectionBar
import com.ivy.ui.neo.components.TransactionSelection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** Batch delete for multi-select lists. The repository posts `TransactionsChanged`, so every list reloads. */
@HiltViewModel
class TransactionBatchViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
) : ViewModel() {
    suspend fun delete(ids: List<String>) {
        transactionRepository.deleteByIds(ids.map { TransactionId(UUID.fromString(it)) })
    }
}

/**
 * The floating "N selected · Cancel · Delete" bar for [selection], shown only in selection mode. Back leaves the
 * mode first. [bottomClearance] lifts it above a dock when the screen has one.
 */
@Composable
fun BoxScope.TransactionSelectionBar(
    selection: TransactionSelection,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 0.dp,
) {
    val viewModel: TransactionBatchViewModel = viewModel()
    val scope = rememberCoroutineScope()
    BackHandler(enabled = selection.active) { selection.clear() }
    // keeps showing the last count while the bar slides out
    var shownCount by remember { mutableIntStateOf(selection.count) }
    if (selection.count > 0) shownCount = selection.count
    AnimatedVisibility(
        visible = selection.active,
        enter = slideInVertically(NeoMotion.sheet()) { it } + fadeIn(),
        exit = slideOutVertically(NeoMotion.sheet()) { it } + fadeOut(),
        modifier = modifier
            .align(Alignment.BottomCenter)
            .zIndex(SelectionBarZ)
            .padding(bottom = bottomClearance),
    ) {
        NeoSelectionBar(
            count = shownCount,
            onCancel = selection::clear,
            onDelete = {
                val ids = selection.selectedIds
                selection.clear()
                scope.launch { viewModel.delete(ids) }
            },
        )
    }
}

private const val SelectionBarZ = 3000f
