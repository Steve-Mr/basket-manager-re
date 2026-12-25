package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.engine.ContractEngine
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.ui.components.*
import top.maary.basketmanager.re.ui.theme.RatingGreen
import top.maary.basketmanager.re.ui.theme.RatingRed
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

@Composable
fun RenewalsScreen(
    viewModel: GameDashboardViewModel,
    onNavigateToPlayer: (Long) -> Unit
) {
    val userTeam by viewModel.userTeam.collectAsState()
    val userRoster by viewModel.userRoster.collectAsState()
    val userTactic by viewModel.userTactic.collectAsState()

    val expiringPlayers = remember(userRoster) {
        userRoster.filter { it.yearsContract <= 1 }.sortedByDescending { it.overallRating }
    }
    val baseCap = userTeam?.salaryCap ?: 70_000_000
    val birdCapAvailable = remember(userRoster, baseCap) {
        ContractEngine.calculateRenewalCapAvailable(baseCap, userRoster, -1L)
    }
    val insufficientBirdCapMsg = stringResource(R.string.err_renewal_exceeds_bird_cap)

    var negotiatingPlayer by remember { mutableStateOf<Player?>(null) }
    var feedbackDialog by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${stringResource(R.string.free_agent_salary_available)}: ${formatCurrencyMoney(birdCapAvailable)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (birdCapAvailable >= 0) RatingGreen else RatingRed
                )
                Text(
                    text = stringResource(R.string.bird_rights_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider()

        if (expiringPlayers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.no_expiring_players),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(expiringPlayers) { idx, player ->
                    val loyaltyMsg = when (player.loyalty) {
                        1 -> stringResource(R.string.news_renewals_loyalty_1, player.shortName)
                        2 -> stringResource(R.string.news_renewals_loyalty_2, player.shortName)
                        3 -> stringResource(R.string.news_renewals_loyalty_3, player.shortName)
                        4 -> stringResource(R.string.news_renewals_loyalty_4, player.shortName)
                        else -> stringResource(R.string.news_renewals_loyalty_5, player.shortName)
                    }
                    val starRank = when (player.id) {
                        userTactic?.starOnePlayerId -> 1
                        userTactic?.starTwoPlayerId -> 2
                        userTactic?.starThreePlayerId -> 3
                        else -> null
                    }
                    Bm15PlayerRow(
                        player = player,
                        index = idx,
                        mode = PlayerRowMode.CONTRACT,
                        rotationSlot = userTactic?.findSlotForPlayer(player.id),
                        starRank = starRank,
                        subtitleOverride = "${player.positionFirst.shortName} • $loyaltyMsg",
                        onClick = { negotiatingPlayer = player },
                        onLongClick = { onNavigateToPlayer(player.id) }
                    )
                }
            }
        }
    }

    negotiatingPlayer?.let { player ->
        val playerBirdCapAvailable = remember(userRoster, baseCap, player.id) {
            ContractEngine.calculateRenewalCapAvailable(baseCap, userRoster, player.id)
        }
        ContractNegotiationDialog(
            player = player,
            isHomeTeamRenewal = true,
            capAvailable = playerBirdCapAvailable,
            onDismiss = { negotiatingPlayer = null },
            onConfirmOffer = { totalYears, salary, accepted, msg ->
                negotiatingPlayer = null
                if (accepted) {
                    // ContractNegotiationDialog already computes totalContractYears = player.yearsContract + selectedYears
                    viewModel.extendContract(player.id, totalYears, salary) { ok ->
                        feedbackDialog = if (ok) msg else insufficientBirdCapMsg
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
