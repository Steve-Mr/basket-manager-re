package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.engine.PlayoffsEngine
import top.maary.basketmanager.re.domain.model.Match
import top.maary.basketmanager.re.domain.model.MatchResult
import top.maary.basketmanager.re.domain.model.PlayoffSeries
import top.maary.basketmanager.re.domain.model.Tactic
import top.maary.basketmanager.re.domain.model.Team
import top.maary.basketmanager.re.ui.components.Bm15SectionHeader
import top.maary.basketmanager.re.ui.components.zebraBackground
import top.maary.basketmanager.re.ui.theme.RatingBlue
import top.maary.basketmanager.re.ui.theme.RatingGreen
import top.maary.basketmanager.re.ui.theme.RatingOrange
import top.maary.basketmanager.re.ui.theme.RatingRed
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

private data class ProjectedPlayoffGame(
    val series: PlayoffSeries,
    val gameNumber: Int,
    val homeTeamId: Long,
    val awayTeamId: Long,
    val isIfNecessary: Boolean
)

private fun playoffRoundStartDay(round: Int): Int = when (round) {
    1 -> 168
    2 -> 183
    3 -> 198
    else -> 213
}

private fun playoffGameIndexOnDay(day: Int): Pair<Int, Int>? {
    return when (day) {
        in 168..180 -> if ((day - 168) % 2 == 0) 1 to ((day - 168) / 2) else null
        in 183..195 -> if ((day - 183) % 2 == 0) 2 to ((day - 183) / 2) else null
        in 198..210 -> if ((day - 198) % 2 == 0) 3 to ((day - 198) / 2) else null
        in 213..225 -> if ((day - 213) % 2 == 0) 4 to ((day - 213) / 2) else null
        else -> null
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CalendarScreen(
    initialMatchday: Int? = null,
    initialMatchId: Long? = null,
    viewModel: GameDashboardViewModel,
    onRequestPlayToDay: (Int) -> Unit,
    onNavigateToTeam: (Long) -> Unit,
    onNavigateToPlayer: (Long) -> Unit
) {
    val game by viewModel.game.collectAsState()
    val userTeam by viewModel.userTeam.collectAsState()
    val allTeams by viewModel.allTeams.collectAsState()
    val allMatches by viewModel.allMatches.collectAsState()
    val allTactics by viewModel.allTactics.collectAsState()
    val playoffSeries by viewModel.playoffSeries.collectAsState()

    val currentMatchday = game?.currentMatchday ?: 1
    val userTeamId = userTeam?.id ?: -1L
    val teamMap = remember(allTeams) { allTeams.associateBy { it.id } }

    val matchesByDay = remember(allMatches) { allMatches.groupBy { it.matchday } }
    val userMatchByDay = remember(allMatches, userTeamId) {
        allMatches
            .filter { it.teamLocalId == userTeamId || it.teamVisitorId == userTeamId }
            .associateBy { it.matchday }
    }

    var selectedTab by remember(initialMatchId) { mutableIntStateOf(if (initialMatchId != null) 1 else 0) }
    var selectedDay by remember(initialMatchday, currentMatchday) {
        mutableIntStateOf((initialMatchday ?: currentMatchday).coerceIn(1, 226))
    }
    var selectedMatch by remember(initialMatchId, allMatches) {
        mutableStateOf(
            if (initialMatchId != null) allMatches.find { it.id == initialMatchId } else null
        )
    }
    var boxScores by remember { mutableStateOf<List<MatchResult>>(emptyList()) }

    val dayMatches = remember(matchesByDay, selectedDay) {
        matchesByDay[selectedDay].orEmpty()
    }

    // Derive projected future playoff matchups for selectedDay when no Match rows exist yet
    val projectedPlayoffGames = remember(playoffSeries, selectedDay, dayMatches) {
        if (dayMatches.isNotEmpty()) return@remember emptyList()
        val (round, gameIdx) = playoffGameIndexOnDay(selectedDay) ?: return@remember emptyList()
        playoffSeries
            .filter { it.round == round && it.winnerTeamId == null }
            .mapNotNull { series ->
                val gamesPlayed = series.team1Wins + series.team2Wins
                if (gameIdx < gamesPlayed) return@mapNotNull null
                val (homeId, awayId) = PlayoffsEngine.determinePlayoffHomeTeam(series, gameIdx)
                val maxPossibleLead = (gameIdx + 1) - gamesPlayed
                val neededToClinch = 4 - maxOf(series.team1Wins, series.team2Wins)
                val isIfNecessary = maxPossibleLead > neededToClinch
                ProjectedPlayoffGame(
                    series = series,
                    gameNumber = gameIdx + 1,
                    homeTeamId = homeId,
                    awayTeamId = awayId,
                    isIfNecessary = isIfNecessary
                )
            }
    }

    // Active user playoff series for left strip markers
    val activeUserSeries = remember(playoffSeries, userTeamId) {
        playoffSeries.filter { (it.team1Id == userTeamId || it.team2Id == userTeamId) && it.winnerTeamId == null }
            .associateBy { it.round }
    }

    LaunchedEffect(selectedMatch?.id, currentMatchday) {
        val m = selectedMatch
        boxScores = if (m != null && m.isPlayed) viewModel.getMatchBoxScores(m.id) else emptyList()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.calendar_matchdays)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.calendar_statistics)) }
            )
        }

        when (selectedTab) {
            0 -> {
                val days = remember { (1..226).toList() }
                val dayListState = rememberLazyListState(
                    initialFirstVisibleItemIndex = (selectedDay - 3).coerceAtLeast(0)
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    // Left 94dp Matchday Strip (with W/L colors & Playoff stage markers)
                    LazyColumn(
                        state = dayListState,
                        modifier = Modifier
                            .width(96.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        itemsIndexed(days) { idx, day ->
                            val userMatch = userMatchByDay[day]
                            val isSelected = day == selectedDay
                            val isCurrent = day == currentMatchday

                            val userWon: Boolean? = if (userMatch != null && userMatch.isPlayed) {
                                userMatch.winnerTeamId == userTeamId
                            } else null

                            val bg = when {
                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                userWon == true -> RatingGreen.copy(alpha = 0.18f)
                                userWon == false -> RatingRed.copy(alpha = 0.18f)
                                isCurrent -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                else -> zebraBackground(idx)
                            }

                            val poPair = playoffGameIndexOnDay(day)
                            val projectedUserPo = if (userMatch == null && poPair != null) {
                                activeUserSeries[poPair.first]?.let { s ->
                                    val gamesPlayed = s.team1Wins + s.team2Wins
                                    if (poPair.second >= gamesPlayed) {
                                        val (h, a) = PlayoffsEngine.determinePlayoffHomeTeam(s, poPair.second)
                                        val isHome = h == userTeamId
                                        val oppId = if (isHome) a else h
                                        Triple(isHome, teamMap[oppId]?.name ?: "?", poPair.second + 1)
                                    } else null
                                }
                            } else null

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bg)
                                    .combinedClickable(
                                        onClick = { selectedDay = day },
                                        onLongClick = {
                                            if (day > currentMatchday) {
                                                onRequestPlayToDay(day)
                                            }
                                        }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$day",
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected || isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.width(25.dp),
                                    textAlign = TextAlign.Center
                                )
                                when {
                                    userMatch != null -> {
                                        val isHome = userMatch.teamLocalId == userTeamId
                                        val oppId = if (isHome) userMatch.teamVisitorId else userMatch.teamLocalId
                                        val oppCode = teamMap[oppId]?.name ?: "?"
                                        val textColor = when (userWon) {
                                            true -> RatingGreen
                                            false -> RatingRed
                                            null -> MaterialTheme.colorScheme.onSurface
                                        }
                                        Image(
                                            painter = painterResource(
                                                if (isHome) R.drawable.calendar_home else R.drawable.calendar_away
                                            ),
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = oppCode,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor,
                                            maxLines = 1
                                        )
                                    }
                                    projectedUserPo != null -> {
                                        val (isHome, oppCode, gNum) = projectedUserPo
                                        Image(
                                            painter = painterResource(
                                                if (isHome) R.drawable.calendar_home else R.drawable.calendar_away
                                            ),
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "$oppCode",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                    }
                                    else -> {
                                        val (marker, markerColor) = when (day) {
                                            in 88..90 -> "ASG" to MaterialTheme.colorScheme.tertiary
                                            167 -> "PO" to MaterialTheme.colorScheme.primary
                                            in 168..181 -> "R1" to MaterialTheme.colorScheme.primary
                                            in 182..196 -> "R2" to MaterialTheme.colorScheme.primary
                                            in 197..211 -> "CF" to MaterialTheme.colorScheme.primary
                                            in 212..225 -> "FIN" to MaterialTheme.colorScheme.tertiary
                                            226 -> "END" to RatingRed
                                            else -> "-" to MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        Text(
                                            text = marker,
                                            fontSize = 10.sp,
                                            fontWeight = if (day >= 167 || day in 88..90) FontWeight.Bold else FontWeight.Normal,
                                            color = markerColor,
                                            modifier = Modifier.padding(start = 4.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        }
                    }

                    VerticalDivider()

                    // Right Pane: Stage Banner + Matches / Projected Playoff Games + Play Button
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val stageTitle = when (selectedDay) {
                            in 1..166 -> "${stringResource(R.string.playoff_stage_regular)} • ${stringResource(R.string.day_short, selectedDay)}"
                            167 -> "${stringResource(R.string.playoff_series_title)} • ${stringResource(R.string.day_short, 167)}"
                            in 168..181 -> "${stringResource(R.string.playoffs_quarters)} • ${stringResource(R.string.day_short, selectedDay)}"
                            in 182..196 -> "${stringResource(R.string.playoffs_semifinals)} • ${stringResource(R.string.day_short, selectedDay)}"
                            in 197..211 -> "${stringResource(R.string.playoffs_conference)} • ${stringResource(R.string.day_short, selectedDay)}"
                            in 212..225 -> "${stringResource(R.string.playoffs_world)} • ${stringResource(R.string.day_short, selectedDay)}"
                            else -> "${stringResource(R.string.calendar_game_season_finish)} • ${stringResource(R.string.day_short, selectedDay)}"
                        }
                        Surface(
                            color = if (selectedDay >= 167) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stageTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedDay >= 167) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                        HorizontalDivider()

                        when {
                            dayMatches.isNotEmpty() -> {
                                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    itemsIndexed(dayMatches) { idx, m ->
                                        val visitor = teamMap[m.teamVisitorId]?.name ?: "?"
                                        val local = teamMap[m.teamLocalId]?.name ?: "?"
                                        val involvesUser = m.teamLocalId == userTeamId || m.teamVisitorId == userTeamId
                                        val localWon = m.isPlayed && (m.localScore ?: 0) > (m.visitorScore ?: 0)
                                        val visitorWon = m.isPlayed && (m.visitorScore ?: 0) > (m.localScore ?: 0)
                                        val userWon = involvesUser && m.isPlayed && m.winnerTeamId == userTeamId
                                        val bg = when {
                                            involvesUser && m.isPlayed && userWon -> RatingGreen.copy(alpha = 0.14f)
                                            involvesUser && m.isPlayed && !userWon -> RatingRed.copy(alpha = 0.14f)
                                            involvesUser -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                            else -> zebraBackground(idx)
                                        }

                                        val visitorColor = when {
                                            visitorWon -> RatingGreen
                                            localWon -> RatingRed
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                        val localColor = when {
                                            localWon -> RatingGreen
                                            visitorWon -> RatingRed
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(bg)
                                                .clickable(enabled = m.isPlayed) {
                                                    selectedMatch = m
                                                    selectedTab = 1
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = visitor,
                                                    modifier = Modifier.weight(1f),
                                                    textAlign = TextAlign.End,
                                                    fontWeight = if (visitorWon || m.teamVisitorId == userTeamId) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = visitorColor,
                                                    fontSize = 13.sp
                                                )
                                                if (m.isPlayed) {
                                                    Text(
                                                        text = "  ${m.visitorScore ?: 0}",
                                                        fontWeight = if (visitorWon) FontWeight.ExtraBold else FontWeight.Medium,
                                                        color = visitorColor,
                                                        fontSize = 13.sp
                                                    )
                                                    Text(
                                                        text = " @ ",
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontSize = 12.sp
                                                    )
                                                    Text(
                                                        text = "${m.localScore ?: 0}  ",
                                                        fontWeight = if (localWon) FontWeight.ExtraBold else FontWeight.Medium,
                                                        color = localColor,
                                                        fontSize = 13.sp
                                                    )
                                                } else {
                                                    Text(
                                                        text = "  @  ",
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = local,
                                                    modifier = Modifier.weight(1f),
                                                    textAlign = TextAlign.Start,
                                                    fontWeight = if (localWon || m.teamLocalId == userTeamId) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = localColor,
                                                    fontSize = 13.sp
                                                )
                                            }
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                        }
                                    }
                                }
                            }

                            projectedPlayoffGames.isNotEmpty() -> {
                                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    item {
                                        Bm15SectionHeader(stringResource(R.string.playoff_stage_projected))
                                    }
                                    itemsIndexed(projectedPlayoffGames) { idx, pg ->
                                        val awayCode = teamMap[pg.awayTeamId]?.name ?: "?"
                                        val homeCode = teamMap[pg.homeTeamId]?.name ?: "?"
                                        val involvesUser = pg.homeTeamId == userTeamId || pg.awayTeamId == userTeamId
                                        val bg = if (involvesUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                        else zebraBackground(idx)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(bg)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "G${pg.gameNumber}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.width(28.dp)
                                                )
                                                Text(
                                                    text = "$awayCode @ $homeCode",
                                                    fontSize = 13.sp,
                                                    fontWeight = if (involvesUser) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (pg.isIfNecessary) {
                                                    Text(
                                                        text = stringResource(R.string.playoff_if_necessary),
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                        }
                                    }
                                }
                            }

                            else -> {
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.no_matches_day),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Play button at bottom right (faithful to fragment_calendar.xml)
                        if (selectedDay > currentMatchday && currentMatchday < 226) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Button(
                                    onClick = { onRequestPlayToDay(selectedDay) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("${stringResource(R.string.calendar_play)} (${stringResource(R.string.day_short, selectedDay)})")
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                MatchBoxScoreView(
                    match = selectedMatch,
                    teamMap = teamMap,
                    allTactics = allTactics,
                    boxScores = boxScores,
                    onTeamClick = onNavigateToTeam,
                    onPlayerClick = onNavigateToPlayer
                )
            }
        }
    }
}

@Composable
private fun MatchBoxScoreView(
    match: Match?,
    teamMap: Map<Long, Team>,
    allTactics: Map<Long, Tactic>,
    boxScores: List<MatchResult>,
    onTeamClick: (Long) -> Unit,
    onPlayerClick: (Long) -> Unit
) {
    if (match == null || !match.isPlayed) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.no_matches_day),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val visitorTeam = teamMap[match.teamVisitorId]
    val localTeam = teamMap[match.teamLocalId]
    val visitorStats = remember(boxScores, match) {
        boxScores.filter { it.teamId == match.teamVisitorId }.sortedByDescending { it.minutesPlayed }
    }
    val localStats = remember(boxScores, match) {
        boxScores.filter { it.teamId == match.teamLocalId }.sortedByDescending { it.minutesPlayed }
    }

    val visitorTactic = allTactics[match.teamVisitorId]
    val localTactic = allTactics[match.teamLocalId]

    val horizontalScroll = rememberScrollState()

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        // 1. Quarter-by-quarter table
        item {
            val visitorWon = (match.visitorScore ?: 0) > (match.localScore ?: 0)
            QuarterScoreRow(
                teamName = stringResource(R.string.team),
                q1 = stringResource(R.string.calendar_game_result_title_1),
                q2 = stringResource(R.string.calendar_game_result_title_2),
                q3 = stringResource(R.string.calendar_game_result_title_3),
                q4 = stringResource(R.string.calendar_game_result_title_4),
                ot = stringResource(R.string.calendar_game_result_title_5),
                total = stringResource(R.string.calendar_game_result_title_total),
                isHeader = true
            )
            QuarterScoreRow(
                teamName = "${visitorTeam?.name ?: "?"} ${stringResource(R.string.calendar_visitor)}",
                q1 = "${match.visitorQuarter1 ?: 0}",
                q2 = "${match.visitorQuarter2 ?: 0}",
                q3 = "${match.visitorQuarter3 ?: 0}",
                q4 = "${match.visitorQuarter4 ?: 0}",
                ot = if ((match.visitorOt ?: 0) > 0 || (match.localOt ?: 0) > 0) "${match.visitorOt ?: 0}" else "-",
                total = "${match.visitorScore ?: 0}",
                totalColor = if (visitorWon) RatingGreen else RatingRed,
                onClick = { onTeamClick(match.teamVisitorId) }
            )
            QuarterScoreRow(
                teamName = "${localTeam?.name ?: "?"} ${stringResource(R.string.calendar_local)}",
                q1 = "${match.localQuarter1 ?: 0}",
                q2 = "${match.localQuarter2 ?: 0}",
                q3 = "${match.localQuarter3 ?: 0}",
                q4 = "${match.localQuarter4 ?: 0}",
                ot = if ((match.visitorOt ?: 0) > 0 || (match.localOt ?: 0) > 0) "${match.localOt ?: 0}" else "-",
                total = "${match.localScore ?: 0}",
                totalColor = if (!visitorWon) RatingGreen else RatingRed,
                onClick = { onTeamClick(match.teamLocalId) }
            )
        }

        // 2. Team Shooting & Totals Comparison
        item {
            TeamShootingComparisonCard(
                visitorName = visitorTeam?.name ?: "VIS",
                localName = localTeam?.name ?: "LOC",
                visitorStats = visitorStats,
                localStats = localStats
            )
        }

        // 3. Visitor Detailed Box Score (Starters vs Substitutes + Star +3/+2/+1 badges)
        item {
            Bm15SectionHeader(visitorTeam?.fullName ?: "Visitor")
        }
        item {
            DetailedTeamBoxScoreBlock(
                stats = visitorStats,
                tactic = visitorTactic,
                scrollState = horizontalScroll,
                onPlayerClick = onPlayerClick
            )
        }

        // 4. Local Detailed Box Score (Starters vs Substitutes + Star +3/+2/+1 badges)
        item {
            Bm15SectionHeader(localTeam?.fullName ?: "Local")
        }
        item {
            DetailedTeamBoxScoreBlock(
                stats = localStats,
                tactic = localTactic,
                scrollState = horizontalScroll,
                onPlayerClick = onPlayerClick
            )
        }
    }
}

@Composable
private fun TeamShootingComparisonCard(
    visitorName: String,
    localName: String,
    visitorStats: List<MatchResult>,
    localStats: List<MatchResult>
) {
    fun fmtSplit(made: Int, att: Int): String {
        val pct = if (att > 0) (made * 100.0 / att) else 0.0
        return "$made/$att (${String.format("%.0f", pct)}%)"
    }

    val vFg = fmtSplit(visitorStats.sumOf { it.totalFgMade }, visitorStats.sumOf { it.totalFgAttempted })
    val lFg = fmtSplit(localStats.sumOf { it.totalFgMade }, localStats.sumOf { it.totalFgAttempted })
    val v3p = fmtSplit(visitorStats.sumOf { it.shotsExteriorTripleOk }, visitorStats.sumOf { it.total3PtAttempted })
    val l3p = fmtSplit(localStats.sumOf { it.shotsExteriorTripleOk }, localStats.sumOf { it.total3PtAttempted })
    val vFt = fmtSplit(visitorStats.sumOf { it.shotsFreeOk }, visitorStats.sumOf { it.totalFtAttempted })
    val lFt = fmtSplit(localStats.sumOf { it.shotsFreeOk }, localStats.sumOf { it.totalFtAttempted })

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = stringResource(R.string.boxscore_shooting_title),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        ComparisonLine(visitorName, stringResource(R.string.boxscore_fg), vFg, lFg, localName)
        ComparisonLine(visitorName, stringResource(R.string.boxscore_3p), v3p, l3p, localName)
        ComparisonLine(visitorName, stringResource(R.string.boxscore_ft), vFt, lFt, localName)
        ComparisonLine(
            visitorName,
            "${stringResource(R.string.spinner_match_result_rebound)}/${stringResource(R.string.spinner_match_result_pass)}/${stringResource(R.string.boxscore_to)}",
            "${visitorStats.sumOf { it.rebounds }}/${visitorStats.sumOf { it.passesOk }}/${visitorStats.sumOf { it.passesKo }}",
            "${localStats.sumOf { it.rebounds }}/${localStats.sumOf { it.passesOk }}/${localStats.sumOf { it.passesKo }}",
            localName
        )
    }
    HorizontalDivider()
}

@Composable
private fun ComparisonLine(vLabel: String, metric: String, vVal: String, lVal: String, lLabel: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$vLabel: $vVal",
            modifier = Modifier.weight(1.4f),
            fontSize = 11.sp,
            textAlign = TextAlign.Start
        )
        Text(
            text = metric,
            modifier = Modifier.weight(1f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Text(
            text = "$lLabel: $lVal",
            modifier = Modifier.weight(1.4f),
            fontSize = 11.sp,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun DetailedTeamBoxScoreBlock(
    stats: List<MatchResult>,
    tactic: Tactic?,
    scrollState: androidx.compose.foundation.ScrollState,
    onPlayerClick: (Long) -> Unit
) {
    val starterSet = remember(tactic, stats) {
        val tIds = tactic?.starterIds?.toSet().orEmpty()
        if (tIds.isNotEmpty()) tIds else stats.sortedByDescending { it.minutesPlayed }.take(5).map { it.playerId }.toSet()
    }
    val starters = remember(stats, starterSet) {
        stats.filter { it.playerId in starterSet }.sortedByDescending { it.points }
    }
    val subs = remember(stats, starterSet) {
        stats.filter { it.playerId !in starterSet }.sortedByDescending { it.minutesPlayed }
    }

    fun starBonus(playerId: Long): String? = when (playerId) {
        tactic?.starOnePlayerId -> "+3"
        tactic?.starTwoPlayerId -> "+2"
        tactic?.starThreePlayerId -> "+1"
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
    ) {
        DetailedBoxScoreRow(
            name = stringResource(R.string.name),
            starBadge = null,
            min = stringResource(R.string.spinner_match_result_minutes),
            pts = stringResource(R.string.spinner_match_result_points),
            reb = stringResource(R.string.spinner_match_result_rebound),
            ast = stringResource(R.string.spinner_match_result_pass),
            stl = stringResource(R.string.spinner_match_result_steal),
            blk = stringResource(R.string.spinner_match_result_block),
            tov = stringResource(R.string.boxscore_to),
            pf = stringResource(R.string.boxscore_pf),
            fg = stringResource(R.string.boxscore_fg),
            tp = stringResource(R.string.boxscore_3p),
            ft = stringResource(R.string.boxscore_ft),
            per = stringResource(R.string.spinner_match_result_per),
            isHeader = true
        )

        if (starters.isNotEmpty()) {
            BoxScoreGroupBar(stringResource(R.string.team_titular), RatingBlue)
            starters.forEachIndexed { idx, mr ->
                DetailedBoxScorePlayerRow(mr, starBonus(mr.playerId), idx, onPlayerClick)
            }
        }
        if (subs.isNotEmpty()) {
            BoxScoreGroupBar(stringResource(R.string.team_reserve), RatingGreen)
            subs.forEachIndexed { idx, mr ->
                DetailedBoxScorePlayerRow(mr, starBonus(mr.playerId), idx, onPlayerClick)
            }
        }
    }
}

@Composable
private fun BoxScoreGroupBar(label: String, color: Color) {
    Text(
        text = label,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = color,
        modifier = Modifier
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun DetailedBoxScorePlayerRow(
    mr: MatchResult,
    starBadge: String?,
    index: Int,
    onPlayerClick: (Long) -> Unit
) {
    DetailedBoxScoreRow(
        name = mr.playerName,
        starBadge = starBadge,
        min = "${mr.minutesPlayed}",
        pts = "${mr.points}",
        reb = "${mr.rebounds}",
        ast = "${mr.passesOk}",
        stl = "${mr.steals}",
        blk = "${mr.blocks}",
        tov = "${mr.passesKo}",
        pf = "${mr.fouls}",
        fg = "${mr.totalFgMade}-${mr.totalFgAttempted}",
        tp = "${mr.shotsExteriorTripleOk}-${mr.total3PtAttempted}",
        ft = "${mr.shotsFreeOk}-${mr.totalFtAttempted}",
        per = String.format("%.1f", mr.per),
        index = index,
        onClick = { onPlayerClick(mr.playerId) }
    )
}

@Composable
private fun DetailedBoxScoreRow(
    name: String,
    starBadge: String?,
    min: String,
    pts: String,
    reb: String,
    ast: String,
    stl: String,
    blk: String,
    tov: String,
    pf: String,
    fg: String,
    tp: String,
    ft: String,
    per: String,
    isHeader: Boolean = false,
    index: Int = 0,
    onClick: (() -> Unit)? = null
) {
    val bg = if (isHeader) MaterialTheme.colorScheme.primaryContainer else zebraBackground(index)
    val fgColor = if (isHeader) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val fw = if (isHeader) FontWeight.Bold else FontWeight.Normal

    Row(
        modifier = Modifier
            .background(bg)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.width(126.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = name,
                fontSize = 11.sp,
                fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Medium,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (starBadge != null) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = RatingOrange.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = starBadge,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = RatingOrange,
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                    )
                }
            }
        }
        StatBoxCell(min, 32, fgColor, fw)
        StatBoxCell(pts, 34, fgColor, if (isHeader) FontWeight.Bold else FontWeight.SemiBold)
        StatBoxCell(reb, 32, fgColor, fw)
        StatBoxCell(ast, 32, fgColor, fw)
        StatBoxCell(stl, 30, fgColor, fw)
        StatBoxCell(blk, 30, fgColor, fw)
        StatBoxCell(tov, 30, fgColor, fw)
        StatBoxCell(pf, 28, fgColor, fw)
        StatBoxCell(fg, 44, fgColor, fw)
        StatBoxCell(tp, 40, fgColor, fw)
        StatBoxCell(ft, 40, fgColor, fw)
        StatBoxCell(per, 38, fgColor, FontWeight.SemiBold)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
}

@Composable
private fun StatBoxCell(text: String, widthDp: Int, color: Color, fontWeight: FontWeight) {
    Text(
        text = text,
        modifier = Modifier.width(widthDp.dp),
        fontSize = 11.sp,
        fontWeight = fontWeight,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1
    )
}

@Composable
private fun QuarterScoreRow(
    teamName: String,
    q1: String,
    q2: String,
    q3: String,
    q4: String,
    ot: String,
    total: String,
    isHeader: Boolean = false,
    totalColor: Color? = null,
    onClick: (() -> Unit)? = null
) {
    val bg = if (isHeader) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    val fg = if (isHeader) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(teamName, modifier = Modifier.weight(2.6f), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = fg)
        listOf(q1, q2, q3, q4, ot, total).forEachIndexed { idx, v ->
            val cellColor = if (!isHeader && idx == 5 && totalColor != null) totalColor else fg
            Text(
                text = v,
                modifier = Modifier.weight(1f),
                fontSize = 12.sp,
                fontWeight = if (isHeader || idx == 5) FontWeight.Bold else FontWeight.Normal,
                color = cellColor,
                textAlign = TextAlign.Center
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}
