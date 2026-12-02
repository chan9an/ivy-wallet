package com.ivy.design

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ivy.base.legacy.Theme

@Deprecated("Legacy code. Don't use it, please.")
abstract class IvyContext {
    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    var theme: Theme by mutableStateOf(Theme.LIGHT)
        private set

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    var screenWidth: Int = -1
        get() {
            return if (field > 0) field else throw IllegalStateException("screenWidth not initialized")
        }

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    var screenHeight: Int = -1
        get() {
            return if (field > 0) field else throw IllegalStateException("screenHeight not initialized")
        }

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    fun switchTheme(theme: Theme) {
        this.theme = theme
    }
}
