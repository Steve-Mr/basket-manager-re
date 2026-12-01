package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.engine.LineupSynergyEngine
import top.maary.basketmanager.re.domain.model.*
import top.maary.basketmanager.re.ui.components.*
import top.maary.basketmanager.re.ui.theme.RatingBlue
import top.maary.basketmanager.re.ui.theme.RatingGreen
import top.maary.basketmanager.re.ui.theme.RatingRed
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel
import top.maary.basketmanager.re.ui.viewmodel.PlayerSeasonStats
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamScreen(
    teamId: Long,
    initialTab: Int = 0,
    viewModel: GameDashboardViewModel,
    onNavigateToPlayer: (Long, Int) -> Unit,
    onNavigateToFinances: (Long) -> Unit
) {
    val userTeam by viewModel.userTeam.collectAsState()
    val allTeams by viewModel.allTeams.collectAsState()
    val allPlayers by viewModel.allPlayers.collectAsState()
    val userRoster by viewModel.userRoster.collectAsState()
    val userTactic by viewModel.userTactic.collectAsState()
    val allTactics by viewModel.allTactics.collectAsState()
    val draftPicks by viewModel.draftPicks.collectAsState()
    val regularStats by viewModel.playerStatsList.collectAsState()
    val playoffStats by viewModel.playerPlayoffStatsList.collectAsState()

    val isUserTeam = teamId == userTeam?.id
    val team = remember(teamId, userTeam, allTeams) {
        if (isUserTeam) userTeam else allTeams.find { it.id == teamId }
    }

    val players = remember(teamId, isUserTeam, userRoster, allPlayers) {
        if (isUserTeam) userRoster else allPlayers.filter { it.teamId == teamId }
    }
    val tactic = remember(teamId, isUserTeam, userTactic, allTactics) {
        if (isUserTeam) userTactic else allTactics[teamId]
    }
    val teamDraftPicks = remember(teamId, draftPicks) {
        draftPicks.filter { it.currentTeamId == teamId }
    }

    var selectedTab by remember(teamId, initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var showDraftPicksDialog by remember { mutableStateOf(false) }

    if (team == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val teamMap = remember(allTeams) { allTeams.associateBy { it.id } }

    Column(modifier = Modifier.fillMaxSize()) {
        Bm15TeamHeader(team = team, players = players, tactic = tactic)

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.team_tab_squad), maxLines = 1, fontSize = 13.sp) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.team_tab_lineup), maxLines = 1, fontSize = 13.sp) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(stringResource(R.string.team_tab_tactic), maxLines = 1, fontSize = 13.sp) }
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text(stringResource(R.string.team_tab_statistic), maxLines = 1, fontSize = 13.sp) }
            )
        }

        when (selectedTab) {
            0 -> TeamSquadTab(
                team = team,
                players = players,
                tactic = tactic,
                isUserTeam = isUserTeam,
                onPlayerClick = { onNavigateToPlayer(it.id, 0) },
                onAssignSlot = { slot, playerId ->
                    val current = userTactic ?: return@TeamSquadTab
                    viewModel.updateTactic(current.assignPlayerToSlot(slot, playerId))
                },
                onAutoLineup = { viewModel.optimizeUserLineup() },
                onOpenDraftPicks = { showDraftPicksDialog = true }
            )

            1 -> TeamLineupTab(
                players = players,
                tactic = tactic,
                isUserTeam = isUserTeam,
                onAssignSlot = { slot, playerId ->
                    val current = userTactic ?: return@TeamLineupTab
                    viewModel.updateTactic(current.assignPlayerToSlot(slot, playerId))
                },
                onAutoLineup = { viewModel.optimizeUserLineup() },
                onClearLineup = { viewModel.clearUserLineup() }
            )

            2 -> TeamTacticsTab(
                players = players,
                tactic = tactic,
                isUserTeam = isUserTeam,
                onUpdateTactic = { updated -> viewModel.updateTactic(updated) }
            )

            3 -> TeamStatisticsTab(
                teamId = teamId,
                regularStats = regularStats,
                playoffStats = playoffStats,
                onPlayerClick = { pid -> onNavigateToPlayer(pid, 1) }
            )
        }
    }

    if (showDraftPicksDialog) {
        AlertDialog(
            onDismissRequest = { showDraftPicksDialog = false },
            title = { Text(stringResource(R.string.team_squad_draft_rounds), fontWeight = FontWeight.Bold) },
            text = {
                if (teamDraftPicks.isEmpty()) {
                    Text(stringResource(R.string.no_draft_picks))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        teamDraftPicks.sortedWith(compareBy<DraftPick> { it.round }.thenBy { it.id }).forEach { pick ->
                            val ownerName = teamMap[pick.originalTeamId]?.name ?: "?"
                            val label = if (pick.round == 1) {
                                stringResource(R.string.trade_round_1, ownerName)
                            } else {
                                stringResource(R.string.trade_round_2, ownerName)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                                if (pick.position != null) {
                                    Text(
                                        "#${pick.position}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showDraftPicksDialog = false }) {
                    Text(stringResource(R.string.button_close))
                }
            }
        )
    }
}

@Composable
private fun TeamSquadTab(
    team: Team,
    players: List<Player>,
    tactic: Tactic?,
    isUserTeam: Boolean,
    onPlayerClick: (Player) -> Unit,
    onAssignSlot: (LineupSlot, Long) -> Unit,
    onAutoLineup: () -> Unit,
    onOpenDraftPicks: () -> Unit
) {
    val playerMap = remember(players) { players.associateBy { it.id } }
    val starterSlots = listOf(
        LineupSlot.STARTER_PG, LineupSlot.STARTER_SG, LineupSlot.STARTER_SF,
        LineupSlot.STARTER_PF, LineupSlot.STARTER_C
    )
    val reserveSlots = listOf(
        LineupSlot.RESERVE_PG, LineupSlot.RESERVE_SG, LineupSlot.RESERVE_SF,
        LineupSlot.RESERVE_PF, LineupSlot.RESERVE_C
    )

    val starters = remember(tactic, playerMap) {
        starterSlots.mapNotNull { slot -> tactic?.getPlayerIdForSlot(slot)?.let { playerMap[it] }?.let { it to slot } }
    }
    val reserves = remember(tactic, playerMap) {
        reserveSlots.mapNotNull { slot -> tactic?.getPlayerIdForSlot(slot)?.let { playerMap[it] }?.let { it to slot } }
    }
    val rotationIds = remember(tactic) { (tactic?.rotationIds ?: emptyList()).toSet() }
    val restPlayers = remember(players, rotationIds) {
        players.filter { it.id !in rotationIds }.sortedByDescending { it.overallRating }
    }

    var longPressedPlayer by remember { mutableStateOf<Player?>(null) }
    val teamColor = parseTeamColor(team.colorHex, MaterialTheme.colorScheme.primary)

    fun starRank(pid: Long): Int? = when (pid) {
        tactic?.starOnePlayerId -> 1
        tactic?.starTwoPlayerId -> 2
        tactic?.starThreePlayerId -> 3
        else -> null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(modifier = Modifier.weight(1f)) {
            if (starters.isNotEmpty()) {
                item { Bm15SectionHeader(stringResource(R.string.team_titular), accentColor = RatingBlue) }
                itemsIndexed(starters) { idx, (player, slot) ->
                    Bm15PlayerRow(
                        player = player,
                        index = idx,
                        assignedSlot = slot,
                        starRank = starRank(player.id),
                        onClick = { onPlayerClick(player) },
                        onLongClick = if (isUserTeam) { { longPressedPlayer = player } } else null
                    )
                }
            }
            if (reserves.isNotEmpty()) {
                item { Bm15SectionHeader(stringResource(R.string.team_reserve), accentColor = RatingGreen) }
                itemsIndexed(reserves) { idx, (player, slot) ->
                    Bm15PlayerRow(
                        player = player,
                        index = idx,
                        assignedSlot = slot,
                        starRank = starRank(player.id),
                        onClick = { onPlayerClick(player) },
                        onLongClick = if (isUserTeam) { { longPressedPlayer = player } } else null
                    )
                }
            }
            if (restPlayers.isNotEmpty()) {
                item { Bm15SectionHeader(stringResource(R.string.team_remain), accentColor = teamColor) }
                itemsIndexed(restPlayers) { idx, player ->
                    Bm15PlayerRow(
                        player = player,
                        index = idx,
                        starRank = starRank(player.id),
                        onClick = { onPlayerClick(player) },
                        onLongClick = if (isUserTeam) { { longPressedPlayer = player } } else null
                    )
                }
            }
        }

        if (isUserTeam) {
            Text(
                text = stringResource(R.string.team_squad_long_click),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isUserTeam) {
                Button(
                    onClick = onAutoLineup,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(stringResource(R.string.team_squad_auto), fontSize = 13.sp)
                }
            }
            FilledTonalButton(
                onClick = onOpenDraftPicks,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(stringResource(R.string.team_squad_draft_rounds), fontSize = 13.sp)
            }
        }
    }

    longPressedPlayer?.let { target ->
        val slotPairs = listOf(
            LineupSlot.STARTER_PG to LineupSlot.RESERVE_PG,
            LineupSlot.STARTER_SG to LineupSlot.RESERVE_SG,
            LineupSlot.STARTER_SF to LineupSlot.RESERVE_SF,
            LineupSlot.STARTER_PF to LineupSlot.RESERVE_PF,
            LineupSlot.STARTER_C to LineupSlot.RESERVE_C
        )
        Bm15WideDialog(
            title = stringResource(R.string.assign_lineup_slot_title),
            subtitle = "${target.name} (${target.positionFirst.shortName}, ${target.overallRating})",
            onDismissRequest = { longPressedPlayer = null },
            actions = {
                TextButton(onClick = { longPressedPlayer = null }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slotPairs.forEach { (starterSlot, reserveSlot) ->
                    val curStarter = tactic?.getPlayerIdForSlot(starterSlot)?.let { playerMap[it] }
                    val curReserve = tactic?.getPlayerIdForSlot(reserveSlot)?.let { playerMap[it] }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = starterSlot.position.shortName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    onAssignSlot(starterSlot, target.id)
                                    longPressedPlayer = null
                                },
                                modifier = Modifier.weight(1f).height(40.dp),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            ) {
                                Text(
                                    text = "${stringResource(R.string.role_starter_short)}: ${curStarter?.shortName ?: stringResource(R.string.empty_slot)}",
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    onAssignSlot(reserveSlot, target.id)
                                    longPressedPlayer = null
                                },
                                modifier = Modifier.weight(1f).height(40.dp),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            ) {
                                Text(
                                    text = "${stringResource(R.string.role_reserve_short)}: ${curReserve?.shortName ?: stringResource(R.string.empty_slot)}",
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamLineupTab(
    players: List<Player>,
    tactic: Tactic?,
    isUserTeam: Boolean,
    onAssignSlot: (LineupSlot, Long) -> Unit,
    onAutoLineup: () -> Unit,
    onClearLineup: () -> Unit
) {
    val playerMap = remember(players) { players.associateBy { it.id } }
    var slotToPick by remember { mutableStateOf<LineupSlot?>(null) }

    val positionPairs = listOf(
        Triple(R.string.position_point_guard, LineupSlot.STARTER_PG, LineupSlot.RESERVE_PG),
        Triple(R.string.position_shooting_guard, LineupSlot.STARTER_SG, LineupSlot.RESERVE_SG),
        Triple(R.string.position_small_forward, LineupSlot.STARTER_SF, LineupSlot.RESERVE_SF),
        Triple(R.string.position_power_forward, LineupSlot.STARTER_PF, LineupSlot.RESERVE_PF),
        Triple(R.string.position_center, LineupSlot.STARTER_C, LineupSlot.RESERVE_C)
    )

    val synergyReport = remember(tactic, playerMap) {
        if (tactic == null) null else {
            val starterSlots = listOf(
                LineupSlot.STARTER_PG, LineupSlot.STARTER_SG, LineupSlot.STARTER_SF,
                LineupSlot.STARTER_PF, LineupSlot.STARTER_C
            )
            val starters = starterSlots.mapNotNull { slot -> tactic.getPlayerIdForSlot(slot)?.let { playerMap[it] } }
            val slotPos = starterSlots.mapNotNull { slot ->
                tactic.getPlayerIdForSlot(slot)?.let { pid -> pid to slot.position }
            }.toMap()
            if (starters.size == 5) LineupSynergyEngine.evaluate(starters, slotPos, tactic) else null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            positionPairs.forEach { (titleRes, starterSlot, reserveSlot) ->
                val starter = tactic?.getPlayerIdForSlot(starterSlot)?.let { playerMap[it] }
                val reserve = tactic?.getPlayerIdForSlot(reserveSlot)?.let { playerMap[it] }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LineupSlotButton(
                            player = starter,
                            slot = starterSlot,
                            isStarter = true,
                            enabled = isUserTeam,
                            modifier = Modifier.weight(1f),
                            onClick = { slotToPick = starterSlot }
                        )
                        LineupSlotButton(
                            player = reserve,
                            slot = reserveSlot,
                            isStarter = false,
                            enabled = isUserTeam,
                            modifier = Modifier.weight(1f),
                            onClick = { slotToPick = reserveSlot }
                        )
                    }
                }
            }

            if (synergyReport != null && synergyReport.tags.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "${stringResource(R.string.lineup_synergy)} (ATT ${if (synergyReport.teamAttackMod >= 0) "+" else ""}${synergyReport.teamAttackMod} / DEF ${if (synergyReport.teamDefenseMod >= 0) "+" else ""}${synergyReport.teamDefenseMod})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = synergyReport.tags.joinToString(" • ") { it.label },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (isUserTeam) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAutoLineup,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(stringResource(R.string.team_squad_auto), fontSize = 13.sp)
                }
                FilledTonalButton(
                    onClick = onClearLineup,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) {
                    Text(stringResource(R.string.team_lineup_none), fontSize = 13.sp)
                }
            }
        }
    }

    slotToPick?.let { slot ->
        val firstPos = players.filter { it.positionFirst == slot.position }
            .sortedByDescending { it.calculateValuation(slot.position) }
        val secondPos = players.filter { it.positionFirst != slot.position && it.positionSecond == slot.position }
            .sortedByDescending { it.calculateValuation(slot.position) }
        val otherPos = players.filter { it.positionFirst != slot.position && it.positionSecond != slot.position }
            .sortedByDescending { it.calculateValuation(slot.position) }

        fun slotStarRank(pid: Long): Int? = when (pid) {
            tactic?.starOnePlayerId -> 1
            tactic?.starTwoPlayerId -> 2
            tactic?.starThreePlayerId -> 3
            else -> null
        }

        Bm15WideDialog(
            title = "${if (slot.isStarter) stringResource(R.string.team_titular) else stringResource(R.string.team_reserve)} • ${slot.position.shortName}",
            onDismissRequest = { slotToPick = null },
            actions = {
                TextButton(onClick = { slotToPick = null }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        ) {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                if (firstPos.isNotEmpty()) {
                    item { Bm15SectionHeader(stringResource(R.string.team_position_first), accentColor = RatingBlue) }
                    itemsIndexed(firstPos) { idx, p ->
                        Bm15PlayerRow(
                            player = p,
                            index = idx,
                            assignedSlot = slot,
                            rotationSlot = tactic?.findSlotForPlayer(p.id),
                            starRank = slotStarRank(p.id),
                            onClick = {
                                onAssignSlot(slot, p.id)
                                slotToPick = null
                            }
                        )
                    }
                }
                if (secondPos.isNotEmpty()) {
                    item { Bm15SectionHeader(stringResource(R.string.team_position_second), accentColor = RatingGreen) }
                    itemsIndexed(secondPos) { idx, p ->
                        Bm15PlayerRow(
                            player = p,
                            index = idx,
                            assignedSlot = slot,
                            rotationSlot = tactic?.findSlotForPlayer(p.id),
                            starRank = slotStarRank(p.id),
                            onClick = {
                                onAssignSlot(slot, p.id)
                                slotToPick = null
                            }
                        )
                    }
                }
                if (otherPos.isNotEmpty()) {
                    item { Bm15SectionHeader(stringResource(R.string.team_position_other)) }
                    itemsIndexed(otherPos) { idx, p ->
                        Bm15PlayerRow(
                            player = p,
                            index = idx,
                            assignedSlot = slot,
                            rotationSlot = tactic?.findSlotForPlayer(p.id),
                            starRank = slotStarRank(p.id),
                            onClick = {
                                onAssignSlot(slot, p.id)
                                slotToPick = null
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LineupSlotButton(
    player: Player?,
    slot: LineupSlot,
    isStarter: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val container = if (isStarter) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer
    val content = if (isStarter) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer
    val outOfPos = player != null && player.positionFirst != slot.position

    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(42.dp),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = container,
            contentColor = content
        )
    ) {
        if (player == null) {
            Text(
                text = stringResource(if (isStarter) R.string.team_titular else R.string.team_reserve),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = "${player.shortName} (${player.overallRating})",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (player.stateInjury > 0 || outOfPos) RatingRed else content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TeamTacticsTab(
    players: List<Player>,
    tactic: Tactic?,
    isUserTeam: Boolean,
    onUpdateTactic: (Tactic) -> Unit
) {
    if (tactic == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val playerMap = remember(players) { players.associateBy { it.id } }
    var pickingStarRank by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TacticSliderBlock(
            title = stringResource(R.string.team_tactic_game_type),
            leftLabel = stringResource(R.string.team_tactic_game_type_defensive),
            centerLabel = stringResource(R.string.team_tactic_game_type_neutral),
            rightLabel = stringResource(R.string.team_tactic_game_type_offensive),
            value = tactic.gameType.toFloat(),
            valueRange = -2f..2f,
            steps = 3,
            enabled = isUserTeam,
            onValueChange = { onUpdateTactic(tactic.copy(gameType = it.roundToInt())) }
        )

        TacticSliderBlock(
            title = stringResource(R.string.team_tactic_bench_importance),
            leftLabel = stringResource(R.string.team_tactic_common_low),
            centerLabel = stringResource(R.string.team_tactic_common_normal),
            rightLabel = stringResource(R.string.team_tactic_common_high),
            value = tactic.benchImportance.toFloat(),
            valueRange = 1f..5f,
            steps = 3,
            enabled = isUserTeam,
            onValueChange = { onUpdateTactic(tactic.copy(benchImportance = it.roundToInt())) }
        )

        TacticSliderBlock(
            title = stringResource(R.string.team_tactic_shot_int_percent),
            leftLabel = stringResource(R.string.team_tactic_common_low),
            centerLabel = stringResource(R.string.team_tactic_common_normal),
            rightLabel = stringResource(R.string.team_tactic_common_high),
            value = tactic.shotInteriorPercent.toFloat(),
            valueRange = 35f..45f,
            steps = 9,
            enabled = isUserTeam,
            onValueChange = { onUpdateTactic(tactic.copy(shotInteriorPercent = it.roundToInt())) }
        )

        TacticSliderBlock(
            title = stringResource(R.string.team_tactic_shot_triple_percent),
            leftLabel = stringResource(R.string.team_tactic_common_low),
            centerLabel = stringResource(R.string.team_tactic_common_normal),
            rightLabel = stringResource(R.string.team_tactic_common_high),
            value = tactic.shotTriplePercent.toFloat(),
            valueRange = 35f..45f,
            steps = 9,
            enabled = isUserTeam,
            onValueChange = { onUpdateTactic(tactic.copy(shotTriplePercent = it.roundToInt())) }
        )

        HorizontalDivider()

        Text(
            text = stringResource(R.string.team_tactic_stars_of_your_team),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val stars = listOf(
                Triple(1, R.string.team_tactic_star_one, tactic.starOnePlayerId),
                Triple(2, R.string.team_tactic_star_two, tactic.starTwoPlayerId),
                Triple(3, R.string.team_tactic_star_three, tactic.starThreePlayerId)
            )
            stars.forEach { (rank, labelRes, pid) ->
                val starName = pid?.let { playerMap[it]?.shortName } ?: stringResource(labelRes)
                FilledTonalButton(
                    onClick = { pickingStarRank = rank },
                    enabled = isUserTeam,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text(
                        text = starName,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.team_tactic_stars_info),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    pickingStarRank?.let { rank ->
        val sortedRoster = remember(players) { players.sortedByDescending { it.overallRating } }
        Bm15WideDialog(
            title = stringResource(R.string.team_tactic_stars_of_your_team),
            onDismissRequest = { pickingStarRank = null },
            actions = {
                TextButton(onClick = {
                    onUpdateTactic(tactic.assignStar(rank, null))
                    pickingStarRank = null
                }) {
                    Text(stringResource(R.string.button_remove))
                }
                TextButton(onClick = { pickingStarRank = null }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        ) {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                itemsIndexed(sortedRoster) { idx, p ->
                    val sRank = when (p.id) {
                        tactic.starOnePlayerId -> 1
                        tactic.starTwoPlayerId -> 2
                        tactic.starThreePlayerId -> 3
                        else -> null
                    }
                    Bm15PlayerRow(
                        player = p,
                        index = idx,
                        rotationSlot = tactic.findSlotForPlayer(p.id),
                        starRank = sRank,
                        onClick = {
                            onUpdateTactic(tactic.assignStar(rank, p.id))
                            pickingStarRank = null
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TacticSliderBlock(
    title: String,
    leftLabel: String,
    centerLabel: String,
    rightLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(leftLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(centerLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(rightLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled
        )
    }
}

@Composable
private fun TeamStatisticsTab(
    teamId: Long,
    regularStats: List<PlayerSeasonStats>,
    playoffStats: List<PlayerSeasonStats>,
    onPlayerClick: (Long) -> Unit
) {
    var showPlayoffs by remember { mutableStateOf(false) }
    val hasPlayoffs = remember(teamId, playoffStats) {
        playoffStats.any { it.player.teamId == teamId && it.gamesPlayed > 0 }
    }
    val activeStats = remember(teamId, showPlayoffs, regularStats, playoffStats) {
        val list = if (showPlayoffs && hasPlayoffs) playoffStats else regularStats
        list.filter { it.player.teamId == teamId }.sortedByDescending { it.ppg }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (hasPlayoffs) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showPlayoffs,
                    onClick = { showPlayoffs = false },
                    label = { Text(stringResource(R.string.team_stats_regular)) }
                )
                FilterChip(
                    selected = showPlayoffs,
                    onClick = { showPlayoffs = true },
                    label = { Text(stringResource(R.string.team_stats_playoffs)) }
                )
            }
        }

        Bm15MatchResultRow(
            name = stringResource(R.string.name),
            gamesPlayed = stringResource(R.string.spinner_match_result_matches),
            minutes = stringResource(R.string.spinner_match_result_minutes),
            points = stringResource(R.string.spinner_match_result_points),
            rebounds = stringResource(R.string.spinner_match_result_rebound),
            assists = stringResource(R.string.spinner_match_result_pass),
            blocks = stringResource(R.string.spinner_match_result_block),
            steals = stringResource(R.string.spinner_match_result_steal),
            per = stringResource(R.string.spinner_match_result_per),
            isHeader = true
        )

        LazyColumn(modifier = Modifier.weight(1f)) {
            itemsIndexed(activeStats) { idx, st ->
                Bm15MatchResultRow(
                    name = st.player.shortName,
                    gamesPlayed = "${st.gamesPlayed}",
                    minutes = String.format("%.1f", st.mpg),
                    points = String.format("%.1f", st.ppg),
                    rebounds = String.format("%.1f", st.rpg),
                    assists = String.format("%.1f", st.apg),
                    blocks = String.format("%.1f", st.bpg),
                    steals = String.format("%.1f", st.spg),
                    per = String.format("%.1f", st.avgPer),
                    index = idx,
                    onClick = { onPlayerClick(st.player.id) }
                )
            }
        }

        val totalPts = activeStats.sumOf { it.ppg }
        val totalReb = activeStats.sumOf { it.rpg }
        val totalAst = activeStats.sumOf { it.apg }
        val totalBlk = activeStats.sumOf { it.bpg }
        val totalStl = activeStats.sumOf { it.spg }
        Bm15MatchResultRow(
            name = stringResource(R.string.spinner_match_result_total_team),
            gamesPlayed = "${activeStats.maxOfOrNull { it.gamesPlayed } ?: 0}",
            minutes = "-",
            points = String.format("%.1f", totalPts),
            rebounds = String.format("%.1f", totalReb),
            assists = String.format("%.1f", totalAst),
            blocks = String.format("%.1f", totalBlk),
            steals = String.format("%.1f", totalStl),
            per = "-",
            isTotal = true
        )
    }
}
