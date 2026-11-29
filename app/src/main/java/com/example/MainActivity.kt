package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GeminiStylistRepository
import com.example.data.LocalPreviewVestiaRepository
import com.example.data.VestiaRepository
import com.example.data.WeatherService
import com.example.data.local.LocalWardrobeDatabase
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.notifications.VestiaNotificationManager
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.VestiaAppScaffold
import com.example.ui.theme.VestiaTheme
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
            VestiaTheme(darkTheme = false) {
                VestiaRootApp()
            }
        }
    }
}

@Composable
private fun VestiaRootApp() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = auth.currentUser
    )
    var isPreviewMode by rememberSaveable { mutableStateOf(false) }

    val user = currentUser

    if (user != null) {
        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Ospite Atelier"
        val email = user.email

        // Authenticated Google session: garments stored 100% locally in Room SQLite;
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
                            repository = VestiaRepository(db, localDb.localGarmentDao(), localDb.localCalendarDao()),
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
                userEmail = email
            )
        }
    } else if (isPreviewMode) {
        // Local test session ("Modalita Provvisoria", PIN 0000) backed by persistent local Room SQLite
        key("preview_local_session") {
            val viewModel: VestiaViewModel = viewModel(
                key = "preview_local_session",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val localDb = LocalWardrobeDatabase.getInstance(app)
                        VestiaViewModel(
                            repository = LocalPreviewVestiaRepository(localDb.localGarmentDao(), localDb.localCalendarDao()),
                            stylistRepository = GeminiStylistRepository(),
                            weatherService = WeatherService(),
                            currentUserId = "preview_local_atelier",
                            initialDisplayName = "Ospite Provvisorio",
                            initialEmail = null,
                            isPreviewMode = true
                        )
                    }
                }
            )

            VestiaAppScaffold(
                viewModel = viewModel,
                userDisplayName = "Ospite Provvisorio",
                userEmail = null,
                onExitPreviewMode = { isPreviewMode = false }
            )
        }
    } else {
        LoginScreen(
            onAuthSuccess = { isPreviewMode = false },
            onEnterPreviewMode = { isPreviewMode = true }
        )
    }
}
