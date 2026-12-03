package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.local.SavedGameStore
import com.example.data.local.TetriDatabase
import com.example.data.remote.LeaderboardRepository
import com.example.game.GameViewModel
import com.example.ui.leaderboard.LeaderboardViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.PlayScreen
import com.example.ui.screens.ScoresScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TetriStackTheme
import com.example.util.NetworkMonitor
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_PLAY = "play"
const val ROUTE_LEADERBOARD = "leaderboard"
const val ROUTE_SCORES = "scores"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianNight.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianSurface.toArgb())
        )
        setContent {
            TetriStackTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val networkMonitor = remember(appContext) { NetworkMonitor(appContext) }
    DisposableEffect(networkMonitor) {
        onDispose { networkMonitor.unregister() }
    }

    val localDb = remember(appContext) { TetriDatabase.getInstance(appContext) }
    val localDao = remember(localDb) { localDb.localScoreDao() }
    val savedGameStore = remember(appContext) { SavedGameStore(appContext) }

    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()
    var isOfflineGuestMode by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { isOfflineGuestMode = false },
                onUnauthenticated = { },
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        if (isOfflineGuestMode) {
            OfflineOnlyApp(
                localDao = localDao,
                savedGameStore = savedGameStore,
                networkMonitor = networkMonitor,
                onExitOfflineToSignIn = { isOfflineGuestMode = false }
            )
        } else {
            val isOnline by networkMonitor.isOnline.collectAsStateWithLifecycle()
            val bestLocal by localDao.observeBestScore().collectAsStateWithLifecycle(initialValue = 0)
            val pendingCount by localDao.observePendingSyncCount().collectAsStateWithLifecycle(initialValue = 0)
            AuthScreen(
                isOnline = isOnline,
                bestLocalScore = bestLocal ?: 0,
                pendingSyncCount = pendingCount,
                onAuthSuccess = { isOfflineGuestMode = false },
                onPlayOfflineClicked = { isOfflineGuestMode = true }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedApp(
                user = user,
                networkMonitor = networkMonitor,
                onSignOut = {
                    signOut(credentialManager = credentialManager, scope = scope)
                }
            )
        }
    }
}

