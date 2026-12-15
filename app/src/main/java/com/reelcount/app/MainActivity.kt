package com.reelcount.app

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Locale

class MainActivity : Activity() {

    private val bg = Color.parseColor("#0F1115")
    private val card = Color.parseColor("#1A1D24")
    private val muted = Color.parseColor("#9AA0A6")

    private lateinit var statusView: TextView
    private lateinit var enableBtn: Button
    private lateinit var heroCard: LinearLayout
    private lateinit var emojiView: TextView
    private lateinit var countView: TextView
    private lateinit var moodView: TextView
    private lateinit var splitView: TextView
    private lateinit var timeView: TextView
    private lateinit var streakView: TextView
    private lateinit var limitInput: EditText
    private lateinit var chart: BarChartView

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        runOnUiThread { refresh() }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(t: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
    }

    private fun cardLayout(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(18), dp(20), dp(18))
        background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(card) }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(48), dp(18), dp(32))
            setBackgroundColor(bg)
        }

        root.addView(text("Scrollmeter", 26f))
        statusView = text("", 13f, muted)
        root.addView(statusView)

        // Hero card: mood + today's count
        heroCard = cardLayout().apply { gravity = Gravity.CENTER_HORIZONTAL }
        emojiView = text("", 64f).apply { gravity = Gravity.CENTER }
        countView = text("", 56f).apply { gravity = Gravity.CENTER }
        moodView = text("", 16f).apply { gravity = Gravity.CENTER }
        heroCard.addView(emojiView)
        heroCard.addView(countView)
        heroCard.addView(moodView)
        splitView = text("", 14f, muted).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0) }
        timeView = text("", 12f, muted).apply { gravity = Gravity.CENTER }
        heroCard.addView(splitView)
        heroCard.addView(timeView)
        root.addView(heroCard)

        // Streak + share
        val streakCard = cardLayout()
        streakView = text("", 16f)
        streakCard.addView(streakView)
        streakCard.addView(Button(this).apply {
            text = "Share today's count"
            setOnClickListener { shareToday() }
        })
        root.addView(streakCard)

        // Chart
        val chartCard = cardLayout()
        chartCard.addView(text("Last 7 days", 14f, muted))
        chart = BarChartView(this)
        chartCard.addView(chart)
        root.addView(chartCard)

        // Limit
        val limitCard = cardLayout()
        limitCard.addView(text("Daily limit (0 = no limit)", 14f, muted))
        limitInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(Color.WHITE)
            setText(Prefs.getLimit(this@MainActivity).toString())
        }
        limitCard.addView(limitInput)
        limitCard.addView(Button(this).apply {
            text = "Save limit"
            setOnClickListener {
                val v = limitInput.text.toString().toIntOrNull() ?: 0
                Prefs.setLimit(this@MainActivity, v.coerceAtLeast(0))
                Toast.makeText(this@MainActivity, "Saved", Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(limitCard)

        enableBtn = Button(this).apply {
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        root.addView(enableBtn)

        root.addView(text(
            "Counts are estimates (about 30 s per reel for the time estimate). Everything stays on your phone.",
            11f, muted
        ).apply { setPadding(0, dp(14), 0, 0) })

        setContentView(ScrollView(this).apply { setBackgroundColor(bg); addView(root) })
    }

    override fun onResume() {
        super.onResume()
        Prefs.registerListener(this, listener)
        refresh()
    }

    override fun onPause() {
        Prefs.unregisterListener(this, listener)
        super.onPause()
    }

    private fun isServiceOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        return s.contains(packageName) && s.contains("ReelAccessibilityService")
    }

    private fun refresh() {
        val count = Prefs.getCount(this)
        val mood = Mood.of(count)

        val on = isServiceOn()
        statusView.text = if (on) "Counting is ON" else "Counting is OFF. Turn it on to start."
        statusView.setTextColor(if (on) Color.parseColor("#2ECC71") else Color.parseColor("#F0623D"))
        enableBtn.text = if (on) "Accessibility settings" else "Enable counting"

        (heroCard.background as GradientDrawable).setColor(
            (mood.color and 0x00FFFFFF) or 0x33000000
        )
        emojiView.text = mood.emoji
        countView.text = count.toString()
        moodView.text = mood.label
        moodView.setTextColor(mood.color)
        splitView.text = "Instagram ${Prefs.getAppCount(this, Prefs.APP_IG)}   •   " +
            "YouTube ${Prefs.getAppCount(this, Prefs.APP_YT)}"
        timeView.text = "≈ ${count * 30 / 60} min on reels today"

        val limit = Prefs.getLimit(this)
        val streak = Prefs.streak(this)
        streakView.text = when {
            limit <= 0 -> "🔥 Set a daily limit to start a streak"
            streak == 0 -> "🔥 Streak: 0 days. Stay under $limit to light it up"
            else -> "🔥 Streak: $streak day${if (streak == 1) "" else "s"} under $limit reels"
        }

        val labelFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        chart.limit = limit
        chart.data = Prefs.lastDays(this, 7).reversed().map { (d, n) ->
            val label = try { labelFmt.format(dayFmt.parse(d)!!) } catch (_: Exception) { d.takeLast(2) }
            label to n
        }
    }

    private fun shareToday() {
        val count = Prefs.getCount(this)
        val mood = Mood.of(count)
        val msg = "I watched $count reels today ${mood.emoji} (${mood.label}). " +
            "Tracked with Scrollmeter."
        startActivity(Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
            }, "Share"
        ))
    }
}
