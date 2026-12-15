package com.reelcount.app

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Prefs {
    const val APP_IG = "ig"
    const val APP_YT = "yt"

    private const val FILE = "reel_counter"
    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun today(): String = fmt.format(Date())

    fun getCount(c: Context, day: String = today()): Int = sp(c).getInt("count_$day", 0)

    fun getAppCount(c: Context, app: String, day: String = today()): Int =
        sp(c).getInt("count_${app}_$day", 0)

    fun increment(c: Context, app: String): Int {
        val d = today()
        firstDay(c)
        val total = getCount(c, d) + 1
        sp(c).edit()
            .putInt("count_$d", total)
            .putInt("count_${app}_$d", getAppCount(c, app, d) + 1)
            .apply()
        return total
    }

    // ---- Limit and "5 more" bonus --------------------------------------------

    fun getLimit(c: Context): Int = sp(c).getInt("limit", 0)

    fun setLimit(c: Context, limit: Int) {
        sp(c).edit().putInt("limit", limit).apply()
    }

    fun bonusUsedToday(c: Context): Boolean = sp(c).getInt("bonus_${today()}", 0) > 0

    fun addBonus(c: Context, n: Int) {
        sp(c).edit().putInt("bonus_${today()}", n).apply()
    }

    /** Limit including today's bonus; 0 means no limit. */
    fun effectiveLimit(c: Context): Int {
        val l = getLimit(c)
        return if (l > 0) l + sp(c).getInt("bonus_${today()}", 0) else 0
    }

    // ---- History and streak -----------------------------------------------------

    fun firstDay(c: Context): String {
        val v = sp(c).getString("first_day", null)
        if (v != null) return v
        val d = today()
        sp(c).edit().putString("first_day", d).apply()
        return d
    }

    /** (date, count) for the last [n] days, newest first. */
    fun lastDays(c: Context, n: Int): List<Pair<String, Int>> {
        val cal = Calendar.getInstance()
        val out = ArrayList<Pair<String, Int>>()
        repeat(n) {
            val d = fmt.format(cal.time)
            out.add(d to getCount(c, d))
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return out
    }

    /** Days in a row (since first use) with count at or under the limit. 0 if no limit is set. */
    fun streak(c: Context): Int {
        val limit = getLimit(c)
        if (limit <= 0) return 0
        val first = firstDay(c)
        val cal = Calendar.getInstance()
        var s = 0
        repeat(365) {
            val d = fmt.format(cal.time)
            if (d < first) return s
            if (getCount(c, d) > limit) return s
            s++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return s
    }

    fun registerListener(c: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        sp(c).registerOnSharedPreferenceChangeListener(l)

    fun unregisterListener(c: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        sp(c).unregisterOnSharedPreferenceChangeListener(l)
}
