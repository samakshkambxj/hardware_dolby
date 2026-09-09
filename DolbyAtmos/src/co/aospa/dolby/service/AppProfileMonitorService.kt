/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.service

import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.preference.PreferenceManager
import co.aospa.dolby.DolbyConstants
import co.aospa.dolby.DolbyController
import co.aospa.dolby.R
import co.aospa.dolby.data.AppProfileManager
import co.aospa.dolby.utils.ToastHelper

class AppProfileMonitorService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val switchHandler = Handler(Looper.getMainLooper())
    private lateinit var appProfileManager: AppProfileManager
    private lateinit var dolbyController: DolbyController
    private var lastPackageName: String? = null
    private var originalProfile: Int = -1
    private var hasOriginalProfile = false
    private var isMonitoring = false
    private var pendingSwitchRunnable: Runnable? = null

    private val checkForegroundAppRunnable =
        object : Runnable {
            override fun run() {
                checkForegroundApp()
                if (isMonitoring) handler.postDelayed(this, CHECK_INTERVAL)
            }
        }

    override fun onCreate() {
        super.onCreate()
        appProfileManager = AppProfileManager(this)
        dolbyController = DolbyController.getInstance(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_MONITORING -> {
                captureOriginalProfile()
                startMonitoring()
            }
            ACTION_STOP_MONITORING -> stopMonitoring()
            else -> {
                val prefs = PreferenceManager.getDefaultSharedPreferences(this)
                if (prefs.getBoolean(PREF_MONITORING_ENABLED, false)) {
                    captureOriginalProfile()
                    startMonitoring()
                } else {
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    private fun captureOriginalProfile() {
        if (hasOriginalProfile) return
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val persisted = prefs.getInt(PREF_ORIGINAL_PROFILE, -1)
        originalProfile =
            if (persisted >= 0) {
                persisted
            } else {
                val current =
                    prefs.getString(DolbyConstants.PREF_PROFILE, "0")?.toIntOrNull() ?: 0
                prefs.edit().putInt(PREF_ORIGINAL_PROFILE, current).apply()
                current
            }
        hasOriginalProfile = true
        DolbyConstants.dlog(TAG, "Captured original profile: $originalProfile")
    }

    private fun startMonitoring() {
        if (isMonitoring) return
        isMonitoring = true
        DolbyConstants.dlog(TAG, "Started monitoring foreground app")
        handler.post(checkForegroundAppRunnable)
    }

    private fun stopMonitoring() {
        PreferenceManager.getDefaultSharedPreferences(this)
            .edit()
            .remove(PREF_ORIGINAL_PROFILE)
            .apply()
        if (!isMonitoring) return
        isMonitoring = false
        handler.removeCallbacks(checkForegroundAppRunnable)
        pendingSwitchRunnable?.let { switchHandler.removeCallbacks(it) }
        pendingSwitchRunnable = null
        if (hasOriginalProfile && originalProfile >= 0) applyProfile(originalProfile)
        hasOriginalProfile = false
        originalProfile = -1
        DolbyConstants.dlog(TAG, "Stopped monitoring foreground app")
    }

    private fun checkForegroundApp() {
        try {
            val packageName = getForegroundPackage() ?: return
            if (packageName == lastPackageName) return
            lastPackageName = packageName
            pendingSwitchRunnable?.let { switchHandler.removeCallbacks(it) }
            pendingSwitchRunnable =
                Runnable {
                    try {
                        val assignedProfile = appProfileManager.getAppProfile(packageName)
                        val prefs = PreferenceManager.getDefaultSharedPreferences(this@AppProfileMonitorService)
                        val showToasts = prefs.getBoolean(PREF_SHOW_TOASTS, true)
                        if (assignedProfile >= 0) {
                            DolbyConstants.dlog(
                                TAG,
                                "Switching to profile $assignedProfile for $packageName",
                            )
                            applyProfile(assignedProfile)
                            if (showToasts) {
                                ToastHelper.showToast(
                                    this@AppProfileMonitorService,
                                    getString(
                                        R.string.app_profile_switch_toast,
                                        getProfileName(assignedProfile),
                                        getAppName(packageName),
                                    ),
                                )
                            }
                        } else if (originalProfile >= 0) {
                            applyProfile(originalProfile)
                            if (showToasts) {
                                ToastHelper.showToast(
                                    this@AppProfileMonitorService,
                                    getString(
                                        R.string.app_profile_restore_toast,
                                        getProfileName(originalProfile),
                                    ),
                                )
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error switching profile", e)
                    }
                    pendingSwitchRunnable = null
                }
            switchHandler.postDelayed(pendingSwitchRunnable!!, SWITCH_DELAY)
        } catch (e: Exception) {
            Log.e(TAG, "Error checking foreground app", e)
        }
    }

    private fun applyProfile(profile: Int) {
        PreferenceManager.getDefaultSharedPreferences(this@AppProfileMonitorService)
            .edit()
            .putString(DolbyConstants.PREF_PROFILE, profile.toString())
            .apply()
        dolbyController.profile = profile
    }

    private fun getForegroundPackage(): String? {
        val usageStatsManager =
            getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val currentTime = System.currentTimeMillis()
        val usageEvents = usageStatsManager.queryEvents(currentTime - 1_000, currentTime)
        val event = UsageEvents.Event()
        var lastPackage: String? = null
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                lastPackage = event.packageName
            }
        }
        return lastPackage
    }

    private fun getProfileName(profile: Int): String {
        val profiles = resources.getStringArray(R.array.dolby_profile_entries)
        val profileValues = resources.getStringArray(R.array.dolby_profile_values)
        val index = profileValues.indexOfFirst { it.toIntOrNull() == profile }
        return if (index >= 0) profiles[index] else getString(R.string.dolby_unknown)
    }

    private fun getAppName(packageName: String): String =
        runCatching {
                val appInfo = packageManager.getApplicationInfo(packageName, 0)
                packageManager.getApplicationLabel(appInfo).toString()
            }
            .getOrDefault(packageName)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopMonitoring()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AppProfileMonitor"
        private const val CHECK_INTERVAL = 2_000L
        private const val SWITCH_DELAY = 300L
        const val PREF_MONITORING_ENABLED = "app_profile_monitoring_enabled"
        private const val PREF_ORIGINAL_PROFILE = "app_profile_original_profile"
        const val PREF_SHOW_TOASTS = "app_profile_show_toasts"
        const val ACTION_START_MONITORING = "co.aospa.dolby.START_MONITORING"
        const val ACTION_STOP_MONITORING = "co.aospa.dolby.STOP_MONITORING"

        fun startMonitoring(context: Context) {
            val intent =
                Intent(context, AppProfileMonitorService::class.java).apply {
                    action = ACTION_START_MONITORING
                }
            context.startService(intent)
        }

        fun stopMonitoring(context: Context) {
            val intent =
                Intent(context, AppProfileMonitorService::class.java).apply {
                    action = ACTION_STOP_MONITORING
                }
            context.startService(intent)
        }
    }
}
