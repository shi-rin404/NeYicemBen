package com.example.ackalmakistemiyorum

import java.util.Locale
import kotlin.math.roundToInt

internal val turkish = Locale.forLanguageTag("tr")
private val whitespace = Regex("\\s+")
internal fun normalized(text: String) = text.trim().lowercase(turkish).replace(whitespace, " ")

internal data class Nutrients(val kcal: Double, val protein: Double, val carbs: Double, val fat: Double) {
    fun add(food: Nutrients, scale: Double) = Nutrients(
        kcal + food.kcal * scale, protein + food.protein * scale,
        carbs + food.carbs * scale, fat + food.fat * scale
    )
}

internal val foodTable by lazy {
    checkNotNull(Nutrients::class.java.getResourceAsStream("/foods-tr.tsv"))
        .bufferedReader().useLines { lines ->
            lines.drop(1).associate { line ->
                val f = line.split('\t')
                f[0] to Nutrients(f[2].toDouble(), f[3].toDouble(), f[4].toDouble(), f[5].toDouble())
            }
        }
}

private val aliases = mapOf(
    "tavuk göğsü" to "tavuk", "tavuk göğüs" to "tavuk", "beyaz peynir" to "peynir",
    "yeşil biber" to "biber", "kuru soğan" to "soğan", "domates salçası" to "salça",
    "kırmızı mercimek" to "mercimek", "yeşil mercimek" to "mercimek", "taze fasulye" to "fasulye",
    "dana kıyma" to "kıyma", "zeytin yağı" to "zeytinyağı", "tereyağ" to "tereyağı"
)
private val pieceGrams = mapOf(
    "yumurta" to 50, "domates" to 120, "biber" to 80, "soğan" to 110, "patates" to 150,
    "havuç" to 60, "muz" to 118, "elma" to 180, "salatalık" to 150, "limon" to 60
)
private val amount = Regex("""^(\d+(?:[.,]\d+)?)\s*(kilogram|kg|gram|gr|g|adet|diş)?\s+(.+)$""")
private val separator = Regex("""(?<!\d),|,(?!\d)|[;\n]""")
internal fun ingredientLines(text: String) = text.split(separator).map(String::trim).filter(String::isNotEmpty)

internal data class Ingredient(val name: String, val grams: Double?)
internal fun ingredient(text: String): Ingredient {
    val line = normalized(text)
    val match = amount.matchEntire(line)
    val raw = match?.groupValues?.get(3) ?: line
    val key = aliases[raw] ?: raw
    val number = match?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
    val unit = when (match?.groupValues?.get(2)) {
        "kg", "kilogram" -> 1000
        "gram", "gr", "g" -> 1
        "diş" -> if (key == "sarımsak") 3 else null
        else -> pieceGrams[key]
    }
    val grams = if (number != null && unit != null) (number * unit).takeIf { it > 0 && it.isFinite() } else null
    return Ingredient(key, grams)
}

internal data class Estimate(val total: Nutrients, val counted: Int, val skipped: List<String>) {
    val summary get() = when {
        counted == 0 -> "Hesap için örneğin 150 g tavuk yaz."
        else -> (if (skipped.isEmpty()) "Tarif" else "Kısmi toplam") + " · ≈ " + total.kcal.roundToInt() + " kcal"
    }
}

internal fun estimate(lines: List<String>): Estimate {
    var total = Nutrients(0.0, 0.0, 0.0, 0.0)
    val skipped = mutableListOf<String>()
    for (line in lines) {
        val (key, grams) = ingredient(line)
        val food = foodTable[key]
        if (food == null || grams == null) skipped.add(line)
        else total = total.add(food, grams / 100)
    }
    return Estimate(total, lines.size - skipped.size, skipped)
}

internal data class Suggestion(val meal: Meal, val matched: Set<String>, val missing: Set<String>) {
    val score = matched.size.toFloat() / (matched.size + missing.size)
}

private val pantryPrefix = Regex("""^(?:dolapta|dolabımda|evde|elimde)\s+""")
private val pantrySuffix = Regex("""\s+var\b.*$""", RegexOption.DOT_MATCHES_ALL)

internal fun suggest(meals: List<Meal>, pantry: String, level: Difficulty?): List<Suggestion> {
    val list = normalized(pantry.replace('\n', ',')).replace(pantryPrefix, "").replace(pantrySuffix, "")
        .replace(" ve ", ",")
    val have = ingredientLines(list).map { ingredient(it).name }.toSet()
    return meals.mapNotNull { meal ->
        if (level != null && meal.draft.difficulty != level) return@mapNotNull null
        val need = meal.draft.ingredients.map { ingredient(it).name }.toSet()
        val matched = need.intersect(have)
        if (matched.isEmpty()) null else Suggestion(meal, matched, need - have)
    }.sortedWith(compareBy<Suggestion> { it.missing.size }.thenByDescending { it.score }
        .thenByDescending { it.matched.size }.thenBy { normalized(it.meal.draft.name) })
}
