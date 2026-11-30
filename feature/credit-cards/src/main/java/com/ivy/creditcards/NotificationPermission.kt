package com.ivy.creditcards

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Asks for POST_NOTIFICATIONS (Android 13+) when [enabled] turns on. Returns whether notifications can
 * currently be shown, so the screen can explain why reminders won't appear.
 */
@Composable
internal fun rememberNotificationPermission(enabled: Boolean): Boolean {
    // Previews / screenshot tests have no notification service.
    if (LocalInspectionMode.current) return true
    val context = LocalContext.current
    fun notificationsOn(): Boolean =
        runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(true)
    var allowed by remember { mutableStateOf(notificationsOn()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted && notificationsOn()
    }
    LaunchedEffect(enabled) {
        val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (enabled && needsRuntimePermission) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            allowed = notificationsOn()
        }
    }
    return allowed
}
