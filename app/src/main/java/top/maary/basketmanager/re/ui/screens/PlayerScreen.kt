package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.Position
import top.maary.basketmanager.re.ui.components.*
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel
import top.maary.basketmanager.re.ui.viewmodel.PlayerSeasonStats

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    playerId: Long,
    initialTab: Int = 0,
    viewModel: GameDashboardViewModel,
    onNavigateToTeam: (Long) -> Unit
) {
    val allPlayers by viewModel.allPlayers.collectAsState()
    val allTeams by viewModel.allTeams.collectAsState()
    val userTeam by viewModel.userTeam.collectAsState()
    val userTactic by viewModel.userTactic.collectAsState()
    val regularStatsList by viewModel.playerStatsList.collectAsState()
    val playoffStatsList by viewModel.playerPlayoffStatsList.collectAsState()

    val player = remember(playerId, allPlayers) { allPlayers.find { it.id == playerId } }
    if (player == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val team = remember(player.teamId, allTeams) { player.teamId?.let { tid -> allTeams.find { it.id == tid } } }
    val isUserPlayer = player.teamId != null && player.teamId == userTeam?.id
    val assignedSlot = if (isUserPlayer) userTactic?.findSlotForPlayer(player.id) else null

    var selectedTab by remember(playerId, initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    Column(modifier = Modifier.fillMaxSize()) {
        Bm15PlayerHeader(player = player, team = team, assignedSlot = assignedSlot)

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.player_tab_skills)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.player_tab_statistic)) }
            )
        }

        when (selectedTab) {
            0 -> PlayerSkillsTab(
                player = player,
                isUserPlayer = isUserPlayer,
                teamName = team?.fullName,
                onOpenTeam = { team?.id?.let { onNavigateToTeam(it) } },
                onExchangePositions = { viewModel.swapPlayerPositions(player) }
            )

            1 -> {
                val reg = regularStatsList.find { it.player.id == player.id }
                val po = playoffStatsList.find { it.player.id == player.id }
                PlayerStatisticsTab(regularStats = reg, playoffStats = po)
            }
        }
    }
}

