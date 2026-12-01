package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.model.Match
import top.maary.basketmanager.re.domain.model.MatchResult
import top.maary.basketmanager.re.domain.model.Team
import top.maary.basketmanager.re.ui.components.Bm15MatchResultRow
import top.maary.basketmanager.re.ui.components.Bm15SectionHeader
import top.maary.basketmanager.re.ui.components.zebraBackground
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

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
    val userSchedule by viewModel.userTeamSchedule.collectAsState()

    val currentMatchday = game?.currentMatchday ?: 1
    val userTeamId = userTeam?.id ?: -1L
    val teamMap = remember(allTeams) { allTeams.associateBy { it.id } }
    val userMatchByDay = remember(userSchedule) { userSchedule.associateBy { it.matchday } }

    var selectedTab by remember { mutableIntStateOf(if (initialMatchId != null) 1 else 0) }
    var selectedDay by remember(initialMatchday, currentMatchday) {
        mutableIntStateOf((initialMatchday ?: currentMatchday).coerceIn(1, 226))
    }
    var dayMatches by remember { mutableStateOf<List<Match>>(emptyList()) }
    var selectedMatch by remember { mutableStateOf<Match?>(null) }
    var boxScores by remember { mutableStateOf<List<MatchResult>>(emptyList()) }

    LaunchedEffect(selectedDay, currentMatchday) {
        dayMatches = viewModel.getMatchesForDay(selectedDay)
        if (selectedMatch == null && initialMatchId != null) {
            val found = dayMatches.find { it.id == initialMatchId }
            if (found != null) {
                selectedMatch = found
                boxScores = viewModel.getMatchBoxScores(found.id)
            }
        }
    }

    LaunchedEffect(initialMatchday) {
        if (initialMatchday != null) {
            val matches = viewModel.getMatchesForDay(initialMatchday)
            dayMatches = matches
            val userM = matches.find { (it.teamLocalId == userTeamId || it.teamVisitorId == userTeamId) && it.isPlayed }
            if (userM != null) {
                selectedMatch = userM
                boxScores = viewModel.getMatchBoxScores(userM.id)
                selectedTab = 1
            }
        }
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
                    // Left 92dp Matchday Strip (faithful to fragment_calendar.xml)
                    LazyColumn(
                        state = dayListState,
                        modifier = Modifier
                            .width(94.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        itemsIndexed(days) { idx, day ->
                            val userMatch = userMatchByDay[day]
                            val isSelected = day == selectedDay
                            val isCurrent = day == currentMatchday
                            val bg = when {
                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                isCurrent -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                                else -> zebraBackground(idx)
                            }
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
                                    modifier = Modifier.width(26.dp),
                                    textAlign = TextAlign.Center
                                )
                                if (userMatch != null) {
                                    val isHome = userMatch.teamLocalId == userTeamId
                                    val oppId = if (isHome) userMatch.teamVisitorId else userMatch.teamLocalId
                                    val oppCode = teamMap[oppId]?.name ?: "?"
                                    Image(
                                        painter = painterResource(
                                            if (isHome) R.drawable.calendar_home else R.drawable.calendar_away
                                        ),
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = oppCode,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                } else {
                                    val marker = when (day) {
                                        in 88..90 -> "ASG"
                                        167 -> "PO"
                                        226 -> "END"
                                        else -> "-"
                                    }
                                    Text(
                                        text = marker,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        }
                    }

                    VerticalDivider()

                    // Right Pane: Matches for selectedDay + Play button
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (dayMatches.isEmpty()) {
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
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                itemsIndexed(dayMatches) { idx, m ->
                                    val visitor = teamMap[m.teamVisitorId]?.name ?: "?"
                                    val local = teamMap[m.teamLocalId]?.name ?: "?"
                                    val involvesUser = m.teamLocalId == userTeamId || m.teamVisitorId == userTeamId
                                    val bg = if (involvesUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    else zebraBackground(idx)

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
                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = visitor,
                                                modifier = Modifier.weight(1f),
                                                textAlign = TextAlign.End,
                                                fontWeight = if (m.teamVisitorId == userTeamId) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                text = if (m.isPlayed) "  ${m.visitorScore ?: 0}  @  ${m.localScore ?: 0}  " else "  @  ",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = if (m.isPlayed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = local,
                                                modifier = Modifier.weight(1f),
                                                textAlign = TextAlign.Start,
                                                fontWeight = if (m.teamLocalId == userTeamId) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                    }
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
                // Reload box scores whenever selectedMatch changes
                LaunchedEffect(selectedMatch?.id) {
                    val m = selectedMatch
                    boxScores = if (m != null && m.isPlayed) viewModel.getMatchBoxScores(m.id) else emptyList()
                }
                MatchBoxScoreView(
                    match = selectedMatch,
                    teamMap = teamMap,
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
        boxScores.filter { it.teamId == match.teamVisitorId }.sortedByDescending { it.points }
    }
    val localStats = remember(boxScores, match) {
        boxScores.filter { it.teamId == match.teamLocalId }.sortedByDescending { it.points }
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        // Quarter-by-quarter table (spinner_game_result.xml)
        item {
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
                onClick = { onTeamClick(match.teamLocalId) }
            )
        }

        // Visitor Box Score
        item {
            Bm15SectionHeader(visitorTeam?.fullName ?: "Visitor")
            BoxScoreHeader()
        }
        itemsIndexed(visitorStats) { idx, mr ->
            BoxScoreRow(mr = mr, index = idx, onClick = { onPlayerClick(mr.playerId) })
        }

        // Local Box Score
        item {
            Bm15SectionHeader(localTeam?.fullName ?: "Local")
            BoxScoreHeader()
        }
        itemsIndexed(localStats) { idx, mr ->
            BoxScoreRow(mr = mr, index = idx, onClick = { onPlayerClick(mr.playerId) })
        }
    }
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
            Text(
                text = v,
                modifier = Modifier.weight(1f),
                fontSize = 12.sp,
                fontWeight = if (isHeader || idx == 5) FontWeight.Bold else FontWeight.Normal,
                color = fg,
                textAlign = TextAlign.Center
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@Composable
private fun BoxScoreHeader() {
    Bm15MatchResultRow(
        name = stringResource(R.string.name),
        gamesPlayed = null,
        minutes = stringResource(R.string.spinner_match_result_minutes),
        points = stringResource(R.string.spinner_match_result_points),
        rebounds = stringResource(R.string.spinner_match_result_rebound),
        assists = stringResource(R.string.spinner_match_result_pass),
        blocks = stringResource(R.string.spinner_match_result_block),
        steals = stringResource(R.string.spinner_match_result_steal),
        per = stringResource(R.string.spinner_match_result_per),
        isHeader = true
    )
}

@Composable
private fun BoxScoreRow(mr: MatchResult, index: Int, onClick: () -> Unit) {
    Bm15MatchResultRow(
        name = mr.playerName,
        gamesPlayed = null,
        minutes = "${mr.minutesPlayed}",
        points = "${mr.points}",
        rebounds = "${mr.rebounds}",
        assists = "${mr.passesOk}",
        blocks = "${mr.blocks}",
        steals = "${mr.steals}",
        per = String.format("%.1f", mr.per),
        index = index,
        onClick = onClick
    )
}
