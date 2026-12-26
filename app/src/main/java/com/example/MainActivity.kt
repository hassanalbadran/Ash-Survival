package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GameRepository
import com.example.data.GameWorld
import com.example.data.LocalGamePrefs
import com.example.data.PreferencesManager
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.signOutFromApp
import com.example.ui.AgeGateScreen
import com.example.ui.AuthScreen
import com.example.ui.CharacterScreen
import com.example.ui.GameScreen
import com.example.ui.HomeHubScreen
import com.example.ui.MainViewModel
import com.example.ui.SettingsScreen
import com.example.ui.theme.AshSurvivalTheme
import androidx.compose.foundation.background
import com.example.ui.theme.ObsidianVoid
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class HubTab(val label: String) {
    BASE("Base"),
    HEROINE("Heroine"),
    SETTINGS("Settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AshSurvivalTheme {
                AshSurvivalRoot()
            }
        }
    }
}

@Composable
private fun AshSurvivalRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsManager = remember(context) { PreferencesManager(context.applicationContext) }
    val localPrefsState by prefsManager.prefsFlow.collectAsStateWithLifecycle(initialValue = null)
    val firebaseReady = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }

    var currentUser by remember {
        mutableStateOf(if (firebaseReady) Firebase.auth.currentUser else null)
    }
    DisposableEffect(firebaseReady) {
        if (!firebaseReady) return@DisposableEffect onDispose {}
        val auth = Firebase.auth
        val listener = FirebaseAuth.AuthStateListener { a -> currentUser = a.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val localPrefs = localPrefsState
    if (localPrefs == null) {
        // Lightweight instant static frame so SurfaceSyncGroup finishes immediately while DataStore loads
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid)
        )
    } else if (!localPrefs.ageVerified) {
        AgeGateScreen(
            onConfirmed18Plus = {
                scope.launch { prefsManager.setAgeVerified(true) }
            }
        )
    } else if (currentUser == null) {
        AuthScreen(onAuthSuccess = {
            currentUser = if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth.currentUser else null
        })
    } else {
        val uid = currentUser!!.uid
        val displayEmail = currentUser?.email
        val displayName = currentUser?.displayName?.take(40) ?: "Lyra"
        key(uid) {
            AuthenticatedApp(
                uid = uid,
                defaultName = displayName,
                userEmail = displayEmail,
                localPrefs = localPrefs,
                prefsManager = prefsManager
            )
        }
    }
}

@Composable
private fun AuthenticatedApp(
    uid: String,
    defaultName: String,
    userEmail: String?,
    localPrefs: LocalGamePrefs,
    prefsManager: PreferencesManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val vm: MainViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                MainViewModel(
                    uid = uid,
                    defaultDisplayName = defaultName,
                    repository = GameRepository(context.applicationContext),
                    prefsManager = prefsManager
                )
            }
        }
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val worldsState by vm.worldsState.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val isSaving by vm.isSaving.collectAsStateWithLifecycle()

    var activeWorld by remember { mutableStateOf<GameWorld?>(null) }
    var currentTab by remember { mutableStateOf(HubTab.BASE) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearToast()
    }

    val profile = (profileState as? UiState.Success)?.data ?: UserProfile(userId = uid, displayName = defaultName)

    if (activeWorld != null) {
        GameScreen(
            worldModel = activeWorld!!,
            profile = profile,
            localPrefs = localPrefs,
            onPerspectiveChanged = vm::setPerspectivePreference,
            onSaveWorld = { w, lvl, xp, silent -> vm.saveWorldSnapshot(w, lvl, xp, silent) },
            onExitToHub = { activeWorld = null }
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.navigationBars,
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            HubTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = when (tab) {
                                                HubTab.BASE -> Icons.Rounded.Home
                                                HubTab.HEROINE -> Icons.Rounded.Person
                                                HubTab.SETTINGS -> Icons.Rounded.Settings
                                            },
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail {
                            HubTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = when (tab) {
                                                HubTab.BASE -> Icons.Rounded.Home
                                                HubTab.HEROINE -> Icons.Rounded.Person
                                                HubTab.SETTINGS -> Icons.Rounded.Settings
                                            },
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (currentTab) {
                            HubTab.BASE -> HomeHubScreen(
                                profileState = profileState,
                                worldsState = worldsState,
                                onPlayWorld = { activeWorld = it },
                                onCreateWorld = { name ->
                                    vm.createNewWorld(name) { created -> activeWorld = created }
                                },
                                onDeleteWorld = vm::deleteWorld,
                                onOpenHeroine = { currentTab = HubTab.HEROINE },
                                onOpenSettings = { currentTab = HubTab.SETTINGS }
                            )
                            HubTab.HEROINE -> CharacterScreen(
                                profile = profile,
                                isSaving = isSaving,
                                onSave = vm::saveHeroineBuild
                            )
                            HubTab.SETTINGS -> SettingsScreen(
                                profile = profile,
                                localPrefs = localPrefs,
                                userEmail = userEmail,
                                onSelectQuality = vm::setQualityPreset,
                                onSelectPerspective = vm::setPerspectivePreference,
                                onToggleAutoAim = vm::setAutoAim,
                                onToggleVibration = vm::setVibration,
                                onResetAgeGate = vm::resetAgeGate,
                                onSignOut = {
                                    signOutFromApp(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
