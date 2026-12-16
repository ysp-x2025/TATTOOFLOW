package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Menu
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.example.data.Booking
import com.example.data.Studio
import com.example.data.StudioOperationsRepository
import com.example.data.StudioRepository
import com.example.data.authStateFlow
import com.example.data.signOut
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.LocalePreferences
import com.example.i18n.ProvideAppLocalization
import com.example.ui.components.LuxuryErrorState
import com.example.ui.components.LuxuryLoadingState
import com.example.ui.screens.ArtistsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookingsScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DesignsScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.ObsidianPrimary
import com.example.ui.theme.TattooFlowTheme
import com.example.ui.viewmodel.SessionViewModel
import com.example.ui.viewmodel.StudioWorkspaceViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private object Routes {
    const val DASHBOARD = "dashboard"
    const val BOOKINGS = "bookings"
    const val CUSTOMERS = "customers"
    const val FINANCE = "finance"
    const val MORE = "more"
    const val ARTISTS = "artists"
    const val DESIGNS = "designs"
    const val INVENTORY = "inventory"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
}

private data class BottomTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianPrimary.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianPrimary.toArgb())
        )
        setContent {
            TattooFlowTheme {
                TattooFlowRoot()
            }
        }
    }
}

@Composable
private fun TattooFlowRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localePrefs = remember(context) { LocalePreferences(context) }
    val appLanguage by localePrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)
    val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    ProvideAppLocalization(language = appLanguage) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                selectedLanguage = appLanguage,
                onSelectLanguage = { lang -> scope.launch { localePrefs.setLanguage(lang) } },
                onAuthSuccess = {}
            )
        } else {
            key(user.uid) {
                AuthenticatedSessionHost(user = user)
            }
        }
    }
}

