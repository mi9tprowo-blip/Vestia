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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ShoppingVerdict
import com.example.model.ShoppingVerdictLevel
import com.example.model.StylistMessage
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.CoutureCrimson
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster

private val QuickPrompts = listOf(
    "Consigliami un look per oggi",
    "Analisi lacune del mio armadio",
    "Abbinamento formale per cena",
    "Come valorizzare la mia armocromia"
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
                    photoDecodeError = "Impossibile leggere la foto selezionata. Riprovi con un'altra immagine."
                }
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top In-Store Verdict Action Ribbon
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ChampagneMist,
            border = BorderStroke(0.8.dp, PaleGoldHairline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ATELIER PERSONAL STYLIST",
                        style = MaterialTheme.typography.labelSmall,
                        color = TuscanBronze
                    )
                    Text(
                        text = "Consulenza sartoriale e verdetto in negozio",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArchitecturalInk
                    )
                }
                OutlinedButton(
                    onClick = {
                        shoppingPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, TuscanBronze),
                    modifier = Modifier.testTag("in_store_verdict_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = "Valuta capo in negozio",
                        tint = TuscanBronze,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("VERDETTO", style = MaterialTheme.typography.labelSmall, color = ArchitecturalInk)
                }
            }
        }

        // Conversation Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                StylistMessageBubble(message = msg)
            }

            val activeError = photoDecodeError ?: errorMessage
            if (activeError != null) {
                item(key = "stylist_error_banner") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = activeError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Quick Sartorial Prompts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickPrompts.forEach { prompt ->
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = WarmAlabaster,
                    border = BorderStroke(1.dp, PaleGoldHairline),
                    onClick = { if (!isLoading) onSendMessage(prompt) }
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = ArchitecturalInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = PaleGoldHairline)

        // Input Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(OpticalWhite)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Chieda al suo Personal Stylist...") },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier
                    .weight(1f)
                    .testTag("stylist_message_input")
            )
            val canSend = inputText.isNotBlank() && !isLoading
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                border = if (canSend) null else BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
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
                            color = MaterialTheme.colorScheme.secondary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Invia messaggio",
                            tint = if (canSend) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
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
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start
    ) {
        if (message.verdict != null) {
            ShoppingVerdictCard(verdict = message.verdict)
        } else {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (message.fromUser) ArchitecturalInk else OpticalWhite,
                border = if (message.fromUser) null else BorderStroke(1.dp, PaleGoldHairline),
                modifier = Modifier.fillMaxWidth(0.92f)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!message.fromUser) {
                        Text(
                            text = "VESTIA STYLIST",
                            style = MaterialTheme.typography.labelSmall,
                            color = TuscanBronze
                        )
                    }
                    if (message.text.isBlank() && message.isStreaming) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = TuscanBronze,
                                strokeWidth = 1.8.dp
                            )
                            Text(
                                text = "Elaborazione consulenza sartoriale...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (message.fromUser) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = OpticalWhite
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
                            .padding(top = 7.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(TuscanBronze)
                    )
                    Text(
                        text = content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ArchitecturalInk
                    )
                }
            } else {
                Text(
                    text = trimmed,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ArchitecturalInk
                )
            }
        }
    }
}

@Composable
private fun ShoppingVerdictCard(verdict: ShoppingVerdict) {
    val badgeColor = when (verdict.level) {
        ShoppingVerdictLevel.CONSIGLIATO -> AtelierSage
        ShoppingVerdictLevel.DA_VALUTARE -> TuscanBronze
        ShoppingVerdictLevel.NON_NECESSARIO -> CoutureCrimson
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = ChampagneMist,
        border = BorderStroke(1.2.dp, badgeColor.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = badgeColor
                ) {
                    Text(
                        text = verdict.level.labelIt,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = OpticalWhite,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "ARMONIA ${verdict.harmonyScore}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
            }

            Text(
                text = verdict.title,
                style = MaterialTheme.typography.headlineSmall,
                color = ArchitecturalInk
            )
            Text(
                text = verdict.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = ArchitecturalInk
            )

            if (verdict.pairings.isNotEmpty()) {
                HorizontalDivider(color = PaleGoldHairline)
                Text(
                    text = "ABBINAMENTI DAL SUO ARMADIO",
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
                verdict.pairings.forEach { pairing ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(TuscanBronze)
                        )
                        Text(
                            text = pairing,
                            style = MaterialTheme.typography.bodySmall,
                            color = ArchitecturalInk
                        )
                    }
                }
            }
        }
    }
}