@Composable
private fun PlayerSkillsTab(
    player: Player,
    isUserPlayer: Boolean,
    teamName: String?,
    onOpenTeam: () -> Unit,
    onExchangePositions: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Attack Skills Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.player_skills_attack),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${player.attackRating}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = ratingTextColor(player.attackRating)
            )
        }

        SkillBarRow(stringResource(R.string.player_skills_pass), player.skillPass)
        SkillBarRow(stringResource(R.string.player_skills_shot_int), player.skillShotInterior)
        SkillBarRow(stringResource(R.string.player_skills_shot_ext), player.skillShotExterior)
        SkillBarRow(stringResource(R.string.player_skills_shot_fre), player.skillShotFree)

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Defense Skills Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.player_skills_defense),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${player.defenseRating}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = ratingTextColor(player.defenseRating)
            )
        }

        SkillBarRow(stringResource(R.string.player_skills_physique), player.skillPhysique)
        SkillBarRow(stringResource(R.string.player_skills_block), player.skillBlock)
        SkillBarRow(stringResource(R.string.player_skills_rebound), player.skillRebound)
        SkillBarRow(stringResource(R.string.player_skills_steal), player.skillSteal)

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Compact Contract & Bio Row
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = teamName ?: stringResource(R.string.free_agent),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.experience_years, player.yearsExperience),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${stringResource(R.string.free_agent_salary)}: ${formatCurrencyMoney(player.salary)} (${player.yearsContract} ${stringResource(R.string.free_agent_years_contract)})",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = stringResource(R.string.market_value_label, String.format("%.1f", player.marketValue)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (teamName != null) {
                    TextButton(
                        onClick = onOpenTeam,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(stringResource(R.string.button_go, teamName), fontSize = 12.sp)
                    }
                }
            }
        }

        if (isUserPlayer && player.positionSecond != Position.NONE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilledTonalButton(
                    onClick = onExchangePositions,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(stringResource(R.string.player_skills_exchange_positions), fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun SkillBarRow(label: String, value: Int) {
    val progress = ((value - 40).coerceIn(0, 59)) / 59f
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(108.dp)
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .weight(1f)
                .height(8.dp),
            color = ratingTextColor(value),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        Text(
            text = "$value",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = ratingTextColor(value),
            textAlign = TextAlign.End,
            modifier = Modifier.width(34.dp)
        )
    }
}

@Composable
private fun PlayerStatisticsTab(
    regularStats: PlayerSeasonStats?,
    playoffStats: PlayerSeasonStats?
) {
    var showPlayoffs by remember { mutableStateOf(false) }
    val hasPlayoffs = (playoffStats?.gamesPlayed ?: 0) > 0
    val stats = if (showPlayoffs && hasPlayoffs) playoffStats else regularStats

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (hasPlayoffs) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        val gp = stats?.gamesPlayed ?: 0
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${stringResource(R.string.player_statistics_match)}: $gp",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${stringResource(R.string.spinner_match_result_per)}: ${String.format("%.1f", stats?.avgPer ?: 0.0)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = "${stringResource(R.string.player_statistics_minute)}: ${String.format("%.1f", stats?.mpg ?: 0.0)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        HorizontalDivider()

        // 3x3 Authentic BM15 Stat Grid
        StatGridRow(
            Triple(
                stringResource(R.string.player_statistics_point),
                String.format("%.1f", stats?.ppg ?: 0.0),
                "${((stats?.ppg ?: 0.0) * gp).toInt()} ${stringResource(R.string.player_statistics_total)}"
            ),
            Triple(
                stringResource(R.string.player_statistics_rebound),
                String.format("%.1f", stats?.rpg ?: 0.0),
                "${((stats?.rpg ?: 0.0) * gp).toInt()} ${stringResource(R.string.player_statistics_total)}"
            ),
            Triple(
                stringResource(R.string.player_statistics_pass_ok),
                String.format("%.1f", stats?.apg ?: 0.0),
                "${((stats?.apg ?: 0.0) * gp).toInt()} ${stringResource(R.string.player_statistics_total)}"
            )
        )

        StatGridRow(
            Triple(
                stringResource(R.string.player_statistics_block),
                String.format("%.1f", stats?.bpg ?: 0.0),
                "${((stats?.bpg ?: 0.0) * gp).toInt()} ${stringResource(R.string.player_statistics_total)}"
            ),
            Triple(
                stringResource(R.string.player_statistics_steal),
                String.format("%.1f", stats?.spg ?: 0.0),
                "${((stats?.spg ?: 0.0) * gp).toInt()} ${stringResource(R.string.player_statistics_total)}"
            ),
            Triple(
                stringResource(R.string.player_statistics_pass_ko),
                String.format("%.1f", stats?.topg ?: 0.0),
                "${((stats?.topg ?: 0.0) * gp).toInt()} ${stringResource(R.string.player_statistics_total)}"
            )
        )

        StatGridRow(
            Triple(
                stringResource(R.string.player_statistics_shot_one_point_ok),
                "${String.format("%.1f", stats?.ftPercentage ?: 0.0)}%",
                "${String.format("%.1f", stats?.ftMadePerGame ?: 0.0)}/${String.format("%.1f", stats?.ftAttPerGame ?: 0.0)}"
            ),
            Triple(
                stringResource(R.string.player_statistics_shot_two_points_ok),
                "${String.format("%.1f", stats?.fgPercentage ?: 0.0)}%",
                "${String.format("%.1f", stats?.fgMadePerGame ?: 0.0)}/${String.format("%.1f", stats?.fgAttPerGame ?: 0.0)}"
            ),
            Triple(
                stringResource(R.string.player_statistics_shot_three_points_ok),
                "${String.format("%.1f", stats?.threePtPercentage ?: 0.0)}%",
                "${String.format("%.1f", stats?.threePtMadePerGame ?: 0.0)}/${String.format("%.1f", stats?.threePtAttPerGame ?: 0.0)}"
            )
        )
    }
}

@Composable
private fun StatGridRow(
    c1: Triple<String, String, String>,
    c2: Triple<String, String, String>,
    c3: Triple<String, String, String>
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(c1, c2, c3).forEach { (label, mainVal, subVal) ->
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = mainVal,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = subVal,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
