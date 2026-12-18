package com.example.aerokit

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.WidgetConfig
import com.example.aerokit.data.WidgetDataRepository
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetDataRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("aerokit_widget_prefs", Context.MODE_PRIVATE).edit().clear().apply()
    }

    @Test
    fun testDefaultTodosLoaded() {
        val todos = WidgetDataRepository.getTodos(context)
        assertNotNull(todos)
        assertTrue(todos.isNotEmpty())
        assertEquals(4, todos.size)
    }

    @Test
    fun testAddAndToggleTodo() {
        val initialCount = WidgetDataRepository.getTodos(context).size
        WidgetDataRepository.addTodo(context, "Buy groceries for home")
        val afterAdd = WidgetDataRepository.getTodos(context)
        assertEquals(initialCount + 1, afterAdd.size)
        val newTodo = afterAdd.first()
        assertEquals("Buy groceries for home", newTodo.text)
        assertFalse(newTodo.isDone)

        // Toggle Done
        WidgetDataRepository.toggleTodo(context, newTodo.id)
        val afterToggle = WidgetDataRepository.getTodos(context)
        assertTrue(afterToggle.first { it.id == newTodo.id }.isDone)

        // Remove
        WidgetDataRepository.removeTodo(context, newTodo.id)
        val afterRemove = WidgetDataRepository.getTodos(context)
        assertEquals(initialCount, afterRemove.size)
    }

    @Test
    fun testNotesPersistence() {
        WidgetDataRepository.addNote(context, "Test Launcher Widget", "Native Android widgets implemented with Glance.")
        val notes = WidgetDataRepository.getNotes(context)
        assertNotNull(notes)
        assertTrue(notes.isNotEmpty())
        val first = notes.first()
        assertEquals("Test Launcher Widget", first.title)
        assertEquals("Native Android widgets implemented with Glance.", first.content)
    }

    @Test
    fun testCalculatorKeypadOperations() {
        WidgetDataRepository.updateCalc(context, "0", "0")
        WidgetDataRepository.appendCalcInput(context, "1")
        WidgetDataRepository.appendCalcInput(context, "2")
        WidgetDataRepository.appendCalcInput(context, "+")
        WidgetDataRepository.appendCalcInput(context, "8")
        WidgetDataRepository.appendCalcInput(context, "=")

        val result = WidgetDataRepository.getCalcResult(context)
        assertEquals("20", result)

        // Clear
        WidgetDataRepository.appendCalcInput(context, "C")
        assertEquals("0", WidgetDataRepository.getCalcExpression(context))
        assertEquals("0", WidgetDataRepository.getCalcResult(context))
    }

    @Test
    fun testPomodoroTimerTransitions() {
        WidgetDataRepository.resetPomodoro(context)
        assertFalse(WidgetDataRepository.isPomodoroRunning(context))
        assertEquals(25 * 60, WidgetDataRepository.getPomodoroRemaining(context))

        // Start
        WidgetDataRepository.togglePomodoro(context)
        assertTrue(WidgetDataRepository.isPomodoroRunning(context))

        // Pause
        WidgetDataRepository.togglePomodoro(context)
        assertFalse(WidgetDataRepository.isPomodoroRunning(context))

        // Reset
        WidgetDataRepository.resetPomodoro(context)
        assertFalse(WidgetDataRepository.isPomodoroRunning(context))
        assertEquals(25 * 60, WidgetDataRepository.getPomodoroRemaining(context))
    }

    @Test
    fun testCountdownDurationAndClamping() {
        WidgetDataRepository.setCountdownDuration(context, 300)
        assertFalse(WidgetDataRepository.isPomodoroRunning(context))
        assertEquals(300, WidgetDataRepository.getPomodoroRemaining(context))

        // Clamps below minimum 10s
        WidgetDataRepository.setCountdownDuration(context, 2)
        assertEquals(10, WidgetDataRepository.getPomodoroRemaining(context))
    }

    @Test
    fun testStorageAndNetworkTelemetry() {
        // Unshadowed/zero-block StatFs reports honest unavailable state rather than fake hardcoded numbers
        val unavailableStorage = WidgetDataRepository.getDetailedStorageInfo()
        assertEquals(0L, unavailableStorage.totalGb)
        assertEquals("Unavailable", unavailableStorage.formattedTotal)

        // When valid filesystem blocks are exposed by Android/ShadowStatFs, real metrics are computed
        val dataPath = android.os.Environment.getDataDirectory().path
        org.robolectric.shadows.ShadowStatFs.registerStats(dataPath, 16_000_000, 8_000_000, 8_000_000)
        val storage = WidgetDataRepository.getDetailedStorageInfo()
        assertTrue(storage.totalGb >= 1L)
        assertTrue(storage.usedPercentage in 0..100)
        assertTrue(storage.formattedTotal.endsWith("GB"))

        val network = WidgetDataRepository.getNetworkInfo(context)
        assertNotNull(network.connectionType)
        assertNotNull(network.connectionStatus)
        assertNotNull(network.ipAddress)
    }

    @Test
    fun testCachedWeatherPersistence() {
        assertNull(WidgetDataRepository.getCachedWeather(context))
        WidgetDataRepository.saveCachedWeather(
            context = context,
            city = "London",
            tempC = 18.5,
            condition = "Partly Cloudy",
            humidity = 62,
            windKmh = 14.2
        )
        val cached = WidgetDataRepository.getCachedWeather(context)
        assertNotNull(cached)
        assertEquals("London", cached!!.city)
        assertEquals(18.5, cached.tempC, 0.01)
        assertEquals("Partly Cloudy", cached.condition)
        assertEquals(62, cached.humidity)
        assertEquals(14.2, cached.windKmh, 0.01)
    }

    @Test
    fun testIndependentWidgetConfigurationsAndCleanup() {
        val config1 = WidgetConfig(
            theme = "dark",
            accentColor = "red",
            selectedTool = "calculator",
            title = "Math Lab",
            layoutMode = "expanded",
            showDate = false,
            showSeconds = false,
            use24Hour = true
        )
        val config2 = WidgetConfig(
            theme = "light",
            accentColor = "white",
            selectedTool = "notes",
            title = "Personal Notes",
            layoutMode = "compact",
            showDate = true,
            showSeconds = true,
            use24Hour = false
        )

        WidgetDataRepository.saveWidgetConfig(context, 101, config1)
        WidgetDataRepository.saveWidgetConfig(context, 102, config2)

        val retrieved1 = WidgetDataRepository.getWidgetConfig(context, 101)
        val retrieved2 = WidgetDataRepository.getWidgetConfig(context, 102)

        assertEquals("dark", retrieved1.theme)
        assertEquals("red", retrieved1.accentColor)
        assertEquals("calculator", retrieved1.selectedTool)
        assertEquals("Math Lab", retrieved1.title)
        assertEquals("expanded", retrieved1.layoutMode)
        assertFalse(retrieved1.showDate)
        assertFalse(retrieved1.showSeconds)
        assertTrue(retrieved1.use24Hour)

        assertEquals("light", retrieved2.theme)
        assertEquals("white", retrieved2.accentColor)
        assertEquals("notes", retrieved2.selectedTool)
        assertEquals("Personal Notes", retrieved2.title)
        assertEquals("compact", retrieved2.layoutMode)
        assertTrue(retrieved2.showDate)
        assertTrue(retrieved2.showSeconds)
        assertFalse(retrieved2.use24Hour)

        // Cleanup instance 101
        WidgetDataRepository.removeWidgetConfig(context, 101)
        val cleaned = WidgetDataRepository.getWidgetConfig(context, 101)
        assertEquals("system", cleaned.theme)
        assertEquals("auto", cleaned.layoutMode)
        assertTrue(cleaned.showDate)
        assertTrue(cleaned.showSeconds)
        assertFalse(cleaned.use24Hour)
    }

    @Test
    fun testStopwatchProviderStartStopResetAndRebootRecovery() {
        context.getSharedPreferences(
            com.example.aerokit.widgets.providers.StopwatchAppWidgetProvider.PREFS_NAME,
            Context.MODE_PRIVATE
        ).edit().clear().apply()

        val receiver = com.example.aerokit.widgets.providers.StopwatchControlReceiver()
        receiver.onReceive(
            context,
            android.content.Intent(com.example.aerokit.widgets.providers.StopwatchAppWidgetProvider.ACTION_START)
        )
        val prefs = context.getSharedPreferences(
            com.example.aerokit.widgets.providers.StopwatchAppWidgetProvider.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        assertTrue(prefs.getBoolean("is_running", false))

        // Simulate device reboot resetting elapsedRealtime
        com.example.aerokit.widgets.providers.StopwatchAppWidgetProvider.resetRunningAfterReboot(context)
        assertFalse(prefs.getBoolean("is_running", false))

        receiver.onReceive(
            context,
            android.content.Intent(com.example.aerokit.widgets.providers.StopwatchAppWidgetProvider.ACTION_RESET)
        )
        assertFalse(prefs.getBoolean("is_running", false))
        assertEquals(0L, prefs.getLong("elapsed_time", -1L))
    }

    @Test
    fun testStopwatchProviderRejectsExternalControlBroadcast() {
        val prefs = context.getSharedPreferences(
            com.example.aerokit.widgets.providers.StopwatchAppWidgetProvider.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        prefs.edit().clear().apply()

        val exportedProvider = com.example.aerokit.widgets.providers.StopwatchAppWidgetProvider()
        exportedProvider.onReceive(
            context,
            android.content.Intent(com.example.aerokit.widgets.providers.StopwatchAppWidgetProvider.ACTION_START)
        )
        assertFalse(prefs.getBoolean("is_running", false))
    }
}
