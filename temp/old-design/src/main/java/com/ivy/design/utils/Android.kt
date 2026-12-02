package com.ivy.design.utils

import android.os.Handler
import android.os.Looper

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun postDelayed(delayMs: Long, run: () -> Unit) {
    Handler(Looper.getMainLooper()).postDelayed({ run() }, delayMs)
}
