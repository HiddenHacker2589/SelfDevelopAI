package com.example.sa4c.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class HardwareTier(val label: String, val recommendedQuantization: String) {
    COMPACT_EDGE("Compact Edge (<4 GB RAM)", "Q4_K_S / 1B–2B Models"),
    STANDARD_LOCAL("Standard Local (4–8 GB RAM)", "Q4_K_M / 3B–4B Models"),
    HIGH_CAPACITY_LOCAL("High-Capacity Local (>8 GB RAM)", "Q5_K_M–Q8_0 / 7B+ Models")
}

data class DeviceTelemetry(
    val totalRamMb: Long = 0L,
    val availableRamMb: Long = 0L,
    val usedRamMb: Long = 0L,
    val totalStorageMb: Long = 0L,
    val availableStorageMb: Long = 0L,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val deviceAbi: String = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
    val androidSdk: Int = Build.VERSION.SDK_INT,
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val isNetworkConnected: Boolean = false,
    val hardwareTier: HardwareTier = HardwareTier.COMPACT_EDGE,
    val capturedAt: Long = System.currentTimeMillis()
)

class SystemStateManager(private val appContext: Context) {
    private val _telemetry = MutableStateFlow(captureTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    fun refresh(): DeviceTelemetry {
        val fresh = captureTelemetry()
        _telemetry.value = fresh
        return fresh
    }

    private fun captureTelemetry(): DeviceTelemetry {
        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorageMb = (statFs.blockCountLong * statFs.blockSizeLong) / (1024L * 1024L)
        val availStorageMb = (statFs.availableBlocksLong * statFs.blockSizeLong) / (1024L * 1024L)

        val (batteryPercent, isCharging) = readBatteryInfo()
        val isOnline = readConnectivityStatus()

        val tier = when {
            totalRamMb >= 7500L -> HardwareTier.HIGH_CAPACITY_LOCAL
            totalRamMb >= 3800L -> HardwareTier.STANDARD_LOCAL
            else -> HardwareTier.COMPACT_EDGE
        }

        return DeviceTelemetry(
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            usedRamMb = usedRamMb,
            totalStorageMb = totalStorageMb,
            availableStorageMb = availStorageMb,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            deviceAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            androidSdk = Build.VERSION.SDK_INT,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            isNetworkConnected = isOnline,
            hardwareTier = tier,
            capturedAt = System.currentTimeMillis()
        )
    }

    private fun readBatteryInfo(): Pair<Int, Boolean> {
        return try {
            val intent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (intent != null) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                pct to charging
            } else {
                -1 to false
            }
        } catch (_: Exception) {
            -1 to false
        }
    }

    private fun readConnectivityStatus(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val activeNetwork = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }
}