@Composable
private fun OfflineOnlyApp(
    localDao: com.example.data.local.LocalScoreDao,
    savedGameStore: SavedGameStore,
    networkMonitor: NetworkMonitor,
    onExitOfflineToSignIn: () -> Unit
) {
    val gameViewModel: GameViewModel = viewModel(
        key = "offline_guest",
        factory = viewModelFactory {
            initializer {
                GameViewModel(
                    localDao = localDao,
                    savedGameStore = savedGameStore,
                    networkMonitor = networkMonitor,
                    onScoreCompleted = null
                )
            }
        }
    )

    PauseGameOnLifecyclePause(gameViewModel)

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_PLAY

    BackHandler(enabled = currentRoute == ROUTE_PLAY) {
        val state = gameViewModel.gameState.value
        if (!state.paused && !state.isFinished) {
            gameViewModel.pauseGame()
        } else {
            onExitOfflineToSignIn()
        }
    }

    val items = remember {
        listOf(
            NavDestinationItem(ROUTE_PLAY, R.string.nav_play, Icons.Filled.Gamepad, Icons.Outlined.Gamepad, "nav_play"),
            NavDestinationItem(ROUTE_SCORES, R.string.nav_scores, Icons.Filled.History, Icons.Outlined.History, "nav_scores")
        )
    }

    AdaptiveNavigationScaffold(
        items = items,
        currentRoute = currentRoute,
        pendingSyncCount = 0,
        onNavigate = { route ->
            if (route != ROUTE_PLAY) gameViewModel.pauseGame()
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    ) { innerModifier ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_PLAY,
            modifier = innerModifier
        ) {
            composable(ROUTE_PLAY) {
                PlayScreen(
                    viewModel = gameViewModel,
                    isGuestOfflineMode = true,
                    onRequestSignIn = {
                        gameViewModel.pauseGame()
                        onExitOfflineToSignIn()
                    }
                )
            }
            composable(ROUTE_SCORES) {
                ScoresScreen(
                    gameViewModel = gameViewModel,
                    userDisplayName = null,
                    userEmail = null,
                    isSignedIn = false,
                    onSignInClicked = {
                        gameViewModel.pauseGame()
                        onExitOfflineToSignIn()
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedApp(
    user: FirebaseUser,
    networkMonitor: NetworkMonitor,
    onSignOut: () -> Unit
) {
    val uid = user.uid
    val displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Arcade Player"

    val leaderboardViewModel: LeaderboardViewModel = viewModel(
        key = "lb_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val localDao = TetriDatabase.getInstance(app).localScoreDao()
                val repository = LeaderboardRepository(db = db, localDao = localDao)
                LeaderboardViewModel(
                    repository = repository,
                    localDao = localDao,
                    networkMonitor = networkMonitor,
                    currentUserId = uid,
                    displayName = displayName
                )
            }
        }
    )

    val gameViewModel: GameViewModel = viewModel(
        key = "game_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val localDao = TetriDatabase.getInstance(app).localScoreDao()
                val savedGameStore = SavedGameStore(app)
                val repository = LeaderboardRepository(db = db, localDao = localDao)
                GameViewModel(
                    localDao = localDao,
                    savedGameStore = savedGameStore,
                    networkMonitor = networkMonitor,
                    onScoreCompleted = { score ->
                        repository.saveLocalAndTrySync(score, displayName)
                    }
                )
            }
        }
    )

    PauseGameOnLifecyclePause(gameViewModel)

    val pendingCount by gameViewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isSyncing by leaderboardViewModel.isSyncing.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_PLAY

    val items = remember {
        listOf(
            NavDestinationItem(ROUTE_PLAY, R.string.nav_play, Icons.Filled.Gamepad, Icons.Outlined.Gamepad, "nav_play"),
            NavDestinationItem(ROUTE_LEADERBOARD, R.string.nav_global, Icons.Filled.Leaderboard, Icons.Outlined.Leaderboard, "nav_global"),
            NavDestinationItem(ROUTE_SCORES, R.string.nav_scores, Icons.Filled.History, Icons.Outlined.History, "nav_scores")
        )
    }

    AdaptiveNavigationScaffold(
        items = items,
        currentRoute = currentRoute,
        pendingSyncCount = pendingCount,
        onNavigate = { route ->
            if (route != ROUTE_PLAY) gameViewModel.pauseGame()
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    ) { innerModifier ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_PLAY,
            modifier = innerModifier
        ) {
            composable(ROUTE_PLAY) {
                PlayScreen(
                    viewModel = gameViewModel,
                    isGuestOfflineMode = false
                )
            }
            composable(ROUTE_LEADERBOARD) {
                LeaderboardScreen(
                    viewModel = leaderboardViewModel,
                    currentUserId = uid,
                    pendingSyncCount = pendingCount
                )
            }
            composable(ROUTE_SCORES) {
                ScoresScreen(
                    gameViewModel = gameViewModel,
                    userDisplayName = displayName,
                    userEmail = user.email,
                    isSignedIn = true,
                    isSyncing = isSyncing,
                    onSyncClicked = { leaderboardViewModel.syncPendingScores() },
                    onSignOutClicked = {
                        gameViewModel.pauseGame()
                        onSignOut()
                    }
                )
            }
        }
    }
}

@Composable
private fun AdaptiveNavigationScaffold(
    items: List<NavDestinationItem>,
    currentRoute: String,
    pendingSyncCount: Int,
    onNavigate: (String) -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
    ) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Scaffold(
                containerColor = ObsidianNight,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        items.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onNavigate(item.route) },
                                icon = {
                                    NavTabIcon(item = item, selected = selected, pendingSyncCount = pendingSyncCount)
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ObsidianElevated,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                    content(Modifier.weight(1f).fillMaxHeight())
                }
            }
        } else {
            Scaffold(
                containerColor = ObsidianNight,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        tonalElevation = 0.dp
                    ) {
                        items.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onNavigate(item.route) },
                                icon = {
                                    NavTabIcon(item = item, selected = selected, pendingSyncCount = pendingSyncCount)
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ObsidianElevated,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                content(Modifier.fillMaxSize().padding(innerPadding))
            }
        }
    }
}

@Composable
private fun NavTabIcon(
    item: NavDestinationItem,
    selected: Boolean,
    pendingSyncCount: Int
) {
    val icon = if (selected) item.selectedIcon else item.unselectedIcon
    if (item.route == ROUTE_SCORES && pendingSyncCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(pendingSyncCount.coerceAtMost(99).toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(item.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(item.labelRes))
    }
}

@Composable
private fun PauseGameOnLifecyclePause(gameViewModel: GameViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, gameViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                gameViewModel.pauseGame(persistSnapshot = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}
