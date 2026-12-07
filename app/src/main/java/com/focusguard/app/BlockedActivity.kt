package com.focusguard.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class BlockedActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                goHome()
            }
        })

        val prefs = getSharedPreferences("FocusGuardPrefs", Context.MODE_PRIVATE)
        val endTime = prefs.getLong("session_end_time", 0L)
        val violations = prefs.getInt("violations_count", 1)
        val remainingMin = ((endTime - System.currentTimeMillis()) / 60000).coerceAtLeast(1)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            setPadding(64, 64, 64, 64)
        }

        val iconText = TextView(this).apply {
            text = "⛔"
            textSize = 54f
            gravity = Gravity.CENTER
        }
        layout.addView(iconText)

        val title = TextView(this).apply {
            text = "ممنوع الفتح وقت المذاكرة!"
            textSize = 24f
            setTextColor(Color.parseColor("#FF4444"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 16)
        }
        layout.addView(title)

        val info = TextView(this).apply {
            text = "باقي على نهاية الجلسة: $remainingMin دقيقة\nعدد محاولات التشتت: $violations\n\nارجع لمذاكرتك وخلّص اللي وراك."
            textSize = 16f
            setTextColor(Color.parseColor("#CCCCCC"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }
        layout.addView(info)

        val btnBack = Button(this).apply {
            text = "الرجوع للشاشة الرئيسية"
            setBackgroundColor(Color.parseColor("#222222"))
            setTextColor(Color.WHITE)
            setPadding(48, 28, 48, 28)
            setOnClickListener { goHome() }
        }
        layout.addView(btnBack)

        setContentView(layout)
    }

    private fun goHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }
}
