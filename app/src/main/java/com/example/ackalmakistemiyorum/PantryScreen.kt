package com.example.ackalmakistemiyorum

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun NutritionPanel(lines: List<String>) {
    val result = remember(lines) { estimate(lines) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(result.summary, style = MaterialTheme.typography.titleMedium)
            if (result.counted > 0) {
                val n = result.total
                Text(String.format(turkish, "Protein %.1f g · Karbonhidrat %.1f g · Yağ %.1f g",
                    n.protein, n.carbs, n.fat))
            }
            if (result.skipped.isNotEmpty()) {
                Text("Miktarı veya besin değeri bilinmediği için hariç: " + result.skipped.joinToString())
            }
            Text("USDA SR Legacy · Çiğ malzeme ve ortalama adet ağırlıklarıyla tahmin.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun PantryScreen(
    modifier: Modifier, meals: List<Meal>, pantry: String, onPantry: (String) -> Unit,
    level: Difficulty?, onLevel: (Difficulty?) -> Unit, open: (Meal) -> Unit
) {
    val results = remember(meals, pantry, level) { suggest(meals, pantry, level) }
    LazyColumn(modifier, contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Ne yapabilirim?", style = MaterialTheme.typography.headlineSmall)
            Text("Kayıtlı yemeklerini en az eksik malzemeden başlayarak sıralar. Miktarlar karşılaştırılmaz.",
                modifier = Modifier.padding(vertical = 8.dp))
            OutlinedTextField(pantry, onPantry, Modifier.fillMaxWidth(),
                label = { Text("Dolaptaki malzemeler") },
                placeholder = { Text("Tavuk, domates, biber") },
                supportingText = { Text("Virgülle veya yeni satırla ayır") })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Difficulty.entries.forEach {
                    FilterChip(selected = level == it, label = { Text(it.label) },
                        onClick = { onLevel(if (it == level) null else it) })
                }
            }
            if (meals.isEmpty()) Text("Önce kütüphanene malzemeleriyle bir yemek ekle.")
            else if (pantry.isNotBlank() && results.isEmpty()) Text("Eşleşen yemek bulunamadı.")
        }
        items(results, key = { it.meal.id }) { result ->
            Card(onClick = { open(result.meal) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(result.meal.draft.name, style = MaterialTheme.typography.titleLarge)
                    Text(result.meal.draft.difficulty.label + " · %" + (result.score * 100).roundToInt() + " eşleşme")
                    LinearProgressIndicator(progress = { result.score }, modifier = Modifier.fillMaxWidth())
                    Text("Var: " + result.matched.joinToString())
                    Text(if (result.missing.isEmpty()) "Tüm malzemeler var"
                        else "Eksik (${result.missing.size}): " + result.missing.joinToString(),
                        color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
