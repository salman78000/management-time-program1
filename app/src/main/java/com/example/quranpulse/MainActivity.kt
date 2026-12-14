package com.example.quranpulse

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var timerRunnable: Runnable? = null

    private val bgColor = Color.parseColor("#F4F7F5")
    private val cardColor = Color.parseColor("#FFFFFF")
    private val primaryGreen = Color.parseColor("#1B5E20")
    private val accentTeal = Color.parseColor("#00695C")
    private val warmGold = Color.parseColor("#8D6E63")
    private val textDark = Color.parseColor("#1C2420")
    private val textMuted = Color.parseColor("#546E7A")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(bgColor)
            fillViewport = true
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 36, 24, 36)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val headerCard = createCard().apply {
            orientation = LinearLayout.VERTICAL
        }

        val titleText = TextView(this).apply {
            text = "نبض القرآن"
            textSize = 24f
            setTextColor(primaryGreen)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        val subtitleText = TextView(this).apply {
            text = "تنظيم الورد اليومي ومراجعة الحفظ والتذكير الدوري"
            textSize = 14f
            setTextColor(textMuted)
            setPadding(0, 6, 0, 16)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        val statusBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 14, 16, 14)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E8F5E9"))
                cornerRadius = 18f
            }
        }

        val statusLabel = TextView(this).apply {
            text = "الحالة الحالية"
            textSize = 12f
            setTextColor(primaryGreen)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        val statusText = TextView(this).apply {
            text = "جاهز لبدء المراجعة وضبط التذكير"
            textSize = 16f
            setTextColor(textDark)
            setPadding(0, 4, 0, 0)
            setLineSpacing(6f, 1.15f)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        statusBox.addView(statusLabel)
        statusBox.addView(statusText)

        headerCard.addView(titleText)
        headerCard.addView(subtitleText)
        headerCard.addView(statusBox)

        val actionsCard = createCard().apply {
            orientation = LinearLayout.VERTICAL
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 20
            }
            layoutParams = params
        }

        val sectionTitle = TextView(this).apply {
            text = "التحكم والمراجعة"
            textSize = 16f
            setTextColor(textDark)
            setPadding(0, 0, 0, 14)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        val testQuizButton = createActionButton(
            text = "اختبار سؤال المراجعة الآن",
            bg = primaryGreen
        ).apply {
            setOnClickListener {
                statusText.text = "سؤال المراجعة: ما السورة التي تبدأ وتنتهي بالتسبيح أو ما وردك اليوم؟"
                Toast.makeText(this@MainActivity, "تم عرض سؤال المراجعة", Toast.LENGTH_SHORT).show()
            }
        }

        val tenMinTimerButton = createActionButton(
            text = "تشغيل مؤقت التذكير (كل 10 دقائق)",
            bg = accentTeal
        ).apply {
            setOnClickListener {
                startTenMinuteReminder(statusText)
            }
        }

        val overlayButton = createActionButton(
            text = "إعداد صلاحية الظهور فوق التطبيقات",
            bg = warmGold
        ).apply {
            setOnClickListener {
                requestOverlayPermission()
            }
        }

        actionsCard.addView(sectionTitle)
        actionsCard.addView(testQuizButton)
        actionsCard.addView(tenMinTimerButton)
        actionsCard.addView(overlayButton)

        rootLayout.addView(headerCard)
        rootLayout.addView(actionsCard)
        scrollView.addView(rootLayout)

        setContentView(scrollView)
    }

    private fun createCard(): LinearLayout {
        return LinearLayout(this).apply {
            setPadding(22, 22, 22, 22)
            background = GradientDrawable().apply {
                setColor(cardColor)
                cornerRadius = 24f
                setStroke(2, Color.parseColor("#DCE5E0"))
            }
        }
    }

    private fun createActionButton(text: String, bg: Int): Button {
        return Button(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            minHeight = 120
            setPadding(20, 18, 20, 18)
            background = GradientDrawable().apply {
                setColor(bg)
                cornerRadius = 20f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 14
            }
            textDirection = View.TEXT_DIRECTION_RTL
        }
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
        statusText.text = "المؤقت نشط: سيتم تذكيرك كل 10 دقائق بمراجعة الورد"
        Toast.makeText(this, "تم تشغيل مؤقت كل 10 دقائق", Toast.LENGTH_SHORT).show()

        timerRunnable = Runnable {
            statusText.text = "حان وقت مراجعة وردك القرآني والإجابة على سؤال المراجعة"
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
