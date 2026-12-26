package com.example.ackalmakistemiyorum

internal data class RecipeIntent(
    val dish: String?, val meal: String?, val ingredients: List<String>, val time: String?
)

private val dishes = mapOf(
    "menemen" to listOf("yumurta", "domates", "biber"),
    "omlet" to listOf("yumurta"),
    "bulgur pilavı" to listOf("bulgur"),
    "pilav" to listOf("pirinç"),
    "mercimek çorbası" to listOf("mercimek"),
    "yayla çorbası" to listOf("yoğurt", "pirinç"),
    "mücver" to listOf("kabak", "yumurta", "un"),
    "krep" to listOf("un", "süt", "yumurta"),
    "makarna" to listOf("makarna")
)
private val days = Regex("""\b(öbür gün|yarın|bugün|bu gece|pazartesi|salı|çarşamba|perşembe|cuma|cumartesi|pazar)\b""")
private val meals = Regex("""\b(kahvaltı|sabah|öğle|akşam|ara öğün)(?:ya|ye|a|e|leyin)?(?: yemeği(?:ne)?)?\b""")
private val action = Regex("""\b(yapayım|yapalım|yapacağım|yapmak|pişirelim|pişireceğim|pişireyim|hazırlayalım|hazırlayayım|istiyorum|tarifi)\b""")
private val punctuation = Regex("""[^\p{L}\d ]""")
private val suffix = Regex("""(?:lı|li|lu|lü|lar|ler|dan|den|tan|ten|yu|yü|yi|yı|ı|i|u|ü)?""")
private val vocabulary by lazy {
    (foodTable.keys + setOf("sucuk", "kaşar", "köfte", "et", "mantar", "salça"))
        .sortedByDescending { it.length }
}

internal fun parseRecipe(text: String): RecipeIntent {
    val plain = normalized(punctuation.replace(text, " "))
    val day = days.find(plain)?.value
    val meal = meals.find(plain)?.groupValues?.get(1)
    val body = normalized(days.replace(meals.replace(plain, " "), " "))
        .removePrefix("ben ").removePrefix("bu ").removePrefix("bir ")
    val beforeVerb = action.find(body)?.let { body.substring(0, it.range.first).trim() }
    val dish = beforeVerb?.takeIf { it.isNotEmpty() }
        ?: body.substringBefore(" yanına ").substringBefore(" ile ").takeIf {
            it.isNotBlank() && !it.endsWith(" var") && !it.endsWith(" yok")
        }
        ?: dishes.keys.firstOrNull { body.startsWith("$it ") }
    val ingredients = linkedSetOf<String>()
    fun collect(words: String) {
        val tokens = words.split(' ')
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            val pair = token + " " + tokens.getOrNull(i + 1)
            val key = when {
                pair in foodTable -> pair
                token == "pirinci" -> "pirinç"
                token == "tavuğu" -> "tavuk"
                else -> vocabulary.firstOrNull { token.startsWith(it) && suffix.matches(token.drop(it.length)) }
            }
            if (key != null) {
                if (key == pair) i++
                val next = tokens.getOrNull(i + 1)
                if (next !in listOf("yok", "olmasın", "istemiyorum")) ingredients.add(key)
            }
            i++
        }
    }
    if (dish != null) {
        collect(dish)
        dishes.entries.firstOrNull { dish == it.key || dish.endsWith(" " + it.key) }
            ?.let { ingredients.addAll(it.value) }
    }
    collect(body.removePrefix(dish.orEmpty()))
    return RecipeIntent(dish, meal, ingredients.toList(), day)
}

private val marks = mapOf("nokta" to ".", "virgül" to ",", "soru işareti" to "?", "ünlem" to "!")
private val commands = Regex("""\s*\b(soru işareti|virgül|nokta|ünlem)\b""")
internal fun dictate(text: String): String {
    val sentence = commands.replace(normalized(text)) { marks.getValue(it.groupValues[1]) }
        .replaceFirstChar { it.titlecase(turkish) }
    return if (sentence.isEmpty() || sentence.last() in ".,?!") sentence else "$sentence."
}
