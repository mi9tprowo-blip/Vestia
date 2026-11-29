package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.onGoogleSignInClicked
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.EditorialItalicStyle
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster

@Composable
fun LoginScreen(
    onAuthSuccess: () -> Unit,
    onEnterPreviewMode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var isAutoSigningIn by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPreviewCodeBox by remember { mutableStateOf(false) }
    var previewCode by remember { mutableStateOf("") }
    var previewCodeError by remember { mutableStateOf<String?>(null) }

    // Silent auto sign-in check on startup (separate GetGoogleIdOption request)
    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isAutoSigningIn = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isAutoSigningIn = false
            },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(OpticalWhite, WarmAlabaster, ChampagneMist)
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Bespoke Didone Monogram Emblem
            VestiaMonogramCrest(modifier = Modifier.size(84.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "VESTIA",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "ATELIER DIGITALE PRIVATO",
                    style = MaterialTheme.typography.labelMedium,
                    color = TuscanBronze
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Il guardaroba intelligente che valorizza fibre nobili, armonia cromatica CIELAB e cura sartoriale quotidiana.",
                    style = EditorialItalicStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            // Editorial Pillar Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = OpticalWhite,
                border = BorderStroke(1.dp, PaleGoldHairline)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AtelierFeatureRow(
                        icon = Icons.Outlined.CloudSync,
                        title = "Accesso Google & Armadio sul Dispositivo",
                        subtitle = "Autenticazione rapida con Google. Tutti i capi e le foto restano salvati localmente sul telefono, anche oltre 100 capi."
                    )
                    HorizontalDivider(color = PaleGoldHairline, thickness = 0.8.dp)
                    AtelierFeatureRow(
                        icon = Icons.Outlined.NotificationsActive,
                        title = "Carosello Outfit & Manichino a Strati",
                        subtitle = "Scorra i capi divisi per categoria e li indossi sul manichino con sovrapposizione realistica."
                    )
                    HorizontalDivider(color = PaleGoldHairline, thickness = 0.8.dp)
                    AtelierFeatureRow(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "Scontorno ML Kit & Personal Stylist AI",
                        subtitle = "Scatta o carica una foto per scontornare il capo sul dispositivo e generare abbinamenti armoniosi."
                    )
                }
            }

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Mandatory visible interactive Google Sign-In button
            Button(
                onClick = {
                    errorMessage = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = {
                            isLoading = false
                        }
                    )
                },
                enabled = !isLoading && !isAutoSigningIn,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArchitecturalInk,
                    contentColor = OpticalWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isLoading || isAutoSigningIn) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = ChampagneGold,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (isAutoSigningIn) "VERIFICA SESSIONE..." else "ACCESSO IN CORSO...",
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = ChampagneGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "ACCEDI CON GOOGLE",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.6.sp
                        )
                    )
                }
            }

            // Alternative local test access: Modalita Provvisoria (PIN 0000)
            OutlinedButton(
                onClick = {
                    showPreviewCodeBox = !showPreviewCodeBox
                    previewCodeError = null
                },
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, TuscanBronze),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("toggle_preview_mode_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.LockOpen,
                    contentDescription = null,
                    tint = TuscanBronze,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "MODALITA PROVVISORIA (TEST)",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArchitecturalInk
                )
            }

            if (showPreviewCodeBox) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = OpticalWhite,
                    border = BorderStroke(1.dp, ChampagneGold)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ACCESSO PROVVISORIO LOCALE",
                            style = MaterialTheme.typography.labelMedium,
                            color = TuscanBronze
                        )
                        Text(
                            text = "Inserisca il codice 0000 per testare subito Armadio, Camerino, Stylist AI e Notifiche in locale (senza sincronizzazione cloud).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = previewCode,
                            onValueChange = { input ->
                                previewCode = input.filter { it.isDigit() }.take(4)
                                previewCodeError = null
                            },
                            label = { Text("Codice di accesso (0000)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_code_input")
                        )
                        if (previewCodeError != null) {
                            Text(
                                text = previewCodeError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Button(
                            onClick = {
                                if (previewCode == "0000") {
                                    previewCodeError = null
                                    onEnterPreviewMode()
                                } else {
                                    previewCodeError = "Codice non valido. Inserisca 0000 per entrare in Modalita Provvisoria."
                                }
                            },
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TuscanBronze,
                                contentColor = OpticalWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("confirm_preview_code_button")
                        ) {
                            Text(
                                text = "ACCEDI CON CODICE",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            Text(
                text = "Acceda con il suo Account Google per personalizzare il profilo. Tutti i vestiti e le foto restano salvati in locale sul dispositivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }
}

@Composable
private fun AtelierFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TuscanBronze,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun VestiaMonogramCrest(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // Obsidian diamond medallion
        val outerDiamond = Path().apply {
            moveTo(cx, 2f)
            lineTo(w - 2f, cy)
            lineTo(cx, h - 2f)
            lineTo(2f, cy)
            close()
        }
        drawPath(path = outerDiamond, color = ArchitecturalInk)
        drawPath(path = outerDiamond, color = ChampagneGold, style = Stroke(width = 2.2f))

        // Inner hairline gold frame
        val inset = w * 0.10f
        val innerDiamond = Path().apply {
            moveTo(cx, inset)
            lineTo(w - inset, cy)
            lineTo(cx, h - inset)
            lineTo(inset, cy)
            close()
        }
        drawPath(path = innerDiamond, color = TuscanBronze, style = Stroke(width = 1.0f))

        // Sculpted Didone V monogram
        val vPath = Path().apply {
            moveTo(w * 0.34f, h * 0.35f)
            lineTo(w * 0.43f, h * 0.35f)
            lineTo(cx + w * 0.01f, h * 0.62f)
            lineTo(w * 0.59f, h * 0.35f)
            lineTo(w * 0.66f, h * 0.35f)
            lineTo(cx + w * 0.02f, h * 0.71f)
            lineTo(cx - w * 0.03f, h * 0.71f)
            close()
        }
        drawPath(path = vPath, color = ChampagneGold)
        // Hairline top serifs
        drawLine(
            color = ChampagneGold,
            start = Offset(w * 0.31f, h * 0.355f),
            end = Offset(w * 0.45f, h * 0.355f),
            strokeWidth = 2.0f
        )
        drawLine(
            color = ChampagneGold,
            start = Offset(w * 0.56f, h * 0.355f),
            end = Offset(w * 0.69f, h * 0.355f),
            strokeWidth = 2.0f
        )
    }
}
