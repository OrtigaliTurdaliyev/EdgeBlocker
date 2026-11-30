package com.example.edgeblocker

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var permCard: LinearLayout
    private lateinit var statusDot: View
    private lateinit var statusTitle: TextView
    private lateinit var statusSubtitle: TextView
    private lateinit var mainActionBtn: TextView
    private lateinit var previewView: LandscapePreviewView
    private lateinit var leftValueBadge: TextView
    private lateinit var rightValueBadge: TextView
    private lateinit var leftSeekBar: SeekBar
    private lateinit var rightSeekBar: SeekBar

    private val bgObsidian = Color.parseColor("#090C10")
    private val cardSurface = Color.parseColor("#131822")
    private val cardBorder = Color.parseColor("#212A3A")
    private val cyanAccent = Color.parseColor("#00E5FF")
    private val bluePrimary = Color.parseColor("#2979FF")
    private val greenActive = Color.parseColor("#00E676")
    private val redDanger = Color.parseColor("#FF5252")
    private val textPrimary = Color.parseColor("#F1F5F9")
    private val textSecondary = Color.parseColor("#8B9BB4")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = bgObsidian
        window.navigationBarColor = bgObsidian

        val prefs = getSharedPreferences("edge_prefs", Context.MODE_PRIVATE)
        var leftWidth = prefs.getInt("left_width", 55)
        var rightWidth = prefs.getInt("right_width", 55)
        var showTint = prefs.getBoolean("show_tint", true)
        var landscapeOnly = prefs.getBoolean("landscape_only", true)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(bgObsidian)
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(32))
        }

        // --- HEADER ---
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(18))
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val appTitle = TextView(this).apply {
            text = "EdgeBlocker"
            setTextColor(textPrimary)
            textSize = 26f
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }

        val appSub = TextView(this).apply {
            text = "Pro Touch Guard • S25 Ultra"
            setTextColor(textSecondary)
            textSize = 13f
            setPadding(0, dp(2), 0, 0)
        }

        titleCol.addView(appTitle)
        titleCol.addView(appSub)

        val badgePill = TextView(this).apply {
            text = "ONE UI 7"
            setTextColor(cyanAccent)
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = pillDrawable(Color.parseColor("#102A38"), Color.parseColor("#1D4E68"))
        }

        headerRow.addView(titleCol)
        headerRow.addView(badgePill)
        root.addView(headerRow)

        // --- PERMISSION ALERT CARD ---
        permCard = createCard(Color.parseColor("#1D1619"), Color.parseColor("#4A202A")).apply {
            val permTitle = TextView(this@MainActivity).apply {
                text = "Tizim ruxsati talab qilinadi"
                setTextColor(redDanger)
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
            }
            val permDesc = TextView(this@MainActivity).apply {
                text = "O'yin ustida chetki zonalarni bloklash uchun «Boshqa ilovalar ustida ko'rsatish» ruxsatini yoqing."
                setTextColor(textSecondary)
                textSize = 13f
                setPadding(0, dp(6), 0, dp(14))
            }
            val permBtn = TextView(this@MainActivity).apply {
                text = "RUXSATNI YOQISH"
                setTextColor(Color.WHITE)
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(12), dp(16), dp(12))
                background = roundRectDrawable(redDanger, 12)
                setOnClickListener {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                }
            }
            addView(permTitle)
            addView(permDesc)
            addView(permBtn)
        }
        root.addView(permCard)

        // --- HERO STATUS & POWER CARD ---
        val statusCard = createCard(cardSurface, cardBorder).apply {
            val topStatusRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            statusDot = View(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply {
                    rightMargin = dp(10)
                }
            }

            statusTitle = TextView(this@MainActivity).apply {
                setTextColor(textPrimary)
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
            }

            topStatusRow.addView(statusDot)
            topStatusRow.addView(statusTitle)

            statusSubtitle = TextView(this@MainActivity).apply {
                setTextColor(textSecondary)
                textSize = 13f
                setPadding(0, dp(6), 0, dp(16))
            }

            mainActionBtn = TextView(this@MainActivity).apply {
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(15), dp(16), dp(15))
                setOnClickListener {
                    if (!Settings.canDrawOverlays(this@MainActivity)) {
                        Toast.makeText(
                            this@MainActivity,
                            "Avval tizim ruxsatini yoqing!",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }
                    val intent = Intent(this@MainActivity, EdgeBlockService::class.java)
                    if (EdgeBlockService.isRunning) {
                        stopService(intent)
                    } else {
                        startForegroundService(intent)
                    }
                    postDelayed({ refreshUiState() }, 120)
                }
            }

            addView(topStatusRow)
            addView(statusSubtitle)
            addView(mainActionBtn)
        }
        root.addView(statusCard)

        // --- LIVE LANDSCAPE PREVIEW CARD ---
        val previewCard = createCard(cardSurface, cardBorder).apply {
            val secTitle = TextView(this@MainActivity).apply {
                text = "JONLI EKRAN KO'RINISHI (GORIZONTAL)"
                setTextColor(textSecondary)
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.08f
                setPadding(0, 0, 0, dp(12))
            }

            previewView = LandscapePreviewView(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(145)
                )
                this.leftPx = leftWidth
                this.rightPx = rightWidth
                this.showTint = showTint
            }

            // Preset buttons row
            val presetsRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(14), 0, 0)
            }

            val presets = listOf(
                "Yengil (35px)" to 35,
                "O'rta (60px)" to 60,
                "Keng (90px)" to 90
            )

            presets.forEachIndexed { index, (label, value) ->
                val chip = TextView(this@MainActivity).apply {
                    text = label
                    setTextColor(textPrimary)
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(10), dp(8), dp(10))
                    background = roundRectDrawable(Color.parseColor("#1B2332"), 10, cardBorder)
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                    ).apply {
                        if (index < presets.lastIndex) rightMargin = dp(8)
                    }
                    setOnClickListener {
                        leftWidth = value
                        rightWidth = value
                        leftSeekBar.progress = value
                        rightSeekBar.progress = value
                        leftValueBadge.text = "$value px"
                        rightValueBadge.text = "$value px"
                        previewView.leftPx = value
                        previewView.rightPx = value
                        previewView.invalidate()
                        prefs.edit()
                            .putInt("left_width", value)
                            .putInt("right_width", value)
                            .apply()
                        notifyServiceRefresh()
                    }
                }
                presetsRow.addView(chip)
            }

            addView(secTitle)
            addView(previewView)
            addView(presetsRow)
        }
        root.addView(previewCard)

        // --- EDGE WIDTH SLIDERS CARD ---
        val slidersCard = createCard(cardSurface, cardBorder).apply {
            val secTitle = TextView(this@MainActivity).apply {
                text = "CHETKI ZONA KENGLIGI"
                setTextColor(textSecondary)
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.08f
                setPadding(0, 0, 0, dp(14))
            }
            addView(secTitle)

            // Left slider
            val leftHeader = createSliderHeader("Chap chet (Joystik tomon)", "$leftWidth px")
            leftValueBadge = leftHeader.second
            leftSeekBar = createStyledSeekBar(leftWidth) { progress ->
                leftWidth = progress
                leftValueBadge.text = "$progress px"
                previewView.leftPx = progress
                previewView.invalidate()
                prefs.edit().putInt("left_width", progress).apply()
                notifyServiceRefresh()
            }
            addView(leftHeader.first)
            addView(leftSeekBar)

            // Right slider
            val rightHeader = createSliderHeader("O'ng chet (Tugmalar tomon)", "$rightWidth px").apply {
                (first.layoutParams as LinearLayout.LayoutParams).topMargin = dp(18)
            }
            rightValueBadge = rightHeader.second
            rightSeekBar = createStyledSeekBar(rightWidth) { progress ->
                rightWidth = progress
                rightValueBadge.text = "$progress px"
                previewView.rightPx = progress
                previewView.invalidate()
                prefs.edit().putInt("right_width", progress).apply()
                notifyServiceRefresh()
            }
            addView(rightHeader.first)
            addView(rightSeekBar)
        }
        root.addView(slidersCard)

        // --- SMART BEHAVIOR SWITCHES CARD ---
        val switchesCard = createCard(cardSurface, cardBorder).apply {
            val secTitle = TextView(this@MainActivity).apply {
                text = "AQLLI SOZLAMALAR"
                setTextColor(textSecondary)
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.08f
                setPadding(0, 0, 0, dp(10))
            }
            addView(secTitle)

            val landscapeSwitch = createSwitchRow(
                title = "Faqat gorizontal holatda ishlash",
                subtitle = "Telefon tik turganda chetlar avtomatik ochiladi",
                checked = landscapeOnly
            ) { isChecked ->
                landscapeOnly = isChecked
                prefs.edit().putBoolean("landscape_only", isChecked).apply()
                notifyServiceRefresh()
            }

            val divider = View(this@MainActivity).apply {
                setBackgroundColor(cardBorder)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(1)
                ).apply {
                    topMargin = dp(12)
                    bottomMargin = dp(12)
                }
            }

            val tintSwitch = createSwitchRow(
                title = "Chetki chiziqni ko'rsatish",
                subtitle = "O'chirilsa 100% ko'rinmas shaffof bo'ladi",
                checked = showTint
            ) { isChecked ->
                showTint = isChecked
                previewView.showTint = isChecked
                previewView.invalidate()
                prefs.edit().putBoolean("show_tint", isChecked).apply()
                notifyServiceRefresh()
            }

            addView(landscapeSwitch)
            addView(divider)
            addView(tintSwitch)
        }
        root.addView(switchesCard)

        // --- FOOTER TIP ---
        val tipText = TextView(this).apply {
            text = "Tezkor boshqaruv: Telefonning yuqori pardasini tushirib, tahrirlash (✏️) orqali «Edge Block» tugmasini qo'shib qo'ysangiz, o'yindan chiqmasdan yoqib-o'chira olasiz."
            setTextColor(textSecondary)
            textSize = 12f
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(4), dp(4), dp(4), 0)
        }
        root.addView(tipText)

        scrollView.addView(root)
        setContentView(scrollView)
        refreshUiState()
    }

    override fun onResume() {
        super.onResume()
        refreshUiState()
    }

    private fun refreshUiState() {
        val hasPerm = Settings.canDrawOverlays(this)
        permCard.visibility = if (hasPerm) View.GONE else View.VISIBLE

        val active = EdgeBlockService.isRunning
        if (active) {
            statusDot.background = pillDrawable(greenActive, greenActive)
            statusTitle.text = "Himoya faol"
            statusSubtitle.text = "O'yin vaqtida ikki chetdagi tasodifiy tegishlar bloklanmoqda"
            mainActionBtn.text = "HIMOYANI O'CHIRISH"
            mainActionBtn.setTextColor(redDanger)
            mainActionBtn.background = roundRectDrawable(Color.parseColor("#24151B"), 14, Color.parseColor("#5C2331"))
        } else {
            statusDot.background = pillDrawable(textSecondary, textSecondary)
            statusTitle.text = "Himoya o'chirilgan"
            statusSubtitle.text = "eFootball o'ynashdan oldin faollashtiring"
            mainActionBtn.text = "HIMOYANI YOQISH"
            mainActionBtn.setTextColor(Color.WHITE)
            mainActionBtn.background = roundRectDrawable(bluePrimary, 14)
        }
    }

    private fun notifyServiceRefresh() {
        if (EdgeBlockService.isRunning) {
            val intent = Intent(this, EdgeBlockService::class.java).apply {
                action = EdgeBlockService.ACTION_REFRESH
            }
            startService(intent)
        }
    }

    private fun createCard(bgColor: Int, borderColor: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = roundRectDrawable(bgColor, 18, borderColor)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
        }
    }

    private fun createSliderHeader(label: String, initialVal: String): Pair<LinearLayout, TextView> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }
        val titleTv = TextView(this).apply {
            text = label
            setTextColor(textPrimary)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val badgeTv = TextView(this).apply {
            text = initialVal
            setTextColor(cyanAccent)
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = roundRectDrawable(Color.parseColor("#0D2330"), 8)
        }
        row.addView(titleTv)
        row.addView(badgeTv)
        return Pair(row, badgeTv)
    }

    private fun createStyledSeekBar(initial: Int, onChange: (Int) -> Unit): SeekBar {
        return SeekBar(this).apply {
            max = 140
            progress = initial
            progressTintList = ColorStateList.valueOf(cyanAccent)
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#253042"))
            setPadding(dp(6), dp(4), dp(6), dp(4))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) onChange(p)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
    }

    private fun createSwitchRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        onToggle: (Boolean) -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(12)
            }
        }
        val titleTv = TextView(this).apply {
            text = title
            setTextColor(textPrimary)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
        }
        val subTv = TextView(this).apply {
            text = subtitle
            setTextColor(textSecondary)
            textSize = 12f
            setPadding(0, dp(2), 0, 0)
        }
        textCol.addView(titleTv)
        textCol.addView(subTv)

        val sw = MaterialSwitch(this).apply {
            isChecked = checked
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(bluePrimary, Color.parseColor("#263144"))
            )
            setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
        }
        row.addView(textCol)
        row.addView(sw)
        return row
    }

    private fun roundRectDrawable(fill: Int, radiusDp: Int, strokeColor: Int = fill): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radiusDp).toFloat()
            setStroke(dp(1), strokeColor)
        }
    }

    private fun pillDrawable(fill: Int, strokeColor: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(100).toFloat()
            setStroke(dp(1), strokeColor)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // --- CUSTOM LIVE PHONE PREVIEW ---
    class LandscapePreviewView(context: Context) : View(context) {
        var leftPx: Int = 55
        var rightPx: Int = 55
        var showTint: Boolean = true

        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B0E14")
            style = Paint.Style.FILL
        }
        private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        private val fieldLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#182232")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        private val zoneFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val zoneStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 26f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        private val cameraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            style = Paint.Style.FILL
        }

        private val rect = RectF()
        private val clipPath = Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val pad = 8f
            val w = width.toFloat() - pad * 2
            val h = height.toFloat() - pad * 2
            val corner = 34f

            rect.set(pad, pad, pad + w, pad + h)
            canvas.drawRoundRect(rect, corner, corner, bodyPaint)

            clipPath.reset()
            clipPath.addRoundRect(rect, corner, corner, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clipPath)

            // Subtle stadium center pitch lines
            val cx = pad + w / 2f
            val cy = pad + h / 2f
            canvas.drawLine(cx, pad, cx, pad + h, fieldLinePaint)
            canvas.drawCircle(cx, cy, h * 0.24f, fieldLinePaint)

            // Scale 0..140px to visual width on preview phone
            val maxVisualZone = w * 0.22f
            val leftW = (leftPx / 140f) * maxVisualZone
            val rightW = (rightPx / 140f) * maxVisualZone

            zoneFillPaint.color = if (showTint) {
                Color.argb(95, 0, 229, 255)
            } else {
                Color.argb(38, 148, 163, 184)
            }
            zoneStrokePaint.color = if (showTint) {
                Color.parseColor("#00E5FF")
            } else {
                Color.parseColor("#475569")
            }

            if (leftW > 1f) {
                canvas.drawRect(pad, pad, pad + leftW, pad + h, zoneFillPaint)
                canvas.drawLine(pad + leftW, pad, pad + leftW, pad + h, zoneStrokePaint)
            }
            if (rightW > 1f) {
                canvas.drawRect(pad + w - rightW, pad, pad + w, pad + h, zoneFillPaint)
                canvas.drawLine(pad + w - rightW, pad, pad + w - rightW, pad + h, zoneStrokePaint)
            }

            // Punch-hole camera dot (S25 Ultra style)
            canvas.drawCircle(pad + 26f, cy, 7f, cameraPaint)

            // Center label
            labelPaint.textSize = 11f * resources.displayMetrics.density
            canvas.drawText("S25 ULTRA • O'YIN EKRANI", cx, cy + 4f * resources.displayMetrics.density, labelPaint)

            canvas.restore()
            canvas.drawRoundRect(rect, corner, corner, framePaint)
        }
    }
}
