package com.ivy.ui.privacy

import io.kotest.matchers.shouldBe
import org.junit.Test

class PrivacyModeControllerTest {

    private class InMemoryPrefs(
        override var privacyModeEnabled: Boolean = false,
        override var hideOnLaunch: Boolean = false,
    ) : PrivacyPreferences

    @Test
    fun `off by default`() {
        val controller = PrivacyModeController(InMemoryPrefs())

        controller.enabled.value shouldBe false
        controller.mask("1,234.00") shouldBe "1,234.00"
    }

    @Test
    fun `toggle masks amounts and persists the choice`() {
        val prefs = InMemoryPrefs()
        val controller = PrivacyModeController(prefs)

        controller.toggle()

        controller.enabled.value shouldBe true
        prefs.privacyModeEnabled shouldBe true
        controller.mask("1,234.00") shouldBe PrivacyMask
        PrivacyMask shouldBe "•••••"

        controller.toggle()

        controller.enabled.value shouldBe false
        prefs.privacyModeEnabled shouldBe false
    }

    @Test
    fun `the persisted state survives a restart`() {
        val prefs = InMemoryPrefs()
        PrivacyModeController(prefs).setEnabled(true)

        PrivacyModeController(prefs).enabled.value shouldBe true
    }

    @Test
    fun `hide on launch turns privacy mode on at launch even if it was turned off`() {
        val prefs = InMemoryPrefs(privacyModeEnabled = false, hideOnLaunch = true)

        val controller = PrivacyModeController(prefs)
        controller.enabled.value shouldBe true

        controller.setEnabled(false)
        controller.onAppLaunch()

        controller.enabled.value shouldBe true
    }

    @Test
    fun `launch without hide on launch keeps the current state`() {
        val controller = PrivacyModeController(InMemoryPrefs())

        controller.onAppLaunch()

        controller.enabled.value shouldBe false
    }

    @Test
    fun `hide on launch setting is stored`() {
        val prefs = InMemoryPrefs()
        val controller = PrivacyModeController(prefs)

        controller.setHideOnLaunch(true)

        prefs.hideOnLaunch shouldBe true
        controller.hideOnLaunch shouldBe true
        controller.enabled.value shouldBe false
    }
}
