package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ShoppingVerdict
import com.example.model.ShoppingVerdictLevel
import com.example.model.StylistMessage
import com.example.ui.components.HarmonyMeterBar
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.CoutureCrimson
import com.example.ui.theme.EditorialItalicStyle

private val QuickPrompts = listOf(
    "Look oggi",
    "Cosa manca?",
    "Per stasera",
    "Colori"
)

@Composable
fun StylistScreen(
    messages: List<StylistMessage>,
    isLoading: Boolean,
    errorMessage: String?,
    onSendMessage: (String) -> Unit,
    onEvaluateInStorePhoto: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme
    var inputText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var photoDecodeError by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val shoppingPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                photoDecodeError = null
                val bitmap = com.example.ui.util.loadBitmapFromUriAsync(context, uri)
                if (bitmap != null) {
                    onEvaluateInStorePhoto(bitmap)
                } else {
                    photoDecodeError = "Impossibile leggere la foto."
                }
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        // Serene Atelier Concierge Header Strip
        Column(modifier = Modifier.background(colorScheme.surface)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Stylist",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = "Consulenza e acquisti",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        shoppingPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, colorScheme.secondary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("in_store_verdict_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = "Valuta capo in negozio",
                        tint = colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Valuta", style = MaterialTheme.typography.labelMedium, color = colorScheme.onSurface)
                }
            }
            HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.7f), thickness = 0.6.dp)
        }

        // Conversation Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                StylistMessageBubble(message = msg)
            }

            val activeError = photoDecodeError ?: errorMessage
            if (activeError != null) {
                item(key = "stylist_error_banner") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.error.copy(alpha = 0.08f),
                        border = BorderStroke(0.8.dp, colorScheme.error.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = activeError,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.error,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Quick Sartorial Prompts (capsule pills)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickPrompts.forEach { prompt ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colorScheme.surface,
                    border = BorderStroke(0.7.dp, colorScheme.outline),
                    onClick = { if (!isLoading) onSendMessage(prompt) }
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }

        // Minimalist Pill Input Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorScheme.surface)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        "Scrivi allo stylist...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colorScheme.background,
                    unfocusedContainerColor = colorScheme.surfaceVariant,
                    focusedBorderColor = colorScheme.secondary,
                    unfocusedBorderColor = Color.Transparent,
                    cursorColor = colorScheme.secondary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("stylist_message_input")
            )
            val canSend = inputText.isNotBlank() && !isLoading
            Surface(
                shape = CircleShape,
                color = if (canSend) colorScheme.primary else colorScheme.surfaceVariant,
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = {
                        val toSend = inputText
                        inputText = ""
                        onSendMessage(toSend)
                    },
                    enabled = canSend,
                    modifier = Modifier.testTag("stylist_send_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = colorScheme.secondary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Invia messaggio",
                            tint = if (canSend) {
                                colorScheme.onPrimary
                            } else {
                                colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StylistMessageBubble(message: StylistMessage) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start
    ) {
        if (message.verdict != null) {
            ShoppingVerdictCard(verdict = message.verdict)
        } else {
            val bubbleShape = if (message.fromUser) {
                RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp)
            } else {
                RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
            }
            Surface(
                shape = bubbleShape,
                color = if (message.fromUser) colorScheme.primary else colorScheme.surface,
                border = if (message.fromUser) null else BorderStroke(0.6.dp, colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(0.90f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!message.fromUser) {
                        Text(
                            text = "VESTIA STYLIST",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.secondary
                        )
                    }
                    if (message.text.isBlank() && message.isStreaming) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = colorScheme.secondary,
                                strokeWidth = 1.8.dp
                            )
                            Text(
                                text = "Elaborazione consulenza sartoriale...",
                                style = EditorialItalicStyle,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (message.fromUser) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onPrimary
                        )
                    } else {
                        EditorialFormattedText(text = message.text)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialFormattedText(text: String) {
    val colorScheme = MaterialTheme.colorScheme
    val lines = remember(text) { text.lines().filter { it.isNotBlank() } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("- ") || trimmed.startsWith("• ")) {
                val content = trimmed.removePrefix("- ").removePrefix("• ").trim()
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(colorScheme.secondary)
                    )
                    Text(
                        text = content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurface
                    )
                }
            } else {
                Text(
                    text = trimmed,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ShoppingVerdictCard(verdict: ShoppingVerdict) {
    val colorScheme = MaterialTheme.colorScheme
    val badgeColor = when (verdict.level) {
        ShoppingVerdictLevel.CONSIGLIATO -> AtelierSage
        ShoppingVerdictLevel.DA_VALUTARE -> colorScheme.secondary
        ShoppingVerdictLevel.NON_NECESSARIO -> CoutureCrimson
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.primaryContainer,
        border = BorderStroke(0.9.dp, badgeColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeColor
                ) {
                    Text(
                        text = verdict.level.labelIt,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "ARMONIA ${verdict.harmonyScore}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.secondary
                )
            }

            HarmonyMeterBar(score = verdict.harmonyScore, height = 3.dp)

            Text(
                text = verdict.title,
                style = MaterialTheme.typography.headlineSmall,
                color = colorScheme.onPrimaryContainer
            )
            Text(
                text = verdict.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onPrimaryContainer
            )

            if (verdict.pairings.isNotEmpty()) {
                HorizontalDivider(color = colorScheme.outline, thickness = 0.7.dp)
                Text(
                    text = "ABBINAMENTI DAL SUO ARMADIO",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.secondary
                )
                verdict.pairings.forEach { pairing ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(4.5.dp)
                                .clip(CircleShape)
                                .background(colorScheme.secondary)
                        )
                        Text(
                            text = pairing,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}
