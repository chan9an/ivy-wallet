package com.ivy.design.api

import com.ivy.base.legacy.Theme
import com.ivy.design.IvyContext
import com.ivy.design.l0_system.IvyColors
import com.ivy.design.l0_system.IvyShapes
import com.ivy.design.l0_system.IvyTypography

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
interface IvyDesign {
    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    fun context(): IvyContext

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    fun typography(): IvyTypography

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    fun colors(theme: Theme, isDarkModeEnabled: Boolean): IvyColors

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    fun shapes(): IvyShapes
}
