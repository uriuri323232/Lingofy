package com.example.vocabmaster.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class WordRepository(private val context: Context) {
    val words: List<Word> by lazy {
        val json = context.assets.open("words.json").bufferedReader().use { it.readText() }
        val a = JSONArray(json)
        val ex = runCatching {
            val t = context.assets.open("examples.json").bufferedReader().use { it.readText() }
            JSONObject(t)
        }.getOrNull()
        buildList(a.length()) {
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val en = o.getString("en").trim()
                val e = ex?.optJSONObject(en.lowercase())
                val s = e?.optString("s", "")?.replace("{", "")?.replace("}", "") ?: o.optString("example", "")
                add(Word(en, o.getString("he").trim(), o.getString("category").trim(), s, e?.optString("he", "") ?: ""))
            }
        }.distinctBy { it.en.lowercase() }
    }

    private val order = listOf("בסיסי", "פעלים", "ביטויים", "משפחה", "אוכל", "בית", "גוף", "בריאות", "ביגוד", "זמן", "מספרים", "צבעים", "נסיעות", "עיר", "קניות", "לימודים", "טבע", "בעלי חיים", "רגשות", "טכנולוגיה", "עבודה", "תארים", "מדע", "חברה", "מתקדמים")

    val categories: List<String> by lazy {
        val present = words.map { it.category }.distinct()
        present.sortedWith(compareBy({ order.indexOf(it).let { i -> if (i < 0) 999 else i } }, { it }))
    }

    val withExamples: List<Word> by lazy { words.filter { it.hasExample } }

    fun inCategory(category: String): List<Word> =
        if (category == ALL) words else words.filter { it.category == category }

    companion object {
        const val ALL = "הכול"
        fun emoji(category: String) = when (category) {
            ALL -> "📚"; "בסיסי" -> "🧩"; "בית" -> "🏠"; "אוכל" -> "🍎"; "נסיעות" -> "✈️"
            "טכנולוגיה" -> "💻"; "טבע" -> "🌿"; "עבודה" -> "💼"; "תארים" -> "✨"
            "מתקדמים" -> "🎓"; "משפחה" -> "👨‍👩‍👧"; "גוף" -> "🖐️"; "זמן" -> "⏰"; "צבעים" -> "🎨"
            "פעלים" -> "🏃"; "ביטויים" -> "💬"; "בריאות" -> "🩺"; "ביגוד" -> "👕"; "מספרים" -> "🔢"
            "עיר" -> "🏙️"; "קניות" -> "🛒"; "לימודים" -> "📝"; "בעלי חיים" -> "🐾"; "רגשות" -> "😊"; "מדע" -> "🔬"; "חברה" -> "🏛️"
            else -> "📖"
        }
    }
}
