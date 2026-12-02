package com.ivy.design.utils

import androidx.compose.animation.core.spring

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun <T> springBounce(
    stiffness: Float = 500f,
) = spring<T>(
    dampingRatio = 0.75f,
    stiffness = stiffness,
)
