package com.reelcount.app

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.CountDownTimer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Privacy design: the service config limits events to Instagram and YouTube only
 * (android:packageNames), and this code never reads any other app's screen.
 * When no Instagram/YouTube event arrives for a few seconds, overlays are removed.
 */
class ReelAccessibilityService : AccessibilityService() {

    private companion object {
        const val IG = "com.instagram.android"
        const val YT = "com.google.android.youtube"
        const val IG_PAGER = "$IG:id/clips_viewer_view_pager"
        const val IG_CONTAINER = "$IG:id/clips_video_container"
        const val YT_RECYCLER = "$YT:id/reel_recycler"
        const val YT_CONTENT = "$YT:id/reel_player_page_content"
        const val LEAVE_DELAY_MS = 1200L   // left the reels page inside the app
        const val IDLE_TIMEOUT_MS = 3000L  // no events from Instagram/YouTube at all
        const val BONUS_REELS = 5
        const val BONUS_WAIT_SECONDS = 10L
    }

    private lateinit var wm: WindowManager
    private var pill: TextView? = null
    private var blocker: View? = null
    private var countdown: CountDownTimer? = null
    private var lastKey: String? = null
    private var inReels = false
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val leaveRunnable = Runnable { leaveReels(resetKey = true) }
    private val idleRunnable = Runnable { leaveReels(resetKey = false) }

    override fun onServiceConnected() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeOverlays()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        // Safety net: never look at anything except Instagram and YouTube.
        if (pkg != IG && pkg != YT) return

        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return

        val onReelsPage = root.findAccessibilityNodeInfosByViewId(
            if (pkg == IG) IG_PAGER else YT_RECYCLER
        ).isNotEmpty()

        if (!onReelsPage) {
            scheduleLeave()
            return
        }

        handler.removeCallbacks(leaveRunnable)
        handler.removeCallbacks(idleRunnable)
        handler.postDelayed(idleRunnable, IDLE_TIMEOUT_MS)
        inReels = true

        val key = if (pkg == IG) instagramKey(root) else youtubeKey(root)
        if (!key.isNullOrBlank() && key != lastKey) {
            lastKey = key
            val total = Prefs.increment(this, if (pkg == IG) Prefs.APP_IG else Prefs.APP_YT)
            Mood.milestoneMessage(total)?.let {
                Toast.makeText(this, it, Toast.LENGTH_LONG).show()
            }
        }
        updateUi()
    }

    // ---- Reel identification -------------------------------------------------

    private fun instagramKey(root: AccessibilityNodeInfo): String? {
        val nodes = root.findAccessibilityNodeInfosByViewId(IG_CONTAINER)
        val visible = nodes.firstOrNull { it.isVisibleToUser } ?: return null
        val desc = visible.contentDescription?.toString().orEmpty()
        val text = longestText(visible, 0)
        return (desc + "|" + text).takeIf { it.length > 1 }
    }

    private fun youtubeKey(root: AccessibilityNodeInfo): String? {
        val nodes = root.findAccessibilityNodeInfosByViewId(YT_CONTENT)
        val visible = nodes.firstOrNull { it.isVisibleToUser } ?: return null
        return longestText(visible, 0).take(40).ifBlank { null }
    }

    private fun longestText(node: AccessibilityNodeInfo, depth: Int): String {
        if (depth > 12) return ""
        var best = node.text?.toString().orEmpty()
        val cd = node.contentDescription?.toString().orEmpty()
        if (cd.length > best.length) best = cd
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val t = longestText(child, depth + 1)
            if (t.length > best.length) best = t
        }
        return best
    }

    // ---- State ----------------------------------------------------------------

    private fun scheduleLeave() {
        if (!inReels) return
        handler.removeCallbacks(leaveRunnable)
        handler.removeCallbacks(idleRunnable)
        handler.postDelayed(leaveRunnable, LEAVE_DELAY_MS)
    }

    /** resetKey = true when the reels page was really left, so coming back counts the reel again. */
    private fun leaveReels(resetKey: Boolean) {
        inReels = false
        if (resetKey) lastKey = null
        removeOverlays()
    }

    // ---- Overlays -------------------------------------------------------------

    private fun updateUi() {
        if (!inReels) return
        val count = Prefs.getCount(this)
        val limit = Prefs.effectiveLimit(this)
        showPill(count, limit)
        if (limit in 1..count) showBlocker(count, limit) else hideBlocker()
    }

    private fun overlayParams(full: Boolean): WindowManager.LayoutParams {
        val p = WindowManager.LayoutParams(
            if (full) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
            if (full) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                (if (full) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
            PixelFormat.TRANSLUCENT
        )
        if (!full) {
            p.gravity = Gravity.TOP or Gravity.END
            p.y = 220
            p.x = 24
        }
        return p
    }

    private fun showPill(count: Int, limit: Int) {
        val mood = Mood.of(count)
        var tv = pill
        if (tv == null) {
            tv = TextView(this).apply {
                setTextColor(Color.WHITE)
                textSize = 16f
                setPadding(36, 18, 36, 18)
                background = GradientDrawable().apply { cornerRadius = 60f }
            }
            pill = tv
            try { wm.addView(tv, overlayParams(false)) } catch (_: Exception) {}
        }
        tv.text = if (limit > 0) "${mood.emoji} $count / $limit" else "${mood.emoji} $count"
        (tv.background as? GradientDrawable)?.setColor((mood.color and 0x00FFFFFF) or 0xE6000000.toInt())
    }

    private fun showBlocker(count: Int, limit: Int) {
        if (blocker != null) return
        val mood = Mood.of(count)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F2101216"))
            setPadding(64, 64, 64, 64)
            isClickable = true
        }
        layout.addView(TextView(this).apply {
            text = mood.emoji
            textSize = 72f
            gravity = Gravity.CENTER
        })
        layout.addView(TextView(this).apply {
            text = "Limit reached\n$count / $limit reels today"
            setTextColor(Color.WHITE)
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 48)
        })
        layout.addView(Button(this).apply {
            text = "Close Reels"
            setOnClickListener {
                performGlobalAction(GLOBAL_ACTION_BACK)
                hideBlocker()
            }
        })

        if (!Prefs.bonusUsedToday(this)) {
            val bonus = Button(this).apply {
                isEnabled = false
                text = "Give me $BONUS_REELS more (${BONUS_WAIT_SECONDS}s)"
            }
            countdown = object : CountDownTimer(BONUS_WAIT_SECONDS * 1000, 1000) {
                override fun onTick(ms: Long) {
                    bonus.text = "Give me $BONUS_REELS more (${ms / 1000 + 1}s)"
                }
                override fun onFinish() {
                    bonus.text = "Give me $BONUS_REELS more (once a day)"
                    bonus.isEnabled = true
                }
            }.start()
            bonus.setOnClickListener {
                Prefs.addBonus(this, BONUS_REELS)
                hideBlocker()
                updateUi()
            }
            layout.addView(bonus)
        }

        blocker = layout
        try { wm.addView(layout, overlayParams(true)) } catch (_: Exception) { blocker = null }
    }

    private fun hideBlocker() {
        countdown?.cancel()
        countdown = null
        blocker?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        blocker = null
    }

    private fun removeOverlays() {
        pill?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        pill = null
        hideBlocker()
    }
}
