package com.example.aerokit.permissions

import android.Manifest
import android.app.Application
import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.MainActivity
import com.example.aerokit.data.ToolRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SmartPermissionManagerTest {

    private lateinit var app: Application
    private lateinit var context: Context

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        context = app
        SmartPermissionManager.resetForTest(context)
    }

    @After
    fun tearDown() {
        SmartPermissionManager.resetForTest(context)
    }

    @Test
    fun firstUseNotificationAutoRequestRunsOnlyOnApi33Plus() {
        assertTrue(
            SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = SmartPermissionManager.notificationRequirement,
                sdkInt = 34,
                hardwareAvailableOverride = true,
                rationaleProvider = { false }
            )
        )
        assertTrue(
            SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = SmartPermissionManager.notificationRequirement,
                sdkInt = 33,
                hardwareAvailableOverride = true,
                rationaleProvider = { false }
            )
        )
        assertFalse(
            SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = SmartPermissionManager.notificationRequirement,
                sdkInt = 32,
                hardwareAvailableOverride = true,
                rationaleProvider = { false }
            )
        )
        assertFalse(
            SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = SmartPermissionManager.notificationRequirement,
                sdkInt = 24,
                hardwareAvailableOverride = true,
                rationaleProvider = { false }
            )
        )
    }

    @Test
    fun notificationGrantedNeverAutoRequestsAgain() {
        val result = SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = SmartPermissionManager.notificationRequirement,
            results = mapOf(Manifest.permission.POST_NOTIFICATIONS to true),
            sdkInt = 34,
            rationaleProvider = { false }
        )
        assertEquals(AeroPermissionStatus.GRANTED, result.status)
        assertTrue(result.isGrantedOrNotRequired)
        assertFalse(
            SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = SmartPermissionManager.notificationRequirement,
                sdkInt = 34,
                hardwareAvailableOverride = true,
                rationaleProvider = { false }
            )
        )
    }

    @Test
    fun deniedPermissionIsRespectedAcrossRestartAndNeverRePromptsAutomatically() {
        val qrReq = SmartPermissionManager.qrScannerRequirement
        val denied = SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = qrReq,
            results = mapOf(Manifest.permission.CAMERA to false),
            sdkInt = 34,
            rationaleProvider = { true }
        )
        assertEquals(AeroPermissionStatus.DENIED_RETRYABLE, denied.status)
        assertFalse(
            SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = qrReq,
                sdkInt = 34,
                hardwareAvailableOverride = true,
                rationaleProvider = { true }
            )
        )

        // Simulate app process restart
        SmartPermissionManager.resetForTest(context = null)
        assertFalse(
            SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = qrReq,
                sdkInt = 34,
                hardwareAvailableOverride = true,
                rationaleProvider = { true }
            )
        )
    }

    @Test
    fun unavailableHardwareSkipsPermissionAutoRequest() {
        assertFalse(
            SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = SmartPermissionManager.qrScannerRequirement,
                sdkInt = 34,
                hardwareAvailableOverride = false,
                rationaleProvider = { false }
            )
        )
        assertFalse(
            SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = SmartPermissionManager.soundMeterRequirement,
                sdkInt = 34,
                hardwareAvailableOverride = false,
                rationaleProvider = { false }
            )
        )
    }

    @Test
    fun cameraToolRequiresCameraWhileFlashlightAndCompassDoNot() {
        val qrReq = SmartPermissionManager.requirementForTool("qr_scanner")
        assertNotNull(qrReq)
        assertEquals(listOf(Manifest.permission.CAMERA), qrReq!!.resolvePermissions(34))

        val snap = SmartPermissionManager.evaluateSnapshot(context, qrReq, sdkInt = 34, rationaleProvider = { false })
        assertEquals(AeroPermissionStatus.NOT_REQUESTED, snap.status)
        assertFalse(snap.isGrantedOrNotRequired)

        // Tools that genuinely do NOT need runtime permissions stay zero-friction
        assertNull(SmartPermissionManager.requirementForTool("flashlight"))
        assertNull(SmartPermissionManager.requirementForTool("compass"))
        assertNull(SmartPermissionManager.requirementForTool("haptic_tester"))
        assertNull(SmartPermissionManager.requirementForTool("device_info"))
        assertNull(SmartPermissionManager.requirementForTool("image_compressor"))
        assertNull(SmartPermissionManager.requirementForTool("merge_pdf"))
    }

    @Test
    fun multiPermissionWifiAnalyzerResolvesPerAndroidVersion() {
        val wifiReq = SmartPermissionManager.requirementForTool("wifi_analyzer")
        assertNotNull(wifiReq)

        val api34Perms = wifiReq!!.resolvePermissions(34)
        assertEquals(
            listOf(
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            api34Perms
        )

        val api32Perms = wifiReq.resolvePermissions(32)
        assertEquals(
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            api32Perms
        )

        // Partial grant on API 34 (only COARSE granted) must NOT mark tool satisfied
        val partial = SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = wifiReq,
            results = mapOf(
                Manifest.permission.NEARBY_WIFI_DEVICES to false,
                Manifest.permission.ACCESS_FINE_LOCATION to false,
                Manifest.permission.ACCESS_COARSE_LOCATION to true
            ),
            sdkInt = 34,
            rationaleProvider = { true }
        )
        assertEquals(AeroPermissionStatus.DENIED_RETRYABLE, partial.status)
        assertFalse(partial.isGrantedOrNotRequired)

        // Full grant satisfies tool
        val granted = SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = wifiReq,
            results = mapOf(
                Manifest.permission.NEARBY_WIFI_DEVICES to true,
                Manifest.permission.ACCESS_FINE_LOCATION to true,
                Manifest.permission.ACCESS_COARSE_LOCATION to true
            ),
            sdkInt = 34,
            rationaleProvider = { false }
        )
        assertEquals(AeroPermissionStatus.GRANTED, granted.status)
        assertTrue(granted.isGrantedOrNotRequired)
    }

    @Test
    fun grantedToolOpensImmediatelyWithoutPrompting() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val micReq = SmartPermissionManager.soundMeterRequirement

        val snap = SmartPermissionManager.evaluateSnapshot(context, micReq, sdkInt = 34, rationaleProvider = { false })
        assertEquals(AeroPermissionStatus.GRANTED, snap.status)
        assertTrue(snap.isGrantedOrNotRequired)
        assertTrue(snap.missingPermissions.isEmpty())
        assertFalse(
            SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = micReq,
                sdkInt = 34,
                hardwareAvailableOverride = true,
                rationaleProvider = { false }
            )
        )
    }

    @Test
    fun firstDenialIsRetryableAndRepeatedDenialBecomesPermanent() {
        val micReq = SmartPermissionManager.soundMeterRequirement

        val firstDenial = SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = micReq,
            results = mapOf(Manifest.permission.RECORD_AUDIO to false),
            sdkInt = 34,
            rationaleProvider = { true }
        )
        assertEquals(AeroPermissionStatus.DENIED_RETRYABLE, firstDenial.status)
        assertFalse(firstDenial.isPermanentlyDenied)
        assertEquals(1, firstDenial.denialCount)

        val permanent = SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = micReq,
            results = mapOf(Manifest.permission.RECORD_AUDIO to false),
            sdkInt = 34,
            rationaleProvider = { false }
        )
        assertEquals(AeroPermissionStatus.PERMANENTLY_DENIED, permanent.status)
        assertTrue(permanent.isPermanentlyDenied)
        assertEquals(2, permanent.denialCount)

        val settingsIntent = SmartPermissionManager.createAppSettingsIntent(context)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, settingsIntent.action)
        assertEquals("package:${context.packageName}", settingsIntent.dataString)
    }

    @Test
    fun externallyRevokedPermissionIsDetectedGracefully() {
        val qrReq = SmartPermissionManager.qrScannerRequirement
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = qrReq,
            results = mapOf(Manifest.permission.CAMERA to true),
            sdkInt = 34,
            rationaleProvider = { false }
        )
        assertEquals(AeroPermissionStatus.GRANTED, SmartPermissionManager.evaluateSnapshot(context, qrReq, sdkInt = 34).status)

        shadowOf(app).denyPermissions(Manifest.permission.CAMERA)
        val revokedSnap = SmartPermissionManager.evaluateSnapshot(
            context = context,
            requirement = qrReq,
            sdkInt = 34,
            rationaleProvider = { false }
        )
        assertFalse(revokedSnap.isGrantedOrNotRequired)
        assertTrue(revokedSnap.wasExternallyRevoked)
        assertEquals(AeroPermissionStatus.DENIED_RETRYABLE, revokedSnap.status)
    }

    @Test
    fun belowApi33NotificationIsNotRequiredAndDuplicateRequestsAreBlocked() {
        val api32Snap = SmartPermissionManager.evaluateSnapshot(
            context = context,
            requirement = SmartPermissionManager.notificationRequirement,
            sdkInt = 32
        )
        assertEquals(AeroPermissionStatus.NOT_REQUIRED, api32Snap.status)
        assertTrue(api32Snap.isGrantedOrNotRequired)
        assertEquals("SYSTEM", api32Snap.statusBadgeLabel)

        assertTrue(SmartPermissionManager.tryBeginRequest("qr_scanner"))
        assertFalse(SmartPermissionManager.tryBeginRequest("sound_meter"))
        assertTrue(SmartPermissionManager.isRequestInFlight())
        assertFalse(
            SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = SmartPermissionManager.qrScannerRequirement,
                sdkInt = 34,
                hardwareAvailableOverride = true,
                rationaleProvider = { false }
            )
        )
        SmartPermissionManager.endRequest("qr_scanner")
        assertFalse(SmartPermissionManager.isRequestInFlight())
        assertTrue(SmartPermissionManager.tryBeginRequest("sound_meter"))
    }

    @Test
    fun allMappedToolsExistInRegistryAndResolveByRoute() {
        val managedToolIds = listOf("qr_scanner", "sound_meter", "wifi_analyzer")
        managedToolIds.forEach { id ->
            val tool = ToolRegistry.toolById(id)
            assertNotNull("Tool $id must exist in ToolRegistry", tool)
            val routeMatch = SmartPermissionManager.requirementForRoute(tool!!.route)
            assertNotNull("Route ${tool.route} must resolve permission requirement", routeMatch)
            assertEquals(id, routeMatch!!.first.id)
            assertEquals(tool.route, MainActivity.resolveSafeNavigationRoute(tool.route))
        }
    }
}
