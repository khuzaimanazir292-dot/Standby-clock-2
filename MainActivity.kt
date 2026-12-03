package com.example.standbyclock

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextClock
import kotlin.math.abs
import kotlin.random.Random

class MainActivity : Activity() {

    private class Look(val bg: String, val fg: String, val sub: String, val dim: Float)

    // Themes: tap to cycle
    private val looks = listOf(
        Look("#000000", "#FFFFFF", "#8E8E93", 1.0f),   // Classic white
        Look("#000000", "#FF3B30", "#8B1E18", 0.75f),  // Night red
        Look("#000000", "#30D158", "#1B7A33", 1.0f),   // Matrix green
        Look("#000000", "#FF9F0A", "#8A5600", 0.9f),   // Amber
        Look("#000000", "#0A84FF", "#1B4F8F", 1.0f),   // Ocean blue
        Look("#000000", "#BF5AF2", "#6B2E8C", 1.0f),   // Purple
        Look("#FFFFFF", "#000000", "#6E6E73", 1.0f),   // Light
        Look("#1C1C1E", "#FFD60A", "#8A7506", 1.0f)    // Graphite + yellow
    )

    // Fonts: long-press to cycle
    private val fonts = listOf(
        Typeface.create("sans-serif-thin", Typeface.NORMAL),
        Typeface.create("sans-serif-light", Typeface.NORMAL),
        Typeface.create("sans-serif-condensed", Typeface.BOLD),
        Typeface.create("sans-serif-black", Typeface.NORMAL),
        Typeface.MONOSPACE,
        Typeface.create(Typeface.SERIF, Typeface.BOLD)
    )

    private lateinit var root: FrameLayout
    private lateinit var col: LinearLayout
    private lateinit var time: TextClock
    private lateinit var date: TextClock
    private val handler = Handler(Looper.getMainLooper())

    private var lookIdx = 0
    private var fontIdx = 0
    private var showSeconds = false
    private var use24h = false

    private val drift = object : Runnable {
        override fun run() {
            val m = dp(14)
            col.animate().translationX(Random.nextInt(-m, m).toFloat())
                .translationY(Random.nextInt(-m, m).toFloat()).setDuration(2000).start()
            handler.postDelayed(this, 60_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val p = getSharedPreferences("clock", MODE_PRIVATE)
        lookIdx = p.getInt("look", 0).coerceIn(looks.indices)
        fontIdx = p.getInt("font", 1).coerceIn(fonts.indices)
        showSeconds = p.getBoolean("sec", false)
        use24h = p.getBoolean("h24", false)

        root = FrameLayout(this)
        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(dp(24), dp(16), dp(24), dp(16))
        }
        time = TextClock(this).apply {
            gravity = android.view.Gravity.CENTER
            includeFontPadding = false
            maxLines = 1
            setAutoSizeTextTypeUniformWithConfiguration(
                40, 700, 2, TypedValue.COMPLEX_UNIT_SP
            )
        }
        date = TextClock(this).apply {
            gravity = android.view.Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
        }
        col.addView(time, LinearLayout.LayoutParams(MATCH_PARENT, 0, 4f))
        col.addView(date, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        root.addView(col, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)

        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                lookIdx = (lookIdx + 1) % looks.size; apply(); return true
            }
            override fun onDoubleTap(e: MotionEvent): Boolean {
                showSeconds = !showSeconds; apply(); return true
            }
            override fun onLongPress(e: MotionEvent) {
                fontIdx = (fontIdx + 1) % fonts.size; apply()
            }
            override fun onFling(a: MotionEvent?, b: MotionEvent, vx: Float, vy: Float): Boolean {
                if (abs(vy) > abs(vx)) { use24h = !use24h; apply(); return true }
                return false
            }
        })
        root.setOnTouchListener { _, e -> gd.onTouchEvent(e) }
        apply()
    }

    private fun apply() {
        val l = looks[lookIdx]
        root.setBackgroundColor(Color.parseColor(l.bg))
        col.alpha = l.dim
        time.setTextColor(Color.parseColor(l.fg))
        date.setTextColor(Color.parseColor(l.sub))
        time.typeface = fonts[fontIdx]
        val pat = (if (use24h) "HH" else "h") + ":mm" + (if (showSeconds) ":ss" else "")
        time.format12Hour = pat
        time.format24Hour = pat
        val dpat = "EEEE, d MMMM" + if (use24h) "" else "  •  a"
        date.format12Hour = dpat
        date.format24Hour = dpat
        getSharedPreferences("clock", MODE_PRIVATE).edit()
            .putInt("look", lookIdx).putInt("font", fontIdx)
            .putBoolean("sec", showSeconds).putBoolean("h24", use24h).apply()
    }

    override fun onResume() { super.onResume(); handler.postDelayed(drift, 60_000) }
    override fun onPause() { super.onPause(); handler.removeCallbacks(drift) }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
