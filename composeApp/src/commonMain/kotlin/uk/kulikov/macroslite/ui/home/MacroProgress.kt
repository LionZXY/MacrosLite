package uk.kulikov.macroslite.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun MacroBar(label: String, current: Double, target: Int, color: Color) {
    val pct = if (target > 0) (current / target).coerceIn(0.0, 1.0).toFloat() else 0f
    Column(Modifier.padding(horizontal = 6.dp)) {
        Text(label, color = color, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(
            progress = { pct },
            color = color,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        )
        Text(
            text = "${current.toInt()} / $target g",
            color = color,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

object MacroColors {
    val Carbs   = Color(0xFFE91E63)
    val Protein = Color(0xFF1E88E5)
    val Fat     = Color(0xFFFFC107)
    val Kcal    = Color(0xFF1E88E5)
}
