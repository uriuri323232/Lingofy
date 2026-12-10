package com.example.vocabmaster.data

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate
import kotlin.random.Random

class ProgressStore(context: Context) {
    private val p = context.getSharedPreferences("progress", Context.MODE_PRIVATE)
    private fun key(word: String, suffix: String) = "${word.lowercase()}_$suffix"

    // ---- התקדמות למילה ----
    fun score(word: String) = p.getInt(key(word, "score"), 0)
    fun tries(word: String) = p.getInt(key(word, "n"), 0)
    // ---- חזרה מרווחת (Leitner): קופסה 0..5, וכל קופסה מגדירה בעוד כמה ימים המילה חוזרת ----
    private val intervals = intArrayOf(0, 1, 3, 7, 14, 30)
    private fun today() = LocalDate.now().toString()
    private fun todayEpoch() = LocalDate.now().toEpochDay()
    private fun legacyBox(word: String): Int =
        if (tries(word) == 0) 0 else score(word).let { s -> if (s <= 0) 0 else if (s < 3) 1 else 3 }
    fun box(word: String) = p.getInt(key(word, "box"), legacyBox(word))
    fun dueDay(word: String) = p.getLong(key(word, "due"), 0L)
    fun isDue(word: String) = tries(word) > 0 && dueDay(word) <= todayEpoch()

    fun mark(word: String, correct: Boolean) {
        val s = if (correct) (score(word) + 1).coerceAtMost(20) else (score(word) - 1).coerceAtLeast(-10)
        val b = box(word)
        val day = todayEpoch()
        // קידום קופסה רק אם המילה "הגיע זמנה" – תשובות נכונות חוזרות באותו יום לא נחשבות כלמידה
        val advance = correct && (tries(word) == 0 || day >= dueDay(word))
        val nb = if (!correct) maxOf(b - 2, 0) else if (advance) (b + 1).coerceAtMost(5) else b
        val due = if (!correct) day else if (advance) day + intervals[nb] else dueDay(word)
        p.edit().putInt(key(word, "score"), s).putInt(key(word, "n"), tries(word) + 1)
            .putInt(key(word, "box"), nb).putLong(key(word, "due"), due).apply()
    }

    /** היכרות ראשונה עם מילה חדשה: רואים אותה עם התרגום, בלי "ציון" – ובודקים אותה מיד אחר כך */
    fun introduce(word: String) {
        p.edit().putInt(key(word, "score"), 0).putInt(key(word, "n"), 1)
            .putInt(key(word, "box"), 0).putLong(key(word, "due"), todayEpoch()).apply()
    }
    fun isFavorite(word: String) = p.getBoolean(key(word, "fav"), false)
    fun toggleFavorite(word: String) { p.edit().putBoolean(key(word, "fav"), !isFavorite(word)).apply() }

    /** 0 חדשה, 1 קשה, 2 בלמידה, 3 נלמדה */
    fun level(word: String): Int {
        if (tries(word) == 0) return 0
        val b = box(word)
        return when { b >= 3 -> 3; b >= 1 -> 2; score(word) < 0 || tries(word) > 1 -> 1; else -> 2 }
    }
    fun learnedCount(words: List<Word>) = words.count { level(it.en) == 3 }
    fun favorites(words: List<Word>) = words.filter { isFavorite(it.en) }
    fun weakWords(words: List<Word>) = words.filter { level(it.en) == 1 }.sortedBy { score(it.en) }

    /** דגימה משוקללת: מילים חדשות וחלשות מופיעות לעתים קרובות יותר (חזרה מרווחת פשוטה) */
    fun sample(words: List<Word>, n: Int): List<Word> {
        val rest = words.toMutableList(); val out = mutableListOf<Word>()
        while (out.size < n && rest.isNotEmpty()) {
            val w = rest.map { if (tries(it.en) == 0) 12.0 else (10 - 2 * score(it.en)).coerceIn(1, 22).toDouble() }
            var r = Random.nextDouble() * w.sum(); var idx = w.lastIndex
            for (i in w.indices) { r -= w[i]; if (r <= 0) { idx = i; break } }
            out += rest.removeAt(idx)
        }
        return out
    }

    /**
     * סבב לימוד: קודם מילים שהגיע זמן לחזור עליהן, ומילים חדשות רק במנה קטנה –
     * כך לא מציפים את הלומד ב־20 מילים לא מוכרות בכל פעם.
     */
    fun session(words: List<Word>, n: Int, newCap: Int = 6): List<Word> {
        val day = todayEpoch()
        val due = words.filter { tries(it.en) > 0 && dueDay(it.en) <= day }.sortedWith(compareBy({ box(it.en) }, { dueDay(it.en) }))
        val fresh = words.filter { tries(it.en) == 0 }.shuffled()
        val room = n - due.size
        val newLimit = if (room >= newCap) minOf(maxOf(newCap, minOf(room, 10)), fresh.size) else minOf(newCap, fresh.size)
        val out = (due.take(maxOf(n - newLimit, 0)) + fresh.take(newLimit)).shuffled()
        return if (out.isNotEmpty()) out else sample(words, n)
    }

