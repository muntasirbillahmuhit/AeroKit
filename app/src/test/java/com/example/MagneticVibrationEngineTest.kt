package com.example

import com.example.sensor.MagneticFieldVibrationProcessor
import com.example.sensor.MagneticVibrationZone
import com.example.sensor.PulseDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MagneticVibrationEngineTest {

    private fun feedSettled(
        processor: MagneticFieldVibrationProcessor,
        magnitudeUt: Float,
        count: Int = 40,
    ) = (1..count).map { processor.onMagnitudeReading(magnitudeUt) }.last()

    @Test
    fun calibrationPhaseStaysSilentAndCapturesAmbientBaseline() {
        val p = MagneticFieldVibrationProcessor(calibrationSamples = 5)
        repeat(4) {
            val out = p.onMagnitudeReading(45f)
            assertFalse(p.isCalibrated)
            assertFalse(out.isActive)
            assertEquals(MagneticVibrationZone.NONE, out.zone)
        }
        val fifth = p.onMagnitudeReading(45f)
        assertTrue(p.isCalibrated)
        assertEquals(45f, p.currentBaselineUt!!, 0.01f)
        assertFalse(fifth.isActive)
        assertEquals(0, fifth.amplitude)
    }

    @Test
    fun magnitudeComputedFrom3AxisReadingsAndDeviationStopsNearBaseline() {
        val p = MagneticFieldVibrationProcessor()
        p.setBaseline(50f)

        // (30, 40, 0) -> magnitude = 50 µT (zero deviation from baseline)
        val atBaseline = p.onReading(30f, 40f, 0f)
        assertEquals(50f, atBaseline.smoothedMagnitudeUt, 0.01f)
        assertEquals(0f, atBaseline.deviationUt, 0.01f)
        assertEquals(MagneticVibrationZone.NONE, atBaseline.zone)
        assertFalse(atBaseline.isActive)
    }

    @Test
    fun intensityAndFrequencyScaleMonotonicallyWithDeviation() {
        val p = MagneticFieldVibrationProcessor()
        p.setBaseline(45f)

        val nearBaseline = feedSettled(p, 48f) // +3 µT -> NONE
        val small = feedSettled(p, 58f)        // +13 µT -> GENTLE
        val medium = feedSettled(p, 80f)       // +35 µT -> MODERATE
        val high = feedSettled(p, 115f)        // +70 µT -> STRONG
        val veryHigh = feedSettled(p, 185f)    // +140 µT -> MAXIMUM

        assertEquals(MagneticVibrationZone.NONE, nearBaseline.zone)
        assertEquals(MagneticVibrationZone.GENTLE, small.zone)
        assertEquals(MagneticVibrationZone.MODERATE, medium.zone)
        assertEquals(MagneticVibrationZone.STRONG, high.zone)
        assertEquals(MagneticVibrationZone.MAXIMUM, veryHigh.zone)

        assertTrue(small.amplitude < medium.amplitude)
        assertTrue(medium.amplitude < high.amplitude)
        assertTrue(high.amplitude < veryHigh.amplitude)
        assertEquals(MagneticFieldVibrationProcessor.MAX_AMPLITUDE, veryHigh.amplitude)

        assertTrue(small.pulseFrequencyHz < medium.pulseFrequencyHz)
        assertTrue(medium.pulseFrequencyHz < high.pulseFrequencyHz)
        assertTrue(high.pulseFrequencyHz < veryHigh.pulseFrequencyHz)
        assertTrue(small.pulseIntervalMs > medium.pulseIntervalMs)
        assertTrue(medium.pulseIntervalMs > high.pulseIntervalMs)
        assertTrue(high.pulseIntervalMs > veryHigh.pulseIntervalMs)
    }

    @Test
    fun loweringDeviationReducesFeedbackAndReturningToBaselineStopsCompletely() {
        val p = MagneticFieldVibrationProcessor()
        p.setBaseline(45f)

        val strong = feedSettled(p, 120f)
        assertTrue(strong.isActive)

        val reduced = feedSettled(p, 65f)
        assertTrue(reduced.isActive)
        assertTrue(reduced.amplitude < strong.amplitude)
        assertTrue(reduced.pulseFrequencyHz < strong.pulseFrequencyHz)

        val backToBaseline = feedSettled(p, 45f)
        assertFalse(backToBaseline.isActive)
        assertEquals(MagneticVibrationZone.NONE, backToBaseline.zone)
        assertEquals(0, backToBaseline.amplitude)
        assertEquals(PulseDecision.STOP, p.evaluatePulse(nowMs = 1_000L, params = backToBaseline))
    }

    @Test
    fun smoothingSuppressesSingleSampleNoiseSpike() {
        val p = MagneticFieldVibrationProcessor(smoothingAlpha = 0.25f)
        p.setBaseline(45f)

        // Single noisy spike of +20 µT -> smoothed = 45 + 0.25 * 20 = 50 µT (+5 µT < 8 µT threshold)
        val afterSpike = p.onMagnitudeReading(65f)
        assertEquals(50f, afterSpike.smoothedMagnitudeUt, 0.01f)
        assertFalse(afterSpike.isActive)
    }

    @Test
    fun schedulerPreventsOverlappingPulsesAndPreemptsOnlyOnLargeSurgeOrStop() {
        val p = MagneticFieldVibrationProcessor()
        p.setBaseline(45f)

        val gentle = feedSettled(p, 60f) // +15 µT
        assertEquals(PulseDecision.PULSE_NOW, p.evaluatePulse(nowMs = 100L, params = gentle))
        p.recordPulseDispatched(nowMs = 100L, params = gentle)

        // Immediately afterwards with same steady deviation -> must WAIT (no overlap / restart).
        assertEquals(PulseDecision.WAIT, p.evaluatePulse(nowMs = 150L, params = gentle))
        assertTrue(p.delayUntilNextPulseMs(nowMs = 150L) > 0L)

        // After full interval elapses -> PULSE_NOW.
        val nextDue = 100L + gentle.pulseIntervalMs
        assertEquals(PulseDecision.PULSE_NOW, p.evaluatePulse(nowMs = nextDue, params = gentle))
        p.recordPulseDispatched(nowMs = nextDue, params = gentle)

        // Large upward surge after minimum pulse duration -> preempts wait window immediately.
        val veryHigh = feedSettled(p, 190f)
        assertEquals(
            PulseDecision.PULSE_NOW,
            p.evaluatePulse(nowMs = nextDue + veryHigh.pulseDurationMs + 5L, params = veryHigh),
        )

        // Return to baseline -> STOP immediately regardless of wait window.
        val stopped = feedSettled(p, 45f)
        assertEquals(PulseDecision.STOP, p.evaluatePulse(nowMs = nextDue + 10L, params = stopped))
    }

    @Test
    fun durationWithoutAmplitudeControlScalesWithIntensity() {
        val p = MagneticFieldVibrationProcessor()
        p.setBaseline(45f)

        val gentle = feedSettled(p, 58f)
        val high = feedSettled(p, 130f)

        val gentleMs = p.durationWithoutAmplitudeControl(gentle)
        val highMs = p.durationWithoutAmplitudeControl(high)
        assertTrue(gentleMs >= MagneticFieldVibrationProcessor.NO_AMP_MIN_PULSE_MS)
        assertTrue(highMs > gentleMs)
    }

    @Test
    fun nonFiniteSensorValuesAreIgnoredSafely() {
        val p = MagneticFieldVibrationProcessor()
        p.setBaseline(45f)
        val steady = feedSettled(p, 80f)

        val afterNan = p.onReading(Float.NaN, 10f, 10f)
        val afterInf = p.onReading(Float.POSITIVE_INFINITY, 0f, 0f)
        assertEquals(steady, afterNan)
        assertEquals(steady, afterInf)
    }
}
