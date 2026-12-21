package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.SupportedAtelierCities
import com.example.domain.ColorHarmonyEngine
import com.example.model.ArmocromiaSeason
import com.example.model.AtelierNotification
import com.example.model.BodySilhouette
import com.example.model.MannequinModel
import com.example.model.NotificationKind
import com.example.model.UiState
import com.example.model.UserStyleProfile
import com.example.notifications.VestiaNotificationManager
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster

private val ReminderHours = listOf(7, 8, 9, 10, 20)

@Composable
fun AtelierSettingsScreen(
    userEmail: String?,
    userDisplayName: String,
    isPreviewMode: Boolean,
    profileState: UiState<UserStyleProfile?>,
    notificationsState: UiState<List<AtelierNotification>>,
    onUpdateSeason: (ArmocromiaSeason) -> Unit,
    onUpdateSilhouette: (BodySilhouette) -> Unit,
    onUpdateMannequin: (MannequinModel) -> Unit,
    onUpdateCity: (String) -> Unit,
    onUpdateDailyReminder: (enabled: Boolean, hour: Int, minute: Int, city: String) -> Unit,
    onUpdateFiberRestAlerts: (enabled: Boolean) -> Unit,
    onSendTestNotification: (title: String, body: String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    backupInProgress: Boolean,
    accountDeleting: Boolean,
    onExportBackupZip: (Uri) -> Unit,
    onImportBackupZip: (Uri) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val profile = (profileState as? UiState.Success)?.data
    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()

    var hasNotifPermission by remember {
        mutableStateOf(VestiaNotificationManager.hasNotificationPermission(context))
    }
    var showDeleteAccountDialog by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showAllNotifications by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = VestiaNotificationManager.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    // Zero-permission Android Storage Access Framework (SAF) ZIP Backup & Restore
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportBackupZip(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackupZip(uri)
    }

    val currentSeason = ArmocromiaSeason.fromRaw(profile?.season)
    val currentSilhouette = BodySilhouette.fromRaw(profile?.silhouette)
    val currentMannequin = MannequinModel.fromRaw(profile?.mannequinModel)
    val currentCity = profile?.city ?: "Milano"
    val dailyEnabled = profile?.dailyReminderEnabled ?: true
    val dailyHour = profile?.dailyReminderHour ?: 8
    val fiberRestEnabled = profile?.fiberRestAlertsEnabled ?: true

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Account & Cloud Sync Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = OpticalWhite,
                border = BorderStroke(1.dp, PaleGoldHairline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(ArchitecturalInk),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = userDisplayName.firstOrNull()?.uppercase() ?: "V",
                                style = MaterialTheme.typography.headlineSmall,
                                color = ChampagneGold
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = ArchitecturalInk
                            )
                            if (!userEmail.isNullOrBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(6.dp),
                        color = AtelierSage.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, AtelierSage.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDone,
                                contentDescription = "Account Google sincronizzato",
                                tint = AtelierSage,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isPreviewMode) {
                                    "Modalità locale attiva. I capi e le foto restano salvati in privato su questo dispositivo."
                                } else {
                                    "Account Google connesso. I capi e le foto restano salvati privatamente sul dispositivo per prestazioni istantanee."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, PaleGoldHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            tint = ArchitecturalInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DISCONNETTI ACCOUNT GOOGLE",
                            style = MaterialTheme.typography.labelMedium,
                            color = ArchitecturalInk
                        )
                    }
                }
            }
        }

        // Local Wardrobe ZIP Backup & Restore (SAF Zero-Permission)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("local_backup_card"),
                shape = RoundedCornerShape(8.dp),
                color = OpticalWhite,
                border = BorderStroke(1.dp, PaleGoldHairline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "BACKUP & PORTABILITA ARMADIO LOCALE",
                        style = MaterialTheme.typography.labelMedium,
                        color = TuscanBronze
                    )
                    Text(
                        text = "Esporti tutto il guardaroba locale (capi, foto scontornate e calendario) in un archivio .zip da conservare su Google Drive o trasferire su un nuovo dispositivo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (backupInProgress) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = TuscanBronze,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Elaborazione archivio ZIP in corso...",
                                style = MaterialTheme.typography.labelSmall,
                                color = ArchitecturalInk
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { exportBackupLauncher.launch("vestia_backup_armadio.zip") },
                            enabled = !backupInProgress,
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArchitecturalInk,
                                contentColor = OpticalWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_backup_zip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudUpload,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ESPORTA ZIP", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                importBackupLauncher.launch(
                                    arrayOf("application/zip", "application/octet-stream")
                                )
                            },
                            enabled = !backupInProgress,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, TuscanBronze),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_backup_zip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = null,
                                tint = TuscanBronze,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("RIPRISTINA", style = MaterialTheme.typography.labelSmall, color = ArchitecturalInk)
                        }
                    }
                }
            }
        }

        // Notifications & Reminders Control Center
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = ChampagneMist,
                border = BorderStroke(1.dp, PaleGoldHairline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "NOTIFICHE ANDROID & ATELIER CARE",
                        style = MaterialTheme.typography.labelMedium,
                        color = TuscanBronze
                    )

                    // Android 13+ Runtime Permission Banner
                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(6.dp),
                            color = OpticalWhite,
                            border = BorderStroke(1.dp, ChampagneGold)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsOff,
                                        contentDescription = null,
                                        tint = TuscanBronze,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Autorizzi le notifiche di sistema per ricevere il Look del Giorno e gli avvisi di riposo fibre.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Button(
                                    onClick = {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    shape = RoundedCornerShape(4.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ArchitecturalInk),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("request_notifications_button")
                                ) {
                                    Text("ABILITA NOTIFICHE ANDROID", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    // Daily Look Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Promemoria Look del Giorno", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Notifica giornaliera alle ${String.format(java.util.Locale.ITALY, "%02d:00", dailyHour)} per $currentCity",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = dailyEnabled,
                            onCheckedChange = { checked ->
                                onUpdateDailyReminder(checked, dailyHour, 0, currentCity)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = OpticalWhite,
                                checkedTrackColor = ArchitecturalInk
                            ),
                            modifier = Modifier.testTag("daily_reminder_switch")
                        )
                    }

                    if (dailyEnabled) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReminderHours.forEach { hour ->
                                FilterChip(
                                    selected = dailyHour == hour,
                                    onClick = { onUpdateDailyReminder(true, hour, 0, currentCity) },
                                    label = { Text("%02d:00".format(hour), style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ArchitecturalInk,
                                        selectedLabelColor = OpticalWhite,
                                        containerColor = OpticalWhite
                                    )
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = PaleGoldHairline)

                    // Fiber Rest Alerts Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Avvisi Riposo Fibre Nobili", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Notifica automatica al termine del ciclo 48h (Cashmere/Lana) o 24h (Seta/Lino).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = fiberRestEnabled,
                            onCheckedChange = onUpdateFiberRestAlerts,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = OpticalWhite,
                                checkedTrackColor = ArchitecturalInk
                            ),
                            modifier = Modifier.testTag("fiber_rest_switch")
                        )
                    }

                    Button(
                        onClick = {
                            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSendTestNotification(
                                    "Vestia — Look del Giorno ($currentCity)",
                                    "Il suo abbinamento sartoriale e pronto nell'atelier digitale."
                                )
                            }
                        },
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArchitecturalInk,
                            contentColor = OpticalWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("send_test_notification_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("INVIA NOTIFICA DI PROVA", style = MaterialTheme.typography.labelMedium)
                    }

                    Text(
                        text = "Nota Push Cloud: le notifiche schedulate locali e il registro cloud Firestore sono attivi subito; per campagne push remote server-side e possibile aggiungere Firebase Cloud Messaging dalla Firebase Console.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Style Profile & Armocromia Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = OpticalWhite,
                border = BorderStroke(1.dp, PaleGoldHairline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "PROFILO STILE & ARMOCROMIA",
                        style = MaterialTheme.typography.labelMedium,
                        color = TuscanBronze
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArmocromiaSeason.entries.forEach { season ->
                            FilterChip(
                                selected = currentSeason == season,
                                onClick = { onUpdateSeason(season) },
                                label = { Text(season.labelIt, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ArchitecturalInk,
                                    selectedLabelColor = OpticalWhite,
                                    containerColor = WarmAlabaster
                                )
                            )
                        }
                    }

                    // Armocromia Palette Preview Strip
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        currentSeason.paletteHexes.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(ColorHarmonyEngine.parseHexColor(hex))
                                    .border(1.dp, PaleGoldHairline, CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = currentSeason.subtitleIt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(color = PaleGoldHairline)

                    Text("SILHOUETTE & MANICHINO", style = MaterialTheme.typography.labelSmall, color = TuscanBronze)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BodySilhouette.entries.forEach { sil ->
                            FilterChip(
                                selected = currentSilhouette == sil,
                                onClick = { onUpdateSilhouette(sil) },
                                label = { Text(sil.labelIt, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TuscanBronze,
                                    selectedLabelColor = OpticalWhite,
                                    containerColor = WarmAlabaster
                                )
                            )
                        }
                        MannequinModel.entries.forEach { model ->
                            FilterChip(
                                selected = currentMannequin == model,
                                onClick = { onUpdateMannequin(model) },
                                label = { Text(model.labelIt, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ArchitecturalInk,
                                    selectedLabelColor = OpticalWhite,
                                    containerColor = WarmAlabaster
                                )
                            )
                        }
                    }

                    HorizontalDivider(color = PaleGoldHairline)

                    Text("CITTA METEO (OPEN-METEO LIVE)", style = MaterialTheme.typography.labelSmall, color = TuscanBronze)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SupportedAtelierCities.forEach { city ->
                            FilterChip(
                                selected = currentCity.equals(city.name, ignoreCase = true),
                                onClick = { onUpdateCity(city.name) },
                                label = { Text(city.name, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ArchitecturalInk,
                                    selectedLabelColor = OpticalWhite,
                                    containerColor = WarmAlabaster
                                )
                            )
                        }
                    }
                }
            }
        }

        // Cloud Notification History
        item {
            Text(
                text = "REGISTRO NOTIFICHE (${notifications.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        when {
            notificationsState is UiState.Loading -> {
                item(key = "notif_loading") {
                    Text(
                        text = "Caricamento registro notifiche...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
            notificationsState is UiState.Error -> {
                item(key = "notif_error") {
                    Text(
                        text = "Impossibile caricare lo storico notifiche: ${notificationsState.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
            notifications.isEmpty() -> {
                item(key = "notif_empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = "Nessuna notifica registrata. Invii una notifica di prova o registri un capo indossato.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            else -> {
                val visibleNotifications = if (showAllNotifications) notifications else notifications.take(12)
                items(visibleNotifications, key = { it.id }) { notif ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (!notif.read) onMarkNotificationRead(notif.id) },
                        shape = RoundedCornerShape(6.dp),
                        color = if (notif.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(
                            1.dp,
                            if (notif.read) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.tertiary
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = NotificationKind.fromRaw(notif.kind).labelIt.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            if (!notif.read) {
                                Text(
                                    text = "NUOVA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Text(
                            text = notif.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = notif.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (notifications.size > 12) {
                item(key = "notif_toggle_all") {
                    TextButton(
                        onClick = { showAllNotifications = !showAllNotifications },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (showAllNotifications) {
                                "MOSTRA MENO"
                            } else {
                                "MOSTRA TUTTE (${notifications.size})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
        }

        // Privacy Policy & Account Deletion Card (Mandatory for Google Play compliance)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("privacy_and_account_card"),
                shape = RoundedCornerShape(8.dp),
                color = OpticalWhite,
                border = BorderStroke(1.dp, PaleGoldHairline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "PRIVACY & GESTIONE ACCOUNT",
                        style = MaterialTheme.typography.labelMedium,
                        color = TuscanBronze
                    )
                    Text(
                        text = "Consulti l'informativa completa sul trattamento dei dati oppure richieda l'eliminazione immediata e definitiva del suo account, dei capi locali e dei dati cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onOpenPrivacyPolicy,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, PaleGoldHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_privacy_policy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Policy,
                            contentDescription = null,
                            tint = TuscanBronze,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "INFORMATIVA PRIVACY & SICUREZZA",
                            style = MaterialTheme.typography.labelMedium,
                            color = ArchitecturalInk
                        )
                    }
                    OutlinedButton(
                        onClick = { showDeleteAccountDialog = true },
                        enabled = !accountDeleting,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("delete_account_button")
                    ) {
                        if (accountDeleting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.error,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ELIMINAZIONE IN CORSO...",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ELIMINA ACCOUNT E TUTTI I DATI",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            containerColor = OpticalWhite,
            title = {
                Text(
                    text = "Eliminare definitivamente l'account?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ArchitecturalInk
                )
            },
            text = {
                Text(
                    text = "Questa azione rimuovera in modo irreversibile il suo profilo Google da Vestia, gli outfit salvati su Firestore, tutte le foto scontornate e l'intero armadio locale sul dispositivo. Consigliamo di esportare prima un backup .ZIP se desidera conservare i suoi capi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = OpticalWhite
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("ELIMINA TUTTO")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("ANNULLA", color = TuscanBronze)
                }
            }
        )
    }
}
