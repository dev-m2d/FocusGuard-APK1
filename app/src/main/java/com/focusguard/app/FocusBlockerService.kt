package com.focusguard.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class FocusBlockerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val checkInterval = 500L
    private var lastDetectedPackage = ""

    private val monitorRunnable = object : Runnable {
        override fun run() {
            val prefs = getSharedPreferences("FocusGuardPrefs", Context.MODE_PRIVATE)
            val endTime = prefs.getLong("session_end_time", 0L)

            if (System.currentTimeMillis() >= endTime) {
                stopSelf()
                return
            }

            val blockedPackages = prefs.getStringSet("blocked_packages", emptySet()) ?: emptySet()
            val foregroundPkg = getForegroundPackageName()

            if (foregroundPkg.isNotEmpty() &&
                foregroundPkg != packageName &&
                blockedPackages.contains(foregroundPkg)
            ) {
                val violations = prefs.getInt("violations_count", 0)
                prefs.edit().putInt("violations_count", violations + 1).apply()

                val blockIntent = Intent(this@FocusBlockerService, BlockedActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra("blocked_pkg", foregroundPkg)
                }
                startActivity(blockIntent)
            }

            handler.postDelayed(this, checkInterval)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundNotification()
        handler.removeCallbacks(monitorRunnable)
        handler.post(monitorRunnable)
        return START_STICKY
    }

    private fun getForegroundPackageName(): String {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 5000, now)
        val event = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                lastDetectedPackage = event.packageName
            }
        }
        return lastDetectedPackage
    }

    private fun startForegroundNotification() {
        val channelId = "FocusGuardChannel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "FocusGuard Active Protection",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
                .setContentTitle("FocusGuard شغال")
                .setContentText("جلسة المذاكرة المقفولة نشطة الآن — ركّز!")
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("FocusGuard شغال")
                .setContentText("جلسة المذاكرة المقفولة نشطة الآن")
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .build()
        }

        startForeground(101, notification)
    }

    override fun onDestroy() {
        handler.removeCallbacks(monitorRunnable)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
