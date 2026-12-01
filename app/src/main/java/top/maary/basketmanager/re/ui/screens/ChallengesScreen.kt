package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.ui.components.parseTeamColor
import top.maary.basketmanager.re.ui.components.zebraBackground
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

@Composable
fun ChallengesScreen(
    viewModel: GameDashboardViewModel
) {
    val allTeams by viewModel.allTeams.collectAsState()
    val challenges by viewModel.challenges.collectAsState()

    val challengeMap = remember(challenges) { challenges.associateBy { it.teamName } }
    val completedCount = remember(challenges) { challenges.count { it.completed } }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.home_drawer_other_challenges),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = stringResource(R.string.challenges_progress, completedCount),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        HorizontalDivider()

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(allTeams) { idx, team ->
                val ch = challengeMap[team.name]
                val isCompleted = ch?.completed == true
                val teamColor = parseTeamColor(team.colorHex, MaterialTheme.colorScheme.primary)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(zebraBackground(idx))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(30.dp)
                                .background(teamColor, RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Image(
                            painter = painterResource(if (isCompleted) R.drawable.star6 else R.drawable.star1),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = team.fullName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCompleted) FontWeight.Bold else FontWeight.Medium
                            )
                            Text(
                                text = if (isCompleted && ch?.completedSeason != null) {
                                    stringResource(R.string.challenges_adquireds, ch.completedSeason)
                                } else {
                                    stringResource(R.string.locked_challenge)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }
        }
    }
}
