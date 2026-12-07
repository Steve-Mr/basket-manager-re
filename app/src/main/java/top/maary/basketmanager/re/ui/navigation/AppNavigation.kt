package top.maary.basketmanager.re.ui.navigation

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.ui.components.parseTeamColor
import top.maary.basketmanager.re.ui.screens.*
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel
import top.maary.basketmanager.re.ui.viewmodel.MainViewModel

enum class AppEntryScreen {
    MAIN_MENU,
    SELECT_TEAM,
    HOME
}

sealed interface HomeRoute {
    data object News : HomeRoute
    data class Team(val teamId: Long, val initialTab: Int = 0) : HomeRoute
    data class Player(val playerId: Long, val initialTab: Int = 0) : HomeRoute
    data class Calendar(val initialMatchday: Int? = null, val initialMatchId: Long? = null) : HomeRoute
    data object Classification : HomeRoute
    data object Playoffs : HomeRoute
    data object Top100 : HomeRoute
    data object Rookies : HomeRoute
    data object Trade : HomeRoute
    data object FreeAgents : HomeRoute
    data object Renewals : HomeRoute
    data object Draft : HomeRoute
    data class Finances(val teamId: Long? = null) : HomeRoute
    data object Challenges : HomeRoute
    data object Guide : HomeRoute
}

