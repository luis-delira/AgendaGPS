package com.luisdevlandez.agendagps.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.ui.components.GirlyBackground
import com.luisdevlandez.agendagps.ui.components.GirlyButton
import com.luisdevlandez.agendagps.ui.theme.Girly
import com.luisdevlandez.agendagps.ui.theme.girlyCard

@Composable
fun LoginScreen(salon: SalonViewModel) {
    val error by salon.authError.collectAsStateWithLifecycle()
    val busy by salon.authBusy.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") } // No se guarda en ningún sitio
    var isLogin by rememberSaveable { mutableStateOf(true) }

    val canSubmit = email.isNotBlank() && password.length >= 6 && !busy
    val submit = { if (canSubmit) { if (isLogin) salon.signIn(email, password) else salon.signUp(email, password) } }

    GirlyBackground {
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).systemBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(40.dp))
            Box(
                Modifier.size(130.dp).shadow(12.dp, CircleShape, spotColor = Girly.Pink)
                    .background(Girly.PinkGradient, CircleShape).border(3.dp, Girly.GoldGradient, CircleShape),
                Alignment.Center,
            ) { Icon(Icons.Filled.AutoAwesome, null, Modifier.size(60.dp), tint = Color.White) }
            Spacer(Modifier.height(40.dp))

            Text(
                if (isLogin) "Bienvenida" else "Crear Cuenta",
                style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Girly.DeepRose,
            )
            Spacer(Modifier.height(8.dp))
            Text("Tu agenda de belleza", color = Girly.SoftText)
            Spacer(Modifier.height(32.dp))

            Column(Modifier.widthIn(max = 520.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
                LoginField(email, { email = it }, "Correo electrónico", Icons.Filled.Email, KeyboardType.Email, ImeAction.Next)
                LoginField(
                    password, { password = it }, "Contraseña (mínimo 6 caracteres)", Icons.Filled.Lock,
                    KeyboardType.Password, ImeAction.Done, submit,
                )
                if (error.isNotEmpty()) {
                    Text(error, color = Girly.Danger, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(4.dp))
                GirlyButton(
                    if (busy) "Un momento..." else if (isLogin) "Iniciar Sesión" else "Registrarse",
                    onClick = submit, enabled = canSubmit,
                )
                TextButton(onClick = { isLogin = !isLogin; salon.clearAuthError() }) {
                    Text(if (isLogin) "¿No tienes cuenta? Regístrate aquí" else "¿Ya tienes cuenta? Inicia sesión", color = Girly.DeepRose)
                }
            }
        }
    }
}

@Composable
private fun LoginField(
    value: String, onChange: (String) -> Unit, hint: String, icon: ImageVector,
    type: KeyboardType, action: ImeAction, onDone: () -> Unit = {},
) {
    Row(Modifier.girlyCard(14.dp)) {
        TextField(
            value, onChange, Modifier.weight(1f),
            placeholder = { Text(hint, color = Girly.SoftText.copy(alpha = 0.7f)) },
            leadingIcon = { Icon(icon, null, tint = Girly.Pink) },
            singleLine = true,
            visualTransformation = if (type == KeyboardType.Password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = action, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            ),
        )
    }
}
