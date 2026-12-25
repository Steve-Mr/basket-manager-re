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
import androidx.compose.ui.unit.sp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.engine.ContractEngine
import top.maary.basketmanager.re.domain.engine.FreeAgencyEngine
import top.maary.basketmanager.re.domain.model.OfferStatus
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
    val userPendingRenewals = remember(pendingOffers, userTeamId) {
        pendingOffers.filter { it.teamId == userTeamId && it.isRenewal && it.status == OfferStatus.PENDING }
    }
    val pendingReservedSalary = remember(userPendingRenewals) {
        userPendingRenewals.sumOf { it.salary }
    }
    val rosterNameMap = remember(userRoster) { userRoster.associate { it.id to it.shortName } }

    val expiringPlayers = remember(userRoster) {
        userRoster.filter { it.yearsContract <= 1 }.sortedByDescending { it.overallRating }
    }
    val baseCap = userTeam?.salaryCap ?: 70_000_000
    val birdCapAvailable = remember(userRoster, baseCap, pendingReservedSalary) {
        ContractEngine.calculateRenewalCapAvailable(baseCap, userRoster, -1L) - pendingReservedSalary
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

        if (userPendingRenewals.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(
                        text = stringResource(R.string.pending_offers_header, userPendingRenewals.size),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    userPendingRenewals.forEach { offer ->
                        val pName = rosterNameMap[offer.playerId] ?: "#${offer.playerId}"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$pName • ${formatCurrencyMoney(offer.salary)}/yr (${offer.years}y) • ${stringResource(R.string.offer_resolves_day, offer.resolveMatchday)}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { viewModel.withdrawOffer(offer.id) {} },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text(stringResource(R.string.button_withdraw), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
        }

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
                    val pendingForPlayer = userPendingRenewals.find { it.playerId == player.id }
                    val cooldownUntil = FreeAgencyEngine.cooldownUntilMatchday(pendingOffers, userTeamId, player.id, currentMatchday)
                    val statusSubtitle = when {
                        pendingForPlayer != null -> stringResource(R.string.offer_pending_badge, pendingForPlayer.resolveMatchday)
                        cooldownUntil != null -> stringResource(R.string.offer_cooldown_badge, cooldownUntil)
                        else -> "${player.positionFirst.shortName} • $loyaltyMsg"
                    }
                    Bm15PlayerRow(
                        player = player,
                        index = idx,
                        mode = PlayerRowMode.CONTRACT,
                        rotationSlot = userTactic?.findSlotForPlayer(player.id),
                        starRank = starRank,
                        subtitleOverride = statusSubtitle,
                        onClick = {
                            if (pendingForPlayer != null || cooldownUntil != null) {
                                feedbackDialog = statusSubtitle
                            } else {
                                negotiatingPlayer = player
                            }
                        },
                        onLongClick = { onNavigateToPlayer(player.id) }
                    )
                }
            }
        }
    }

    negotiatingPlayer?.let { player ->
        val playerPendingReserved = remember(userPendingRenewals, player.id) {
            userPendingRenewals.filter { it.playerId != player.id }.sumOf { it.salary }
        }
        val playerBirdCapAvailable = remember(userRoster, baseCap, player.id, playerPendingReserved) {
            ContractEngine.calculateRenewalCapAvailable(baseCap, userRoster, player.id) - playerPendingReserved
        }
        ContractNegotiationDialog(
            player = player,
            isHomeTeamRenewal = true,
            capAvailable = playerBirdCapAvailable,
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
