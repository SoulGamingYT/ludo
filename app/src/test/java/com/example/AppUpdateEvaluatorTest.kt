package com.example

import com.example.update.InstalledAppVersion
import com.example.update.RemoteUpdateConfig
import com.example.update.UpdateEvaluator
import com.example.update.UpdateGateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateEvaluatorTest {
    private val installed12 = InstalledAppVersion(versionCode = 12L, versionName = "1.2.0")

    @Test
    fun equalOrNewerInstalledVersionNeverTriggersUpdateEvenIfForceEnabled() {
        val sameConfig = RemoteUpdateConfig(
            latestVersionCode = 12L,
            minimumVersionCode = 12L,
            forceUpdate = true,
        )
        assertEquals(
            UpdateGateState.Idle,
            UpdateEvaluator.evaluate(installed12, sameConfig, dismissedOptionalVersionCode = null),
        )

        val olderRemoteConfig = RemoteUpdateConfig(
            latestVersionCode = 11L,
            minimumVersionCode = 10L,
            forceUpdate = true,
        )
        assertEquals(
            UpdateGateState.Idle,
            UpdateEvaluator.evaluate(installed12, olderRemoteConfig, dismissedOptionalVersionCode = null),
        )
    }

    @Test
    fun optionalUpdateTriggersAndRespectsSessionDismissal() {
        val config = RemoteUpdateConfig(
            latestVersionCode = 13L,
            latestVersionName = "1.3.0",
            minimumVersionCode = 12L,
            updateTitle = "Update Ready",
            updateMessage = "New boards & bug fixes!",
            downloadUrl = "https://example.com/ludo-1.3.0.apk",
            forceUpdate = false,
        )
        val result = UpdateEvaluator.evaluate(installed12, config, dismissedOptionalVersionCode = null)
        assertTrue(result is UpdateGateState.UpdateAvailable)
        val available = result as UpdateGateState.UpdateAvailable
        assertFalse(available.isMandatory)
        assertEquals("v1.3.0 (Build 13)", available.availableVersionLabel)

        val dismissed = UpdateEvaluator.evaluate(installed12, config, dismissedOptionalVersionCode = 13L)
        assertEquals(UpdateGateState.Idle, dismissed)
    }

    @Test
    fun forceUpdateAndBelowMinimumRequireMandatoryUpdate() {
        val forced = RemoteUpdateConfig(
            latestVersionCode = 13L,
            minimumVersionCode = 12L,
            forceUpdate = true,
        )
        val forcedState = UpdateEvaluator.evaluate(installed12, forced, dismissedOptionalVersionCode = 13L)
        assertTrue(forcedState is UpdateGateState.UpdateAvailable)
        assertTrue((forcedState as UpdateGateState.UpdateAvailable).isMandatory)

        val belowMin = RemoteUpdateConfig(
            latestVersionCode = 13L,
            minimumVersionCode = 13L,
            forceUpdate = false,
        )
        val minState = UpdateEvaluator.evaluate(installed12, belowMin, dismissedOptionalVersionCode = 13L)
        assertTrue(minState is UpdateGateState.UpdateAvailable)
        assertTrue((minState as UpdateGateState.UpdateAvailable).isMandatory)
    }

    @Test
    fun maintenanceModeTakesPriorityOverEverything() {
        val config = RemoteUpdateConfig(
            latestVersionCode = 15L,
            minimumVersionCode = 15L,
            forceUpdate = true,
            maintenanceMode = true,
            maintenanceMessage = "Server upgrade in progress.",
        )
        val state = UpdateEvaluator.evaluate(installed12, config, dismissedOptionalVersionCode = null)
        assertTrue(state is UpdateGateState.Maintenance)
        assertEquals("Server upgrade in progress.", (state as UpdateGateState.Maintenance).message)
    }

    @Test
    fun downloadUrlValidationEnforcesHttpsAndBlocksPrivateHosts() {
        assertTrue(UpdateEvaluator.validateDownloadUrl("https://github.com/org/repo/releases/download/v1.3.0/app.apk").isSuccess)
        assertTrue(UpdateEvaluator.validateDownloadUrl("http://example.com/app.apk").isFailure)
        assertTrue(UpdateEvaluator.validateDownloadUrl("file:///sdcard/app.apk").isFailure)
        assertTrue(UpdateEvaluator.validateDownloadUrl("javascript:alert(1)").isFailure)
        assertTrue(UpdateEvaluator.validateDownloadUrl("https://127.0.0.1/app.apk").isFailure)
        assertTrue(UpdateEvaluator.validateDownloadUrl("https://192.168.1.10/app.apk").isFailure)
        assertTrue(UpdateEvaluator.validateDownloadUrl("https://10.0.0.5/app.apk").isFailure)
        assertTrue(UpdateEvaluator.validateDownloadUrl("https://localhost/app.apk").isFailure)
        assertTrue(UpdateEvaluator.validateDownloadUrl("").isFailure)
    }
}
