package com.ivy.legacy.utils

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Immutable
sealed interface UiText {
    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    @Immutable
    data class DynamicString(val value: String) : UiText

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    @Immutable
    class StringResource(
        @StringRes val resId: Int,
        vararg val args: Any
    ) : UiText

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    @Composable
    fun asString(): String {
        return when (this) {
            is DynamicString -> value
            is StringResource -> stringResource(resId, *args)
        }
    }
}
