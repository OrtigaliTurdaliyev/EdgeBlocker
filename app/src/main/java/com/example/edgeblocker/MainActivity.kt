package com.example.edgeblocker

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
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
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var permCard: LinearLayout
    private lateinit var overlayPermRow: LinearLayout
    private lateinit var usagePermRow: LinearLayout

    private lateinit var statusDot: View
    private lateinit var statusTitle: TextView
    private lateinit var statusSubtitle: TextView
    private lateinit var mainActionBtn: TextView

    private lateinit var gamesSummaryText: TextView
    private lateinit var modeBtnChip: TextView
    private lateinit var modeHandleChip: TextView
    private lateinit var modeDescText: TextView
    private lateinit var sizeBadge: TextView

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

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(bgObsidian)
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(36))
        }

        // =====================================================================
        // 1. HEADER
        // =====================================================================
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(16))
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val appTitle = TextView(this).apply {
            text = "EdgeBlocker Pro"
            setTextColor(textPrimary)
            textSize = 25f
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }

        val appSub = TextView(this).apply {
            text = "Smart Game Touch Guard • S25 Ultra"
            setTextColor(textSecondary)
            textSize = 13f
            setPadding(0, dp(2), 0, 0)
        }

        titleCol.addView(appTitle)
        titleCol.addView(appSub)

        val versionPill = TextView(this).apply {
            text = "v3.0"
            setTextColor(cyanAccent)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = pillDrawable(Color.parseColor("#102A38"), Color.parseColor("#1D4E68"))
        }

        headerRow.addView(titleCol)
        headerRow.addView(versionPill)
        root.addView(headerRow)

        // =====================================================================
        // 2. PERMISSIONS CARD (AUTO-HIDES WHEN BOTH GRANTED)
        // =====================================================================
        permCard = createCard(Color.parseColor("#1B1419"), Color.parseColor("#4A202C")).apply {
            val pTitle = TextView(this@MainActivity).apply {
                text = "Kerakli ruxsatlar"
                setTextColor(redDanger)
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, 0, 0, dp(10))
            }
            addView(pTitle)

            overlayPermRow = createPermActionRow(
                "1. Boshqa ilovalar ustida ko'rsatish",
                "Chetki himoya va tugmani ekranga chiqarish uchun"
            ) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }

            usagePermRow = createPermActionRow(
                "2. Foydalanish ma'lumotlariga ruxsat",
                "Faqat o'yinga kirganda yoqilib, chiqqanda o'chishi uchun"
            ) {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }

            addView(overlayPermRow)
            addView(usagePermRow)
        }
        root.addView(permCard)

        // =====================================================================
        // 3. GAME GUARD STATUS & MASTER POWER CARD
        // =====================================================================
        val statusCard = createCard(cardSurface, cardBorder).apply {
            val topRow = LinearLayout(this@MainActivity).apply {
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

            topRow.addView(statusDot)
            topRow.addView(statusTitle)

            statusSubtitle = TextView(this@MainActivity).apply {
                setTextColor(textSecondary)
                textSize = 13f
                setPadding(0, dp(6), 0, dp(16))
            }

            mainActionBtn = TextView(this@MainActivity).apply {
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(14), dp(16), dp(14))
                setOnClickListener {
                    if (!PrefsHelper.hasOverlayPermission(this@MainActivity) ||
                        !PrefsHelper.hasUsageStatsPermission(this@MainActivity)
                    ) {
                        Toast.makeText(
                            this@MainActivity,
                            "Avval yuqoridagi 2 ta ruxsatni yoqing!",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }
                    if (PrefsHelper.getSelectedGames(this@MainActivity).isEmpty()) {
                        Toast.makeText(
                            this@MainActivity,
                            "Avval kamida 1 ta o'yinni tanlang!",
                            Toast.LENGTH_SHORT
                        ).show()
                        showGamePickerDialog()
                        return@setOnClickListener
                    }
                    val intent = Intent(this@MainActivity, EdgeBlockService::class.java)
                    if (EdgeBlockService.isServiceRunning) {
                        stopService(intent)
                    } else {
                        startForegroundService(intent)
                    }
                    postDelayed({ refreshUiState() }, 150)
                }
            }

            addView(topRow)
            addView(statusSubtitle)
            addView(mainActionBtn)
        }
        root.addView(statusCard)

        // =====================================================================
        // 4. SELECTED GAMES CARD (ONLY WORKS INSIDE THESE GAMES)
        // =====================================================================
        val gamesCard = createCard(cardSurface, cardBorder).apply {
            val secTitle = TextView(this@MainActivity).apply {
                text = "O'YINLAR RO'YXATI (FAQAT SHULARDA ISHLAYDI)"
                setTextColor(textSecondary)
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.06f
            }

            gamesSummaryText = TextView(this@MainActivity).apply {
                setTextColor(textPrimary)
                textSize = 14f
                setPadding(0, dp(8), 0, dp(14))
            }

            val pickGamesBtn = TextView(this@MainActivity).apply {
                text = "+ O'YINLARNI TANLASH"
                setTextColor(cyanAccent)
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = roundRectDrawable(Color.parseColor("#0D2330"), 12, Color.parseColor("#1D4E68"))
                setOnClickListener { showGamePickerDialog() }
            }

            addView(secTitle)
            addView(gamesSummaryText)
            addView(pickGamesBtn)
        }
        root.addView(gamesCard)

        // =====================================================================
        // 5. FLOATING CONTROLLER SETTINGS (MODE 1 & MODE 2 + SIZE + AUTO-DIM)
        // =====================================================================
        val controllerCard = createCard(cardSurface, cardBorder).apply {
            val secTitle = TextView(this@MainActivity).apply {
                text = "SUZIB YURUVCHI BOSHQARUV TUGMASI"
                setTextColor(textSecondary)
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.06f
                setPadding(0, 0, 0, dp(10))
            }
            addView(secTitle)

            // Enable / Disable floating controller switch
            val enableCtrlRow = createSwitchRow(
                title = "O'yin ichida tugmani ko'rsatish",
                subtitle = "O'chirilsa tugma ham, chiziq ham ko'rinmaydi",
                checked = PrefsHelper.isControllerEnabled(this@MainActivity)
            ) { checked ->
                PrefsHelper.setControllerEnabled(this@MainActivity, checked)
                notifyServiceRefresh()
            }
            addView(enableCtrlRow)

            // Mode selector pills
            val modeRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(14), 0, dp(10))
            }

            modeBtnChip = TextView(this@MainActivity).apply {
                text = "1. Dumaloq tugma"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(11), dp(10), dp(11))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = dp(8)
                }
                setOnClickListener {
                    PrefsHelper.setControllerMode(this@MainActivity, PrefsHelper.MODE_FLOATING_BUTTON)
                    updateControllerModeUi()
                    notifyServiceRefresh()
                }
            }

            modeHandleChip = TextView(this@MainActivity).apply {
                text = "2. Chetdagi chiziq"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(11), dp(10), dp(11))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    PrefsHelper.setControllerMode(this@MainActivity, PrefsHelper.MODE_EDGE_HANDLE)
                    updateControllerModeUi()
                    notifyServiceRefresh()
                }
            }

            modeRow.addView(modeBtnChip)
            modeRow.addView(modeHandleChip)
            addView(modeRow)

            modeDescText = TextView(this@MainActivity).apply {
                setTextColor(textSecondary)
                textSize = 12f
                setPadding(0, 0, 0, dp(14))
            }
            addView(modeDescText)

            // Controller Size Slider
            val curSize = PrefsHelper.getControllerSize(this@MainActivity)
            val sizeHeader = createSliderHeader("Tugma / Chiziq o'lchami", "${curSize} dp")
            sizeBadge = sizeHeader.second
            val sizeSeek = SeekBar(this@MainActivity).apply {
                max = 44 // 40..84 dp
                progress = (curSize - 40).coerceIn(0, 44)
                progressTintList = ColorStateList.valueOf(cyanAccent)
                thumbTintList = ColorStateList.valueOf(Color.WHITE)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        if (fromUser) {
                            val newSize = 40 + p
                            sizeBadge.text = "${newSize} dp"
                            PrefsHelper.setControllerSize(this@MainActivity, newSize)
                            notifyServiceRefresh()
                        }
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }
            addView(sizeHeader.first)
            addView(sizeSeek)

            // 5-second Auto-Dim Switch
            val dimRow = createSwitchRow(
                title = "5 soniya tegilmasa xiralashish",
                subtitle = "Xalaqit bermasligi uchun kichrayib xiralashadi",
                checked = PrefsHelper.isAutoDimEnabled(this@MainActivity)
            ) { checked ->
                PrefsHelper.setAutoDimEnabled(this@MainActivity, checked)
                notifyServiceRefresh()
            }.apply {
                setPadding(0, dp(14), 0, dp(12))
            }
            addView(dimRow)

            // Test Preview Button (lets user see and drag Mode 1 / Mode 2 right now!)
            val testBtn = TextView(this@MainActivity).apply {
                text = "HOZIR EKRANDA SINAB KO'RISH (8 SONIYA)"
                setTextColor(textPrimary)
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(11), dp(12), dp(11))
                background = roundRectDrawable(Color.parseColor("#1B2434"), 10, cardBorder)
                setOnClickListener {
                    if (!PrefsHelper.hasOverlayPermission(this@MainActivity)) {
                        Toast.makeText(
                            this@MainActivity,
                            "Avval 1-ruxsatni yoqing!",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }
                    val intent = Intent(this@MainActivity, EdgeBlockService::class.java).apply {
                        action = EdgeBlockService.ACTION_TEST_PREVIEW
                    }
                    startForegroundService(intent)
                    postDelayed({ refreshUiState() }, 150)
                }
            }
            addView(testBtn)
        }
        root.addView(controllerCard)

        // =====================================================================
        // 6. EDGE ZONE WIDTH, COLOR & TRANSPARENCY CARD + LIVE PREVIEW
        // =====================================================================
        val edgeCard = createCard(cardSurface, cardBorder).apply {
            val secTitle = TextView(this@MainActivity).apply {
                text = "CHETKI BLOKLASH ZONASI VA RANGI"
                setTextColor(textSecondary)
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.06f
                setPadding(0, 0, 0, dp(12))
            }
            addView(secTitle)

            previewView = LandscapePreviewView(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(140)
                )
                leftPx = PrefsHelper.getLeftWidth(this@MainActivity)
                rightPx = PrefsHelper.getRightWidth(this@MainActivity)
                edgeColor = PrefsHelper.getEdgeColor(this@MainActivity)
                showTint = PrefsHelper.isShowTint(this@MainActivity)
            }
            addView(previewView)

            // Color Palette Row
            val colorLabel = TextView(this@MainActivity).apply {
                text = "Chetki chiziq rangi"
                setTextColor(textPrimary)
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, dp(14), 0, dp(10))
            }
            addView(colorLabel)

            val paletteRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val savedColor = PrefsHelper.getEdgeColor(this@MainActivity)
            val swatchViews = mutableListOf<View>()

            PrefsHelper.COLOR_PALETTE.forEachIndexed { index, colorVal ->
                val swatch = View(this@MainActivity).apply {
                    val sz = dp(34)
                    layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                        if (index < PrefsHelper.COLOR_PALETTE.lastIndex) rightMargin = dp(12)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(colorVal)
                        setStroke(
                            dp(3),
                            if (colorVal == savedColor) Color.WHITE else Color.parseColor("#2A3548")
                        )
                    }
                    setOnClickListener {
                        PrefsHelper.setEdgeColor(this@MainActivity, colorVal)
                        PrefsHelper.setShowTint(this@MainActivity, true)
                        previewView.edgeColor = colorVal
                        previewView.showTint = true
                        previewView.invalidate()
                        swatchViews.forEachIndexed { i, sv ->
                            val c = PrefsHelper.COLOR_PALETTE[i]
                            (sv.background as GradientDrawable).setStroke(
                                dp(3),
                                if (c == colorVal) Color.WHITE else Color.parseColor("#2A3548")
                            )
                        }
                        notifyServiceRefresh()
                    }
                }
                swatchViews.add(swatch)
                paletteRow.addView(swatch)
            }
            addView(paletteRow)

            // Transparent / Invisible Toggle
            val transSwitch = createSwitchRow(
                title = "100% Shaffof (Ko'rinmas rejim)",
                subtitle = "Rangli chiziq yo'qoladi, lekin sensor bloklanadi",
                checked = !PrefsHelper.isShowTint(this@MainActivity)
            ) { invisible ->
                PrefsHelper.setShowTint(this@MainActivity, !invisible)
                previewView.showTint = !invisible
                previewView.invalidate()
                notifyServiceRefresh()
            }.apply {
                setPadding(0, dp(14), 0, dp(14))
            }
            addView(transSwitch)

            // Left Width Slider
            val leftW = PrefsHelper.getLeftWidth(this@MainActivity)
            val leftHeader = createSliderHeader("Chap chet kengligi", "$leftW px")
            leftValueBadge = leftHeader.second
            leftSeekBar = SeekBar(this@MainActivity).apply {
                max = 140
                progress = leftW
                progressTintList = ColorStateList.valueOf(cyanAccent)
                thumbTintList = ColorStateList.valueOf(Color.WHITE)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        if (fromUser) {
                            leftValueBadge.text = "$p px"
                            previewView.leftPx = p
                            previewView.invalidate()
                            PrefsHelper.setLeftWidth(this@MainActivity, p)
                            notifyServiceRefresh()
                        }
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }
            addView(leftHeader.first)
            addView(leftSeekBar)

            // Right Width Slider
            val rightW = PrefsHelper.getRightWidth(this@MainActivity)
            val rightHeader = createSliderHeader("O'ng chet kengligi", "$rightW px").apply {
                (first.layoutParams as LinearLayout.LayoutParams).topMargin = dp(14)
            }
            rightValueBadge = rightHeader.second
            rightSeekBar = SeekBar(this@MainActivity).apply {
                max = 140
                progress = rightW
                progressTintList = ColorStateList.valueOf(cyanAccent)
                thumbTintList = ColorStateList.valueOf(Color.WHITE)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        if (fromUser) {
                            rightValueBadge.text = "$p px"
                            previewView.rightPx = p
                            previewView.invalidate()
                            PrefsHelper.setRightWidth(this@MainActivity, p)
                            notifyServiceRefresh()
                        }
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }
            addView(rightHeader.first)
            addView(rightSeekBar)
        }
        root.addView(edgeCard)

        scrollView.addView(root)
        setContentView(scrollView)

        updateControllerModeUi()
        refreshUiState()
    }

    override fun onResume() {
        super.onResume()
        refreshUiState()
    }

    private fun refreshUiState() {
        val hasOverlay = PrefsHelper.hasOverlayPermission(this)
        val hasUsage = PrefsHelper.hasUsageStatsPermission(this)

        overlayPermRow.visibility = if (hasOverlay) View.GONE else View.VISIBLE
        usagePermRow.visibility = if (hasUsage) View.GONE else View.VISIBLE
        permCard.visibility = if (hasOverlay && hasUsage) View.GONE else View.VISIBLE

        // Selected games list summary
        val selectedPkgs = PrefsHelper.getSelectedGames(this)
        if (selectedPkgs.isEmpty()) {
            gamesSummaryText.text = "Hali hech qanday o'yin tanlanmagan"
            gamesSummaryText.setTextColor(redDanger)
        } else {
            val names = selectedPkgs.map { pkg ->
                runCatching {
                    val info = packageManager.getApplicationInfo(pkg, 0)
                    packageManager.getApplicationLabel(info).toString()
                }.getOrDefault(pkg)
            }.sorted()
            gamesSummaryText.text = "Tanlangan (${names.size}): ${names.joinToString(", ")}"
            gamesSummaryText.setTextColor(textPrimary)
        }

        val running = EdgeBlockService.isServiceRunning
        if (running) {
            statusDot.background = pillDrawable(greenActive, greenActive)
            statusTitle.text = "O'yin nazorati yoqilgan"
            statusSubtitle.text = "Tanlangan o'yinga kirishingiz bilan avtomatik ishga tushadi, chiqqaningizda o'chadi"
            mainActionBtn.text = "NAZORATNI O'CHIRISH"
            mainActionBtn.setTextColor(redDanger)
            mainActionBtn.background = roundRectDrawable(Color.parseColor("#24151B"), 14, Color.parseColor("#5C2331"))
        } else {
            statusDot.background = pillDrawable(textSecondary, textSecondary)
            statusTitle.text = "O'yin nazorati o'chirilgan"
            statusSubtitle.text = "O'yindan tashqari paytda umuman ishlamaydi"
            mainActionBtn.text = "O'YIN NAZORATINI YOQISH"
            mainActionBtn.setTextColor(Color.WHITE)
            mainActionBtn.background = roundRectDrawable(bluePrimary, 14)
        }
    }

    private fun updateControllerModeUi() {
        val mode = PrefsHelper.getControllerMode(this)
        if (mode == PrefsHelper.MODE_FLOATING_BUTTON) {
            modeBtnChip.setTextColor(Color.BLACK)
            modeBtnChip.background = roundRectDrawable(cyanAccent, 10)
            modeHandleChip.setTextColor(textSecondary)
            modeHandleChip.background = roundRectDrawable(Color.parseColor("#1B2332"), 10, cardBorder)
            modeDescText.text = "Ekranning istalgan joyiga qo'yiladigan dumaloq tugma. Bir bosishda himoyani yoqadi/o'chiradi va 5 soniya tegilmasa xiralashib kichrayadi."
        } else {
            modeHandleChip.setTextColor(Color.BLACK)
            modeHandleChip.background = roundRectDrawable(cyanAccent, 10)
            modeBtnChip.setTextColor(textSecondary)
            modeBtnChip.background = roundRectDrawable(Color.parseColor("#1B2332"), 10, cardBorder)
            modeDescText.text = "Ekranning 4 chetiga yopishadigan ingichka chiziq. Ekran markaziga qarab sursangiz tezkor sozlash oynasi ochiladi."
        }
    }

    // =========================================================================
    // INSTALLED APPS / GAMES PICKER DIALOG
    // =========================================================================
    private fun showGamePickerDialog() {
        val pm = packageManager
        val allApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { info ->
                info.packageName != packageName &&
                        pm.getLaunchIntentForPackage(info.packageName) != null
            }
            .map { info ->
                val isGame = (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0 ||
                        info.category == ApplicationInfo.CATEGORY_GAME ||
                        info.packageName.contains("pesam", ignoreCase = true) ||
                        info.packageName.contains("game", ignoreCase = true)
                Triple(
                    info.packageName,
                    pm.getApplicationLabel(info).toString(),
                    isGame
                )
            }
            .sortedWith(compareByDescending<Triple<String, String, Boolean>> { it.third }.thenBy { it.second.lowercase() })

        val selectedSet = PrefsHelper.getSelectedGames(this).toMutableSet()

        val dialogLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(8))
            setBackgroundColor(cardSurface)
        }

        val searchBox = EditText(this).apply {
            hint = "O'yin nomini qidiring (masalan: eFootball)..."
            setHintTextColor(textSecondary)
            setTextColor(textPrimary)
            textSize = 14f
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = roundRectDrawable(bgObsidian, 10, cardBorder)
        }
        dialogLayout.addView(searchBox)

        val listScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(340)
            ).apply {
                topMargin = dp(12)
            }
        }

        val listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        listScroll.addView(listContainer)
        dialogLayout.addView(listScroll)

        fun renderFilteredList(query: String) {
            listContainer.removeAllViews()
            val q = query.trim().lowercase()
            val filtered = if (q.isEmpty()) {
                allApps
            } else {
                allApps.filter { it.second.lowercase().contains(q) || it.first.lowercase().contains(q) }
            }

            filtered.forEach { (pkg, label, isGame) ->
                val cb = CheckBox(this).apply {
                    text = if (isGame) "$label  🎮" else label
                    setTextColor(textPrimary)
                    textSize = 14f
                    isChecked = selectedSet.contains(pkg)
                    buttonTintList = ColorStateList.valueOf(cyanAccent)
                    setPadding(dp(6), dp(10), dp(6), dp(10))
                    setOnCheckedChangeListener { _, checked ->
                        if (checked) selectedSet.add(pkg) else selectedSet.remove(pkg)
                    }
                }
                listContainer.addView(cb)
            }
        }

        renderFilteredList("")

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderFilteredList(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("O'yinlarni tanlang")
            .setView(dialogLayout)
            .setPositiveButton("Saqlash") { _, _ ->
                PrefsHelper.setSelectedGames(this, selectedSet)
                refreshUiState()
                notifyServiceRefresh()
            }
            .setNegativeButton("Bekor qilish", null)
            .show()
    }

    private fun createPermActionRow(title: String, sub: String, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))

            val col = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = dp(10)
                }
            }
            val t1 = TextView(this@MainActivity).apply {
                text = title
                setTextColor(textPrimary)
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
            }
            val t2 = TextView(this@MainActivity).apply {
                text = sub
                setTextColor(textSecondary)
                textSize = 11f
            }
            col.addView(t1)
            col.addView(t2)

            val btn = TextView(this@MainActivity).apply {
                text = "YOQISH"
                setTextColor(Color.WHITE)
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(12), dp(8), dp(12), dp(8))
                background = roundRectDrawable(redDanger, 8)
                setOnClickListener { onClick() }
            }

            addView(col)
            addView(btn)
        }
    }

    private fun notifyServiceRefresh() {
        if (EdgeBlockService.isServiceRunning) {
            val intent = Intent(this, EdgeBlockService::class.java).apply {
                action = EdgeBlockService.ACTION_REFRESH
            }
            startService(intent)
        }
    }

    private fun createCard(bgColor: Int, borderColor: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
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
                bottomMargin = dp(6)
            }
        }
        val titleTv = TextView(this).apply {
            text = label
            setTextColor(textPrimary)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val badgeTv = TextView(this).apply {
            text = initialVal
            setTextColor(cyanAccent)
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(dp(9), dp(3), dp(9), dp(3))
            background = roundRectDrawable(Color.parseColor("#0D2330"), 8)
        }
        row.addView(titleTv)
        row.addView(badgeTv)
        return Pair(row, badgeTv)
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

    // =========================================================================
    // CUSTOM LIVE LANDSCAPE PREVIEW
    // =========================================================================
    class LandscapePreviewView(context: Context) : View(context) {
        var leftPx: Int = 55
        var rightPx: Int = 55
        var edgeColor: Int = Color.parseColor("#00E5FF")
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
        private val zoneFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val zoneStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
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
            val corner = 32f

            rect.set(pad, pad, pad + w, pad + h)
            canvas.drawRoundRect(rect, corner, corner, bodyPaint)

            clipPath.reset()
            clipPath.addRoundRect(rect, corner, corner, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clipPath)

            val cx = pad + w / 2f
            val cy = pad + h / 2f
            canvas.drawLine(cx, pad, cx, pad + h, fieldLinePaint)
            canvas.drawCircle(cx, cy, h * 0.24f, fieldLinePaint)

            val maxVisualZone = w * 0.22f
            val leftW = (leftPx / 140f) * maxVisualZone
            val rightW = (rightPx / 140f) * maxVisualZone

            val r = Color.red(edgeColor)
            val g = Color.green(edgeColor)
            val b = Color.blue(edgeColor)

            zoneFillPaint.color = if (showTint) {
                Color.argb(95, r, g, b)
            } else {
                Color.argb(35, 148, 163, 184)
            }
            zoneStrokePaint.color = if (showTint) {
                edgeColor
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

            canvas.drawCircle(pad + 24f, cy, 7f, cameraPaint)
            labelPaint.textSize = 11f * resources.displayMetrics.density
            canvas.drawText("S25 ULTRA • O'YIN EKRANI", cx, cy + 4f * resources.displayMetrics.density, labelPaint)

            canvas.restore()
            canvas.drawRoundRect(rect, corner, corner, framePaint)
        }
    }
}
