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
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.Position
import top.maary.basketmanager.re.ui.components.*
import top.maary.basketmanager.re.ui.theme.RatingGreen
import top.maary.basketmanager.re.ui.theme.RatingRed
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

@Composable
fun FreeAgentsScreen(
    viewModel: GameDashboardViewModel,
    onNavigateToPlayer: (Long) -> Unit
) {
    val freeAgents by viewModel.freeAgents.collectAsState()
    val userTeam by viewModel.userTeam.collectAsState()
    val userRoster by viewModel.userRoster.collectAsState()

    var positionFilter by remember { mutableStateOf<Position?>(null) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var negotiatingPlayer by remember { mutableStateOf<Player?>(null) }
    var feedbackDialog by remember { mutableStateOf<String?>(null) }

    val totalSalary = remember(userRoster) { userRoster.filter { it.yearsContract > 0 }.sumOf { it.salary } }
    val capAvailable = (userTeam?.salaryCap ?: 70_000_000) - totalSalary

    val filteredList = remember(freeAgents, positionFilter) {
        freeAgents
            .filter { positionFilter == null || it.positionFirst == positionFilter || it.positionSecond == positionFilter }
            .sortedByDescending { it.overallRating }
    }

    val maxRosterMsg = stringResource(R.string.warning_max_players_in_team)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${stringResource(R.string.free_agent_salary_available)}: ${formatCurrencyMoney(capAvailable)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (capAvailable >= 0) RatingGreen else RatingRed
                )
                Text(
                    text = "${userRoster.size}/20 • ${positionFilter?.shortName ?: stringResource(R.string.all_positions)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = { showFilterDialog = true },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text(stringResource(R.string.button_filter), fontSize = 12.sp)
            }
        }
        HorizontalDivider()

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(filteredList) { idx, player ->
                Bm15PlayerRow(
                    player = player,
                    index = idx,
                    mode = PlayerRowMode.CONTRACT,
                    onClick = {
                        if (userRoster.size >= 20) {
                            feedbackDialog = maxRosterMsg
                        } else {
                            negotiatingPlayer = player
                        }
                    },
                    onLongClick = { onNavigateToPlayer(player.id) }
                )
            }
        }
    }

    if (showFilterDialog) {
        val options: List<Position?> = listOf(
            null, Position.POINT_GUARD, Position.SHOOTING_GUARD,
            Position.SMALL_FORWARD, Position.POWER_FORWARD, Position.CENTER
        )
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = { Text(stringResource(R.string.button_filter_by), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    options.forEach { pos ->
                        TextButton(
                            onClick = {
                                positionFilter = pos
                                showFilterDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(pos?.shortName ?: stringResource(R.string.all_positions))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFilterDialog = false }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        )
    }

    negotiatingPlayer?.let { player ->
        ContractNegotiationDialog(
            player = player,
            isHomeTeamRenewal = false,
            capAvailable = capAvailable,
            onDismiss = { negotiatingPlayer = null },
            onConfirmOffer = { years, salary, accepted, msg ->
                negotiatingPlayer = null
                if (accepted) {
                    viewModel.signFreeAgent(player.id, salary, years) { ok ->
                        feedbackDialog = if (ok) msg else maxRosterMsg
                    }
                } else {
                    feedbackDialog = msg
                }
            }
        )
    }

    feedbackDialog?.let { msg ->
        AlertDialog(
            onDismissRequest = { feedbackDialog = null },
            title = { Text(stringResource(R.string.notice_title), fontWeight = FontWeight.Bold) },
            text = { Text(msg) },
            confirmButton = {
                Button(onClick = { feedbackDialog = null }) {
                    Text(stringResource(R.string.button_accept))
                }
            }
        )
    }
}