@Composable
private fun AuthenticatedSessionHost(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = LocalAppStrings.current

    val sessionViewModel: SessionViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SessionViewModel(
                    repository = StudioRepository(db),
                    localePreferences = LocalePreferences(app),
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: "Studio Owner",
                    userEmail = user.email,
                    userPhotoUrl = user.photoUrl?.toString()
                )
            }
        }
    )

    val sessionState by sessionViewModel.sessionState.collectAsStateWithLifecycle()
    val language by sessionViewModel.preferredLanguage.collectAsStateWithLifecycle()
    val sessionBusy by sessionViewModel.busy.collectAsStateWithLifecycle()
    val sessionFeedback by sessionViewModel.feedback.collectAsStateWithLifecycle()

    ProvideAppLocalization(language = language) {
        when (val state = sessionState) {
            UiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianPrimary)
            ) {
                LuxuryLoadingState()
            }

            is UiState.Error -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianPrimary)
                    .padding(24.dp)
            ) {
                LuxuryErrorState(message = state.message)
            }

            is UiState.Success -> {
                val studio = state.data.activeStudio
                if (studio == null) {
                    OnboardingScreen(
                        defaultOwnerName = user.displayName ?: "",
                        defaultEmail = user.email ?: "",
                        selectedLanguage = language,
                        onSelectLanguage = sessionViewModel::setLanguage,
                        busy = sessionBusy,
                        errorMessage = sessionFeedback,
                        onCreateStudio = sessionViewModel::createStudio,
                        onSignOut = { signOut(credentialManager, scope) }
                    )
                } else {
                    key(studio.id) {
                        StudioWorkspaceShell(
                            user = user,
                            studio = studio,
                            sessionViewModel = sessionViewModel,
                            onSignOut = { signOut(credentialManager, scope) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioWorkspaceShell(
    user: FirebaseUser,
    studio: Studio,
    sessionViewModel: SessionViewModel,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val workspaceViewModel: StudioWorkspaceViewModel = viewModel(
        key = "${user.uid}:${studio.id}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                StudioWorkspaceViewModel(
                    repository = StudioOperationsRepository(db),
                    studioId = studio.id
                )
            }
        }
    )

    val workspaceState by workspaceViewModel.workspaceState.collectAsStateWithLifecycle()
    val workspaceBusy by workspaceViewModel.busy.collectAsStateWithLifecycle()
    val workspaceFeedback by workspaceViewModel.feedback.collectAsStateWithLifecycle()
    val sessionBusy by sessionViewModel.busy.collectAsStateWithLifecycle()
    val sessionFeedback by sessionViewModel.feedback.collectAsStateWithLifecycle()
    val sessionDataState by sessionViewModel.sessionState.collectAsStateWithLifecycle()
    val membersState by sessionViewModel.membersState.collectAsStateWithLifecycle()
    val logsState by sessionViewModel.activityLogsState.collectAsStateWithLifecycle()

    var bookingEditorTrigger by remember { mutableIntStateOf(0) }
    var customerEditorTrigger by remember { mutableIntStateOf(0) }
    var paymentEditorTrigger by remember { mutableIntStateOf(0) }
    var designEditorTrigger by remember { mutableIntStateOf(0) }
    var paymentTargetBooking by remember { mutableStateOf<Booking?>(null) }

    LaunchedEffect(workspaceFeedback) {
        workspaceFeedback?.let {
            snackbarHostState.showSnackbar(it)
            workspaceViewModel.clearFeedback()
        }
    }
    LaunchedEffect(sessionFeedback) {
        sessionFeedback?.let {
            snackbarHostState.showSnackbar(it)
            sessionViewModel.clearFeedback()
        }
    }

    val navItems = listOf(
        BottomTabItem(Routes.DASHBOARD, strings.navDashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
        BottomTabItem(Routes.BOOKINGS, strings.navBookings, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
        BottomTabItem(Routes.CUSTOMERS, strings.navCustomers, Icons.Filled.Group, Icons.Outlined.Group),
        BottomTabItem(Routes.FINANCE, strings.navFinance, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
        BottomTabItem(Routes.MORE, strings.navMore, Icons.Filled.Menu, Icons.Outlined.Menu)
    )
    val primaryRoutes = remember { navItems.map { it.route }.toSet() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val actorName = (sessionDataState as? UiState.Success)?.data?.profile?.displayName
        ?: user.displayName ?: "Studio Owner"

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianPrimary)) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianPrimary,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && currentRoute in primaryRoutes) {
                    NavigationBar(
                        containerColor = studioColors.backgroundSecondary,
                        contentColor = studioColors.textPrimary
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = studioColors.goldAccent,
                                    selectedTextColor = studioColors.goldHighlight,
                                    indicatorColor = studioColors.goldTint,
                                    unselectedIconColor = studioColors.textMuted,
                                    unselectedTextColor = studioColors.textMuted
                                ),
                                modifier = Modifier.testTag("nav_${item.route}")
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
                if (useRail && currentRoute in primaryRoutes) {
                    NavigationRail(
                        containerColor = studioColors.backgroundSecondary,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = studioColors.goldAccent,
                                    selectedTextColor = studioColors.goldHighlight,
                                    indicatorColor = studioColors.goldTint,
                                    unselectedIconColor = studioColors.textMuted,
                                    unselectedTextColor = studioColors.textMuted
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (val ws = workspaceState) {
                        UiState.Loading -> LuxuryLoadingState()
                        is UiState.Error -> Box(Modifier.padding(20.dp)) {
                            LuxuryErrorState(message = ws.message)
                        }
                        is UiState.Success -> {
                            val data = ws.data
                            val financeMetrics = remember(data, studio.timezone) {
                                workspaceViewModel.computeFinanceMetrics(data, studio.timezone)
                            }
                            val logs = (logsState as? UiState.Success)?.data ?: emptyList()
                            val members = (membersState as? UiState.Success)?.data ?: emptyList()
                            val profile = (sessionDataState as? UiState.Success)?.data?.profile

                            NavHost(
                                navController = navController,
                                startDestination = Routes.DASHBOARD
                            ) {
                                composable(Routes.DASHBOARD) {
                                    DashboardScreen(
                                        studio = studio,
                                        data = data,
                                        metrics = financeMetrics,
                                        activityLogs = logs,
                                        onQuickNewBooking = {
                                            bookingEditorTrigger++
                                            navigateTopTab(Routes.BOOKINGS)
                                        },
                                        onQuickAddCustomer = {
                                            customerEditorTrigger++
                                            navigateTopTab(Routes.CUSTOMERS)
                                        },
                                        onQuickRecordPayment = {
                                            paymentTargetBooking = null
                                            paymentEditorTrigger++
                                            navigateTopTab(Routes.FINANCE)
                                        },
                                        onQuickAddDesign = {
                                            designEditorTrigger++
                                            navController.navigate(Routes.DESIGNS)
                                        },
                                        onOpenBookings = { navigateTopTab(Routes.BOOKINGS) },
                                        onOpenCustomers = { navigateTopTab(Routes.CUSTOMERS) },
                                        onOpenFinance = { navigateTopTab(Routes.FINANCE) },
                                        onOpenArtists = { navController.navigate(Routes.ARTISTS) }
                                    )
                                }

                                composable(Routes.BOOKINGS) {
                                    BookingsScreen(
                                        studio = studio,
                                        bookings = data.bookings,
                                        customers = data.customers,
                                        artists = data.artists,
                                        designs = data.designs,
                                        busy = workspaceBusy,
                                        openEditorTrigger = bookingEditorTrigger,
                                        onCheckOverlap = { artId, start, dur, excludeId ->
                                            workspaceViewModel.hasArtistOverlap(data.bookings, artId, start, dur, excludeId)
                                        },
                                        onSaveBooking = { id, cust, art, title, desc, placement, start, dur, total, dep, status, notes, designId ->
                                            workspaceViewModel.saveBooking(
                                                studio, actorName, id, cust, art, title, desc, placement,
                                                start, dur, total, dep, status, notes, designId, strings.savedSuccess
                                            )
                                        },
                                        onUpdateStatus = { booking, newStatus ->
                                            workspaceViewModel.updateBookingStatus(studio, actorName, booking, newStatus, strings.savedSuccess)
                                        },
                                        onRecordDeposit = { booking ->
                                            paymentTargetBooking = booking
                                            paymentEditorTrigger++
                                            navigateTopTab(Routes.FINANCE)
                                        }
                                    )
                                }

                                composable(Routes.CUSTOMERS) {
                                    CustomersScreen(
                                        studio = studio,
                                        customers = data.customers,
                                        bookings = data.bookings,
                                        payments = data.payments,
                                        busy = workspaceBusy,
                                        openEditorTrigger = customerEditorTrigger,
                                        onSaveCustomer = { id, name, phone, email, dob, notes, refs ->
                                            workspaceViewModel.saveCustomer(
                                                studio, actorName, id, name, phone, email, dob, notes, refs, strings.savedSuccess
                                            )
                                        },
                                        onDeleteCustomer = { custId ->
                                            workspaceViewModel.deleteCustomer(custId, strings.savedSuccess)
                                        }
                                    )
                                }

                                composable(Routes.FINANCE) {
                                    FinanceScreen(
                                        studio = studio,
                                        metrics = financeMetrics,
                                        payments = data.payments,
                                        expenses = data.expenses,
                                        bookings = data.bookings,
                                        customers = data.customers,
                                        busy = workspaceBusy,
                                        openPaymentTrigger = paymentEditorTrigger,
                                        preselectedBooking = paymentTargetBooking,
                                        onRecordPayment = { booking, cust, fallback, amt, type, method, notes ->
                                            workspaceViewModel.recordPayment(
                                                studio, actorName, booking, cust, fallback, amt, type, method, notes, strings.savedSuccess
                                            )
                                        },
                                        onAddExpense = { cat, title, amt, vendor, notes ->
                                            workspaceViewModel.addExpense(studio, actorName, cat, title, amt, vendor, notes, strings.savedSuccess)
                                        },
                                        onDeleteExpense = { expId ->
                                            workspaceViewModel.deleteExpense(expId, strings.savedSuccess)
                                        }
                                    )
                                }

                                composable(Routes.MORE) {
                                    MoreScreen(
                                        studio = studio,
                                        artistsCount = data.artists.size,
                                        designsCount = data.designs.size,
                                        lowStockCount = data.inventoryItems.count { it.lowStock },
                                        onOpenArtists = { navController.navigate(Routes.ARTISTS) },
                                        onOpenDesigns = { navController.navigate(Routes.DESIGNS) },
                                        onOpenInventory = { navController.navigate(Routes.INVENTORY) },
                                        onOpenReports = { navController.navigate(Routes.REPORTS) },
                                        onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                                    )
                                }

                                composable(Routes.ARTISTS) {
                                    ArtistsScreen(
                                        studio = studio,
                                        artists = data.artists,
                                        bookings = data.bookings,
                                        payments = data.payments,
                                        busy = workspaceBusy,
                                        onBack = { navController.popBackStack() },
                                        onToggleAvailability = { artist ->
                                            workspaceViewModel.toggleArtistAvailability(studio, artist)
                                        },
                                        onSaveArtist = { id, name, spec, comm, days, hours, bio, phone, avail ->
                                            workspaceViewModel.saveArtist(
                                                studio, actorName, id, name, spec, comm, days, hours, bio, phone, avail, strings.savedSuccess
                                            )
                                        }
                                    )
                                }

                                composable(Routes.DESIGNS) {
                                    DesignsScreen(
                                        designs = data.designs,
                                        customers = data.customers,
                                        bookings = data.bookings,
                                        busy = workspaceBusy,
                                        openEditorTrigger = designEditorTrigger,
                                        onBack = { navController.popBackStack() },
                                        onToggleFavorite = { design -> workspaceViewModel.toggleDesignFavorite(design) },
                                        onDeleteDesign = { id -> workspaceViewModel.deleteDesign(id, strings.savedSuccess) },
                                        onSaveDesign = { id, title, cat, tags, notes, uri, fav, bookingId, custId ->
                                            workspaceViewModel.saveDesign(
                                                studio, actorName, id, title, cat, tags, notes, uri, fav, bookingId, custId, strings.savedSuccess
                                            )
                                        }
                                    )
                                }

                                composable(Routes.INVENTORY) {
                                    InventoryScreen(
                                        studio = studio,
                                        items = data.inventoryItems,
                                        transactions = data.inventoryTransactions,
                                        busy = workspaceBusy,
                                        onBack = { navController.popBackStack() },
                                        onSaveItem = { id, name, cat, qty, minAlert, unit, cost, supplier, notes ->
                                            workspaceViewModel.saveInventoryItem(
                                                studio, actorName, id, name, cat, qty, minAlert, unit, cost, supplier, notes, strings.savedSuccess
                                            )
                                        },
                                        onAdjustStock = { item, delta, reason ->
                                            workspaceViewModel.adjustInventoryStock(studio, actorName, item, delta, reason, strings.savedSuccess)
                                        },
                                        onDeleteItem = { id -> workspaceViewModel.deleteInventoryItem(id, strings.savedSuccess) }
                                    )
                                }

                                composable(Routes.REPORTS) {
                                    ReportsScreen(
                                        studio = studio,
                                        data = data,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(Routes.SETTINGS) {
                                    SettingsScreen(
                                        studio = studio,
                                        userProfile = profile,
                                        members = members,
                                        activityLogs = logs,
                                        busy = sessionBusy,
                                        onBack = { navController.popBackStack() },
                                        onSelectLanguage = sessionViewModel::setLanguage,
                                        onUpdateStudio = { name, addr, phone, email, curr, tz, lang, dep ->
                                            sessionViewModel.updateStudioSettings(
                                                studio, name, addr, phone, email, curr, tz, lang, dep, strings.savedSuccess
                                            )
                                        },
                                        onAddMember = { uid, name, email, role ->
                                            sessionViewModel.addTeamMember(studio, uid, name, email, role, strings.savedSuccess)
                                        },
                                        onSignOut = onSignOut
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
