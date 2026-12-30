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
import top.maary.basketmanager.re.domain.engine.ContractEngine
import top.maary.basketmanager.re.domain.engine.FreeAgencyEngine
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
    val game by viewModel.game.collectAsState()
    val freeAgents by viewModel.freeAgents.collectAsState()
    val pendingOffers by viewModel.pendingOffers.collectAsState()
    val userTeam by viewModel.userTeam.collectAsState()
    val userRoster by viewModel.userRoster.collectAsState()

    val currentMatchday = game?.currentMatchday ?: 1
    val userTeamId = userTeam?.id ?: -1L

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
                val maxAttempts = ContractEngine.maxNegotiationAttempts(player)
                val remainingAttempts = ContractEngine.remainingNegotiationAttempts(
                    offers = pendingOffers,
                    player = player,
                    teamId = userTeamId,
                    isRenewal = false,
                    currentMatchday = currentMatchday
                )
                val cooldownUntil = if (currentMatchday < 233 && remainingAttempts <= 0) {
                    FreeAgencyEngine.cooldownUntilMatchday(pendingOffers, userTeamId, player.id, currentMatchday)
                } else {
                    null
                }
                val statusSubtitle = when {
                    cooldownUntil != null -> stringResource(R.string.offer_paused_day, cooldownUntil.coerceAtMost(233))
                    remainingAttempts <= 0 -> stringResource(R.string.offer_talks_ended)
                    remainingAttempts < maxAttempts -> stringResource(R.string.offer_attempts_left, remainingAttempts, maxAttempts)
                    else -> null
                }
                Bm15PlayerRow(
                    player = player,
                    index = idx,
                    mode = PlayerRowMode.CONTRACT,
                    subtitleOverride = statusSubtitle,
                    onClick = {
                        when {
                            remainingAttempts <= 0 -> feedbackDialog = statusSubtitle
                            userRoster.size >= 20 -> feedbackDialog = maxRosterMsg
                            else -> negotiatingPlayer = player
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
        val maxAttempts = remember(player) { ContractEngine.maxNegotiationAttempts(player) }
        val remainingAttempts = remember(pendingOffers, player, userTeamId, currentMatchday) {
            ContractEngine.remainingNegotiationAttempts(
                offers = pendingOffers,
                player = player,
                teamId = userTeamId,
                isRenewal = false,
                currentMatchday = currentMatchday
            )
        }
        ContractNegotiationDialog(
            player = player,
            isHomeTeamRenewal = false,
            capAvailable = capAvailable,
            remainingAttempts = remainingAttempts,
            maxAttempts = maxAttempts,
            onDismiss = { negotiatingPlayer = null },
            onSubmitPendingOffer = { years, salary ->
                negotiatingPlayer = null
                viewModel.submitContractOffer(player.id, salary, years, isRenewal = false) { result ->
                    feedbackDialog = result.message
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
