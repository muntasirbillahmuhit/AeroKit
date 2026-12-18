package com.example.aerokit

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.widgets.configure.WidgetConfigureActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetConfigureActivityTest {

    @Test
    fun testInvalidWidgetIdFinishesWithResultCanceled() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val intent = Intent(context, WidgetConfigureActivity::class.java)
        val controller = Robolectric.buildActivity(WidgetConfigureActivity::class.java, intent).setup()
        val activity = controller.get()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
    }

    @Test
    fun testUnboundWidgetIdFinishesWithResultCanceled() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val intent = Intent(context, WidgetConfigureActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 99999)
        }
        val controller = Robolectric.buildActivity(WidgetConfigureActivity::class.java, intent).setup()
        val activity = controller.get()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
    }

    @Test
    fun testApplyWidgetUpdateReturnsFailureOnInvalidInputs() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val invalidIdResult = WidgetConfigureActivity.applyWidgetUpdate(
            context,
            AppWidgetManager.INVALID_APPWIDGET_ID,
            "com.example.aerokit.widgets.glance.UniversalWidgetReceiver"
        )
        assertTrue(invalidIdResult.isFailure)

        val blankProviderResult = WidgetConfigureActivity.applyWidgetUpdate(
            context,
            12,
            ""
        )
        assertTrue(blankProviderResult.isFailure)

        // Unbound Glance widget ID must fail rather than pretending to succeed
        val unboundGlanceResult = WidgetConfigureActivity.applyWidgetUpdate(
            context,
            88888,
            "com.example.aerokit.widgets.glance.UniversalWidgetReceiver"
        )
        assertTrue(unboundGlanceResult.isFailure)
    }
}
