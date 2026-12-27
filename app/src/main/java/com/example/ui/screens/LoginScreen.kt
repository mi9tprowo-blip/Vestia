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
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.ui.components.PrivacyPolicySheetContent
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EditorialItalicStyle
import com.example.ui.theme.TuscanBronze

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val colorScheme = MaterialTheme.colorScheme

    var isLoading by remember { mutableStateOf(false) }
    var isAutoSigningIn by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPrivacySheet by remember { mutableStateOf(false) }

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
                    colors = listOf(
                        colorScheme.surface,
                        colorScheme.background,
                        colorScheme.primaryContainer
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Bespoke Didone Monogram Emblem
            VestiaMonogramCrest(modifier = Modifier.size(88.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "VESTIA",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 40.sp,
                        letterSpacing = 6.sp
                    ),
                    color = colorScheme.onBackground
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(
                        modifier = Modifier.width(24.dp),
                        color = colorScheme.tertiary,
                        thickness = 0.8.dp
                    )
                    Text(
                        text = "Atelier digitale",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.secondary
                    )
                    HorizontalDivider(
                        modifier = Modifier.width(24.dp),
                        color = colorScheme.tertiary,
                        thickness = 0.8.dp
                    )
                }
                Text(
                    text = "Il tuo armadio, ordinato e intelligente.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // Open editorial pillar list framed by hairline rules (minimal copy)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HorizontalDivider(color = colorScheme.outline, thickness = 0.75.dp)
                AtelierFeatureRow(
                    icon = Icons.Outlined.CloudSync,
                    title = "Armadio privato",
                    subtitle = "Foto e capi solo sul telefono."
                )
                HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.65f), thickness = 0.6.dp)
                AtelierFeatureRow(
                    icon = Icons.Outlined.Checkroom,
                    title = "Camerino 3D",
                    subtitle = "Abbina capi per categoria."
                )
                HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.65f), thickness = 0.6.dp)
                AtelierFeatureRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "Stylist AI",
                    subtitle = "Scontorno rapido e consigli."
                )
                HorizontalDivider(color = colorScheme.outline, thickness = 0.75.dp)
            }

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = colorScheme.error.copy(alpha = 0.08f),
                    border = BorderStroke(0.8.dp, colorScheme.error.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Sole production authentication gate: Google Sign-In via Credential Manager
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
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading || isAutoSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (isAutoSigningIn) "Verifica..." else "Accesso...",
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Accedi con Google",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                TextButton(
                    onClick = { showPrivacySheet = true },
                    modifier = Modifier.testTag("login_privacy_policy_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Policy,
                        contentDescription = null,
                        tint = colorScheme.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Privacy e sicurezza",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.secondary
                    )
                }
            }
        }
    }

    if (showPrivacySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPrivacySheet = false },
            sheetState = sheetState,
            containerColor = colorScheme.surface
        ) {
            PrivacyPolicySheetContent()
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
