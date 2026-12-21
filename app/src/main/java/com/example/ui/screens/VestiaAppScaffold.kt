package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firebase.deleteFirebaseAccountAndSignOut
import com.example.firebase.reauthenticateWithGoogle
import com.example.firebase.signOutUser
import com.example.model.Garment
import com.example.model.MannequinModel
import com.example.model.NotificationKind
import com.example.model.UiState
import com.example.notifications.VestiaNotificationManager
import com.example.ui.components.OutfitCalendarSheetContent
import com.example.ui.components.PackingCapsuleSheetContent
import com.example.ui.components.PrivacyPolicySheetContent
import com.example.ui.components.WardrobeAnalyticsSheetContent
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.viewmodel.VestiaViewModel
import kotlinx.coroutines.launch

enum class VestiaTab(
    val labelIt: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    WARDROBE("Armadio", Icons.Filled.Checkroom, Icons.Outlined.Checkroom),
    FITTING("Camerino", Icons.Filled.Style, Icons.Outlined.Style),
    STYLIST("Stilista", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    ATELIER("Atelier", Icons.Filled.Person, Icons.Outlined.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VestiaAppScaffold(
    viewModel: VestiaViewModel,
    userDisplayName: String,
    userEmail: String?,
    onExitPreviewMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentTab by rememberSaveable { mutableStateOf(VestiaTab.WARDROBE) }
    var showAddGarmentSheet by remember { mutableStateOf(false) }
    var editingGarment by remember { mutableStateOf<Garment?>(null) }
    var showCalendarSheet by remember { mutableStateOf(false) }
    var showPackingSheet by remember { mutableStateOf(false) }
    var showAnalyticsSheet by remember { mutableStateOf(false) }
    var showPrivacySheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val garmentsState by viewModel.garmentsState.collectAsStateWithLifecycle()
    val outfitsState by viewModel.outfitsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val calendarEntries by viewModel.calendarEntries.collectAsStateWithLifecycle()
    val wardrobeInsights by viewModel.wardrobeInsights.collectAsStateWithLifecycle()
    val batchImportProgress by viewModel.batchImportProgress.collectAsStateWithLifecycle()
    val packingCapsule by viewModel.packingCapsule.collectAsStateWithLifecycle()
    val packingLoading by viewModel.packingLoading.collectAsStateWithLifecycle()
    val backupInProgress by viewModel.backupInProgress.collectAsStateWithLifecycle()
    val accountDeleting by viewModel.accountDeleting.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val dailyLook by viewModel.dailyLook.collectAsStateWithLifecycle()
    val fittingState by viewModel.fittingState.collectAsStateWithLifecycle()
    val outfitSaving by viewModel.outfitSaving.collectAsStateWithLifecycle()
    val stylistMessages by viewModel.stylistMessages.collectAsStateWithLifecycle()
    val stylistLoading by viewModel.stylistLoading.collectAsStateWithLifecycle()
    val stylistError by viewModel.stylistError.collectAsStateWithLifecycle()
    val visionDraft by viewModel.visionDraft.collectAsStateWithLifecycle()
    val visionLoading by viewModel.visionLoading.collectAsStateWithLifecycle()
    val visionError by viewModel.visionError.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val unreadCount = ((notificationsState as? UiState.Success)?.data ?: emptyList()).count { !it.read }

    // Keep Android local Daily Look alarm synchronized with Cloud profile settings
    LaunchedEffect(
        profile?.dailyReminderEnabled,
        profile?.dailyReminderHour,
        profile?.dailyReminderMinute,
        profile?.city
    ) {
        if (profile != null) {
            VestiaNotificationManager.scheduleDailyLookReminder(
                context = context,
                enabled = profile.dailyReminderEnabled,
                hour = profile.dailyReminderHour,
                minute = profile.dailyReminderMinute,
                city = profile.city
            )
        }
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // Back navigation from secondary tabs returns to Wardrobe
    BackHandler(enabled = currentTab != VestiaTab.WARDROBE) {
        currentTab = VestiaTab.WARDROBE
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = OpticalWhite,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    VestiaTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.labelIt
                                )
                            },
                            label = { Text(tab.labelIt, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = ArchitecturalInk,
                                selectedTextColor = ArchitecturalInk,
                                indicatorColor = ChampagneMist,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = OpticalWhite,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = OpticalWhite,
                                titleContentColor = ArchitecturalInk
                            ),
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "VESTIA",
                                        style = MaterialTheme.typography.headlineLarge
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(AtelierSage)
                                        )
                                        Text(
                                            text = if (viewModel.isPreviewMode) "LOCALE" else "GOOGLE • LOCALE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { currentTab = VestiaTab.ATELIER },
                                    modifier = Modifier.testTag("top_notifications_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadCount > 0) {
                                                Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                                                    Text(
                                                        text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                                                        color = MaterialTheme.colorScheme.onSecondary
                                                    )
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Notifications,
                                            contentDescription = "Notifiche e Profilo Atelier",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 0.8.dp)
                    }
                },
                floatingActionButton = {
                    if (currentTab == VestiaTab.WARDROBE) {
                        FloatingActionButton(
                            onClick = {
                                editingGarment = null
                                showAddGarmentSheet = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.tertiary,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("fab_add_garment")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Cataloga nuovo capo"
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 0.8.dp)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                VestiaTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.labelIt
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.labelIt.uppercase(),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = ArchitecturalInk,
                                            selectedTextColor = ArchitecturalInk,
                                            indicatorColor = ChampagneMist,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (currentTab) {
                        VestiaTab.WARDROBE -> WardrobeScreen(
                            garmentsState = garmentsState,
                            weather = weather,
                            dailyLook = dailyLook,
                            onRefreshWeather = { viewModel.refreshWeather(profile?.city ?: "Milano") },
                            onOpenAddGarment = { showAddGarmentSheet = true },
                            onSeedCapsule = { viewModel.seedStarterCapsule() },
                            onWearGarment = { garment ->
                                viewModel.recordGarmentWorn(garment) { g, _ ->
                                    VestiaNotificationManager.scheduleFiberRestAlert(
                                        context = context,
                                        garment = g,
                                        enabled = profile?.fiberRestAlertsEnabled ?: true
                                    )
                                }
                            },
                            onWearDailyLook = { look ->
                                viewModel.recordDailyLookWorn(look) { g, _ ->
                                    VestiaNotificationManager.scheduleFiberRestAlert(
                                        context = context,
                                        garment = g,
                                        enabled = profile?.fiberRestAlertsEnabled ?: true
                                    )
                                }
                            },
                            onOpenDailyLookInFitting = {
                                viewModel.applyDailyLookToFittingRoom()
                                currentTab = VestiaTab.FITTING
                            },
                            onToggleArchive = { garment ->
                                viewModel.toggleGarmentArchived(garment) { id ->
                                    VestiaNotificationManager.cancelFiberRestAlert(context, id)
                                }
                            },
                            onDeleteGarment = { garment ->
                                viewModel.deleteGarment(garment) { id ->
                                    VestiaNotificationManager.cancelFiberRestAlert(context, id)
                                }
                            },
                            onEditGarment = { garment ->
                                editingGarment = garment
                                showAddGarmentSheet = true
                            },
                            onAddGarmentToFitting = { garment ->
                                viewModel.toggleFittingLayer(garment)
                                currentTab = VestiaTab.FITTING
                            },
                            onUpdateGarmentPhoto = { garmentId, photoUri, bitmap, statusNote ->
                                viewModel.updateGarmentPhotoWithAutoTag(garmentId, photoUri, bitmap, statusNote)
                            },
                            onUpdateGarmentTags = { garmentId, tags ->
                                viewModel.updateGarmentStyleTags(garmentId, tags)
                            },
                            batchImportProgress = batchImportProgress,
                            calendarEntriesCount = calendarEntries.size,
                            onBatchImportPhotos = { uris ->
                                viewModel.batchImportGarmentPhotos(context, uris)
                            },
                            onOpenCalendar = { showCalendarSheet = true },
                            onOpenPackingCapsule = { showPackingSheet = true },
                            onOpenAnalytics = { showAnalyticsSheet = true },
                            onToggleLaundry = { garment ->
                                viewModel.toggleGarmentInLaundry(garment) { id ->
                                    VestiaNotificationManager.cancelFiberRestAlert(context, id)
                                }
                            },
                            onSaveEditedCutout = { garmentId, editedBitmap ->
                                viewModel.saveEditedGarmentCutout(context, garmentId, editedBitmap)
                            }
                        )

                        VestiaTab.FITTING -> FittingRoomScreen(
                            garmentsState = garmentsState,
                            outfitsState = outfitsState,
                            fittingState = fittingState,
                            mannequinModel = MannequinModel.fromRaw(profile?.mannequinModel),
                            isSavingOutfit = outfitSaving,
                            isPreviewMode = viewModel.isPreviewMode,
                            onModeChange = { viewModel.setFittingMode(it) },
                            onRotateMannequin = { viewModel.rotateMannequin(it) },
                            onSelectStageLayer = { viewModel.selectStageLayer(it) },
                            onTransformLayer = { cat, isFlatLay, dx, dy, scale, rot ->
                                viewModel.updateLayerTransform(
                                    category = cat,
                                    isFlatLay = isFlatLay,
                                    deltaX = dx,
                                    deltaY = dy,
                                    scaleFactor = scale,
                                    rotationDelta = rot
                                )
                            },
                            onResetStage = { isFlatLay -> viewModel.resetStageTransforms(isFlatLay) },
                            onToggleOpenCoatFront = { viewModel.toggleOpenCoatFront() },
                            onUserBodyPhotoChanged = { uri -> viewModel.setUserBodyPhotoUri(uri) },
                            onUpdateGarmentPhoto = { garmentId, photoUri, bitmap, statusNote ->
                                viewModel.updateGarmentPhotoWithAutoTag(garmentId, photoUri, bitmap, statusNote)
                            },
                            onQuickAddPhotoToCarousel = { category, photoUri, bitmap, statusNote ->
                                viewModel.quickAddPhotoGarmentToCarousel(category, photoUri, bitmap, statusNote)
                            },
                            onSelectCategoryGarment = { category, garment ->
                                viewModel.setFittingLayer(category, garment)
                            },
                            onToggleLayer = { viewModel.toggleFittingLayer(it) },
                            onGenerateOutfit = { viewModel.generateSmartOutfit() },
                            onSelectGeneratorMood = { moodTag -> viewModel.setGeneratorMoodTag(moodTag) },
                            onSaveOutfit = { title, occasion -> viewModel.saveCurrentFittingOutfit(title, occasion) },
                            onSaveCombination = { title, occasion, garments, onSaved ->
                                viewModel.saveOutfitCombination(title, occasion, garments, onSaved)
                            },
                            onTrySavedOutfit = { outfit ->
                                viewModel.loadSavedOutfitIntoFittingRoom(outfit)
                            },
                            onWearSavedOutfit = { outfit ->
                                viewModel.recordSavedOutfitWorn(outfit) { g, _ ->
                                    VestiaNotificationManager.scheduleFiberRestAlert(
                                        context = context,
                                        garment = g,
                                        enabled = profile?.fiberRestAlertsEnabled ?: true
                                    )
                                }
                            },
                            onDeleteOutfit = { viewModel.deleteOutfit(it) },
                            onShareCurrentOutfit = { viewModel.shareCurrentFittingOutfit(context) },
                            onShareSavedOutfit = { outfit -> viewModel.shareSavedOutfit(context, outfit) }
                        )

                        VestiaTab.STYLIST -> StylistScreen(
                            messages = stylistMessages,
                            isLoading = stylistLoading,
                            errorMessage = stylistError,
                            onSendMessage = { viewModel.sendStylistMessage(it) },
                            onEvaluateInStorePhoto = { bitmap -> viewModel.evaluateInStoreGarment(bitmap) }
                        )

                        VestiaTab.ATELIER -> AtelierSettingsScreen(
                            userEmail = userEmail,
                            userDisplayName = profile?.displayName ?: userDisplayName,
                            isPreviewMode = viewModel.isPreviewMode,
                            profileState = profileState,
                            notificationsState = notificationsState,
                            onUpdateSeason = { viewModel.updateProfileSettings(season = it) },
                            onUpdateSilhouette = { viewModel.updateProfileSettings(silhouette = it) },
                            onUpdateMannequin = { viewModel.updateProfileSettings(mannequinModel = it) },
                            onUpdateCity = { city ->
                                viewModel.updateProfileSettings(city = city)
                                viewModel.refreshWeather(city)
                            },
                            onUpdateDailyReminder = { enabled, hour, minute, _ ->
                                viewModel.updateProfileSettings(
                                    dailyReminderEnabled = enabled,
                                    dailyReminderHour = hour,
                                    dailyReminderMinute = minute
                                )
                            },
                            onUpdateFiberRestAlerts = { enabled ->
                                viewModel.updateProfileSettings(fiberRestAlertsEnabled = enabled)
                            },
                            onSendTestNotification = { title, body ->
                                val shown = VestiaNotificationManager.showNotificationNow(
                                    context = context,
                                    channelId = VestiaNotificationManager.CHANNEL_DAILY_LOOK,
                                    title = title,
                                    body = body
                                )
                                viewModel.logAtelierNotification(title, body, NotificationKind.DAILY_LOOK)
                                if (!shown) {
                                    viewModel.logAtelierNotification(
                                        "Permesso Notifiche Richiesto",
                                        "Abiliti le notifiche Android nelle impostazioni di sistema.",
                                        NotificationKind.ATELIER_NOTE
                                    )
                                }
                            },
                            onMarkNotificationRead = { viewModel.markNotificationRead(it) },
                            backupInProgress = backupInProgress,
                            accountDeleting = accountDeleting,
                            onExportBackupZip = { uri -> viewModel.exportWardrobeBackup(context, uri) },
                            onImportBackupZip = { uri -> viewModel.importWardrobeBackup(context, uri) },
                            onOpenPrivacyPolicy = { showPrivacySheet = true },
                            onDeleteAccount = {
                                // Re-authenticate FIRST so we never wipe user data if Auth rejects stale credentials.
                                reauthenticateWithGoogle(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSuccess = {
                                        viewModel.deleteAccountAndAllData(
                                            context = context,
                                            onDataCleared = {
                                                deleteFirebaseAccountAndSignOut(
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    onDeleted = {},
                                                    onError = { msg ->
                                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                                    }
                                                )
                                            },
                                            onError = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )
                                    },
                                    onError = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            },
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddGarmentSheet) {
        val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val targetEdit = editingGarment
        ModalBottomSheet(
            onDismissRequest = {
                viewModel.clearVisionDraft()
                editingGarment = null
                showAddGarmentSheet = false
            },
            sheetState = addSheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AddGarmentSheetContent(
                visionDraft = visionDraft,
                visionLoading = visionLoading,
                visionError = visionError,
                editingGarment = targetEdit,
                onAnalyzePhoto = { bitmap -> viewModel.autoCatalogGarmentFromPhoto(bitmap) },
                onSave = { name, category, subcategory, fabric, brand, colorHex, colorName, season, formality, thermalWeight, careGuide, editorialNotes, photoUri, styleTags ->
                    if (targetEdit != null) {
                        viewModel.updateGarment(
                            garmentId = targetEdit.id,
                            name = name,
                            category = category,
                            subcategory = subcategory,
                            fabric = fabric,
                            brand = brand,
                            colorHex = colorHex,
                            colorName = colorName,
                            season = season,
                            formality = formality,
                            thermalWeight = thermalWeight,
                            careGuide = careGuide,
                            editorialNotes = editorialNotes,
                            photoUri = photoUri,
                            styleTags = styleTags,
                            onSuccess = {
                                editingGarment = null
                                showAddGarmentSheet = false
                            }
                        )
                    } else {
                        viewModel.addGarment(
                            name = name,
                            category = category,
                            subcategory = subcategory,
                            fabric = fabric,
                            brand = brand,
                            colorHex = colorHex,
                            colorName = colorName,
                            season = season,
                            formality = formality,
                            thermalWeight = thermalWeight,
                            careGuide = careGuide,
                            editorialNotes = editorialNotes,
                            photoUri = photoUri,
                            styleTags = styleTags,
                            onSuccess = { showAddGarmentSheet = false }
                        )
                    }
                }
            )
        }
    }

    if (showCalendarSheet) {
        val calSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCalendarSheet = false },
            sheetState = calSheetState,
            containerColor = OpticalWhite
        ) {
            OutfitCalendarSheetContent(
                entries = calendarEntries,
                garments = (garmentsState as? UiState.Success)?.data ?: emptyList(),
                savedOutfits = (outfitsState as? UiState.Success)?.data ?: emptyList(),
                currentFittingGarments = fittingState.selectedLayers.values.toList(),
                onAssignLookToDate = { dateIso, title, garmentIds, outfitId, isPlanned ->
                    viewModel.saveOutfitToCalendar(
                        dateIso = dateIso,
                        title = title,
                        garmentIds = garmentIds,
                        outfitId = outfitId,
                        isPlanned = isPlanned
                    )
                },
                onOpenLookInFitting = { title, garmentIds ->
                    viewModel.loadGarmentIdsIntoFittingRoom(title, garmentIds)
                    showCalendarSheet = false
                    currentTab = VestiaTab.FITTING
                },
                onDeleteEntry = { entryId -> viewModel.deleteCalendarEntry(entryId) }
            )
        }
    }

    if (showPackingSheet) {
        val packSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPackingSheet = false },
            sheetState = packSheetState,
            containerColor = OpticalWhite
        ) {
            PackingCapsuleSheetContent(
                defaultCity = profile?.city ?: "Milano",
                capsule = packingCapsule,
                isLoading = packingLoading,
                onGenerateCapsule = { dest, days, mood ->
                    viewModel.generatePackingCapsule(dest, days, mood)
                },
                onLoadCapsuleInFitting = { title, garmentIds ->
                    viewModel.loadGarmentIdsIntoFittingRoom(title, garmentIds)
                    showPackingSheet = false
                    currentTab = VestiaTab.FITTING
                }
            )
        }
    }

    if (showAnalyticsSheet) {
        val analyticsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAnalyticsSheet = false },
            sheetState = analyticsSheetState,
            containerColor = OpticalWhite
        ) {
            WardrobeAnalyticsSheetContent(
                insights = wardrobeInsights,
                onCreateLookWithForgotten = { forgotten ->
                    viewModel.createOutfitForForgottenGarment(forgotten)
                    showAnalyticsSheet = false
                    currentTab = VestiaTab.FITTING
                }
            )
        }
    }

    if (showPrivacySheet) {
        val privacySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPrivacySheet = false },
            sheetState = privacySheetState,
            containerColor = OpticalWhite
        ) {
            PrivacyPolicySheetContent()
        }
    }
}
