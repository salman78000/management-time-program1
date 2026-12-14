package com.example.quranpulse

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

data class ReviewItem(
    val id: Int,
    val category: String,
    val prompt: String,
    val answer: String,
    var intervalMinutes: Long = 10L,
    var nextReviewAt: Long = 0L,
    var mistakesCount: Int = 0
)

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var timerRunnable: Runnable? = null

    private val bgColor = Color.parseColor("#F4F7F5")
    private val cardColor = Color.parseColor("#FFFFFF")
    private val primaryGreen = Color.parseColor("#1B5E20")
    private val accentTeal = Color.parseColor("#00695C")
    private val warmGold = Color.parseColor("#8D6E63")
    private val dangerRed = Color.parseColor("#B71C1C")
    private val textDark = Color.parseColor("#1C2420")
    private val textMuted = Color.parseColor("#546E7A")

    private val items = mutableListOf(
        ReviewItem(
            id = 1,
            category = "بدايات السور",
            prompt = "سمّع أول ثلاث آيات من سورة الملك",
            answer = "تَبَارَكَ الَّذِي بِيَدِهِ الْمُلْكُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ..."
        ),
        ReviewItem(
            id = 2,
            category = "إكمال المواضع",
            prompt = "أكمل بعد: (إِنَّ اللَّهَ لَا يَغْفِرُ أَن يُشْرَكَ بِهِ...)",
            answer = "...وَيَغْفِرُ مَا دُونَ ذَٰلِكَ لِمَن يَشَاءُ"
        ),
        ReviewItem(
            id = 3,
            category = "المتشابهات",
            prompt = "ما الفارق الشائع بين خواتيم السور المسبّحة وبداياتها؟",
            answer = "راجع المواضع التي تبدأ بـ (سَبَّحَ / يُسَبِّحُ) وقارنها بـ (سَبِّحِ اسْمَ رَبِّكَ)"
        ),
        ReviewItem(
            id = 4,
            category = "مراجعة الورد",
            prompt = "سمّع آخر صفحتين من وردك اليومي غيباً",
            answer = "تحقق من ضبط الوقف والابتداء والربط بين الآيات في وردك"
        )
    )

    private var currentItemIndex = 0
    private var onlyMistakesMode = false
    private var answerVisible = false

    private lateinit var statsText: TextView
    private lateinit var categoryText: TextView
    private lateinit var questionText: TextView
    private lateinit var answerText: TextView
    private lateinit var speechResultText: TextView
    private lateinit var statusText: TextView

    private val requestAudioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                launchSpeechRecognizer()
            } else {
                Toast.makeText(this, "لم يتم منح إذن الميكروفون", Toast.LENGTH_SHORT).show()
            }
        }

    private val speechRecognizerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    speechResultText.visibility = View.VISIBLE
                    speechResultText.text = "ما تم التقاطه صوتياً: \"$spoken\""
                } else {
                    speechResultText.visibility = View.VISIBLE
                    speechResultText.text = "لم يتم التقاط كلام واضح، أعد المحاولة"
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadCustomItems()
        loadProgress()

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(bgColor)
            isFillViewport = true
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 34, 24, 36)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        // بطاقة العنوان والإحصائيات
        val headerCard = createCard().apply {
            orientation = LinearLayout.VERTICAL
        }

        val titleText = TextView(this).apply {
            text = "نبض القرآن - مراجعة وتسميع"
            textSize = 22f
            setTextColor(primaryGreen)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        statsText = TextView(this).apply {
            textSize = 14f
            setTextColor(textMuted)
            setPadding(0, 6, 0, 12)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        statusText = TextView(this).apply {
            text = "الحالة: جاهز للمراجعة المتباعدة"
            textSize = 14f
            setTextColor(primaryGreen)
            setPadding(16, 12, 16, 12)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E8F5E9"))
                cornerRadius = 16f
            }
            textDirection = View.TEXT_DIRECTION_RTL
        }

        headerCard.addView(titleText)
        headerCard.addView(statsText)
        headerCard.addView(statusText)

        // بطاقة السؤال والتسميع
        val trainingCard = createCard().apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 18
            }
        }

        categoryText = TextView(this).apply {
            textSize = 13f
            setTextColor(accentTeal)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        questionText = TextView(this).apply {
            textSize = 18f
            setTextColor(textDark)
            setPadding(0, 8, 0, 12)
            setLineSpacing(6f, 1.15f)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        answerText = TextView(this).apply {
            textSize = 15f
            setTextColor(textDark)
            setPadding(16, 12, 16, 12)
            setLineSpacing(6f, 1.15f)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFF8E1"))
                cornerRadius = 14f
            }
            visibility = View.GONE
            textDirection = View.TEXT_DIRECTION_RTL
        }

        speechResultText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#0D47A1"))
            setPadding(16, 12, 16, 12)
            setLineSpacing(6f, 1.15f)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E3F2FD"))
                cornerRadius = 14f
            }
            visibility = View.GONE
            textDirection = View.TEXT_DIRECTION_RTL
        }

        val toggleAnswerBtn = createActionButton("إظهار / إخفاء الموضع أو الجواب", accentTeal).apply {
            setOnClickListener {
                answerVisible = !answerVisible
                answerText.visibility = if (answerVisible) View.VISIBLE else View.GONE
            }
        }

        val micBtn = createActionButton("تسميع بالصوت (ميكروفون)", Color.parseColor("#1565C0")).apply {
            setOnClickListener {
                startVoiceRecitation()
            }
        }

        val masteredBtn = createActionButton("أتقنتها (تباعد الفترة)", primaryGreen).apply {
            setOnClickListener {
                markCurrentItem(mastered = true)
            }
        }

        val mistakeBtn = createActionButton("أحتاج مراجعتها (إضافة لأخطائي)", dangerRed).apply {
            setOnClickListener {
                markCurrentItem(mastered = false)
            }
        }

        trainingCard.addView(categoryText)
        trainingCard.addView(questionText)
        trainingCard.addView(answerText)
        trainingCard.addView(speechResultText)
        trainingCard.addView(toggleAnswerBtn)
        trainingCard.addView(micBtn)
        trainingCard.addView(masteredBtn)
        trainingCard.addView(mistakeBtn)

        // بطاقة إضافة سؤال أو ورد جديد
        val addCard = createCard().apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 18
            }
        }

        val addTitle = TextView(this).apply {
            text = "إضافة سؤال أو ورد جديد"
            textSize = 16f
            setTextColor(textDark)
            setPadding(0, 0, 0, 10)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        val categoryInput = createInputField("التصنيف (مثال: ورد يومي، سورة البقرة)")
        val promptInput = createInputField("نص السؤال أو الموضع المطلوب تسميعه")
        val answerInput = createInputField("الإجابة أو الآية / الملاحظة المرجعية")

        val saveItemBtn = createActionButton("حفظ السؤال في بنك المراجعة", primaryGreen).apply {
            setOnClickListener {
                val cat = categoryInput.text.toString().trim().ifEmpty { "ورد ومراجعة" }
                val prompt = promptInput.text.toString().trim()
                val answer = answerInput.text.toString().trim().ifEmpty { "راجع هذا الموضع في المصحف وتحقق من الحفظ" }

                if (prompt.isEmpty()) {
                    Toast.makeText(this@MainActivity, "اكتب نص السؤال أو الموضع أولاً", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val nextId = (items.maxOfOrNull { it.id } ?: 0) + 1
                val newItem = ReviewItem(
                    id = nextId,
                    category = cat,
                    prompt = prompt,
                    answer = answer
                )
                items.add(newItem)
                saveCustomItems()
                saveProgress()

                categoryInput.text.clear()
                promptInput.text.clear()
                answerInput.text.clear()

                onlyMistakesMode = false
                currentItemIndex = items.lastIndex
                renderCurrentItem()
                statusText.text = "تمت إضافة سؤال جديد إلى بنك المراجعة بنجاح"
                Toast.makeText(this@MainActivity, "تم حفظ السؤال الجديد", Toast.LENGTH_SHORT).show()
            }
        }

        addCard.addView(addTitle)
        addCard.addView(categoryInput)
        addCard.addView(promptInput)
        addCard.addView(answerInput)
        addCard.addView(saveItemBtn)

        // بطاقة الأدوات والمؤقت
        val toolsCard = createCard().apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 18
            }
        }

        val mistakesModeBtn = createActionButton("وضع سجل أخطائي فقط: إيقاف", warmGold).apply {
            setOnClickListener {
                val mistakes = items.filter { it.mistakesCount > 0 }
                if (!onlyMistakesMode && mistakes.isEmpty()) {
                    Toast.makeText(this@MainActivity, "لا توجد أخطاء مسجلة حالياً", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                onlyMistakesMode = !onlyMistakesMode
                text = if (onlyMistakesMode) {
                    "وضع سجل أخطائي فقط: نشط (العودة للكل)"
                } else {
                    "وضع سجل أخطائي فقط: إيقاف"
                }
                currentItemIndex = 0
                renderCurrentItem()
            }
        }

        val timerBtn = createActionButton("تشغيل مؤقت التذكير (كل 10 دقائق)", accentTeal).apply {
            setOnClickListener {
                startTenMinuteReminder()
            }
        }

        val overlayBtn = createActionButton("إعداد صلاحية الظهور فوق التطبيقات", warmGold).apply {
            setOnClickListener {
                requestOverlayPermission()
            }
        }

        toolsCard.addView(mistakesModeBtn)
        toolsCard.addView(timerBtn)
        toolsCard.addView(overlayBtn)

        rootLayout.addView(headerCard)
        rootLayout.addView(trainingCard)
        rootLayout.addView(addCard)
        rootLayout.addView(toolsCard)
        scrollView.addView(rootLayout)

        setContentView(scrollView)
        renderCurrentItem()
    }

    private fun activePool(): List<ReviewItem> {
        val pool = if (onlyMistakesMode) items.filter { it.mistakesCount > 0 } else items
        return if (pool.isEmpty()) items else pool
    }

    private fun renderCurrentItem() {
        val pool = activePool()
        if (currentItemIndex >= pool.size) currentItemIndex = 0
        val current = pool[currentItemIndex]

        val mistakesCount = items.count { it.mistakesCount > 0 }
        statsText.text = "الأسئلة: ${items.size} | في سجل أخطائي: $mistakesCount"
        categoryText.text = "${current.category} • الفاصل الحالي: ${current.intervalMinutes} دقيقة"
        questionText.text = current.prompt
        answerText.text = current.answer

        answerVisible = false
        answerText.visibility = View.GONE
        speechResultText.visibility = View.GONE
    }

    private fun markCurrentItem(mastered: Boolean) {
        val pool = activePool()
        val current = pool[currentItemIndex]
        val now = System.currentTimeMillis()

        if (mastered) {
            current.intervalMinutes = when (current.intervalMinutes) {
                10L -> 60L
                60L -> 360L
                360L -> 1440L
                else -> 1440L
            }
            if (current.mistakesCount > 0) {
                current.mistakesCount = (current.mistakesCount - 1).coerceAtLeast(0)
            }
            statusText.text = "تم الإتقان: المراجعة القادمة بعد ${current.intervalMinutes} دقيقة"
        } else {
            current.mistakesCount += 1
            current.intervalMinutes = 10L
            statusText.text = "أُضيف إلى سجل أخطائي (مرات التعثر: ${current.mistakesCount}) — مراجعة بعد 10 دقائق"
        }

        current.nextReviewAt = now + current.intervalMinutes * 60_000L
        saveProgress()

        currentItemIndex = (currentItemIndex + 1) % pool.size
        renderCurrentItem()
    }

    private fun startVoiceRecitation() {
        val permission = Manifest.permission.RECORD_AUDIO
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            launchSpeechRecognizer()
        } else {
            requestAudioPermissionLauncher.launch(permission)
        }
    }

    private fun launchSpeechRecognizer() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "سمّع الموضع المطلوب الآن...")
        }
        try {
            speechRecognizerLauncher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "خدمة التعرّف الصوتي غير متوفرة على هذا الجهاز", Toast.LENGTH_SHORT).show()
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

    private fun startTenMinuteReminder() {
        timerRunnable?.let { handler.removeCallbacks(it) }
        val delayMillis = 10 * 60 * 1000L
        statusText.text = "المؤقت نشط: تذكير كل 10 دقائق بمراجعة الورد والأخطاء"
        Toast.makeText(this, "تم تشغيل مؤقت كل 10 دقائق", Toast.LENGTH_SHORT).show()

        timerRunnable = Runnable {
            statusText.text = "حان وقت مراجعة وردك القرآني وسجل أخطائك"
            Toast.makeText(this, "تذكير نبض القرآن", Toast.LENGTH_LONG).show()
            handler.postDelayed(timerRunnable!!, delayMillis)
        }
        handler.postDelayed(timerRunnable!!, delayMillis)
    }

    private fun saveCustomItems() {
        val prefs = getSharedPreferences("quran_pulse_prefs", Context.MODE_PRIVATE)
        val customOnly = items.filter { it.id > 4 }
        val encoded = customOnly.joinToString("||") { item ->
            val safeCat = item.category.replace("|", " ").replace("::", " ")
            val safePrompt = item.prompt.replace("|", " ").replace("::", " ")
            val safeAnswer = item.answer.replace("|", " ").replace("::", " ")
            "${item.id}::$safeCat::$safePrompt::$safeAnswer"
        }
        prefs.edit().putString("custom_items_data", encoded).apply()
    }

    private fun loadCustomItems() {
        val prefs = getSharedPreferences("quran_pulse_prefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("custom_items_data", null) ?: return
        if (raw.isBlank()) return
        raw.split("||").forEach { block ->
            val parts = block.split("::")
            if (parts.size == 4) {
                val id = parts[0].toIntOrNull() ?: return@forEach
                if (items.none { it.id == id }) {
                    items.add(
                        ReviewItem(
                            id = id,
                            category = parts[1],
                            prompt = parts[2],
                            answer = parts[3]
                        )
                    )
                }
            }
        }
    }

    private fun saveProgress() {
        val prefs = getSharedPreferences("quran_pulse_prefs", Context.MODE_PRIVATE)
        val serialized = items.joinToString(";") {
            "${it.id},${it.intervalMinutes},${it.nextReviewAt},${it.mistakesCount}"
        }
        prefs.edit().putString("progress_data", serialized).apply()
    }

    private fun loadProgress() {
        val prefs = getSharedPreferences("quran_pulse_prefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("progress_data", null) ?: return
        raw.split(";").forEach { entry ->
            val parts = entry.split(",")
            if (parts.size == 4) {
                val id = parts[0].toIntOrNull()
                val interval = parts[1].toLongOrNull()
                val nextAt = parts[2].toLongOrNull()
                val mistakes = parts[3].toIntOrNull()
                val target = items.find { it.id == id }
                if (target != null && interval != null && nextAt != null && mistakes != null) {
                    target.intervalMinutes = interval
                    target.nextReviewAt = nextAt
                    target.mistakesCount = mistakes
                }
            }
        }
    }

    private fun createInputField(hintText: String): EditText {
        return EditText(this).apply {
            hint = hintText
            textSize = 14f
            setTextColor(textDark)
            setHintTextColor(textMuted)
            setPadding(16, 14, 16, 14)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F9FBF9"))
                cornerRadius = 16f
                setStroke(2, Color.parseColor("#CFD8DC"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 10
            }
            textDirection = View.TEXT_DIRECTION_RTL
        }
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
            minHeight = 112
            setPadding(18, 16, 18, 16)
            background = GradientDrawable().apply {
                setColor(bg)
                cornerRadius = 18f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 10
            }
            textDirection = View.TEXT_DIRECTION_RTL
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        timerRunnable?.let { handler.removeCallbacks(it) }
    }
}
