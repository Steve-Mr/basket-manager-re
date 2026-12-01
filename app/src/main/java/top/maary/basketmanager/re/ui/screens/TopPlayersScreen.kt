package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.model.Position
import top.maary.basketmanager.re.ui.components.Bm15MatchResultRow
import top.maary.basketmanager.re.ui.components.Bm15PlayerRow
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel
import top.maary.basketmanager.re.ui.viewmodel.PlayerSeasonStats

private enum class StatSortKey(val labelRes: Int) {
    PER(R.string.spinner_match_result_per),
    PTS(R.string.spinner_match_result_points),
    REB(R.string.spinner_match_result_rebound),
    AST(R.string.spinner_match_result_pass),
    BLK(R.string.spinner_match_result_block),
    STL(R.string.spinner_match_result_steal)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopPlayersScreen(
    rookiesOnly: Boolean,
    viewModel: GameDashboardViewModel,
    onNavigateToPlayer: (Long, Int) -> Unit
) {
    val allPlayers by viewModel.allPlayers.collectAsState()
    val allTeams by viewModel.allTeams.collectAsState()
    val regularStats by viewModel.playerStatsList.collectAsState()
    val playoffStats by viewModel.playerPlayoffStatsList.collectAsState()

    val teamMap = remember(allTeams) { allTeams.associateBy { it.id } }

    var selectedTab by remember(rookiesOnly) { mutableIntStateOf(0) }
    var positionFilter by remember(rookiesOnly) { mutableStateOf<Position?>(null) }
    var sortKey by remember(rookiesOnly) { mutableStateOf(StatSortKey.PER) }
    var showPlayoffs by remember { mutableStateOf(false) }
    var showPosDialog by remember { mutableStateOf(false) }
    var showStatSortDialog by remember { mutableStateOf(false) }

    val filteredPlayers = remember(allPlayers, rookiesOnly, positionFilter) {
        allPlayers
            .asSequence()
            .filter { !rookiesOnly || it.yearsExperience == 0 }
            .filter {
                positionFilter == null || it.positionFirst == positionFilter || it.positionSecond == positionFilter
            }
            .sortedByDescending { it.overallRating }
            .take(100)
            .toList()
    }

    val hasPlayoffs = remember(playoffStats) { playoffStats.any { it.gamesPlayed > 0 } }
    val filteredStats = remember(regularStats, playoffStats, rookiesOnly, sortKey, showPlayoffs, hasPlayoffs) {
        val base = if (showPlayoffs && hasPlayoffs) playoffStats else regularStats
        val qualified = base.filter { st ->
            st.gamesPlayed > 0 && (!rookiesOnly || st.player.yearsExperience == 0)
        }
        val comparator: Comparator<PlayerSeasonStats> = when (sortKey) {
            StatSortKey.PER -> compareByDescending { it.avgPer }
            StatSortKey.PTS -> compareByDescending { it.ppg }
            StatSortKey.REB -> compareByDescending { it.rpg }
            StatSortKey.AST -> compareByDescending { it.apg }
            StatSortKey.BLK -> compareByDescending { it.bpg }
            StatSortKey.STL -> compareByDescending { it.spg }
        }
        qualified.sortedWith(comparator).take(100)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = {
                    Text(
                        stringResource(
                            if (rookiesOnly) R.string.rookies_tab_players else R.string.top_100_tab_players
                        )
                    )
                }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    Text(
                        stringResource(
                            if (rookiesOnly) R.string.rookies_tab_statistics else R.string.top_100_tab_statistics
                        )
                    )
                }
            )
        }

        when (selectedTab) {
            0 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = positionFilter?.shortName ?: stringResource(R.string.all_positions),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FilledTonalButton(
                        onClick = { showPosDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(stringResource(R.string.button_filter), fontSize = 12.sp)
                    }
                }
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(filteredPlayers) { idx, player ->
                        val teamCode = player.teamId?.let { teamMap[it]?.name } ?: stringResource(R.string.free_agent)
                        Bm15PlayerRow(
                            player = player,
                            index = idx,
                            teamCode = teamCode,
                            onClick = { onNavigateToPlayer(player.id, 0) }
                        )
                    }
                }
            }

            1 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${stringResource(R.string.sort_by)}: ${stringResource(sortKey.labelRes)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (hasPlayoffs) {
                            FilterChip(
                                selected = showPlayoffs,
                                onClick = { showPlayoffs = !showPlayoffs },
                                label = { Text(stringResource(R.string.team_stats_playoffs), fontSize = 11.sp) }
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = { showStatSortDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(stringResource(R.string.button_filter), fontSize = 12.sp)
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

                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(filteredStats) { idx, st ->
                        val teamCode = st.player.teamId?.let { teamMap[it]?.name } ?: "FA"
                        Bm15MatchResultRow(
                            name = "${idx + 1}. ${st.player.shortName} ($teamCode)",
                            gamesPlayed = "${st.gamesPlayed}",
                            minutes = String.format("%.1f", st.mpg),
                            points = String.format("%.1f", st.ppg),
                            rebounds = String.format("%.1f", st.rpg),
                            assists = String.format("%.1f", st.apg),
                            blocks = String.format("%.1f", st.bpg),
                            steals = String.format("%.1f", st.spg),
                            per = String.format("%.1f", st.avgPer),
                            index = idx,
                            onClick = { onNavigateToPlayer(st.player.id, 1) }
                        )
                    }
                }
            }
        }
    }

    if (showPosDialog) {
        val options: List<Position?> = listOf(
            null, Position.POINT_GUARD, Position.SHOOTING_GUARD,
            Position.SMALL_FORWARD, Position.POWER_FORWARD, Position.CENTER
        )
        AlertDialog(
            onDismissRequest = { showPosDialog = false },
            title = { Text(stringResource(R.string.button_filter_by), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    options.forEach { pos ->
                        TextButton(
                            onClick = {
                                positionFilter = pos
                                showPosDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(pos?.shortName ?: stringResource(R.string.all_positions))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPosDialog = false }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        )
    }

    if (showStatSortDialog) {
        AlertDialog(
            onDismissRequest = { showStatSortDialog = false },
            title = { Text(stringResource(R.string.sort_by), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    StatSortKey.entries.forEach { key ->
                        TextButton(
                            onClick = {
                                sortKey = key
                                showStatSortDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(key.labelRes))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStatSortDialog = false }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        )
    }
}
