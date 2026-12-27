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
import com.example.ui.components.EditorialSectionHeader
import com.example.ui.components.VestiaSegmentedControl
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.EditorialItalicStyle
import com.example.ui.theme.VestiaThemeMode

private val ReminderHours = listOf(7, 8, 9, 10, 20)

@Composable
fun AtelierSettingsScreen(
    userEmail: String?,
    userDisplayName: String,
    isPreviewMode: Boolean,
    themeMode: VestiaThemeMode = VestiaThemeMode.LIGHT,
    onThemeModeChange: (VestiaThemeMode) -> Unit = {},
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
    val colorScheme = MaterialTheme.colorScheme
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
        // Monograph Account & Profile Header Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surface,
                border = BorderStroke(0.75.dp, colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Double-ring Atelier monogram emblem
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .border(1.dp, colorScheme.tertiary, CircleShape)
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = userDisplayName.firstOrNull()?.uppercase() ?: "V",
                                style = MaterialTheme.typography.headlineMedium,
                                color = colorScheme.onPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MEMBRO ATELIER",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.secondary
                            )
                            Text(
                                text = userDisplayName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = colorScheme.onSurface
                            )
                            if (!userEmail.isNullOrBlank()) {
                                Text(
                                    text = userEmail,
                                    style = EditorialItalicStyle,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = AtelierSage.copy(alpha = 0.08f),
                        border = BorderStroke(0.75.dp, AtelierSage.copy(alpha = 0.3f))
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
                                text = if (isPreviewMode) "Solo in locale" else "Google attivo · dati locali",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurface
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.9.dp, colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Esci",
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Atelier Appearance Theme Selector (Light Alabaster / Dark Obsidian / System)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("atelier_theme_card"),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surface,
                border = BorderStroke(0.75.dp, colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Tema",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface
                    )
                    VestiaSegmentedControl(
                        options = VestiaThemeMode.entries,
                        selectedOption = themeMode,
                        labelProvider = { it.labelIt },
                        onSelect = onThemeModeChange,
                        testTagPrefix = "theme_mode"
                    )
                }
            }
        }

        // Local Wardrobe ZIP Backup & Restore (SAF Zero-Permission)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("local_backup_card"),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surface,
                border = BorderStroke(0.75.dp, colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Backup locale",
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "Esporta o ripristina l'armadio in .zip",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    if (backupInProgress) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = colorScheme.secondary,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Elaborazione ZIP...",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurface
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
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.primary,
                                contentColor = colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_backup_zip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudUpload,
                                contentDescription = null,
                                tint = colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Esporta", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = {
                                importBackupLauncher.launch(
                                    arrayOf("application/zip", "application/octet-stream")
                                )
                            },
                            enabled = !backupInProgress,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, colorScheme.secondary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_backup_zip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = null,
                                tint = colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ripristina", style = MaterialTheme.typography.labelLarge, color = colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // Notifications & Reminders Control Center
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.primaryContainer,
                border = BorderStroke(0.75.dp, colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Notifiche",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onPrimaryContainer
                    )

                    // Android 13+ Runtime Permission Banner
                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = colorScheme.surface,
                            border = BorderStroke(0.8.dp, colorScheme.tertiary)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsOff,
                                        contentDescription = null,
                                        tint = colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Notifiche disattivate",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurface
                                    )
                                }
                                Button(
                                    onClick = {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colorScheme.primary,
                                        contentColor = colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("request_notifications_button")
                                ) {
                                    Text("Attiva", style = MaterialTheme.typography.labelMedium)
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
                            Text("Look del giorno", style = MaterialTheme.typography.titleMedium, color = colorScheme.onPrimaryContainer)
                            Text(
                                text = "Ogni giorno alle ${String.format(java.util.Locale.ITALY, "%02d:00", dailyHour)} · $currentCity",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = dailyEnabled,
                            onCheckedChange = { checked ->
                                onUpdateDailyReminder(checked, dailyHour, 0, currentCity)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colorScheme.onPrimary,
                                checkedTrackColor = colorScheme.primary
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
                                val selected = dailyHour == hour
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateDailyReminder(true, hour, 0, currentCity) },
                                    shape = RoundedCornerShape(50),
                                    label = { Text("%02d:00".format(hour), style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colorScheme.primary,
                                        selectedLabelColor = colorScheme.onPrimary,
                                        containerColor = colorScheme.surface,
                                        labelColor = colorScheme.onSurface
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = colorScheme.outline.copy(alpha = 0.7f),
                                        selectedBorderColor = colorScheme.primary
                                    )
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.7f), thickness = 0.6.dp)

                    // Fiber Rest Alerts Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Riposo fibre", style = MaterialTheme.typography.titleMedium, color = colorScheme.onPrimaryContainer)
                            Text(
                                text = "Avviso a fine ciclo (24h–48h)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = fiberRestEnabled,
                            onCheckedChange = onUpdateFiberRestAlerts,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colorScheme.onPrimary,
                                checkedTrackColor = colorScheme.primary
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
                                    "Vestia — Look del giorno ($currentCity)",
                                    "Il tuo abbinamento è pronto."
                                )
                            }
                        },
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("send_test_notification_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Invia test", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Style Profile & Armocromia Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surface,
                border = BorderStroke(0.75.dp, colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "PROFILO STILE & ARMOCROMIA",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.secondary
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArmocromiaSeason.entries.forEach { season ->
                            val selected = currentSeason == season
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSeason(season) },
                                shape = RoundedCornerShape(50),
                                label = { Text(season.labelIt, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colorScheme.primary,
                                    selectedLabelColor = colorScheme.onPrimary,
                                    containerColor = colorScheme.surfaceVariant,
                                    labelColor = colorScheme.onSurfaceVariant
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = androidx.compose.ui.graphics.Color.Transparent,
                                    selectedBorderColor = colorScheme.primary
                                )
                            )
                        }
                    }

                    // Elevated Armocromia Palette Preview Bar
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(0.7.dp, colorScheme.outline, RoundedCornerShape(6.dp))
                        ) {
                            currentSeason.paletteHexes.forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .background(ColorHarmonyEngine.parseHexColor(hex))
                                )
                            }
                        }
                        Text(
                            text = currentSeason.subtitleIt,
                            style = EditorialItalicStyle,
                            color = colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.7f), thickness = 0.6.dp)

                    Text("SILHOUETTE & MANICHINO", style = MaterialTheme.typography.labelSmall, color = colorScheme.secondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BodySilhouette.entries.forEach { sil ->
                            val selected = currentSilhouette == sil
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSilhouette(sil) },
                                shape = RoundedCornerShape(50),
                                label = { Text(sil.labelIt, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colorScheme.secondary,
                                    selectedLabelColor = colorScheme.onSecondary,
                                    containerColor = colorScheme.surfaceVariant,
                                    labelColor = colorScheme.onSurfaceVariant
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = androidx.compose.ui.graphics.Color.Transparent,
                                    selectedBorderColor = colorScheme.secondary
                                )
                            )
                        }
                        MannequinModel.entries.forEach { model ->
                            val selected = currentMannequin == model
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateMannequin(model) },
                                shape = RoundedCornerShape(50),
                                label = { Text(model.labelIt, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colorScheme.primary,
                                    selectedLabelColor = colorScheme.onPrimary,
                                    containerColor = colorScheme.surfaceVariant,
                                    labelColor = colorScheme.onSurfaceVariant
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = androidx.compose.ui.graphics.Color.Transparent,
                                    selectedBorderColor = colorScheme.primary
                                )
                            )
                        }
                    }

                    HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.7f), thickness = 0.6.dp)

                    Text("CITTÀ METEO (OPEN-METEO LIVE)", style = MaterialTheme.typography.labelSmall, color = colorScheme.secondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SupportedAtelierCities.forEach { city ->
                            val selected = currentCity.equals(city.name, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateCity(city.name) },
                                shape = RoundedCornerShape(50),
                                label = { Text(city.name, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colorScheme.primary,
                                    selectedLabelColor = colorScheme.onPrimary,
                                    containerColor = colorScheme.surfaceVariant,
                                    labelColor = colorScheme.onSurfaceVariant
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = androidx.compose.ui.graphics.Color.Transparent,
                                    selectedBorderColor = colorScheme.primary
                                )
                            )
                        }
                    }
                }
            }
        }

        // Cloud Notification History
        item {
            EditorialSectionHeader(
                eyebrow = "Archivio Avvisi",
                title = "Registro notifiche (${notifications.size})"
            )
        }

        when {
            notificationsState is UiState.Loading -> {
                item(key = "notif_loading") {
                    Text(
                        text = "Caricamento registro notifiche...",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
            notificationsState is UiState.Error -> {
                item(key = "notif_error") {
                    Text(
                        text = "Impossibile caricare lo storico notifiche: ${notificationsState.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.error,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
            notifications.isEmpty() -> {
                item(key = "notif_empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Nessuna notifica registrata. Invii una notifica di prova o registri un capo indossato.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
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
                        shape = RoundedCornerShape(10.dp),
                        color = if (notif.read) colorScheme.surface else colorScheme.primaryContainer,
                        border = BorderStroke(
                            0.75.dp,
                            if (notif.read) colorScheme.outline else colorScheme.tertiary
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
                                    color = colorScheme.secondary
                                )
                                if (!notif.read) {
                                    Text(
                                        text = "NUOVA",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurface
                                    )
                                }
                            }
                            Text(
                                text = notif.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = notif.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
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
                                color = colorScheme.secondary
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
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surface,
                border = BorderStroke(0.75.dp, colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "PRIVACY & GESTIONE ACCOUNT",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.secondary
                    )
                    Text(
                        text = "Consulti l'informativa completa sul trattamento dei dati oppure richieda l'eliminazione immediata e definitiva del suo account, dei capi locali e dei dati cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onOpenPrivacyPolicy,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(0.85.dp, colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_privacy_policy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Policy,
                            contentDescription = null,
                            tint = colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "INFORMATIVA PRIVACY & SICUREZZA",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurface
                        )
                    }
                    OutlinedButton(
                        onClick = { showDeleteAccountDialog = true },
                        enabled = !accountDeleting,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(0.85.dp, colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("delete_account_button")
                    ) {
                        if (accountDeleting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = colorScheme.error,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ELIMINAZIONE IN CORSO...",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.error
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ELIMINA ACCOUNT E TUTTI I DATI",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.error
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
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = "Eliminare definitivamente l'account?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "Questa azione rimuoverà in modo irreversibile il suo profilo Google da Vestia, gli outfit salvati su Firestore, tutte le foto scontornate e l'intero armadio locale sul dispositivo. Consigliamo di esportare prima un backup .ZIP se desidera conservare i suoi capi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.error,
                        contentColor = colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("ELIMINA TUTTO")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("ANNULLA", color = colorScheme.secondary)
                }
            }
        )
    }
}
