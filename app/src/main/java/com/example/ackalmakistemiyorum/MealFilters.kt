package com.example.ackalmakistemiyorum

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

internal data class MealFilters(
    val tags: List<String> = emptyList(),
    val difficulties: List<String> = emptyList(),
    val ingredients: List<String> = emptyList()
) {
    val count: Int get() = tags.size + difficulties.size + ingredients.size

    fun matches(meal: Meal): Boolean = with(meal.draft) {
        (difficulties.isEmpty() || difficulty.name in difficulties) &&
            this.tags.containsAll(this@MealFilters.tags) &&
            this.ingredients.containsAll(this@MealFilters.ingredients)
    }
}

private enum class FilterGroup(val label: String) {
    TAGS("Etiketler"), DIFFICULTIES("Zorluk"), INGREDIENTS("Malzemeler")
}

@Composable
internal fun FilterMenu(
    meals: List<Meal>,
    filters: MealFilters,
    enabled: Boolean,
    onChange: (MealFilters) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var group by remember { mutableStateOf<FilterGroup?>(null) }
    val tags = remember(meals) { meals.flatMap { it.draft.tags }.distinct().sorted() }
    val ingredients = remember(meals) { meals.flatMap { it.draft.ingredients }.distinct().sorted() }

    Box {
        BadgedBox(badge = {
            if (filters.count > 0) {
                Badge(Modifier.offset(x = (-6).dp, y = 6.dp)) { Text(filters.count.toString()) }
            }
        }) {
            ToolbarAction("≡", "Filtreler", enabled = enabled) {
                group = null
                expanded = true
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (group == null) {
                FilterGroup.entries.forEach { option ->
                    val count = when (option) {
                        FilterGroup.TAGS -> filters.tags.size
                        FilterGroup.DIFFICULTIES -> filters.difficulties.size
                        FilterGroup.INGREDIENTS -> filters.ingredients.size
                    }
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        trailingIcon = { Text(if (count == 0) "›" else "$count ›") },
                        onClick = { group = option }
                    )
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Filtreleri temizle") },
                    enabled = filters.count > 0,
                    onClick = { onChange(MealFilters()) }
                )
            } else {
                val current = checkNotNull(group)
                DropdownMenuItem(
                    text = { Text("‹  ${current.label}") },
                    onClick = { group = null }
                )
                val options = when (current) {
                    FilterGroup.TAGS -> (tags + filters.tags).distinct().map { it to it }
                    FilterGroup.DIFFICULTIES -> Difficulty.entries.map { it.name to it.label }
                    FilterGroup.INGREDIENTS -> (ingredients + filters.ingredients).distinct().map { it to it }
                }
                val selected = when (current) {
                    FilterGroup.TAGS -> filters.tags
                    FilterGroup.DIFFICULTIES -> filters.difficulties
                    FilterGroup.INGREDIENTS -> filters.ingredients
                }
                if (options.isEmpty()) {
                    Text("Henüz seçenek yok.", Modifier.padding(16.dp))
                }
                // DropdownMenu measures its content intrinsically. A fixed-width box gives
                // the lazy list finite constraints and supplies its intrinsic width.
                Box(Modifier.width(248.dp).heightIn(max = 248.dp)) {
                    LazyColumn {
                        items(options, key = { it.first }) { (key, label) ->
                            val checked = key in selected
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .toggleable(value = checked, role = Role.Checkbox) { checkedNow ->
                                        val next = if (checkedNow) selected + key else selected - key
                                        onChange(when (current) {
                                            FilterGroup.TAGS -> filters.copy(tags = next)
                                            FilterGroup.DIFFICULTIES -> filters.copy(difficulties = next)
                                            FilterGroup.INGREDIENTS -> filters.copy(ingredients = next)
                                        })
                                    }.padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = checked, onCheckedChange = null)
                                Text(label)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionBar(matches: Int, onRandom: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    BottomAppBar(
        actions = {
            Text(
                "$matches yemek",
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.labelLarge
            )
        },
        floatingActionButton = {
            Box {
                FloatingActionButton(
                    onClick = { expanded = true },
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text("Seç")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Rastgele seçim") },
                        enabled = matches > 0,
                        onClick = {
                            expanded = false
                            onRandom()
                        }
                    )
                }
            }
        }
    )
}