@Composable
fun AppNavigation(
    mainViewModel: MainViewModel = viewModel(),
    dashboardViewModel: GameDashboardViewModel = viewModel()
) {
    var currentScreen by remember { mutableStateOf(AppEntryScreen.MAIN_MENU) }
    var selectedGameName by remember { mutableStateOf("Franchise") }
    var customRosterUri by remember { mutableStateOf<Uri?>(null) }

    when (currentScreen) {
        AppEntryScreen.MAIN_MENU -> {
            MainMenuScreen(
                viewModel = mainViewModel,
                onNavigateToSelectTeam = { name, uri ->
                    selectedGameName = name
                    customRosterUri = uri
                    currentScreen = AppEntryScreen.SELECT_TEAM
                },
                onNavigateToGame = { gameId ->
                    dashboardViewModel.loadGame(gameId)
                    currentScreen = AppEntryScreen.HOME
                }
            )
        }

        AppEntryScreen.SELECT_TEAM -> {
            SelectTeamScreen(
                gameName = selectedGameName,
                customRosterUri = customRosterUri,
                viewModel = mainViewModel,
                onBack = { currentScreen = AppEntryScreen.MAIN_MENU },
                onGameCreated = { gameId ->
                    dashboardViewModel.loadGame(gameId)
                    currentScreen = AppEntryScreen.HOME
                }
            )
        }

        AppEntryScreen.HOME -> {
            HomeShell(
                viewModel = dashboardViewModel,
                onExitToMainMenu = {
                    mainViewModel.loadSavedGames()
                    currentScreen = AppEntryScreen.MAIN_MENU
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeShell(
    viewModel: GameDashboardViewModel,
    onExitToMainMenu: () -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val game by viewModel.game.collectAsState()
    val userTeam by viewModel.userTeam.collectAsState()
    val allTeams by viewModel.allTeams.collectAsState()
    val allPlayers by viewModel.allPlayers.collectAsState()
    val userRoster by viewModel.userRoster.collectAsState()
    val newsList by viewModel.news.collectAsState()
    val playoffSeries by viewModel.playoffSeries.collectAsState()
    val draftPicks by viewModel.draftPicks.collectAsState()
    val draftProspects by viewModel.draftProspects.collectAsState()
    val userSchedule by viewModel.userTeamSchedule.collectAsState()
    val isSimulating by viewModel.isSimulating.collectAsState()
    val simulationProgressText by viewModel.simulationProgressText.collectAsState()

    val currentMatchday = game?.currentMatchday ?: 1
    val currentSeason = game?.currentSeason ?: 1
    val userTeamId = userTeam?.id ?: -1L
    val teamMap = remember(allTeams) { allTeams.associateBy { it.id } }
    val playerMap = remember(allPlayers) { allPlayers.associateBy { it.id } }

    // Navigation backstack starting at News (BM15 default home)
    val backStack = remember(game?.id) {
        mutableStateListOf<HomeRoute>(HomeRoute.News)
    }
    val currentRoute = backStack.lastOrNull() ?: HomeRoute.News

    fun navigateTopLevel(route: HomeRoute) {
        backStack.clear()
        if (route !is HomeRoute.News) {
            backStack.add(HomeRoute.News)
        }
        backStack.add(route)
        scope.launch { drawerState.close() }
    }

    fun pushRoute(route: HomeRoute) {
        if (backStack.lastOrNull() != route) {
            backStack.add(route)
        }
        scope.launch { drawerState.close() }
    }

    // Dialog states
    var showExitDialog by remember { mutableStateOf(false) }
    var pendingMultiDayTarget by remember { mutableStateOf<Int?>(null) }
    var showInvalidLineupDialog by remember { mutableStateOf(false) }
    var showRenewalWarningDialog by remember { mutableStateOf(false) }
    var showDraftWarningDialog by remember { mutableStateOf(false) }
    var showFreeAgencyConfirmDialog by remember { mutableStateOf(false) }
    var errorDialogMessage by remember { mutableStateOf<String?>(null) }
    var simPausedMessage by remember { mutableStateOf<String?>(null) }
    var injuredAlertPlayers by remember { mutableStateOf<List<Player>>(emptyList()) }

    val errFreeAgencyMsg = stringResource(R.string.error_free_agency)

    // Today's opponent for "Analize" drawer item
    val todayUserMatch = remember(userSchedule, currentMatchday, userTeamId) {
        userSchedule.find { it.matchday == currentMatchday }
    }
    val todayOpponentInfo = remember(todayUserMatch, userTeamId, teamMap) {
        todayUserMatch?.let { m ->
            val isLocal = m.teamLocalId == userTeamId
            val oppId = if (isLocal) m.teamVisitorId else m.teamLocalId
            val oppName = teamMap[oppId]?.name ?: "?"
            val badge = if (isLocal) oppName else "@ $oppName"
            oppId to badge
        }
    }

    // Latest matchday news count for News badge
    val todayNewsCount = remember(newsList, currentMatchday) {
        val latestDay = newsList.maxOfOrNull { it.matchday } ?: currentMatchday
        newsList.count { it.matchday == latestDay }
    }

    fun triggerSingleDayAdvance(skipOffseasonChecks: Boolean = false) {
        if (currentMatchday in 227..229 && !skipOffseasonChecks) {
            val hasExpiring = userRoster.any { it.yearsContract <= 1 }
            if (hasExpiring) {
                showRenewalWarningDialog = true
                return
            }
        }
        if (currentMatchday in 231..232 && !skipOffseasonChecks) {
            val round = if (currentMatchday == 231) 1 else 2
            val hasPendingPick = draftPicks.any { it.round == round && it.currentTeamId == userTeamId && it.position != null }
            // Only warn if draft prospects remain and user still holds an unpicked pick
            if (hasPendingPick && draftProspects.isNotEmpty()) {
                val totalPicked = 90 - draftProspects.size
                val roundOffset = if (round == 1) 0 else 30
                val hasUnpickedUserPick = draftPicks.any {
                    it.round == round &&
                        it.currentTeamId == userTeamId &&
                        (it.position ?: 99) + roundOffset > totalPicked
                }
                if (hasUnpickedUserPick) {
                    showDraftWarningDialog = true
                    return
                }
            }
        }
        if (currentMatchday >= 233 && !skipOffseasonChecks) {
            if (userRoster.size < 13) {
                errorDialogMessage = errFreeAgencyMsg
                return
            }
            if (currentMatchday == 234) {
                showFreeAgencyConfirmDialog = true
                return
            }
        }
        if (currentMatchday < 226 && !viewModel.validateUserLineup()) {
            showInvalidLineupDialog = true
            return
        }
        viewModel.advanceDay(
            autoAdjustIfInjured = false,
            onHaltOnInjury = { injured -> injuredAlertPlayers = injured },
            onFinished = { navigateTopLevel(HomeRoute.News) }
        )
    }

    fun requestPlayDays(days: Int) {
        scope.launch { drawerState.close() }
        if (days == 1) {
            triggerSingleDayAdvance()
        } else {
            val target = (currentMatchday + days).coerceAtMost(226)
            pendingMultiDayTarget = target
        }
    }

    fun requestPlayToMatchday(targetDay: Int) {
        scope.launch { drawerState.close() }
        if (targetDay <= currentMatchday) return
        if (targetDay == currentMatchday + 1) {
            triggerSingleDayAdvance()
        } else {
            pendingMultiDayTarget = targetDay.coerceAtMost(226)
        }
    }

    BackHandler {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            backStack.size > 1 -> backStack.removeAt(backStack.lastIndex)
            else -> showExitDialog = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(276.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp)
                ) {
                    // Compact team header in drawer
                    val teamAccent = userTeam?.let { parseTeamColor(it.colorHex, MaterialTheme.colorScheme.primary) }
                        ?: MaterialTheme.colorScheme.primary
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = userTeam?.fullName ?: stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.season_day_subtitle, currentSeason, currentMatchday, userTeam?.name ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(thickness = 2.dp, color = teamAccent)

                    // Section 1: Next game
                    DrawerSectionHeader(stringResource(R.string.home_drawer_game))
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_play,
                        label = stringResource(R.string.home_drawer_game_play_1),
                        selected = false,
                        onClick = { requestPlayDays(1) }
                    )
                    if (currentMatchday < 226) {
                        DrawerMenuItem(
                            iconRes = R.drawable.drawer_play,
                            label = stringResource(R.string.home_drawer_game_play_7),
                            selected = false,
                            onClick = { requestPlayDays(7) }
                        )
                        DrawerMenuItem(
                            iconRes = R.drawable.drawer_play,
                            label = stringResource(R.string.home_drawer_game_play_30),
                            selected = false,
                            onClick = { requestPlayDays(30) }
                        )
                    }
                    if (todayOpponentInfo != null) {
                        DrawerMenuItem(
                            iconRes = R.drawable.drawer_analize,
                            label = stringResource(R.string.home_drawer_game_analize),
                            badge = todayOpponentInfo.second,
                            selected = currentRoute is HomeRoute.Team && currentRoute.teamId == todayOpponentInfo.first,
                            onClick = { pushRoute(HomeRoute.Team(todayOpponentInfo.first)) }
                        )
                    }

                    // Section 2: Management
                    DrawerSectionHeader(stringResource(R.string.home_drawer_management))
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_team,
                        label = stringResource(R.string.home_drawer_management_team),
                        selected = currentRoute is HomeRoute.Team && currentRoute.teamId == userTeamId,
                        onClick = { navigateTopLevel(HomeRoute.Team(userTeamId)) }
                    )
                    if (currentMatchday >= 167 || playoffSeries.isNotEmpty()) {
                        DrawerMenuItem(
                            iconRes = R.drawable.drawer_playoffs,
                            label = stringResource(R.string.home_drawer_management_playoffs),
                            selected = currentRoute is HomeRoute.Playoffs,
                            onClick = { navigateTopLevel(HomeRoute.Playoffs) }
                        )
                    }
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_classification,
                        label = stringResource(R.string.home_drawer_management_classification),
                        selected = currentRoute is HomeRoute.Classification,
                        onClick = { navigateTopLevel(HomeRoute.Classification) }
                    )
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_calendar,
                        label = stringResource(R.string.home_drawer_management_calendar),
                        selected = currentRoute is HomeRoute.Calendar,
                        onClick = { navigateTopLevel(HomeRoute.Calendar()) }
                    )
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_news,
                        label = stringResource(R.string.home_drawer_management_news),
                        badge = if (todayNewsCount > 0) "$todayNewsCount" else null,
                        selected = currentRoute is HomeRoute.News,
                        onClick = { navigateTopLevel(HomeRoute.News) }
                    )

                    // Section 3: Market
                    DrawerSectionHeader(stringResource(R.string.home_drawer_market))
                    if (currentMatchday in 227..229) {
                        DrawerMenuItem(
                            iconRes = R.drawable.drawer_renewals,
                            label = stringResource(R.string.home_drawer_market_renewals),
                            selected = currentRoute is HomeRoute.Renewals,
                            onClick = { navigateTopLevel(HomeRoute.Renewals) }
                        )
                    }
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_draft,
                        label = stringResource(R.string.home_drawer_market_draft),
                        badge = when (currentMatchday) {
                            231 -> "1"
                            232 -> "2"
                            else -> null
                        },
                        selected = currentRoute is HomeRoute.Draft,
                        onClick = { navigateTopLevel(HomeRoute.Draft) }
                    )
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_trade,
                        label = stringResource(R.string.home_drawer_market_trades),
                        selected = currentRoute is HomeRoute.Trade,
                        onClick = { navigateTopLevel(HomeRoute.Trade) }
                    )
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_free_agents,
                        label = stringResource(R.string.home_drawer_market_free_agents),
                        selected = currentRoute is HomeRoute.FreeAgents,
                        onClick = { navigateTopLevel(HomeRoute.FreeAgents) }
                    )
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_finances,
                        label = stringResource(R.string.home_drawer_market_finances),
                        selected = currentRoute is HomeRoute.Finances,
                        onClick = { navigateTopLevel(HomeRoute.Finances(userTeamId)) }
                    )

                    // Section 4: Top
                    DrawerSectionHeader(stringResource(R.string.home_drawer_top))
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_all_players,
                        label = stringResource(R.string.home_drawer_top_100),
                        selected = currentRoute is HomeRoute.Top100,
                        onClick = { navigateTopLevel(HomeRoute.Top100) }
                    )
                    if (currentMatchday !in 231..232) {
                        DrawerMenuItem(
                            iconRes = R.drawable.drawer_all_players,
                            label = stringResource(R.string.home_drawer_top_rookies),
                            selected = currentRoute is HomeRoute.Rookies,
                            onClick = { navigateTopLevel(HomeRoute.Rookies) }
                        )
                    }

                    // Section 5: Other
                    DrawerSectionHeader(stringResource(R.string.home_drawer_other))
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_challenges,
                        label = stringResource(R.string.home_drawer_other_challenges),
                        selected = currentRoute is HomeRoute.Challenges,
                        onClick = { navigateTopLevel(HomeRoute.Challenges) }
                    )
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_guide,
                        label = stringResource(R.string.home_drawer_other_guide),
                        selected = currentRoute is HomeRoute.Guide,
                        onClick = { navigateTopLevel(HomeRoute.Guide) }
                    )
                    DrawerMenuItem(
                        iconRes = R.drawable.drawer_exit,
                        label = stringResource(R.string.home_drawer_other_exit),
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showExitDialog = true
                        }
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = routeTitle(currentRoute, teamMap, playerMap),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.season_day_subtitle,
                                    currentSeason,
                                    currentMatchday,
                                    userTeam?.name ?: ""
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    },
                    navigationIcon = {
                        val isDrillDown = backStack.size > 1 &&
                            (currentRoute is HomeRoute.Player ||
                                (currentRoute is HomeRoute.Team && currentRoute.teamId != userTeamId))
                        if (isDrillDown) {
                            IconButton(onClick = { backStack.removeAt(backStack.lastIndex) }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.nav_back)
                                )
                            }
                        } else {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(
                                    Icons.Default.Menu,
                                    contentDescription = stringResource(R.string.home_drawer_open)
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { requestPlayDays(1) },
                            enabled = !isSimulating
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = stringResource(R.string.home_drawer_game_play_1)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (val route = currentRoute) {
                    is HomeRoute.News -> NewsScreen(
                        viewModel = viewModel,
                        onNavigate = { pushRoute(it) }
                    )
                    is HomeRoute.Team -> TeamScreen(
                        teamId = route.teamId,
                        initialTab = route.initialTab,
                        viewModel = viewModel,
                        onNavigateToPlayer = { pid, tab -> pushRoute(HomeRoute.Player(pid, tab)) },
                        onNavigateToFinances = { tid -> pushRoute(HomeRoute.Finances(tid)) }
                    )
                    is HomeRoute.Player -> PlayerScreen(
                        playerId = route.playerId,
                        initialTab = route.initialTab,
                        viewModel = viewModel,
                        onNavigateToTeam = { tid -> pushRoute(HomeRoute.Team(tid)) }
                    )
                    is HomeRoute.Calendar -> CalendarScreen(
                        initialMatchday = route.initialMatchday,
                        initialMatchId = route.initialMatchId,
                        viewModel = viewModel,
                        onRequestPlayToDay = { day -> requestPlayToMatchday(day) },
                        onNavigateToTeam = { tid -> pushRoute(HomeRoute.Team(tid)) },
                        onNavigateToPlayer = { pid -> pushRoute(HomeRoute.Player(pid, initialTab = 1)) }
                    )
                    is HomeRoute.Classification -> ClassificationScreen(
                        viewModel = viewModel,
                        onNavigateToTeam = { tid -> pushRoute(HomeRoute.Team(tid)) }
                    )
                    is HomeRoute.Playoffs -> PlayoffsScreen(
                        viewModel = viewModel,
                        onNavigateToTeam = { tid -> pushRoute(HomeRoute.Team(tid)) }
                    )
                    is HomeRoute.Top100 -> TopPlayersScreen(
                        rookiesOnly = false,
                        viewModel = viewModel,
                        onNavigateToPlayer = { pid, tab -> pushRoute(HomeRoute.Player(pid, tab)) }
                    )
                    is HomeRoute.Rookies -> TopPlayersScreen(
                        rookiesOnly = true,
                        viewModel = viewModel,
                        onNavigateToPlayer = { pid, tab -> pushRoute(HomeRoute.Player(pid, tab)) }
                    )
                    is HomeRoute.Trade -> TradeScreen(
                        viewModel = viewModel,
                        onNavigateToPlayer = { pid -> pushRoute(HomeRoute.Player(pid)) }
                    )
                    is HomeRoute.FreeAgents -> FreeAgentsScreen(
                        viewModel = viewModel,
                        onNavigateToPlayer = { pid -> pushRoute(HomeRoute.Player(pid)) }
                    )
                    is HomeRoute.Renewals -> RenewalsScreen(
                        viewModel = viewModel,
                        onNavigateToPlayer = { pid -> pushRoute(HomeRoute.Player(pid)) }
                    )
                    is HomeRoute.Draft -> DraftScreen(
                        viewModel = viewModel,
                        onAdvanceRound = { triggerSingleDayAdvance(skipOffseasonChecks = true) }
                    )
                    is HomeRoute.Finances -> FinancesScreen(
                        teamId = route.teamId ?: userTeamId,
                        viewModel = viewModel,
                        onNavigateToPlayer = { pid -> pushRoute(HomeRoute.Player(pid)) }
                    )
                    is HomeRoute.Challenges -> ChallengesScreen(viewModel = viewModel)
                    is HomeRoute.Guide -> GuideScreen()
                }

                if (isSimulating) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = simulationProgressText.ifBlank {
                                        stringResource(R.string.play_progress_dialog_playing, currentMatchday, "")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Multi-day Play Confirmation Dialog (warning_matchday_play: Auto / Manual / Cancel)
    pendingMultiDayTarget?.let { targetDay ->
        AlertDialog(
            onDismissRequest = { pendingMultiDayTarget = null },
            title = { Text(stringResource(R.string.warning_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.warning_matchday_play, targetDay)) },
            confirmButton = {
                Button(onClick = {
                    pendingMultiDayTarget = null
                    viewModel.autoSimulateToMatchday(
                        targetDay = targetDay,
                        autoLineup = true,
                        onPaused = { msg -> simPausedMessage = msg },
                        onFinished = { navigateTopLevel(HomeRoute.News) }
                    )
                }) {
                    Text(stringResource(R.string.button_play_auto))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { pendingMultiDayTarget = null }) {
                        Text(stringResource(R.string.button_cancel))
                    }
                    FilledTonalButton(onClick = {
                        pendingMultiDayTarget = null
                        viewModel.autoSimulateToMatchday(
                            targetDay = targetDay,
                            autoLineup = false,
                            onPaused = { msg -> simPausedMessage = msg },
                            onFinished = { navigateTopLevel(HomeRoute.News) }
                        )
                    }) {
                        Text(stringResource(R.string.button_play_manual))
                    }
                }
            }
        )
    }

    // Simulation Paused (Manual Lineup / Injury Halt) Dialog
    simPausedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { simPausedMessage = null },
            title = { Text(stringResource(R.string.sim_paused_injury_title), fontWeight = FontWeight.Bold) },
            text = { Text(msg.removePrefix("PAUSED_LINEUP:").removePrefix("PAUSED:").trim()) },
            confirmButton = {
                Button(onClick = {
                    simPausedMessage = null
                    navigateTopLevel(HomeRoute.Team(userTeamId, initialTab = 1))
                }) {
                    Text(stringResource(R.string.team_tab_lineup))
                }
            },
            dismissButton = {
                TextButton(onClick = { simPausedMessage = null }) {
                    Text(stringResource(R.string.button_close))
                }
            }
        )
    }

    // Invalid Lineup Dialog
    if (showInvalidLineupDialog) {
        AlertDialog(
            onDismissRequest = { showInvalidLineupDialog = false },
            title = { Text(stringResource(R.string.error_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.error_lineup_incorrect)) },
            confirmButton = {
                Button(onClick = {
                    showInvalidLineupDialog = false
                    viewModel.advanceDay(
                        autoAdjustIfInjured = true,
                        onFinished = { navigateTopLevel(HomeRoute.News) }
                    )
                }) {
                    Text(stringResource(R.string.team_squad_auto))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { showInvalidLineupDialog = false }) {
                        Text(stringResource(R.string.button_cancel))
                    }
                    FilledTonalButton(onClick = {
                        showInvalidLineupDialog = false
                        navigateTopLevel(HomeRoute.Team(userTeamId, initialTab = 1))
                    }) {
                        Text(stringResource(R.string.team_tab_lineup))
                    }
                }
            }
        )
    }

    // Injured Starters Alert
    if (injuredAlertPlayers.isNotEmpty()) {
        val names = injuredAlertPlayers.joinToString(", ") { "${it.name} (${it.stateInjury}d)" }
        AlertDialog(
            onDismissRequest = { injuredAlertPlayers = emptyList() },
            title = { Text(stringResource(R.string.warning_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.news_player_injured_body, names, injuredAlertPlayers.maxOf { it.stateInjury })) },
            confirmButton = {
                Button(onClick = {
                    injuredAlertPlayers = emptyList()
                    viewModel.advanceDay(
                        autoAdjustIfInjured = true,
                        onFinished = { navigateTopLevel(HomeRoute.News) }
                    )
                }) {
                    Text(stringResource(R.string.team_squad_auto))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    injuredAlertPlayers = emptyList()
                    navigateTopLevel(HomeRoute.Team(userTeamId, initialTab = 1))
                }) {
                    Text(stringResource(R.string.team_tab_lineup))
                }
            }
        )
    }

    // Renewals Warning Dialog
    if (showRenewalWarningDialog) {
        AlertDialog(
            onDismissRequest = { showRenewalWarningDialog = false },
            title = { Text(stringResource(R.string.warning_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.warning_players_to_renew2)) },
            confirmButton = {
                Button(onClick = {
                    showRenewalWarningDialog = false
                    navigateTopLevel(HomeRoute.Renewals)
                }) {
                    Text(stringResource(R.string.home_drawer_market_renewals))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRenewalWarningDialog = false
                    triggerSingleDayAdvance(skipOffseasonChecks = true)
                }) {
                    Text(stringResource(R.string.button_continue))
                }
            }
        )
    }

    // Draft Warning Dialog
    if (showDraftWarningDialog) {
        AlertDialog(
            onDismissRequest = { showDraftWarningDialog = false },
            title = { Text(stringResource(R.string.warning_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.warning_draft_round)) },
            confirmButton = {
                Button(onClick = {
                    showDraftWarningDialog = false
                    navigateTopLevel(HomeRoute.Draft)
                }) {
                    Text(stringResource(R.string.home_drawer_market_draft))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDraftWarningDialog = false
                    triggerSingleDayAdvance(skipOffseasonChecks = true)
                }) {
                    Text(stringResource(R.string.button_continue))
                }
            }
        )
    }

    // Free Agency Day End Confirmation
    if (showFreeAgencyConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showFreeAgencyConfirmDialog = false },
            title = { Text(stringResource(R.string.warning_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.warning_free_agency)) },
            confirmButton = {
                Button(onClick = {
                    showFreeAgencyConfirmDialog = false
                    triggerSingleDayAdvance(skipOffseasonChecks = true)
                }) {
                    Text(stringResource(R.string.button_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { showFreeAgencyConfirmDialog = false }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        )
    }

    // Generic Error Dialog
    errorDialogMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { errorDialogMessage = null },
            title = { Text(stringResource(R.string.error_title), fontWeight = FontWeight.Bold) },
            text = { Text(msg) },
            confirmButton = {
                Button(onClick = { errorDialogMessage = null }) {
                    Text(stringResource(R.string.button_accept))
                }
            }
        )
    }

    // Exit Confirmation Dialog
    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(stringResource(R.string.info_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.info_exit)) },
            confirmButton = {
                Button(onClick = {
                    showExitDialog = false
                    onExitToMainMenu()
                }) {
                    Text(stringResource(R.string.button_exit))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        )
    }
}

