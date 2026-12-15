package com.example.aerokit

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.glance.*
import com.example.aerokit.widgets.helper.AeroWidgetManager
import com.example.aerokit.widgets.providers.*
import com.example.aerokit.widgets.routing.AeroWidgetRouter
import com.example.aerokit.widgets.shortcuts.AeroShortcutManager
import com.example.aerokit.widgets.work.WidgetSystemReceiver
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
            CountdownTimerWidgetReceiver(),
            TodoListWidgetReceiver(),
            NotesWidgetReceiver(),
            PomodoroWidgetReceiver(),
            BatteryWidgetReceiver(),
            StorageWidgetReceiver(),
            NetworkWidgetReceiver(),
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
    fun testWidgetComponentsRegisteredInManifest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        val expectedReceivers = listOf(
            CalculatorWidgetReceiver::class.java,
            CountdownTimerWidgetReceiver::class.java,
            TodoListWidgetReceiver::class.java,
            NotesWidgetReceiver::class.java,
            PomodoroWidgetReceiver::class.java,
            BatteryWidgetReceiver::class.java,
            StorageWidgetReceiver::class.java,
            NetworkWidgetReceiver::class.java,
            DevToolsWidgetReceiver::class.java,
            ConverterWidgetReceiver::class.java,
            WeatherWidgetReceiver::class.java,
            QuickShortcutsWidgetReceiver::class.java,
            UniversalWidgetReceiver::class.java,
            DigitalClockAppWidgetProvider::class.java,
            AnalogClockAppWidgetProvider::class.java,
            StopwatchAppWidgetProvider::class.java,
            WidgetSystemReceiver::class.java
        )

        for (receiverClass in expectedReceivers) {
            val info = pm.getReceiverInfo(
                ComponentName(context, receiverClass),
                PackageManager.GET_META_DATA
            )
            assertNotNull("Receiver missing from manifest: ${receiverClass.simpleName}", info)
        }
    }

    @Test
    fun testToolToWidgetMappingsAndRouting() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertEquals(CalculatorWidgetReceiver::class.java, AeroWidgetManager.getWidgetProviderForTool(AeroTool.CALCULATOR))
        assertEquals(StopwatchAppWidgetProvider::class.java, AeroWidgetManager.getWidgetProviderForTool(AeroTool.STOPWATCH))
        assertEquals(CountdownTimerWidgetReceiver::class.java, AeroWidgetManager.getWidgetProviderForTool(AeroTool.TIMER))
        assertEquals(BatteryWidgetReceiver::class.java, AeroWidgetManager.getWidgetProviderForTool(AeroTool.BATTERY_INFO))
        assertEquals(StorageWidgetReceiver::class.java, AeroWidgetManager.getWidgetProviderForTool(AeroTool.STORAGE_ANALYZER))
        assertEquals(NetworkWidgetReceiver::class.java, AeroWidgetManager.getWidgetProviderForTool(AeroTool.NETWORK_TOOLS))
        assertEquals(DigitalClockAppWidgetProvider::class.java, AeroWidgetManager.getWidgetProviderForTool(AeroTool.CLOCK))

        val routeIntent = AeroWidgetRouter.createRouteIntent(context, Screen.StorageAnalyzer.route)
        assertEquals(Screen.StorageAnalyzer.route, routeIntent.getStringExtra(AeroWidgetRouter.EXTRA_ROUTE))
        assertEquals(MainActivity::class.java.name, routeIntent.component?.className)
    }

    @Test
    fun testDynamicShortcutsSyncDoesNotThrow() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AeroShortcutManager.updateDynamicShortcuts(context)
    }
}
