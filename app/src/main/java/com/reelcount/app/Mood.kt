package com.reelcount.app

import android.graphics.Color

data class Mood(val emoji: String, val label: String, val color: Int) {
    companion object {
        fun of(count: Int): Mood = when {
            count < 25 -> Mood("😎", "Fresh", Color.parseColor("#2ECC71"))
            count < 60 -> Mood("🙂", "Warming up", Color.parseColor("#9ACD32"))
            count < 100 -> Mood("😵", "Getting foggy", Color.parseColor("#F5A623"))
            count < 150 -> Mood("🥴", "Fried", Color.parseColor("#F0623D"))
            else -> Mood("🧟", "Scroll zombie", Color.parseColor("#D0021B"))
        }

        private val milestones = mapOf(
            25 to "25 reels. Still fresh, keep it light 😎",
            50 to "50 reels! Maybe stretch your thumbs 🙌",
            75 to "75 reels. Your thumb is filing a complaint 👍",
            100 to "100 reels. That is a whole movie of memes 🎬",
            150 to "150 reels. The zombie is awake 🧟",
            200 to "200 reels. Please go touch some grass 🌱"
        )

        fun milestoneMessage(count: Int): String? =
            milestones[count] ?: if (count > 200 && count % 50 == 0) "$count reels. Water? Window? Walk? 🚶" else null
    }
}
