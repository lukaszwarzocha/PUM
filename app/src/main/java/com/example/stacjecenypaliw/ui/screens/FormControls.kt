package com.example.stacjecenypaliw.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp

@Composable
internal fun BackTitle(title: String, back: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Wróć") }
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoiceGroup(options: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options()
    }
}

// Nie dzielimy napisów przy dużej czcionce. Gdy brakuje miejsca, przyciski stają jeden pod drugim.
@Composable
internal fun ActionPair(
    first: String, onFirst: () -> Unit, second: String, onSecond: () -> Unit,
    enabled: Boolean = true, outlined: Boolean = false
) {
    val type = MaterialTheme.typography.labelLarge
    val measure = rememberTextMeasurer()
    val width = with(LocalDensity.current) {
        maxOf(measure.measure(first, type).size.width, measure.measure(second, type).size.width).toDp()
    }
    val space = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
    @Composable fun actions(mod: Modifier) {
        if (outlined) OutlinedButton(onClick = onFirst, enabled = enabled, modifier = mod, contentPadding = space) {
            Text(first, maxLines = 1)
        } else Button(onClick = onFirst, enabled = enabled, modifier = mod, contentPadding = space) {
            Text(first, maxLines = 1)
        }
        OutlinedButton(onClick = onSecond, enabled = enabled, modifier = mod, contentPadding = space) {
            Text(second, maxLines = 1)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= (width + 26.dp) * 2 + 8.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions(Modifier.weight(1f)) }
        } else {
            Column { actions(Modifier.fillMaxWidth()) }
        }
    }
}
