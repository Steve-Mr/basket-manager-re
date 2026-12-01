package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import top.maary.basketmanager.re.domain.model.Conference
import top.maary.basketmanager.re.domain.model.PlayoffSeries
import top.maary.basketmanager.re.ui.components.Bm15SectionHeader
import top.maary.basketmanager.re.ui.components.VerticalPlayoffBracketView
import top.maary.basketmanager.re.ui.components.zebraBackground
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

@Composable
fun PlayoffsScreen(
    viewModel: GameDashboardViewModel,
    onNavigateToTeam: (Long) -> Unit
) {
    val playoffSeries by viewModel.playoffSeries.collectAsState()
    val standings by viewModel.standings.collectAsState()
    val allTeams by viewModel.allTeams.collectAsState()
    val userTeam by viewModel.userTeam.collectAsState()

    val teamMap = remember(allTeams) { allTeams.associateBy { it.id } }
    var showBracket by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !showBracket,
                onClick = { showBracket = false },
                label = { Text(stringResource(R.string.list_view)) }
            )
            FilterChip(
                selected = showBracket,
                onClick = { showBracket = true },
                label = { Text(stringResource(R.string.bracket_view)) }
            )
        }

        if (showBracket) {
            VerticalPlayoffBracketView(
                playoffSeries = playoffSeries,
                standings = standings,
                teamMap = teamMap,
                userTeamId = userTeam?.id,
                isPlayoffsStarted = playoffSeries.isNotEmpty(),
                onSeriesClick = { series -> onNavigateToTeam(series.team1Id) }
            )
        } else {
            val roundOrder = listOf(
                4 to R.string.playoffs_world,
                3 to R.string.playoffs_conference,
                2 to R.string.playoffs_semifinals,
                1 to R.string.playoffs_quarters
            )
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                roundOrder.forEach { (roundNum, titleRes) ->
                    val roundSeries = playoffSeries.filter { it.round == roundNum }
                    if (roundSeries.isNotEmpty()) {
                        item { Bm15SectionHeader(stringResource(titleRes)) }
                        itemsIndexed(roundSeries) { idx, series ->
                            PlayoffSeriesListRow(
                                series = series,
                                team1Name = teamMap[series.team1Id]?.name ?: "?",
                                team2Name = teamMap[series.team2Id]?.name ?: "?",
                                userTeamId = userTeam?.id,
                                index = idx,
                                onTeamClick = onNavigateToTeam
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayoffSeriesListRow(
    series: PlayoffSeries,
    team1Name: String,
    team2Name: String,
    userTeamId: Long?,
    index: Int,
    onTeamClick: (Long) -> Unit
) {
    val confLabel = when (series.conference) {
        Conference.EAST -> stringResource(R.string.conference_east)
        Conference.WEST -> stringResource(R.string.conference_west)
        null -> stringResource(R.string.playoffs_world)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(zebraBackground(index))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = confLabel,
                modifier = Modifier.weight(1.6f),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$team1Name (${series.seed1})",
                modifier = Modifier
                    .weight(1.8f)
                    .clickable { onTeamClick(series.team1Id) },
                fontSize = 13.sp,
                fontWeight = if (series.team1Id == userTeamId) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (series.team1Id == userTeamId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End
            )
            Text(
                text = "${series.team1Wins} - ${series.team2Wins}",
                modifier = Modifier.weight(1.1f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "(${series.seed2}) $team2Name",
                modifier = Modifier
                    .weight(1.8f)
                    .clickable { onTeamClick(series.team2Id) },
                fontSize = 13.sp,
                fontWeight = if (series.team2Id == userTeamId) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (series.team2Id == userTeamId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Start
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    }
}