@Composable
private fun DrawerSectionHeader(title: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 12.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
private fun DrawerMenuItem(
    @DrawableRes iconRes: Int,
    label: String,
    badge: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .background(bg, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!badge.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = badge,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun routeTitle(
    route: HomeRoute,
    teamMap: Map<Long, top.maary.basketmanager.re.domain.model.Team>,
    playerMap: Map<Long, Player>
): String {
    return when (route) {
        is HomeRoute.News -> stringResource(R.string.home_drawer_management_news)
        is HomeRoute.Team -> teamMap[route.teamId]?.fullName ?: stringResource(R.string.home_drawer_management_team)
        is HomeRoute.Player -> playerMap[route.playerId]?.name ?: stringResource(R.string.player_tab_skills)
        is HomeRoute.Calendar -> stringResource(R.string.home_drawer_management_calendar)
        is HomeRoute.Classification -> stringResource(R.string.home_drawer_management_classification)
        is HomeRoute.Playoffs -> stringResource(R.string.home_drawer_management_playoffs)
        is HomeRoute.Top100 -> stringResource(R.string.home_drawer_top_100)
        is HomeRoute.Rookies -> stringResource(R.string.home_drawer_top_rookies)
        is HomeRoute.Trade -> stringResource(R.string.home_drawer_market_trades)
        is HomeRoute.FreeAgents -> stringResource(R.string.home_drawer_market_free_agents)
        is HomeRoute.Renewals -> stringResource(R.string.home_drawer_market_renewals)
        is HomeRoute.Draft -> stringResource(R.string.home_drawer_market_draft)
        is HomeRoute.Finances -> stringResource(R.string.home_drawer_market_finances)
        is HomeRoute.Challenges -> stringResource(R.string.home_drawer_other_challenges)
        is HomeRoute.Guide -> stringResource(R.string.home_drawer_other_guide)
    }
}
