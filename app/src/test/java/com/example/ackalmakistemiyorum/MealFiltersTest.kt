package com.example.ackalmakistemiyorum

import org.junit.Assert.assertEquals
import org.junit.Test

class MealFiltersTest {
    private val meals = listOf(
        Meal(1, MealDraft("Menemen", Difficulty.EASY, "", listOf("Kahvaltı", "Hızlı"), listOf("Yumurta", "Domates"))),
        Meal(2, MealDraft("Omlet", Difficulty.MEDIUM, "", listOf("Kahvaltı"), listOf("Yumurta"))),
        Meal(3, MealDraft("Makarna", Difficulty.HARD, "", listOf("Hızlı"), listOf("Domates")))
    )

    @Test
    fun noFiltersReturnsTheWholeLibrary() {
        assertEquals(meals, meals.filter(MealFilters()::matches))
    }

    @Test
    fun tagAndIngredientSelectionsRequireEverySelectedValue() {
        val filters = MealFilters(
            tags = listOf("Kahvaltı", "Hızlı"),
            ingredients = listOf("Yumurta", "Domates")
        )
        assertEquals(listOf(meals[0]), meals.filter(filters::matches))
    }

    @Test
    fun anySelectedDifficultyCanMatchButOtherGroupsStillApply() {
        val filters = MealFilters(
            difficulties = listOf(Difficulty.EASY.name, Difficulty.MEDIUM.name),
            ingredients = listOf("Yumurta")
        )
        assertEquals(meals.take(2), meals.filter(filters::matches))
        assertEquals(emptyList<Meal>(), meals.filter(filters.copy(tags = listOf("Akşam"))::matches))
    }
}
