package com.ivy.ui.privacy

import com.ivy.base.legacy.SharedPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Shown instead of a money amount while privacy mode is on. */
const val PrivacyMask = "•••••"

/**
 * Where privacy mode settings live; a separate interface so the logic is testable without Android.
 * The on/off state is the existing "Hide balance" setting (`SharedPrefs.HIDE_CURRENT_BALANCE`), so there is
 * one switch for hiding amounts and it is part of the JSON backup.
 */
interface PrivacyPreferences {
    var privacyModeEnabled: Boolean
    var hideOnLaunch: Boolean
}

class SharedPrefsPrivacyPreferences @Inject constructor(
    private val sharedPrefs: SharedPrefs,
) : PrivacyPreferences {
    override var privacyModeEnabled: Boolean
        get() = sharedPrefs.getBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, false)
        set(value) = sharedPrefs.putBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, value)

    override var hideOnLaunch: Boolean
        get() = sharedPrefs.getBoolean(SharedPrefs.PRIVACY_HIDE_ON_LAUNCH, false)
        set(value) = sharedPrefs.putBoolean(SharedPrefs.PRIVACY_HIDE_ON_LAUNCH, value)
}

/**
 * App-wide "hide balances in public" switch. The state is persisted, so it survives restarts, and
 * [onAppLaunch] turns it on when "Hide balances on app launch" is set.
 */
@Singleton
class PrivacyModeController @Inject constructor(
    private val preferences: PrivacyPreferences,
) {
    private val _enabled = MutableStateFlow(preferences.privacyModeEnabled || preferences.hideOnLaunch)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    val hideOnLaunch: Boolean get() = preferences.hideOnLaunch

    fun setEnabled(enabled: Boolean) {
        preferences.privacyModeEnabled = enabled
        _enabled.value = enabled
    }

    fun toggle(): Unit = setEnabled(!_enabled.value)

    fun setHideOnLaunch(hide: Boolean) {
        preferences.hideOnLaunch = hide
    }

    /** Call on a fresh (not restored) launch of the main activity. */
    fun onAppLaunch() {
        if (preferences.hideOnLaunch) setEnabled(true)
    }

    /** [text] unless privacy mode is on. Prefer [maskedIfPrivate] inside composables. */
    fun mask(text: String): String = if (_enabled.value) PrivacyMask else text
}
