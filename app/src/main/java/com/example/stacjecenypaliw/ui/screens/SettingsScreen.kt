package com.example.stacjecenypaliw.ui.screens

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stacjecenypaliw.data.AppSettings
import com.example.stacjecenypaliw.data.Fuel

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onToggleFuel: (Fuel) -> Unit,
    onShowAllFuels: (Boolean) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    alerts: @Composable () -> Unit,
    onSignOut: (() -> Unit)?,
    onBack: () -> Unit
) {
    var showLegal by rememberSaveable { mutableStateOf(false) }
    if (showLegal) {
        LegalScreen { showLegal = false }
        return
    }
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Wróć")
            }
            Text("Ustawienia", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(16.dp))

        SectionTitle("Preferowane paliwa")
        Text(
            "Mapa, lista stacji i filtry pokażą ceny wybranych paliw. Możesz zaznaczyć kilka, np. benzynę i LPG.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Fuel.values().forEach { fuel ->
            val canToggle = !settings.showAllFuels && (settings.fuels.size > 1 || fuel !in settings.fuels)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = canToggle) { onToggleFuel(fuel) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = fuel in settings.fuels,
                    onCheckedChange = null,
                    enabled = canToggle
                )
                Spacer(Modifier.width(16.dp))
                Text(fuel.label, style = MaterialTheme.typography.bodyLarge)
            }
        }
        SwitchRow(
            title = "Pokaż wszystkie paliwa",
            subtitle = "Ignoruje wybór powyżej",
            checked = settings.showAllFuels,
            onCheckedChange = onShowAllFuels
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

        SectionTitle("Wygląd")
        SwitchRow(
            title = "Kolory dynamiczne (Material You)",
            subtitle = if (dynamicSupported) {
                "Kolory dopasowane do tapety telefonu"
            } else {
                "Dostępne od Androida 12"
            },
            checked = settings.dynamicColor && dynamicSupported,
            onCheckedChange = onDynamicColor,
            enabled = dynamicSupported
        )
        Text(
            "Motyw ${settings.themeMode.label.lowercase()} • zmień w Profilu",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        alerts()
        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
        TextButton(onClick = { showLegal = true }) { Text("Regulamin i polityka prywatności") }
        if (onSignOut != null) {
            Spacer(Modifier.height(24.dp))
            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Wyloguj się", color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

@Composable
internal fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
