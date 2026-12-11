package com.hyperos.schoolwidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.*

class MainActivity : Activity() {
    private var day = 0
    private val nEd = mutableListOf<EditText>()
    private val rEd = mutableListOf<EditText>()
    private val sEd = mutableListOf<EditText>()
    private val eEd = mutableListOf<EditText>()
    private lateinit var previewImg: ImageView
    private lateinit var previewTitle: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.BLACK); setPadding(32, 44, 32, 60) }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        root.addView(TextView(this).apply {
            text = "Расписание HyperOS 3"
            setTextColor(Color.WHITE); textSize = 22f
        })
        root.addView(TextView(this).apply {
            text = "Чёрный AMOLED-фон • Белый текст • Перелив акцентного света в правом нижнем углу"
            setTextColor(Color.parseColor("#8E8E93")); textSize = 12.5f; setPadding(0, 4, 0, 18)
        })

        // Live Preview Box inside app
        val previewFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 260).apply { bottomMargin = 18 }
        }
        previewImg = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_XY
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        val previewOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(36, 32, 36, 32)
        }
        previewTitle = TextView(this).apply {
            text = "ПОНЕДЕЛЬНИК • ЖИВОЕ ПРЕВЬЮ"
            textSize = 11f
        }
        val previewSubj = TextView(this).apply {
            text = "2. Алгебра (Каб. 305)"
            setTextColor(Color.WHITE); textSize = 17f; setPadding(0, 8, 0, 12)
        }
        val previewSub = TextView(this).apply {
            text = "Звонок через 14 мин • Перелив света в правом нижнем углу"
            setTextColor(Color.parseColor("#D1D1D6")); textSize = 12f
        }
        previewOverlay.addView(previewTitle)
        previewOverlay.addView(previewSubj)
        previewOverlay.addView(previewSub)
        previewFrame.addView(previewImg)
        previewFrame.addView(previewOverlay)
        root.addView(previewFrame)

        // Direct Pin Buttons
        val pinRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            "➕ 2×2" to Widget2x2Provider::class.java,
            "➕ 4×2" to Widget4x2Provider::class.java,
            "➕ 4×4 (1–9)" to Widget4x4Provider::class.java
        ).forEach { (title, cls) ->
            val b = Button(this).apply {
                text = title; textSize = 12f; setTextColor(Color.WHITE)
                background = GradientDrawable().apply { setColor(Color.parseColor("#1C1C20")); cornerRadius = 28f }
                setOnClickListener {
                    saveAll()
                    val awm = AppWidgetManager.getInstance(this@MainActivity)
                    val cn = ComponentName(this@MainActivity, cls)
                    if (awm.isRequestPinAppWidgetSupported) awm.requestPinAppWidget(cn, null, null)
                    else Toast.makeText(this@MainActivity, "Зажмите экран → Виджеты → Больше виджетов", Toast.LENGTH_LONG).show()
                }
            }
            pinRow.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(4,0,4,0) })
        }
        root.addView(pinRow)

        // Accent Color Picker (Presets + Hue Slider)
        root.addView(TextView(this).apply {
            text = "🎨 Акцентный цвет виджета и подсветки"
            setTextColor(Color.WHITE); textSize = 16f; setPadding(0, 26, 0, 10)
        })
        val colRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            "Hyper Синий" to "#3482FF",
            "Неон Зелёный" to "#00E676",
            "Фиолетовый" to "#BF5AF2",
            "Оранж" to "#FF6B00",
            "Розовый" to "#FF2D55"
        ).forEach { (lbl, hex) ->
            val cInt = Color.parseColor(hex)
            val b = Button(this).apply {
                text = lbl; textSize = 10f; setTextColor(Color.WHITE)
                background = GradientDrawable().apply { setColor(cInt); cornerRadius = 24f }
                setOnClickListener {
                    Store.saveAccent(this@MainActivity, cInt)
                    updatePreview()
                    WidgetEngine.refreshAll(this@MainActivity)
                }
            }
            colRow.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(3,0,3,0) })
        }
        root.addView(colRow)

        // Hue SeekBar for any custom accent color
        val hueBar = SeekBar(this).apply {
            max = 360
            progress = 215
            setPadding(0, 18, 0, 12)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val customColor = Color.HSVToColor(floatArrayOf(p.toFloat(), 0.85f, 1.0f))
                        Store.saveAccent(this@MainActivity, customColor)
                        updatePreview()
                        WidgetEngine.refreshAll(this@MainActivity)
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(hueBar)

        // Days
        root.addView(TextView(this).apply { text = "📚 Уроки (1–9)"; setTextColor(Color.WHITE); textSize = 16f; setPadding(0, 20, 0, 10) })
        val dRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Пн","Вт","Ср","Чт","Пт","Сб").forEachIndexed { idx, d ->
            val b = Button(this).apply {
                text = d; setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#1A1A1E"))
                setOnClickListener { saveDay(); day = idx; loadDay() }
            }
            dRow.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        root.addView(dRow)

        for (i in 0 until 9) {
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 6, 0, 0) }
            val etN = EditText(this).apply { hint = "${i+1}. Предмет"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#141416")); setPadding(14,12,14,12) }
            val etR = EditText(this).apply { hint = "Каб."; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#141416")); setPadding(14,12,14,12) }
            nEd.add(etN); rEd.add(etR)
            r.addView(etN, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 3f))
            r.addView(etR, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            root.addView(r)
        }

        // Bells
        root.addView(TextView(this).apply { text = "🔔 Звонки (1–9)"; setTextColor(Color.WHITE); textSize = 16f; setPadding(0, 24, 0, 10) })
        val bl = Store.bells(this)
        for (i in 0 until 9) {
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 6, 0, 0) }
            val etS = EditText(this).apply { setText(bl[i].start); setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#141416")); setPadding(14,12,14,12) }
            val etE = EditText(this).apply { setText(bl[i].end); setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#141416")); setPadding(14,12,14,12) }
            sEd.add(etS); eEd.add(etE)
            r.addView(etS, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            r.addView(etE, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            root.addView(r)
        }

        val saveBtn = Button(this).apply {
            text = "💾 Сохранить и обновить виджеты"
            setBackgroundColor(Color.parseColor("#00C853")); setTextColor(Color.WHITE)
            setOnClickListener { saveAll(); Toast.makeText(this@MainActivity, "Виджеты обновлены!", Toast.LENGTH_SHORT).show() }
        }
        root.addView(saveBtn)
        scroll.addView(root)
        setContentView(scroll)
        loadDay()
        updatePreview()
    }

    private fun updatePreview() {
        val acc = Store.accent(this)
        previewTitle.setTextColor(acc)
        previewImg.setImageBitmap(WidgetEngine.renderAmbientGlowBitmap(680, 320, acc))
    }

    private fun loadDay() {
        val l = Store.lessons(this, day)
        for (i in 0 until 9) { nEd[i].setText(l[i].name); rEd[i].setText(l[i].room) }
    }

    private fun saveDay() {
        Store.saveLessons(this, day, (0 until 9).map { Lesson(nEd[it].text.toString().trim(), rEd[it].text.toString().trim()) })
    }

    private fun saveAll() {
        saveDay()
        Store.saveBells(this, (0 until 9).map { Bell(sEd[it].text.toString().trim(), eEd[it].text.toString().trim()) })
        WidgetEngine.refreshAll(this)
    }
}
