package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.data.auth.attemptAutoSignIn
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOut
import com.example.data.model.SongTutorial
import com.example.data.remote.MusicCatalogRepository
import com.example.data.remote.TutorialAiRepository
import com.example.data.repository.StudioRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PracticeStageScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.SongCreatorScreen
import com.example.ui.theme.FeltGray
import com.example.ui.theme.IvoryCueTheme
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StudioStageCharcoal
import com.example.ui.theme.StudioWalnutElevated
import com.example.ui.theme.StudioWalnutSurface
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.PracticeViewModel
import com.example.ui.viewmodel.SongCreatorViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_CREATOR = "creator"
private const val ROUTE_PROGRESS = "progress"
private const val ROUTE_PRACTICE = "practice"

private data class StudioTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val STUDIO_TABS = listOf(
    StudioTab(
        route = ROUTE_LIBRARY,
        label = "Library",
        selectedIcon = Icons.Rounded.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic,
        testTag = "nav_library"
    ),
    StudioTab(
        route = ROUTE_CREATOR,
        label = "Create",
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_create"
    ),
    StudioTab(
        route = ROUTE_PROGRESS,
        label = "Progress",
        selectedIcon = Icons.Rounded.TrendingUp,
        unselectedIcon = Icons.Outlined.TrendingUp,
        testTag = "nav_progress"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        val darkScrim = StudioStageCharcoal.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(darkScrim),
            navigationBarStyle = SystemBarStyle.dark(darkScrim)
        )

        setContent {
            IvoryCueTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    IvoryCueAppRoot()
                }
            }
        }
    }
}

@Composable
private fun IvoryCueAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            StudioShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName,
                onSignOut = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioShell(
    currentUserId: String,
    userDisplayName: String?,
    onSignOut: () -> Unit
) {
    val libraryViewModel: LibraryViewModel = viewModel(
        key = "lib_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                LibraryViewModel(
                    repository = StudioRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val creatorViewModel: SongCreatorViewModel = viewModel(
        key = "creator_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SongCreatorViewModel(
                    catalogRepo = MusicCatalogRepository(),
                    aiRepo = TutorialAiRepository(),
                    studioRepo = StudioRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val practiceViewModel: PracticeViewModel = viewModel(
        key = "practice_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                PracticeViewModel(
                    studioRepo = StudioRepository(db),
                    aiRepo = TutorialAiRepository(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_LIBRARY
    val isInPractice = currentRoute == ROUTE_PRACTICE

    val tutorialsState by libraryViewModel.tutorialsState.collectAsStateWithLifecycle()
    val sessionsState by libraryViewModel.sessionsState.collectAsStateWithLifecycle()
    val statusMessage by libraryViewModel.statusMessage.collectAsStateWithLifecycle()

    val searchQuery by creatorViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedDifficulty by creatorViewModel.selectedDifficulty.collectAsStateWithLifecycle()
    val searchState by creatorViewModel.searchState.collectAsStateWithLifecycle()
    val generationState by creatorViewModel.generationState.collectAsStateWithLifecycle()

    val practiceUiState by practiceViewModel.uiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            libraryViewModel.clearStatusMessage()
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openTutorialInPractice(tutorial: SongTutorial) {
        practiceViewModel.loadTutorial(tutorial)
        navController.navigate(ROUTE_PRACTICE) {
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isInPractice && !useNavigationRail) {
                    NavigationBar(
                        containerColor = StudioWalnutSurface,
                        tonalElevation = 0.dp
                    ) {
                        STUDIO_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = StageAmber,
                                    selectedTextColor = StageAmber,
                                    indicatorColor = StudioWalnutElevated,
                                    unselectedIconColor = FeltGray,
                                    unselectedTextColor = FeltGray
                                ),
                                modifier = Modifier.testTag(tab.testTag)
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
                    .consumeWindowInsets(innerPadding)
            ) {
                if (!isInPractice && useNavigationRail) {
                    NavigationRail(
                        containerColor = StudioWalnutSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        STUDIO_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = StageAmber,
                                    selectedTextColor = StageAmber,
                                    indicatorColor = StudioWalnutElevated,
                                    unselectedIconColor = FeltGray,
                                    unselectedTextColor = FeltGray
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_LIBRARY
                    ) {
                        composable(ROUTE_LIBRARY) {
                            LibraryScreen(
                                tutorialsState = tutorialsState,
                                userDisplayName = userDisplayName,
                                onOpenTutorial = ::openTutorialInPractice,
                                onNavigateToCreator = { navigateToTab(ROUTE_CREATOR) },
                                onDeleteTutorial = libraryViewModel::deleteTutorial,
                                onSignOutClick = {
                                    practiceViewModel.stopAllAudio()
                                    onSignOut()
                                }
                            )
                        }
                        composable(ROUTE_CREATOR) {
                            SongCreatorScreen(
                                searchQuery = searchQuery,
                                selectedDifficulty = selectedDifficulty,
                                searchState = searchState,
                                generationState = generationState,
                                onQueryChange = creatorViewModel::updateSearchQuery,
                                onSearchSubmit = creatorViewModel::searchSongs,
                                onSelectDifficulty = creatorViewModel::selectDifficulty,
                                onGenerateFromCandidate = creatorViewModel::generateTutorialFromCandidate,
                                onGenerateDirect = creatorViewModel::generateTutorialFromQuery,
                                onTutorialReady = ::openTutorialInPractice,
                                onResetGeneration = creatorViewModel::resetGenerationState
                            )
                        }
                        composable(ROUTE_PROGRESS) {
                            ProgressScreen(sessionsState = sessionsState)
                        }
                        composable(ROUTE_PRACTICE) {
                            PracticeStageScreen(
                                uiState = practiceUiState,
                                onBack = { navController.popBackStack() },
                                onStartListening = practiceViewModel::startListening,
                                onStopListening = practiceViewModel::stopListening,
                                onTogglePreview = practiceViewModel::togglePreviewPlayback,
                                onSelectSection = practiceViewModel::selectSection,
                                onSelectMode = practiceViewModel::setPracticeMode,
                                onSelectTempoMultiplier = practiceViewModel::setTempoMultiplier,
                                onToggleOctaveForgiving = practiceViewModel::toggleOctaveForgiving,
                                onToggleFullKeyboard = practiceViewModel::toggleFullKeyboard,
                                onRestart = practiceViewModel::restartPractice,
                                onDismissRecap = practiceViewModel::dismissRecap
                            )
                        }
                    }
                }
            }
        }
    }
}
