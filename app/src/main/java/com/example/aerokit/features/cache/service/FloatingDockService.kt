package com.example.aerokit.features.cache.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Optional, user-controlled draggable floating pill overlay that opens
 * AeroKit's Clear Cache Manager tool directly. Requires SYSTEM_ALERT_WINDOW.
 */
class FloatingDockService : Service() {

    private var windowManager: WindowManager? = null
    private var dockView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "Overlay permission not granted; stopping FloatingDockService")
            setEnabledPref(this, false)
            stopSelf()
            return
        }
        if (attachFloatingPill()) {
            _isRunningFlow.value = true
        } else {
            setEnabledPref(this, false)
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            setEnabledPref(this, false)
            stopSelf()
            return START_NOT_STICKY
        }
        if (dockView == null) {
            if (attachFloatingPill()) {
                _isRunningFlow.value = true
            } else {
                setEnabledPref(this, false)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachFloatingPill(): Boolean {
        return try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
            windowManager = wm

            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = dp(20)
                y = dp(240)
            }

            val container = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(14), dp(10))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(999).toFloat()
                    setColor(Color.parseColor("#EE101010"))
                    setStroke(dp(1), Color.parseColor("#FF303030"))
                }
                elevation = dp(6).toFloat()
                contentDescription = "AeroKit Clear Cache Floating Dock"
            }

            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply {
                    marginEnd = dp(8)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#FFE53935"))
                }
            }

            val label = TextView(this).apply {
                text = getString(com.example.aerokit.R.string.floating_dock_cache_label)
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.MONOSPACE
                letterSpacing = 0.08f
            }

            container.addView(dot)
            container.addView(label)

            var initialX = 0
            var initialY = 0
            var initialTouchX = 0f
            var initialTouchY = 0f
            var moved = false

            container.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        moved = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - initialTouchX).toInt()
                        val dy = (event.rawY - initialTouchY).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) moved = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        try {
                            wm.updateViewLayout(container, params)
                        } catch (e: Exception) {
                            Log.w(TAG, "Unable to reposition floating dock", e)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            openClearCacheTool()
                        }
                        true
                    }
                    else -> false
                }
            }

            wm.addView(container, params)
            dockView = container
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to attach floating dock overlay", e)
            false
        }
    }

    private fun openClearCacheTool() {
        try {
            val intent = AeroWidgetRouter.createRouteIntent(this, Screen.ClearCache.route).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open Clear Cache screen from floating dock", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        dockView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (e: Exception) {
                Log.w(TAG, "Error removing floating dock view", e)
            }
        }
        dockView = null
        windowManager = null
        _isRunningFlow.value = false
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        private const val TAG = "FloatingDockService"
        private const val PREFS_NAME = "aerokit_cache_dock_prefs"
        private const val KEY_ENABLED = "floating_dock_enabled"

        private val _isRunningFlow = MutableStateFlow(false)
        val isRunningFlow: StateFlow<Boolean> = _isRunningFlow.asStateFlow()

        fun isEnabledPref(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false)
        }

        private fun setEnabledPref(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, enabled)
                .apply()
        }

        fun setEnabled(context: Context, enabled: Boolean): Boolean {
            return if (enabled) {
                if (!Settings.canDrawOverlays(context)) {
                    setEnabledPref(context, false)
                    false
                } else {
                    try {
                        context.startService(Intent(context, FloatingDockService::class.java))
                        setEnabledPref(context, true)
                        true
                    } catch (e: Exception) {
                        Log.w(TAG, "Unable to start FloatingDockService", e)
                        setEnabledPref(context, false)
                        false
                    }
                }
            } else {
                setEnabledPref(context, false)
                try {
                    context.stopService(Intent(context, FloatingDockService::class.java))
                } catch (e: Exception) {
                    Log.w(TAG, "Unable to stop FloatingDockService", e)
                }
                true
            }
        }
    }
}
