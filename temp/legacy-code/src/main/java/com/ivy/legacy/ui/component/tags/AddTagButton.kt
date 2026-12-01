package com.ivy.legacy.ui.component.tags

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ivy.data.model.TagId
import com.ivy.ui.R
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoAttributeRow
import kotlinx.collections.immutable.ImmutableList

@Composable
fun AddTagButton(
    transactionAssociatedTags: ImmutableList<TagId>,
    onClick: () -> Unit
) {
    val count = transactionAssociatedTags.size
    NeoAttributeRow(
        title = when {
            count == 0 -> stringResource(R.string.add_tags)
            count == 1 -> "1 Tag"
            else -> "$count Tags"
        },
        icon = R.drawable.ic_plus.takeIf { count == 0 },
        dashed = count == 0,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = NeoSpace.Screen),
    )
}
