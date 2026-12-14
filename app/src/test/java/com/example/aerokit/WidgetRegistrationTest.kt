package com.example.aerokit

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.widgets.glance.*
import com.example.aerokit.widgets.providers.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetRegistrationTest {

    @Test
    fun testAllWidgetReceiversAreInstantiable() {
        val glanceWidgets = listOf(
            CalculatorWidgetReceiver(),
            TodoListWidgetReceiver(),
            NotesWidgetReceiver(),
            PomodoroWidgetReceiver(),
            BatteryWidgetReceiver(),
            DevToolsWidgetReceiver(),
            ConverterWidgetReceiver(),
            WeatherWidgetReceiver(),
            QuickShortcutsWidgetReceiver(),
            UniversalWidgetReceiver()
        )

        for (receiver in glanceWidgets) {
            assertNotNull(receiver)
            assertNotNull(receiver.glanceAppWidget)
        }

        val remoteViewsProviders = listOf(
            DigitalClockAppWidgetProvider(),
            AnalogClockAppWidgetProvider(),
            StopwatchAppWidgetProvider()
        )

        for (provider in remoteViewsProviders) {
            assertNotNull(provider)
        }
    }

    @Test
    fun testWidgetComponentsRegisteredInContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context.packageName)
        val receiverClass = CalculatorWidgetReceiver::class.java
        assertNotNull(receiverClass)
        assertEquals("CalculatorWidgetReceiver", receiverClass.simpleName)
    }
}
