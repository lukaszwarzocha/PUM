package com.example.stacjecenypaliw.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.stacjecenypaliw.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.stacjecenypaliw.AuthState
import com.example.stacjecenypaliw.util.Validators

@Composable
fun LoginScreen(
    state: AuthState,
    enabled: Boolean,
    onLogin: (String, String) -> Unit,
    onReset: (String) -> Unit,
    onGuest: () -> Unit,
    onDemo: () -> Unit,
    onRegister: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    var reset by rememberSaveable { mutableStateOf(false) }
    if (reset) {
        AlertDialog(
            onDismissRequest = { reset = false },
            title = { Text("Zmień hasło") },
            text = {
                OutlinedTextField(
                    value = email, onValueChange = { email = it }, singleLine = true,
                    label = { Text("E-mail") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
            },
            confirmButton = {
                TextButton(enabled = Validators.isValidEmail(email), onClick = {
                    reset = false
                    submitted = false
                    onReset(email.trim())
                }) { Text("Wyślij link") }
            },
            dismissButton = { TextButton(onClick = { reset = false }) { Text("Anuluj") } }
        )
    }

    val emailError =
        if (submitted && !Validators.isValidEmail(email)) "Podaj poprawny adres e-mail" else null
    val passwordError = if (submitted && password.isBlank()) "Podaj hasło" else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Icon(Icons.Default.Place, null, Modifier.padding(18.dp).size(36.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (enabled) "Zaloguj się" else stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (enabled) "Ceny paliw na stacjach w całej Polsce, aktualizowane przez kierowców."
            else "Znajdź stację w okolicy lub wyszukaj miasto. Porównaj ceny benzyny, diesla i LPG.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))

        if (!enabled) {
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Tryb lokalny", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Mapa pokazuje stacje z OpenStreetMap. Ceny i oceny są przykładowe. Konta wymagają połączenia z bazą aplikacji.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Button(onClick = onGuest, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Text("Przeglądaj mapę bez konta", maxLines = 1)
            }
            if (com.example.stacjecenypaliw.BuildConfig.DEBUG) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onDemo, modifier = Modifier.fillMaxWidth()) {
                    Text("Profil testowy kierowcy")
                }
                Text("Dane profilu testowego zapisują się tylko na tym urządzeniu.", style = MaterialTheme.typography.bodySmall)
            }
            return@Column
        }

        OutlinedTextField(
            enabled = !state.busy,
            value = email,
            onValueChange = { email = it },
            label = { Text("E-mail") },
            singleLine = true,
            isError = emailError != null,
            supportingText = { emailError?.let { Text(it) } },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            enabled = !state.busy,
            value = password,
            onValueChange = { password = it },
            label = { Text("Hasło") },
            singleLine = true,
            isError = passwordError != null,
            supportingText = { passwordError?.let { Text(it) } },
            visualTransformation = if (showPassword) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                TextButton(onClick = { showPassword = !showPassword }) {
                    Text(if (showPassword) "Ukryj" else "Pokaż")
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(
            enabled = !state.busy,
            onClick = { reset = true },
            modifier = Modifier.align(Alignment.End)
        ) { Text("Nie pamiętam hasła") }
        AuthMessage(state)
        Spacer(Modifier.height(12.dp))

        Button(
            enabled = !state.busy,
            onClick = {
                submitted = true
                if (Validators.isValidEmail(email) && password.isNotBlank()) {
                    onLogin(email.trim(), password)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text(if (state.busy) "Łączenie…" else "Zaloguj się")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onGuest,
            enabled = !state.busy,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Przeglądaj mapę bez konta", maxLines = 1)
        }
        Spacer(Modifier.height(16.dp))
        TextButton(enabled = !state.busy, onClick = onRegister,
            modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Zarejestruj się") }
    }
}

@Composable
private fun AuthMessage(state: AuthState) {
    val message = state.error ?: state.notice ?: return
    Text(
        message, style = MaterialTheme.typography.bodySmall,
        color = if (state.error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
    )
}

@Composable
fun RegisterScreen(
    state: AuthState,
    onRegister: (String, String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(enabled = state.busy) {}
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var accepted by rememberSaveable { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    val usernameError = if (submitted) Validators.usernameError(username) else null
    val emailError =
        if (submitted && !Validators.isValidEmail(email)) "Podaj poprawny adres e-mail" else null
    val passwordError = if (submitted) Validators.passwordError(password) else null
    val repeatError =
        if (submitted && repeat != password) "Hasła muszą być takie same" else null
    val termsError = submitted && !accepted

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        IconButton(enabled = !state.busy, onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Wróć")
        }
        Text("Załóż konto", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Konto jest potrzebne, żeby dodawać ceny, oceniać stacje i zapisywać statystyki.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            enabled = !state.busy,
            value = username,
            onValueChange = { username = it },
            label = { Text("Nazwa użytkownika") },
            singleLine = true,
            isError = usernameError != null,
            supportingText = { usernameError?.let { Text(it) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            enabled = !state.busy,
            value = email,
            onValueChange = { email = it },
            label = { Text("E-mail") },
            singleLine = true,
            isError = emailError != null,
            supportingText = { emailError?.let { Text(it) } },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            enabled = !state.busy,
            value = password,
            onValueChange = { password = it },
            label = { Text("Hasło") },
            singleLine = true,
            isError = passwordError != null,
            supportingText = {
                Text(passwordError ?: "Co najmniej 8 znaków, w tym cyfra.")
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { showPassword = !showPassword }) {
                    Text(if (showPassword) "Ukryj" else "Pokaż")
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            enabled = !state.busy,
            value = repeat,
            onValueChange = { repeat = it },
            label = { Text("Powtórz hasło") },
            singleLine = true,
            isError = repeatError != null,
            supportingText = { repeatError?.let { Text(it) } },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { showPassword = !showPassword }) {
                    Text(if (showPassword) "Ukryj" else "Pokaż")
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { accepted = !accepted }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = accepted, onCheckedChange = null)
            Spacer(Modifier.padding(start = 12.dp))
            Text(
                "Akceptuję regulamin i politykę prywatności.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (termsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        AuthMessage(state)
        Spacer(Modifier.height(16.dp))
        Button(
            enabled = !state.busy,
            onClick = {
                submitted = true
                val valid = Validators.usernameError(username) == null &&
                    Validators.isValidEmail(email) &&
                    Validators.passwordError(password) == null &&
                    repeat == password &&
                    accepted
                if (valid) onRegister(username.trim(), email.trim(), password)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text(if (state.busy) "Tworzenie konta…" else "Załóż konto")
        }
        TextButton(onClick = onBack, enabled = !state.busy, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Wróć do logowania", maxLines = 1)
        }
        Spacer(Modifier.height(12.dp))
    }
}
