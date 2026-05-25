package uk.kulikov.macroslite.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import uk.kulikov.macroslite.domain.model.DailyTarget
import uk.kulikov.macroslite.domain.model.Meal

private fun perMealTarget(target: Int): Int = (target / 4f).toInt()

@Composable
fun MealCard(
    meal: Meal,
    entries: List<HomeMealEntry>,
    target: DailyTarget,
    onAdd: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val mealTitle = meal.name.lowercase().replaceFirstChar(Char::titlecase)
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(mealTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { /* meal-level menu placeholder */ }) {
                    Icon(Icons.Default.MoreVert, contentDescription = null)
                }
            }
            // Three-stripe meal accent (carb/protein/fat)
            Row(Modifier.fillMaxWidth().height(3.dp)) {
                Box(Modifier.weight(1f).background(MacroColors.Carbs))
                Box(Modifier.weight(1f).background(MacroColors.Protein))
                Box(Modifier.weight(1f).background(MacroColors.Fat))
            }
            Spacer(Modifier.height(8.dp))

            entries.forEach { item ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.food?.name ?: "(deleted food)", fontWeight = FontWeight.Medium)
                        Text(
                            "${item.food?.brand ?: ""}${if (item.food?.brand != null) ", " else ""}${item.entry.grams.toInt()} g",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                    Text("${item.kcal.toInt()}", fontWeight = FontWeight.Bold, color = MacroColors.Kcal)
                    IconButton(onClick = { onDelete(item.entry.id) }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "delete")
                    }
                }
            }

            // Per-meal totals bar
            val kcal = entries.sumOf { it.kcal }
            val p = entries.sumOf { it.protein }
            val f = entries.sumOf { it.fat }
            val c = entries.sumOf { it.carbs }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                MealMacro("${c.toInt()} / ${perMealTarget(target.carbsG)}", "Carbohydrate", MacroColors.Carbs)
                MealMacro("${p.toInt()} / ${perMealTarget(target.proteinG)}", "Protein", MacroColors.Protein)
                MealMacro("${f.toInt()} / ${perMealTarget(target.fatG)}", "Fat", MacroColors.Fat)
                MealMacro("${kcal.toInt()} / ${perMealTarget(target.caloriesKcal)}", "Calories", MacroColors.Kcal)
            }

            TextButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null, tint = MacroColors.Carbs)
                Spacer(Modifier.width(6.dp))
                Text("Add food", color = MacroColors.Carbs)
            }
        }
    }
}

@Composable
private fun MealMacro(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}
