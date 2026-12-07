package com.focusguard.app

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val defaultBlockedApps = linkedMapOf(
        "Facebook" to "com.facebook.katana",
        "Facebook Lite" to "com.facebook.lite",
        "Instagram" to "com.instagram.android",
        "TikTok" to "com.zhiliaoapp.musically",
        "YouTube" to "com.google.android.youtube",
        "X (Twitter)" to "com.twitter.android",
        "Snapchat" to "com.snapchat.android",
        "Reddit" to "com.reddit.frontpage"
    )

    private lateinit var statusText: TextView
    private lateinit var durationInput: EditText
    private val checkBoxes = mutableMapOf<String, CheckBox>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("FocusGuardPrefs", Context.MODE_PRIVATE)
        val savedBlocked = prefs.getStringSet("blocked_packages", defaultBlockedApps.values.toSet()) ?: emptySet()

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 64)
            setBackgroundColor(Color.BLACK)
        }

        val title = TextView(this).apply {
            text = "FOCUS GUARD"
            textSize = 26f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        rootLayout.addView(title)

        val subtitle = TextView(this).apply {
            text = "نظام الحظر الصارم للمذاكرة"
            textSize = 14f
            setTextColor(Color.parseColor("#888888"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 32)
        }
        rootLayout.addView(subtitle)

        statusText = TextView(this).apply {
            textSize = 14f
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.parseColor("#111111"))
            setTextColor(Color.parseColor("#CCCCCC"))
        }
        rootLayout.addView(statusText)

        val permHeader = createSectionLabel("1. الصلاحيات الإجبارية")
        rootLayout.addView(permHeader)

        val btnUsage = createDarkButton("تفعيل صلاحية مراقبة التطبيقات (Usage Access)") {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        rootLayout.addView(btnUsage)

        val btnOverlay = createDarkButton("تفعيل الظهور فوق التطبيقات (Overlay)") {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
        rootLayout.addView(btnOverlay)

        val durHeader = createSectionLabel("2. مدة جلسة المذاكرة (بالدقائق)")
        rootLayout.addView(durHeader)

        durationInput = EditText(this).apply {
            setText("60")
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#161616"))
            setPadding(32, 24, 32, 24)
            textSize = 18f
        }
        rootLayout.addView(durationInput)

        val appsHeader = createSectionLabel("3. التطبيقات المحظورة أثناء الجلسة")
        rootLayout.addView(appsHeader)

        for ((name, pkg) in defaultBlockedApps) {
            val cb = CheckBox(this).apply {
                text = "$name ($pkg)"
                setTextColor(Color.WHITE)
                isChecked = savedBlocked.contains(pkg)
                setPadding(16, 16, 16, 16)
            }
            checkBoxes[pkg] = cb
            rootLayout.addView(cb)
        }

        val btnStart = Button(this).apply {
            text = "ابدأ جلسة المذاكرة المقفولة الآن"
            setBackgroundColor(Color.parseColor("#D32F2F"))
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            textSize = 16f
            setPadding(24, 32, 24, 32)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 48
            }
            layoutParams = params
            setOnClickListener { startFocusSession() }
        }
        rootLayout.addView(btnStart)

        scrollView.addView(rootLayout)
        setContentView(scrollView)
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val usageOk = hasUsageStatsPermission()
        val overlayOk = Settings.canDrawOverlays(this)
        val prefs = getSharedPreferences("FocusGuardPrefs", Context.MODE_PRIVATE)
        val endTime = prefs.getLong("session_end_time", 0L)
        val violations = prefs.getInt("violations_count", 0)
        val remainingMin = ((endTime - System.currentTimeMillis()) / 60000).coerceAtLeast(0)

        val sessionStatus = if (endTime > System.currentTimeMillis()) {
            "نشطة حالياً (متبقي $remainingMin دقيقة)"
        } else {
            "غير نشطة"
        }

        val uStatus = if (usageOk) "مفعّلة ✅" else "غير مفعّلة ❌"
        val oStatus = if (overlayOk) "مفعّلة ✅" else "غير مفعّلة ❌"

        statusText.text = "• مراقبة التطبيقات: $uStatus\n• الظهور فوق التطبيقات: $oStatus\n• حالة الجلسة: $sessionStatus\n• محاولات الاختراق المسجلة: $violations"
    }

    private fun startFocusSession() {
        if (!hasUsageStatsPermission() || !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "فعّل الصلاحيتين فوق الأول عشان القفل يشتغل!", Toast.LENGTH_LONG).show()
            return
        }

        val minutes = durationInput.text.toString().toLongOrNull() ?: 60L
        if (minutes <= 0) {
            Toast.makeText(this, "اكتب مدة صحيحة بالدقائق", Toast.LENGTH_SHORT).show()
            return
        }

        val selectedPackages = checkBoxes.filter { it.value.isChecked }.keys
        val endTime = System.currentTimeMillis() + (minutes * 60 * 1000)

        val prefs = getSharedPreferences("FocusGuardPrefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putStringSet("blocked_packages", selectedPackages)
            .putLong("session_end_time", endTime)
            .apply()

        val serviceIntent = Intent(this, FocusBlockerService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        Toast.makeText(this, "تم تفعيل القفل الصارم لمدة $minutes دقيقة!", Toast.LENGTH_LONG).show()
        updateStatus()
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun createSectionLabel(label: String): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#AAAAAA"))
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 36, 0, 12)
        }
    }

    private fun createDarkButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setBackgroundColor(Color.parseColor("#1C1C1C"))
            setTextColor(Color.WHITE)
            setPadding(24, 24, 24, 24)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 16
            }
            layoutParams = params
            setOnClickListener { onClick() }
        }
    }
}
