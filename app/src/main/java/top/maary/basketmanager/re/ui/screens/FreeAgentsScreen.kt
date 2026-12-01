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
        val options = listOf(
            Bm15SelectionOption<Position?>(null, stringResource(R.string.all_positions)),
            Bm15SelectionOption(Position.POINT_GUARD, stringResource(R.string.position_point_guard), Position.POINT_GUARD.shortName),
            Bm15SelectionOption(Position.SHOOTING_GUARD, stringResource(R.string.position_shooting_guard), Position.SHOOTING_GUARD.shortName),
            Bm15SelectionOption(Position.SMALL_FORWARD, stringResource(R.string.position_small_forward), Position.SMALL_FORWARD.shortName),
            Bm15SelectionOption(Position.POWER_FORWARD, stringResource(R.string.position_power_forward), Position.POWER_FORWARD.shortName),
            Bm15SelectionOption(Position.CENTER, stringResource(R.string.position_center), Position.CENTER.shortName)
        )
        Bm15SelectionListDialog(
            title = stringResource(R.string.select_position_dialog_title),
            options = options,
            selectedValue = positionFilter,
            onSelect = {
                positionFilter = it
                showFilterDialog = false
            },
            onDismiss = { showFilterDialog = false }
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
