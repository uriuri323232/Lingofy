package com.example.vocabmaster.data

data class Word(val en: String, val he: String, val category: String, val example: String = "", val exampleHe: String = "") {
    /** משפט לדוגמה עם המילה גלויה */
    val sentence: String get() = example
    /** משפט עם חלל במקום המילה (להשלמת משפט) */
    val cloze: String get() = Regex("\\b" + Regex.escape(en) + "\\b", RegexOption.IGNORE_CASE).replaceFirst(example, "_____")
    val hasExample: Boolean get() = example.isNotBlank()
    /** התרגום הראשי (לפני " / "), משמש להשוואה ולמניעת תשובות כפולות בחידון */
    val heMain: String get() = he.substringBefore(" / ").trim()
}