    /** חידון: קודם מילים שכבר הוצגו בלימוד, ורק אם חסר – משלימים ממילים חדשות */
    fun sampleQuiz(words: List<Word>, n: Int): List<Word> {
        val seen = words.filter { tries(it.en) > 0 }
        val picked = sample(seen, n)
        if (picked.size >= n) return picked
        return picked + sample(words.filter { tries(it.en) == 0 }, n - picked.size)
    }

    // ---- חידון ----
    fun attempts() = p.getInt("attempts", 0)
    fun successes() = p.getInt("successes", 0)
    fun recordQuiz(correct: Boolean) {
        p.edit().putInt("attempts", attempts() + 1).putInt("successes", successes() + if (correct) 1 else 0).apply()
    }

    // ---- רצף ויעד יומי ----
    fun todayCount() = p.getInt("day_${today()}", 0)
    fun reviews() = p.getInt("reviews", 0)
    fun bestStreak() = p.getInt("best", 0)
    fun streak(): Int {
        val last = p.getString("lastDay", "") ?: ""
        return if (last == today() || last == LocalDate.now().minusDays(1).toString()) p.getInt("streak", 0) else 0
    }
    fun touch() {
        val last = p.getString("lastDay", "") ?: ""
        val next = when (last) { today() -> p.getInt("streak", 1); LocalDate.now().minusDays(1).toString() -> p.getInt("streak", 0) + 1; else -> 1 }
        p.edit().putInt("streak", next).putInt("best", maxOf(bestStreak(), next)).putString("lastDay", today())
            .putInt("day_${today()}", todayCount() + 1).putInt("reviews", reviews() + 1).apply()
    }

    fun lastDays(n: Int): List<Pair<LocalDate, Int>> =
        (n - 1 downTo 0).map { val d = LocalDate.now().minusDays(it.toLong()); d to p.getInt("day_$d", 0) }
    fun levelCounts(words: List<Word>): IntArray { val c = IntArray(4); words.forEach { c[level(it.en)]++ }; return c }

    // ---- הגדרות ----
    var themeMode: Int
        get() = p.getInt("theme", 0)
        set(v) { p.edit().putInt("theme", v).apply() }
    var dailyGoal: Int
        get() = p.getInt("goal", 20)
        set(v) { p.edit().putInt("goal", v).apply() }
    var speechRate: Float
        get() = p.getFloat("rate", 0.9f)
        set(v) { p.edit().putFloat("rate", v).apply() }
    var autoSpeak: Boolean
        get() = p.getBoolean("autoSpeak", true)
        set(v) { p.edit().putBoolean("autoSpeak", v).apply() }
    var heFirst: Boolean
        get() = p.getBoolean("heFirst", false)
        set(v) { p.edit().putBoolean("heFirst", v).apply() }
    var quizLen: Int
        get() = p.getInt("quizLen", 10)
        set(v) { p.edit().putInt("quizLen", v).apply() }
    var skipLearned: Boolean
        get() = p.getBoolean("skipLearned", false)
        set(v) { p.edit().putBoolean("skipLearned", v).apply() }
    var learnLen: Int
        get() = p.getInt("learnLen", 20)
        set(v) { p.edit().putInt("learnLen", v).apply() }

    // ---- ייצוא / ייבוא התקדמות ----
    /** כל הנתונים (התקדמות + הגדרות) כ־JSON, עם סוג לכל ערך כדי לשחזר במדויק */
    fun exportJson(): String {
        val data = JSONObject()
        p.all.forEach { (k, v) ->
            val o = JSONObject()
            when (v) {
                is Int -> o.put("t", "i").put("v", v)
                is Long -> o.put("t", "l").put("v", v)
                is Float -> o.put("t", "f").put("v", v.toDouble())
                is Boolean -> o.put("t", "b").put("v", v)
                is String -> o.put("t", "s").put("v", v)
                else -> return@forEach
            }
            data.put(k, o)
        }
        return JSONObject().put("app", "Lingofy").put("version", 1)
            .put("exported", LocalDate.now().toString()).put("data", data).toString(2)
    }

    /** מחזיר true אם הקובץ תקין ושוחזר. אם הקובץ לא תקין – שום דבר לא נמחק. */
    fun importJson(text: String): Boolean {
        return try {
            val root = JSONObject(text)
            if (root.optString("app") != "Lingofy") return false
            val data = root.getJSONObject("data")
            val e = p.edit().clear()
            val keys = data.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = data.getJSONObject(k)
                when (o.getString("t")) {
                    "i" -> e.putInt(k, o.getInt("v"))
                    "l" -> e.putLong(k, o.getLong("v"))
                    "f" -> e.putFloat(k, o.getDouble("v").toFloat())
                    "b" -> e.putBoolean(k, o.getBoolean("v"))
                    "s" -> e.putString(k, o.getString("v"))
                }
            }
            e.apply(); true
        } catch (_: Exception) { false }
    }

    fun resetProgress() {
        val keep = mapOf("theme" to themeMode, "goal" to dailyGoal)
        val rate = speechRate; val auto = autoSpeak; val he = heFirst
        val ql = quizLen; val sk = skipLearned; val ll = learnLen
        p.edit().clear().apply()
        p.edit().putInt("theme", keep["theme"]!!).putInt("goal", keep["goal"]!!).putFloat("rate", rate)
            .putBoolean("autoSpeak", auto).putBoolean("heFirst", he)
            .putInt("quizLen", ql).putBoolean("skipLearned", sk).putInt("learnLen", ll).apply()
    }
}
