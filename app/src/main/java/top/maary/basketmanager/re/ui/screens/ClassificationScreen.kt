package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.model.Conference
import top.maary.basketmanager.re.domain.model.StandingsItem
import top.maary.basketmanager.re.ui.components.Bm15TeamStandingRow
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassificationScreen(
    viewModel: GameDashboardViewModel,
    onNavigateToTeam: (Long) -> Unit
) {
    val standings by viewModel.standings.collectAsState()
    val allTeams by viewModel.allTeams.collectAsState()
    val userTeam by viewModel.userTeam.collectAsState()

    val teamMap = remember(allTeams) { allTeams.associateBy { it.id } }
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Total, 1: East, 2: West

    val list = remember(standings, selectedTab) {
        val sorted = standings.sortedWith(
            compareByDescending<StandingsItem> { it.gamesWon }
                .thenBy { it.gamesLost }
                .thenByDescending { it.pointDiff }
        )
        when (selectedTab) {
            1 -> sorted.filter { it.conference == Conference.EAST }
            2 -> sorted.filter { it.conference == Conference.WEST }
            else -> sorted
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.conference_playoffs)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.conference_east)) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(stringResource(R.string.conference_west)) }
            )
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(list) { index, item ->
                val colorHex = teamMap[item.teamId]?.colorHex ?: "#1E88E5"
                Bm15TeamStandingRow(
                    rank = index + 1,
                    item = item,
                    teamColorHex = colorHex,
                    isUserTeam = item.teamId == userTeam?.id,
                    index = index,
                    onClick = { onNavigateToTeam(item.teamId) }
                )
                if (selectedTab != 0 && index == 7) {
                    HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary)
                } else {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }
        }
    }
}
