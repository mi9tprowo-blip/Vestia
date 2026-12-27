package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GeminiStylistRepository
import com.example.data.VestiaRepository
import com.example.data.WeatherService
import com.example.data.local.LocalWardrobeDatabase
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.notifications.VestiaNotificationManager
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.VestiaAppScaffold
import com.example.ui.theme.VestiaTheme
import com.example.ui.theme.VestiaThemeMode
import com.example.viewmodel.VestiaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory Firebase App Check wiring with launch intent BEFORE UI/ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Prepare Android Notification Channels (Daily Look & Atelier Care)
        VestiaNotificationManager.ensureChannels(this)

        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableStateOf(VestiaThemeMode.load(this)) }
            val systemDark = isSystemInDarkTheme()
            val useDark = when (themeMode) {
                VestiaThemeMode.LIGHT -> false
                VestiaThemeMode.DARK -> true
                VestiaThemeMode.SYSTEM -> systemDark
            }
            SideEffect {
                val style = if (useDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            VestiaTheme(darkTheme = useDark) {
                VestiaRootApp(
                    themeMode = themeMode,
                    onThemeModeChange = { nextMode ->
                        themeMode = nextMode
                        VestiaThemeMode.save(this, nextMode)
                    }
                )
            }
        }
    }
}

@Composable
private fun VestiaRootApp(
    themeMode: VestiaThemeMode,
    onThemeModeChange: (VestiaThemeMode) -> Unit
) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = auth.currentUser
    )

    val user = currentUser

    if (user != null) {
        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Ospite Atelier"
        val email = user.email

        // Authenticated Google session: garments & calendar stored 100% locally in Room SQLite;
        // account identity, style profile & saved outfits synced via Firebase.
        key(uid) {
            val viewModel: VestiaViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        val localDb = LocalWardrobeDatabase.getInstance(app)
                        VestiaViewModel(
                            repository = VestiaRepository(
                                db = db,
                                localGarmentDao = localDb.localGarmentDao(),
                                localCalendarDao = localDb.localCalendarDao(),
                                localProfileDao = localDb.localProfileDao(),
                                localOutfitDao = localDb.localOutfitDao()
                            ),
                            stylistRepository = GeminiStylistRepository(),
                            weatherService = WeatherService(),
                            currentUserId = uid,
                            initialDisplayName = displayName,
                            initialEmail = email,
                            isPreviewMode = false
                        )
                    }
                }
            )

            VestiaAppScaffold(
                viewModel = viewModel,
                userDisplayName = displayName,
                userEmail = email,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange
            )
        }
    } else {
        LoginScreen(onAuthSuccess = {})
    }
}
