package com.example.aerokit

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.AccelerometerSignalProcessor
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.data.VibrationMeterMode
import com.example.aerokit.data.VibrationSensorController
import com.example.aerokit.data.VibrationZone
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.DIAGNOSTIC_PATTERNS
import com.example.aerokit.ui.screens.MotorPulsePreset
import com.example.aerokit.ui.screens.buildCustomSequenceWaveform
import com.example.aerokit.ui.screens.formatWaveformSummary
import com.example.aerokit.ui.screens.inspectVibratorCapabilities
import com.example.aerokit.ui.screens.resolveVibrator
import com.example.aerokit.viewmodel.VibrationMeterViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSensor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HapticTesterTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun testCustomSequenceWaveformGeneration() {
        val steps = listOf(true, false, true, true, false, false, true, false)
        val (timings, amplitudes) = buildCustomSequenceWaveform(
            steps = steps,
            stepDurationMs = 80L,
            amplitude = 200
        )

        assertEquals(steps.size + 1, timings.size)
        assertEquals(timings.size, amplitudes.size)
        assertEquals(0L, timings[0])
        assertEquals(0, amplitudes[0])

        assertEquals(80L, timings[1])
        assertEquals(200, amplitudes[1])
        assertEquals(0, amplitudes[2])
        assertEquals(200, amplitudes[3])
        assertEquals(200, amplitudes[4])
        assertEquals(0, amplitudes[5])

        val (emptyT, emptyA) = buildCustomSequenceWaveform(emptyList(), 80L, 200)
        assertEquals(1, emptyT.size)
        assertEquals(0, emptyA[0])
    }

    @Test
    fun testDiagnosticPatternsAndPulsePresetsValid() {
        assertTrue(DIAGNOSTIC_PATTERNS.size >= 4)
        DIAGNOSTIC_PATTERNS.forEach { preset ->
            assertEquals("Preset ${preset.id} timings and amplitudes must match", preset.timings.size, preset.amplitudes.size)
            assertTrue(preset.timings.sum() > 0L)
            assertTrue(preset.amplitudes.all { it in 0..255 })
            assertTrue(formatWaveformSummary(preset.timings).contains("ms"))
        }

        assertEquals(60L, MotorPulsePreset.SHORT.durationMs)
        assertEquals(220L, MotorPulsePreset.MEDIUM.durationMs)
        assertEquals(600L, MotorPulsePreset.LONG.durationMs)
    }

    @Test
    fun testVibrationMeterRegisteredInRegistryAndIcons() {
        val tool = ToolRegistry.toolById("haptic_tester")
        assertNotNull(tool)
        assertEquals(Screen.HapticTester.route, tool!!.route)
        assertEquals(ToolRegistry.CATEGORY_DEVELOPER, tool.categoryId)
        assertEquals("Vibration Meter", tool.name)
        assertEquals(AeroTool.HAPTIC_TESTER, AeroTool.resolveForName(tool.name, tool.categoryId))
    }

    @Test
    fun testAccelerometerSignalProcessorGravityCompensationPeakHoldAndAverage() {
        val processor = AccelerometerSignalProcessor()

        // First stationary reading under 1g gravity should initialize to 0 relative acceleration
        val first = processor.processSample(
            rawX = 0f,
            rawY = 0f,
            rawZ = 9.81f,
            gravityCompensation = true,
            smoothingAlpha = 0f,
            scaleMaxMs2 = 12f
        )
        assertEquals(0f, first.currentAccelMs2, 0.001f)
        assertEquals(0f, first.minAccelMs2, 0.001f)
        assertEquals(0f, first.peakAccelMs2, 0.001f)
        assertEquals(1L, first.sampleCount)
        assertEquals(VibrationZone.LOW, first.zone)
        assertEquals("Still", com.example.aerokit.ui.screens.classifyVibrationLevel(first.currentAccelMs2, first.zone).label)

        // Sudden 10 m/s² lateral impulse -> gravity estimate moves by 0.2 * 10 = 2.0, compensated = 8.0
        val second = processor.processSample(
            rawX = 10f,
            rawY = 0f,
            rawZ = 9.81f,
            gravityCompensation = true,
            smoothingAlpha = 0f,
            scaleMaxMs2 = 12f
        )
        assertEquals(8.0f, second.currentAccelMs2, 0.01f)
        assertEquals(0f, second.minAccelMs2, 0.001f)
        assertEquals(8.0f, second.peakAccelMs2, 0.01f)
        assertEquals(4.0f, second.averageAccelMs2, 0.01f)
        assertEquals(VibrationZone.MEDIUM, second.zone)
        assertEquals("Moderate", com.example.aerokit.ui.screens.classifyVibrationLevel(second.currentAccelMs2, second.zone).label)

        // Subsequent return toward resting -> peak hold stays at 8.0 while average updates
        val third = processor.processSample(
            rawX = 2.0f,
            rawY = 0f,
            rawZ = 9.81f,
            gravityCompensation = true,
            smoothingAlpha = 0f,
            scaleMaxMs2 = 12f
        )
        assertTrue(third.currentAccelMs2 < third.peakAccelMs2)
        assertEquals(8.0f, third.peakAccelMs2, 0.01f)
        val expectedAvg = (0f + 8.0f + third.currentAccelMs2) / 3f
        assertEquals(expectedAvg, third.averageAccelMs2, 0.02f)

        // Reset clears peak, average, and sample count
        processor.reset()
        val afterReset = processor.processSample(0f, 0f, 9.81f, gravityCompensation = true, smoothingAlpha = 0f)
        assertEquals(1L, afterReset.sampleCount)
        assertEquals(0f, afterReset.minAccelMs2, 0.001f)
        assertEquals(0f, afterReset.peakAccelMs2, 0.001f)
        assertEquals(0f, afterReset.averageAccelMs2, 0.001f)

        // Disabling gravity compensation reads full raw magnitude (~9.81 m/s²)
        processor.reset()
        val raw = processor.processSample(0f, 0f, 9.81f, gravityCompensation = false, smoothingAlpha = 0f, scaleMaxMs2 = 12f)
        assertEquals(9.81f, raw.currentAccelMs2, 0.01f)
        assertEquals(VibrationZone.HIGH, raw.zone)
        assertEquals("Severe", com.example.aerokit.ui.screens.classifyVibrationLevel(raw.currentAccelMs2, raw.zone).label)
    }

    @Test
    fun testGaugeNeedleMappingAndZoneClassification() {
        assertEquals(0f, AccelerometerSignalProcessor.mapAccelToGaugeFraction(-2f, 12f), 0.001f)
        assertEquals(0.25f, AccelerometerSignalProcessor.mapAccelToGaugeFraction(3f, 12f), 0.001f)
        assertEquals(0.5f, AccelerometerSignalProcessor.mapAccelToGaugeFraction(6f, 12f), 0.001f)
        assertEquals(1f, AccelerometerSignalProcessor.mapAccelToGaugeFraction(20f, 12f), 0.001f)

        assertEquals(VibrationZone.LOW, AccelerometerSignalProcessor.classifyVibrationZone(0.15f))
        assertEquals(VibrationZone.MEDIUM, AccelerometerSignalProcessor.classifyVibrationZone(0.45f))
        assertEquals(VibrationZone.HIGH, AccelerometerSignalProcessor.classifyVibrationZone(0.85f))

        assertEquals("01:05.4", AccelerometerSignalProcessor.formatDurationMs(65_400L))
    }

    @Test
    fun testSensorDetectionViewModelStartStopModeAndLifecycleCleanup() {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accelSensor = ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER)
        shadowOf(sensorManager).addSensor(accelSensor)

        val detected = VibrationSensorController.detectAccelerometer(context)
        assertTrue(detected.isAvailable)

        val viewModel = VibrationMeterViewModel()
        viewModel.initialize(context)
        assertTrue(viewModel.uiState.value.hardwareInfo.isAvailable)
        assertTrue(viewModel.uiState.value.isMeasuring)

        viewModel.onLifecycleResumed(context)
        assertTrue(viewModel.uiState.value.isResumed)

        viewModel.stopMeasurement()
        assertFalse(viewModel.uiState.value.isMeasuring)

        viewModel.startMeasurement(context)
        assertTrue(viewModel.uiState.value.isMeasuring)

        viewModel.setScaleMax(24f)
        assertEquals(24f, viewModel.uiState.value.scaleMaxMs2, 0.001f)

        viewModel.selectMode(context, VibrationMeterMode.MOTOR_TESTER)
        assertEquals(VibrationMeterMode.MOTOR_TESTER, viewModel.uiState.value.mode)

        viewModel.onLifecyclePaused()
        assertFalse(viewModel.uiState.value.isResumed)
    }

    @Test
    @Config(sdk = [24])
    fun testApi24CompatibilitySensorAndVibratorInspection() {
        val detected = VibrationSensorController.detectAccelerometer(context)
        assertNotNull(detected)

        val (vibrator, count) = resolveVibrator(context)
        val caps = inspectVibratorCapabilities(vibrator, count)
        assertNotNull(caps)
        assertFalse(caps.hasAmplitudeControl)
        assertTrue(caps.supportedPrimitives.isEmpty())
    }
}
