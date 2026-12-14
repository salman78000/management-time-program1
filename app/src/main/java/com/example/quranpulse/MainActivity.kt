package com.example.quranpulse

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var timerRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 80, 48, 48)
        }

        val titleText = TextView(this).apply {
            text = "نبض القرآن - إدارة الوقت والمراجعة"
            textSize = 20f
        }

        val statusText = TextView(this).apply {
            text = "الحالة: جاهز"
            textSize = 15f
            setPadding(0, 24, 0, 32)
        }

        val overlayButton = Button(this).apply {
            text = "تفعيل صلاحية الظهور فوق التطبيقات"
            setOnClickListener {
                requestOverlayPermission()
            }
        }

        val testQuizButton = Button(this).apply {
            text = "اختبار السؤال الآن"
            setOnClickListener {
                statusText.text = "سؤال سريع: ما أول سورة نزلت كاملة أو ما وردك اليومي؟"
                Toast.makeText(this@MainActivity, "تم تشغيل اختبار السؤال", Toast.LENGTH_SHORT).show()
            }
        }

        val tenMinTimerButton = Button(this).apply {
            text = "تشغيل مؤقت كل 10 دقائق"
            setOnClickListener {
                startTenMinuteReminder(statusText)
            }
        }

        layout.addView(titleText)
        layout.addView(statusText)
        layout.addView(overlayButton)
        layout.addView(testQuizButton)
        layout.addView(tenMinTimerButton)

        setContentView(layout)
    }

    private fun requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } else {
            Toast.makeText(this, "صلاحية الظهور فوق التطبيقات مفعلة", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startTenMinuteReminder(statusText: TextView) {
        timerRunnable?.let { handler.removeCallbacks(it) }
        val delayMillis = 10 * 60 * 1000L
        statusText.text = "المؤقت يعمل: تذكير كل 10 دقائق"
        Toast.makeText(this, "تم جدولة التذكير كل 10 دقائق", Toast.LENGTH_SHORT).show()

        timerRunnable = Runnable {
            statusText.text = "حان وقت مراجعة وردك أو الإجابة على سؤال المراجعة"
            Toast.makeText(this, "تذكير نبض القرآن", Toast.LENGTH_LONG).show()
            handler.postDelayed(timerRunnable!!, delayMillis)
        }
        handler.postDelayed(timerRunnable!!, delayMillis)
    }

    override fun onDestroy() {
        super.onDestroy()
        timerRunnable?.let { handler.removeCallbacks(it) }
    }
}
