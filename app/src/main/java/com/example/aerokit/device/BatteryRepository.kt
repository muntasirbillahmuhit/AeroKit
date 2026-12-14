package com.example.aerokit.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build

enum class BatteryChargingState(val label: String) {
    CHARGING("Charging"),
    DISCHARGING("Discharging"),
    FULL("Full"),
    NOT_CHARGING("Not charging"),
    UNKNOWN("Unknown")
}

enum class BatteryPowerSource(val label: String) {
    USB("USB"),
    AC("AC"),
    WIRELESS("Wireless"),
    OTHER("Other"),
    NOT_CONNECTED("Not connected")
}

enum class BatteryHealthStatus(val label: String, val description: String) {
    GOOD("Good", "OS reports battery operating within normal limits."),
    OVERHEAT("Overheat", "Battery temperature is elevated above safe threshold."),
    DEAD("Dead", "Battery cell is reported as depleted or non-functional."),
    OVER_VOLTAGE("Over Voltage", "Input or cell voltage exceeds safe threshold."),
    COLD("Cold", "Battery temperature is below optimal operating range."),
    UNSPECIFIED_FAILURE("Failure", "Hardware reported an unspecified battery fault."),
    UNKNOWN("Not available on this device.", "Battery health status could not be determined.")
}

data class BatterySnapshot(
    val levelPercent: Int?,
    val chargingState: BatteryChargingState,
    val powerSource: BatteryPowerSource,
    val healthStatus: BatteryHealthStatus,
    val temperatureCelsius: Float?,
    val voltageMv: Int?,
    val technology: String?,
    val chargeCounterUah: Long?,
    val currentNowUa: Long?,
    val energyCounterNwh: Long?,
    val isPresent: Boolean,
    val timestampMillis: Long = System.currentTimeMillis()
)

object BatteryRepository {

    const val UNAVAILABLE_TEXT = "Not available on this device."

    fun readCurrentSnapshot(context: Context): BatterySnapshot? {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val manager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            parseBatteryIntent(intent, manager)
        } catch (_: Exception) {
            null
        }
    }

    fun registerBatteryListener(
        context: Context,
        onSnapshot: (BatterySnapshot) -> Unit
    ): () -> Unit {
        val manager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                    onSnapshot(parseBatteryIntent(intent, manager))
                }
            }
        }
        val stickyIntent = try {
            context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {
            null
        }
        if (stickyIntent != null) {
            onSnapshot(parseBatteryIntent(stickyIntent, manager))
        }

        return {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    internal fun parseBatteryIntent(
        intent: Intent?,
        batteryManager: BatteryManager?,
        timestampMillis: Long = System.currentTimeMillis()
    ): BatterySnapshot {
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1

        val levelFromIntent = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            null
        }

        val levelFromManager = try {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                ?.takeIf { it in 0..100 }
        } catch (_: Exception) {
            null
        }

        val resolvedLevel = levelFromIntent ?: levelFromManager

        val statusExtra = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val chargingState = when (statusExtra) {
            BatteryManager.BATTERY_STATUS_CHARGING -> BatteryChargingState.CHARGING
            BatteryManager.BATTERY_STATUS_DISCHARGING -> BatteryChargingState.DISCHARGING
            BatteryManager.BATTERY_STATUS_FULL -> BatteryChargingState.FULL
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> BatteryChargingState.NOT_CHARGING
            else -> {
                val isChargingFallback = try {
                    batteryManager?.isCharging == true
                } catch (_: Exception) {
                    false
                }
                if (isChargingFallback) BatteryChargingState.CHARGING else BatteryChargingState.UNKNOWN
            }
        }

        val pluggedExtra = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val powerSource = mapPluggedSource(pluggedExtra)

        val healthExtra = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
        val healthStatus = when (healthExtra) {
            BatteryManager.BATTERY_HEALTH_GOOD -> BatteryHealthStatus.GOOD
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> BatteryHealthStatus.OVERHEAT
            BatteryManager.BATTERY_HEALTH_DEAD -> BatteryHealthStatus.DEAD
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> BatteryHealthStatus.OVER_VOLTAGE
            BatteryManager.BATTERY_HEALTH_COLD -> BatteryHealthStatus.COLD
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> BatteryHealthStatus.UNSPECIFIED_FAILURE
            else -> BatteryHealthStatus.UNKNOWN
        }

        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val tempCelsius = if (tempTenths != Int.MIN_VALUE && tempTenths > -500 && tempTenths < 2000 && tempTenths != 0) {
            tempTenths / 10f
        } else {
            null
        }

        val voltageRaw = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val voltageMv = if (voltageRaw != Int.MIN_VALUE && voltageRaw > 0) voltageRaw else null

        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        val isPresent = intent?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true) ?: true

        val chargeCounter = try {
            batteryManager?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                ?.takeIf { it > 0L && it != Long.MIN_VALUE }
        } catch (_: Exception) {
            null
        }

        val currentNow = try {
            batteryManager?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                ?.takeIf { it != 0L && it != Long.MIN_VALUE && it != Int.MIN_VALUE.toLong() }
        } catch (_: Exception) {
            null
        }

        val energyCounter = try {
            batteryManager?.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER)
                ?.takeIf { it > 0L && it != Long.MIN_VALUE }
        } catch (_: Exception) {
            null
        }

        return BatterySnapshot(
            levelPercent = resolvedLevel,
            chargingState = chargingState,
            powerSource = powerSource,
            healthStatus = healthStatus,
            temperatureCelsius = tempCelsius,
            voltageMv = voltageMv,
            technology = tech,
            chargeCounterUah = chargeCounter,
            currentNowUa = currentNow,
            energyCounterNwh = energyCounter,
            isPresent = isPresent,
            timestampMillis = timestampMillis
        )
    }

    internal fun mapPluggedSource(plugged: Int): BatteryPowerSource {
        return when {
            plugged == 0 -> BatteryPowerSource.NOT_CONNECTED
            (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> BatteryPowerSource.AC
            (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> BatteryPowerSource.USB
            (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> BatteryPowerSource.WIRELESS
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                (plugged and BatteryManager.BATTERY_PLUGGED_DOCK) != 0 -> BatteryPowerSource.OTHER
            else -> BatteryPowerSource.OTHER
        }
    }
}
