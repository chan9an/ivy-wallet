package com.ivy.wallet.ui.edit.core

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Category
import com.ivy.ui.R
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoAttributeRow
import com.ivy.wallet.ui.theme.components.getCustomIconIdS
import com.ivy.wallet.ui.theme.toComposeColor

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Composable
fun Category(
    category: Category?,
    onChooseCategory: () -> Unit
) {
    if (category != null) {
        // the category's own color only marks it (a dot); the key itself stays Neo
        NeoAttributeRow(
            title = category.name.value,
            icon = getCustomIconIdS(
                iconName = category.icon?.id,
                defaultIcon = R.drawable.ic_custom_category_s
            ),
            onClick = onChooseCategory,
            modifier = Modifier.padding(horizontal = NeoSpace.Screen),
            trailing = {
                Box(
                    Modifier
                        .size(CategoryDot)
                        .background(category.color.value.toComposeColor(), CircleShape)
                )
            },
        )
    } else {
        NeoAttributeRow(
            title = stringResource(R.string.add_category),
            icon = R.drawable.ic_plus,
            dashed = true,
            onClick = onChooseCategory,
            modifier = Modifier.padding(horizontal = NeoSpace.Screen),
        )
    }
}

private val CategoryDot = 10.dp
