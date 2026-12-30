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
    val game by viewModel.game.collectAsState()
    val pendingOffers by viewModel.pendingOffers.collectAsState()
    val userTeam by viewModel.userTeam.collectAsState()
    val userRoster by viewModel.userRoster.collectAsState()
    val userTactic by viewModel.userTactic.collectAsState()

    val currentMatchday = game?.currentMatchday ?: 1
    val userTeamId = userTeam?.id ?: -1L

    val expiringPlayers = remember(userRoster) {
        userRoster.filter { it.yearsContract == 0 }.sortedByDescending { it.overallRating }
    }
    val extensionPlayers = remember(userRoster) {
        userRoster.filter { it.yearsContract == 1 }.sortedByDescending { it.overallRating }
    }
    val baseCap = userTeam?.salaryCap ?: 70_000_000
    val birdCapAvailable = remember(userRoster, baseCap) {
        ContractEngine.calculateRenewalCapAvailable(baseCap, userRoster, -1L)
    }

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

        if (expiringPlayers.isEmpty() && extensionPlayers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.no_expiring_players),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                if (expiringPlayers.isNotEmpty()) {
                    item(key = "header_expiring") {
                        RenewalsSectionHeader(
                            title = stringResource(R.string.renewals_section_expiring, expiringPlayers.size),
                            subtitle = stringResource(R.string.renewals_section_expiring_note),
                            highlight = true
                        )
                    }
                    itemsIndexed(expiringPlayers, key = { _, p -> "exp_${p.id}" }) { idx, player ->
                        RenewalPlayerRow(
                            player = player,
                            index = idx,
                            userTeamId = userTeamId,
                            currentMatchday = currentMatchday,
                            pendingOffers = pendingOffers,
                            userTactic = userTactic,
                            onNegotiate = { negotiatingPlayer = player },
                            onTalksEnded = { msg -> feedbackDialog = msg },
                            onLongClick = { onNavigateToPlayer(player.id) }
                        )
                    }
                }

                if (extensionPlayers.isNotEmpty()) {
                    item(key = "header_extensions") {
                        RenewalsSectionHeader(
                            title = stringResource(R.string.renewals_section_extensions, extensionPlayers.size),
                            subtitle = stringResource(R.string.renewals_section_extensions_note),
                            highlight = false
                        )
                    }
                    itemsIndexed(extensionPlayers, key = { _, p -> "ext_${p.id}" }) { idx, player ->
                        RenewalPlayerRow(
                            player = player,
                            index = idx,
                            userTeamId = userTeamId,
                            currentMatchday = currentMatchday,
                            pendingOffers = pendingOffers,
                            userTactic = userTactic,
                            onNegotiate = { negotiatingPlayer = player },
                            onTalksEnded = { msg -> feedbackDialog = msg },
                            onLongClick = { onNavigateToPlayer(player.id) }
                        )
                    }
                }
            }
        }
    }

    negotiatingPlayer?.let { player ->
        val playerBirdCapAvailable = remember(userRoster, baseCap, player.id) {
            ContractEngine.calculateRenewalCapAvailable(baseCap, userRoster, player.id)
        }
        val maxAttempts = remember(player) { ContractEngine.maxNegotiationAttempts(player) }
        val remainingAttempts = remember(pendingOffers, player, userTeamId, currentMatchday) {
            ContractEngine.remainingNegotiationAttempts(
                offers = pendingOffers,
                player = player,
                teamId = userTeamId,
                isRenewal = true,
                currentMatchday = currentMatchday
            )
        }
        ContractNegotiationDialog(
            player = player,
            isHomeTeamRenewal = true,
            capAvailable = playerBirdCapAvailable,
            remainingAttempts = remainingAttempts,
            maxAttempts = maxAttempts,
            onDismiss = { negotiatingPlayer = null },
            onSubmitPendingOffer = { totalYears, salary ->
                negotiatingPlayer = null
                viewModel.submitContractOffer(player.id, salary, totalYears, isRenewal = true) { result ->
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

@Composable
private fun RenewalsSectionHeader(
    title: String,
    subtitle: String,
    highlight: Boolean
) {
    Surface(
        color = if (highlight) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (highlight) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    HorizontalDivider()
}

@Composable
private fun RenewalPlayerRow(
    player: Player,
    index: Int,
    userTeamId: Long,
    currentMatchday: Int,
    pendingOffers: List<top.maary.basketmanager.re.domain.model.PendingOffer>,
    userTactic: top.maary.basketmanager.re.domain.model.Tactic?,
    onNegotiate: () -> Unit,
    onTalksEnded: (String) -> Unit,
    onLongClick: () -> Unit
) {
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
    val maxAttempts = remember(player) { ContractEngine.maxNegotiationAttempts(player) }
    val remainingAttempts = remember(pendingOffers, player, userTeamId, currentMatchday) {
        ContractEngine.remainingNegotiationAttempts(
            offers = pendingOffers,
            player = player,
            teamId = userTeamId,
            isRenewal = true,
            currentMatchday = currentMatchday
        )
    }
    val talksEndedLabel = stringResource(R.string.offer_talks_ended)
    val attemptsLabel = stringResource(R.string.offer_attempts_left, remainingAttempts, maxAttempts)
    val statusSubtitle = if (remainingAttempts <= 0) {
        "${player.positionFirst.shortName} • $talksEndedLabel"
    } else {
        "${player.positionFirst.shortName} • $attemptsLabel • $loyaltyMsg"
    }

    Bm15PlayerRow(
        player = player,
        index = index,
        mode = PlayerRowMode.CONTRACT,
        rotationSlot = userTactic?.findSlotForPlayer(player.id),
        starRank = starRank,
        subtitleOverride = statusSubtitle,
        onClick = {
            if (remainingAttempts <= 0) {
                onTalksEnded(talksEndedLabel)
            } else {
                onNegotiate()
            }
        },
        onLongClick = onLongClick
    )
}
