package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.model.NewsItem
import top.maary.basketmanager.re.domain.model.NewsType
import top.maary.basketmanager.re.ui.components.newsIconDrawable
import top.maary.basketmanager.re.ui.components.zebraBackground
import top.maary.basketmanager.re.ui.navigation.HomeRoute
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

@Composable
fun NewsScreen(
    viewModel: GameDashboardViewModel,
    onNavigate: (HomeRoute) -> Unit
) {
    val game by viewModel.game.collectAsState()
    val newsList by viewModel.news.collectAsState()
    val allMatches by viewModel.allMatches.collectAsState()
    val newsScrollVersion by viewModel.newsScrollVersion.collectAsState()

    val currentMatchday = game?.currentMatchday ?: 1
    val currentSeason = game?.currentSeason ?: 1
    val userTeamId = game?.userTeamId ?: -1L

    val sortedNews = remember(newsList) {
        newsList.sortedWith(compareByDescending<NewsItem> { it.matchday }.thenByDescending { it.id })
    }
    val listState = rememberLazyListState()

    // Scroll to newest item whenever NewsScreen is opened or simulation advances
    LaunchedEffect(newsScrollVersion, sortedNews.firstOrNull()?.id) {
        if (sortedNews.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Compact offseason context banner (only during days 226..234)
        if (currentMatchday in 226..234) {
            val phaseLabel = when (currentMatchday) {
                226 -> stringResource(R.string.offseason_phase_retirements)
                in 227..229 -> stringResource(R.string.offseason_phase_renewals)
                230 -> stringResource(R.string.offseason_phase_trade)
                in 231..232 -> stringResource(R.string.offseason_phase_draft)
                233 -> stringResource(R.string.offseason_phase_free_agency)
                else -> stringResource(R.string.offseason_phase_kickoff)
            }
            val actionRoute: HomeRoute? = when (currentMatchday) {
                in 227..229 -> HomeRoute.Renewals
                230 -> HomeRoute.Trade
                in 231..232 -> HomeRoute.Draft
                233 -> HomeRoute.FreeAgents
                else -> null
            }
            val actionLabel: String? = when (currentMatchday) {
                in 227..229 -> stringResource(R.string.home_drawer_market_renewals)
                230 -> stringResource(R.string.home_drawer_market_trades)
                in 231..232 -> stringResource(R.string.home_drawer_market_draft)
                233 -> stringResource(R.string.home_drawer_market_free_agents)
                else -> null
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = phaseLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    if (actionRoute != null && actionLabel != null) {
                        FilledTonalButton(
                            onClick = { onNavigate(actionRoute) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(actionLabel, fontSize = 12.sp)
                        }
                    } else if (currentMatchday >= 234) {
                        Button(
                            onClick = { viewModel.launchNewSeason() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(stringResource(R.string.season_kickoff, currentSeason + 1), fontSize = 12.sp)
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary)
        }

        if (sortedNews.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.no_news),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(sortedNews, key = { _, n -> n.id }) { index, news ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(zebraBackground(index))
                            .clickable {
                                val isMatchNews = news.type in listOf(
                                    NewsType.WON,
                                    NewsType.LOST,
                                    NewsType.PLAYOFFS,
                                    NewsType.WORLD_FINAL
                                )
                                if (isMatchNews) {
                                    // Match news opens that match's BoxScore directly (not MVP player)
                                    val dayMatches = allMatches.filter { it.matchday == news.matchday && it.isPlayed }
                                    val matched = when {
                                        news.team1Id != null && news.team2Id != null -> dayMatches.find {
                                            (it.teamLocalId == news.team1Id && it.teamVisitorId == news.team2Id) ||
                                                (it.teamLocalId == news.team2Id && it.teamVisitorId == news.team1Id)
                                        }
                                        news.team1Id != null -> dayMatches.find {
                                            it.teamLocalId == news.team1Id || it.teamVisitorId == news.team1Id
                                        }
                                        else -> dayMatches.find {
                                            it.teamLocalId == userTeamId || it.teamVisitorId == userTeamId
                                        }
                                    }
                                    if (matched != null) {
                                        onNavigate(
                                            HomeRoute.Calendar(
                                                initialMatchday = news.matchday,
                                                initialMatchId = matched.id
                                            )
                                        )
                                    } else if (news.type == NewsType.PLAYOFFS) {
                                        onNavigate(HomeRoute.Playoffs)
                                    } else {
                                        onNavigate(HomeRoute.Calendar(initialMatchday = news.matchday))
                                    }
                                } else if (news.playerId != null) {
                                    onNavigate(HomeRoute.Player(news.playerId))
                                } else if (news.team1Id != null) {
                                    onNavigate(HomeRoute.Team(news.team1Id))
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Image(
                                painter = painterResource(newsIconDrawable(news.type)),
                                contentDescription = null,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = news.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = stringResource(R.string.day_short, news.matchday),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = news.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    }
                }
            }
        }
    }
}
