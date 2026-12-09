package com.example.ackalmakistemiyorum

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun MealForm(
    modifier: Modifier,
    saving: Boolean,
    saveError: Boolean,
    initialDraft: MealDraft? = null,
    onSave: (MealDraft) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialDraft?.name.orEmpty()) }
    var tags by rememberSaveable { mutableStateOf(initialDraft?.tags?.joinToString(", ").orEmpty()) }
    var difficulty by rememberSaveable { mutableStateOf(initialDraft?.difficulty ?: Difficulty.EASY) }
    var ingredients by rememberSaveable { mutableStateOf(initialDraft?.ingredients?.joinToString("\n").orEmpty()) }
    var recipe by rememberSaveable { mutableStateOf(initialDraft?.recipe.orEmpty()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val nameMissing = submitted && name.isBlank()
    val field = Modifier.fillMaxWidth()

    Column(
        modifier.imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            name, { name = it }, field,
            enabled = !saving,
            label = { Text("İsim *") },
            singleLine = true,
            isError = nameMissing,
            supportingText = if (nameMissing) ({ Text("Yemek adı zorunlu.") }) else null
        )
        OutlinedTextField(
            tags, { tags = it }, field,
            enabled = !saving,
            label = { Text("Etiketler") },
            supportingText = { Text("Virgülle ayır") }
        )
        Text("Zorluk", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Difficulty.entries.forEach { option ->
                FilterChip(
                    selected = difficulty == option,
                    onClick = { difficulty = option },
                    enabled = !saving,
                    label = { Text(option.label) }
                )
            }
        }
        OutlinedTextField(
            ingredients, { ingredients = it }, field,
            enabled = !saving,
            label = { Text("Malzemeler") },
            supportingText = { Text("Virgülle veya yeni satırla ayır") }
        )
        OutlinedTextField(
            recipe, { recipe = it }, field,
            enabled = !saving,
            label = { Text("Tarif") },
            minLines = 3
        )
        if (saveError) {
            Text("Yemek kaydedilemedi. Tekrar dene.", color = MaterialTheme.colorScheme.error)
        }
        Button(
            enabled = !saving,
            modifier = field,
            onClick = {
                submitted = true
                if (name.isNotBlank()) {
                    onSave(MealDraft(name, difficulty, recipe, splitNames(tags), splitNames(ingredients)))
                }
            }
        ) {
            Text(when {
                saving -> "Kaydediliyor…"
                initialDraft != null -> "Kaydet"
                else -> "Ekle"
            })
        }
    }
}

private fun splitNames(value: String): List<String> =
    value.split(',', '\n').map(String::trim).filter(String::isNotEmpty)
