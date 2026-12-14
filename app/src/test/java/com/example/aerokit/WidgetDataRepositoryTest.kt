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
    fun testIndependentWidgetConfigurations() {
        val config1 = WidgetConfig(theme = "dark", accentColor = "purple", selectedTool = "calculator", title = "Math Lab")
        val config2 = WidgetConfig(theme = "light", accentColor = "green", selectedTool = "notes", title = "Personal Notes")

        WidgetDataRepository.saveWidgetConfig(context, 101, config1)
        WidgetDataRepository.saveWidgetConfig(context, 102, config2)

        val retrieved1 = WidgetDataRepository.getWidgetConfig(context, 101)
        val retrieved2 = WidgetDataRepository.getWidgetConfig(context, 102)

        assertEquals("dark", retrieved1.theme)
        assertEquals("purple", retrieved1.accentColor)
        assertEquals("calculator", retrieved1.selectedTool)
        assertEquals("Math Lab", retrieved1.title)

        assertEquals("light", retrieved2.theme)
        assertEquals("green", retrieved2.accentColor)
        assertEquals("notes", retrieved2.selectedTool)
        assertEquals("Personal Notes", retrieved2.title)

        // Cleanup instance 101
        WidgetDataRepository.removeWidgetConfig(context, 101)
        val cleaned = WidgetDataRepository.getWidgetConfig(context, 101)
        assertEquals("system", cleaned.theme)
    }
}
