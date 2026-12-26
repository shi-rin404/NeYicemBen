package com.example.ackalmakistemiyorum

import org.junit.Assert.*
import org.junit.Test

class KitchenTest {
    @Test fun planFromSpeech() {
        assertEquals(RecipeIntent("tavuklu pilav", "akşam", listOf("tavuk", "pirinç", "domates"), "yarın"),
            parseRecipe("Yarın akşam tavuklu pilav yapayım, domates de var."))
    }

    @Test fun otherPlans() {
        assertEquals(RecipeIntent("peynirli omlet", "kahvaltı", listOf("peynir", "yumurta"), "bugün"),
            parseRecipe("Bugün kahvaltıya peynirli omlet yapalım"))
        assertEquals(listOf("bulgur"), parseRecipe("Bulgur pilavı yapayım").ingredients)
        assertNull(parseRecipe("domates var").dish)
        assertTrue(parseRecipe("yarın").ingredients.isEmpty())
    }

    @Test fun punctuation() {
        assertEquals("İyice karıştır, pişir.", dictate("iyice karıştır virgül pişir"))
        assertEquals("Oldu mu?", dictate("oldu mu soru işareti"))
    }

    @Test fun quantities() {
        assertEquals(Ingredient("tavuk", 500.0), ingredient("0,5 kg Tavuk Göğsü"))
        assertEquals(Ingredient("yumurta", 100.0), ingredient("2 adet yumurta"))
        assertEquals(Ingredient("pirinç", 100.0), ingredient("100g PİRİNÇ"))
        assertEquals(2, ingredientLines("0,5 kg domates, 200 g pirinç").size)
    }

    @Test fun energyAndMacros() {
        val r = estimate(listOf("200 g tavuk", "100 g pirinç", "tuz", "1 g bilinmeyen"))
        assertEquals(605.0, r.total.kcal, 0.01)
        assertEquals(52.13, r.total.protein, 0.01)
        assertEquals(79.95, r.total.carbs, 0.01)
        assertEquals(5.9, r.total.fat, 0.01)
        assertEquals(listOf("tuz", "1 g bilinmeyen"), r.skipped)
        assertEquals(0, estimate(listOf("domates")).counted)
    }

    private fun meal(id: Long, vararg items: String) = Meal(id, MealDraft("yemek $id",
        if (id == 1L) Difficulty.HARD else Difficulty.EASY, "", emptyList(), items.toList()))
    private val library = listOf(meal(1, "200 g tavuk", "biber", "pirinç"), meal(2, "biber", "soğan"),
        meal(3, "DOMATES", "100g domates"), meal(4), meal(5, "yumurta"))

    @Test fun orderingAndFilter() {
        val results = suggest(library, "tavuk, domates, biber", null)
        assertEquals(results, suggest(library, "Dolapta tavuk, domates ve biber var, ne yapabilirim?", null))
        assertEquals(listOf(3L, 1L, 2L), results.map { it.meal.id })
        assertEquals(setOf("pirinç"), results[1].missing)
        assertEquals(2f / 3, results[1].score, 0.001f)
        assertEquals(listOf(2L), suggest(library, "biber", Difficulty.EASY).map { it.meal.id })
        assertTrue(suggest(library, "", null).isEmpty())
        assertTrue(MealFilters(ingredients = listOf("Tavuk")).matches(library.first()))
    }
}
