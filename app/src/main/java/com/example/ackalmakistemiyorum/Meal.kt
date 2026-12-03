package com.example.ackalmakistemiyorum

enum class Difficulty(val label: String) {
    EASY("Kolay"), MEDIUM("Orta"), HARD("Zor")
}

data class MealDraft(
    val name: String,
    val difficulty: Difficulty,
    val recipe: String,
    val tags: List<String>,
    val ingredients: List<String>
)

data class Meal(val id: Long, val draft: MealDraft)
