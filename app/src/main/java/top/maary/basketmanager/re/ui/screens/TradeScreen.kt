package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.engine.CpuTargetDemand
import top.maary.basketmanager.re.domain.engine.CpuTargetInquiryResult
import top.maary.basketmanager.re.domain.engine.CpuTradeBid
import top.maary.basketmanager.re.domain.model.*
import top.maary.basketmanager.re.ui.components.*
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

private sealed interface TradeAsset {
    data class PlayerAsset(val player: Player) : TradeAsset
    data class PickAsset(val pick: DraftPick, val originalTeamCode: String) : TradeAsset
}

@Composable
fun TradeScreen(
    viewModel: GameDashboardViewModel,
    onNavigateToPlayer: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val userTeam by viewModel.userTeam.collectAsState()
    val allTeams by viewModel.allTeams.collectAsState()
    val allPlayers by viewModel.allPlayers.collectAsState()
    val draftPicks by viewModel.draftPicks.collectAsState()
    val allTactics by viewModel.allTactics.collectAsState()
    val regularStats by viewModel.playerStatsList.collectAsState()

    val teamMap = remember(allTeams) { allTeams.associateBy { it.id } }
    val statsMap = remember(regularStats) { regularStats.associateBy { it.player.id } }
    var selectedTeamId by remember(userTeam?.id) { mutableStateOf(userTeam?.id ?: -1L) }
    val selectedTeam = teamMap[selectedTeamId] ?: userTeam

    var slots by remember(selectedTeamId) { mutableStateOf<List<TradeAsset?>>(listOf(null, null, null)) }
    var showTeamPicker by remember { mutableStateOf(false) }
    var pickingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var isSearching by remember { mutableStateOf(false) }

    // Offer results & quick player inspector
    var shopBids by remember { mutableStateOf<List<CpuTradeBid>>(emptyList()) }
    var bidIndex by remember { mutableIntStateOf(0) }
    var inquiryResult by remember { mutableStateOf<CpuTargetInquiryResult?>(null) }
    var inquiryOptions by remember { mutableStateOf<List<CpuTargetDemand>>(emptyList()) }
    var inquiryIndex by remember { mutableIntStateOf(0) }
    var inspectedPlayer by remember { mutableStateOf<Player?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    fun clearOfferResults() {
        shopBids = emptyList()
        bidIndex = 0
        inquiryResult = null
        inquiryOptions = emptyList()
        inquiryIndex = 0
    }

    val teamPlayers = remember(selectedTeamId, allPlayers) {
        allPlayers.filter { it.teamId == selectedTeamId }.sortedByDescending { it.overallRating }
    }
    val teamPicks = remember(selectedTeamId, draftPicks) {
        draftPicks.filter { it.currentTeamId == selectedTeamId }.sortedWith(compareBy<DraftPick> { it.round }.thenBy { it.id })
    }

    val isShoppingUserTeam = selectedTeamId == userTeam?.id
    val hasAnyAsset = slots.any { it != null }

    val errNoUserOffers = stringResource(R.string.error_trade_user_team)
    val errNoOtherOffers = stringResource(R.string.error_trade_other_team)
    val tradeDoneMsg = stringResource(R.string.notice_trade_between_teams)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.trade_select_team),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            FilledTonalButton(
                onClick = { showTeamPicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = selectedTeam?.fullName ?: stringResource(R.string.team),
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = if (isShoppingUserTeam) {
                    stringResource(R.string.trade_your_team_hint)
                } else {
                    stringResource(R.string.trade_other_team_hint, selectedTeam?.name ?: "")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            slots.forEachIndexed { idx, asset ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${stringResource(R.string.trade_element)} #${idx + 1}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = { pickingSlotIndex = idx },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        val label = when (asset) {
                            is TradeAsset.PlayerAsset ->
                                "${asset.player.name} (${asset.player.positionFirst.shortName}, ${asset.player.overallRating}, ${formatCompactMoney(asset.player.salary)})"
                            is TradeAsset.PickAsset ->
                                if (asset.pick.round == 1) stringResource(R.string.trade_round_1, asset.originalTeamCode)
                                else stringResource(R.string.trade_round_2, asset.originalTeamCode)
                            null -> stringResource(R.string.trade_element)
                        }
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Button(
            onClick = {
                val pIds = slots.filterIsInstance<TradeAsset.PlayerAsset>().map { it.player.id }
                val kIds = slots.filterIsInstance<TradeAsset.PickAsset>().map { it.pick.id }
                scope.launch {
                    isSearching = true
                    if (isShoppingUserTeam) {
                        val bids = viewModel.findShopOffers(pIds, kIds)
                        if (bids.isEmpty()) {
                            feedbackMessage = errNoUserOffers
                        } else {
                            shopBids = bids
                            bidIndex = 0
                        }
                    } else {
                        val res = viewModel.inquireTargetTeam(selectedTeamId, pIds, kIds)
                        if (!res.isPossible) {
                            feedbackMessage = res.message.ifBlank { errNoOtherOffers }
                        } else {
                            inquiryResult = res
                            inquiryOptions = res.demandOptions.ifEmpty {
                                listOf(
                                    CpuTargetDemand(
                                        demandedPlayers = res.demandedPlayers,
                                        demandedDraftPicks = res.demandedDraftPicks,
                                        valueDemanded = 0.0,
                                        salaryNetChange = 0,
                                        summaryNote = res.message
                                    )
                                )
                            }
                            inquiryIndex = 0
                        }
                    }
                    isSearching = false
                }
            },
            enabled = hasAnyAsset && !isSearching,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp)
        ) {
            if (isSearching) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(stringResource(R.string.trade_offers), fontWeight = FontWeight.Bold)
        }
    }

    // Team Picker Dialog
    if (showTeamPicker) {
        val options = allTeams.map { t ->
            Bm15SelectionOption(
                value = t.id,
                label = if (t.id == userTeam?.id) "${t.fullName} (*)" else t.fullName,
                subtitle = "${stringResource(R.string.spinner_team_cap)}: ${formatCompactMoney(t.salaryCap)}",
                accentHex = t.colorHex
            )
        }
        Bm15SelectionListDialog(
            title = stringResource(R.string.trade_select_team),
            options = options,
            selectedValue = selectedTeamId,
            onSelect = {
                selectedTeamId = it
                clearOfferResults()
                showTeamPicker = false
            },
            onDismiss = { showTeamPicker = false }
        )
    }

    // Wide Asset Picker Dialog (prevents truncated names & clipped salaries)
    pickingSlotIndex?.let { slotIdx ->
        val usedIds = slots.mapIndexedNotNull { i, a ->
            if (i != slotIdx && a is TradeAsset.PlayerAsset) a.player.id else null
        }.toSet()
        val usedPickIds = slots.mapIndexedNotNull { i, a ->
            if (i != slotIdx && a is TradeAsset.PickAsset) a.pick.id else null
        }.toSet()

        Bm15WideDialog(
            title = stringResource(R.string.trade_elements, selectedTeam?.name ?: ""),
            onDismissRequest = { pickingSlotIndex = null },
            actions = {
                if (slots[slotIdx] != null) {
                    TextButton(onClick = {
                        slots = slots.toMutableList().apply { set(slotIdx, null) }
                        clearOfferResults()
                        pickingSlotIndex = null
                    }) {
                        Text(stringResource(R.string.button_remove))
                    }
                }
                TextButton(onClick = { pickingSlotIndex = null }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        ) {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                val selTactic = allTactics[selectedTeamId]
                item { Bm15SectionHeader(stringResource(R.string.trade_players)) }
                itemsIndexed(teamPlayers.filter { it.id !in usedIds }) { idx, p ->
                    val sRank = when (p.id) {
                        selTactic?.starOnePlayerId -> 1
                        selTactic?.starTwoPlayerId -> 2
                        selTactic?.starThreePlayerId -> 3
                        else -> null
                    }
                    Bm15PlayerRow(
                        player = p,
                        index = idx,
                        mode = PlayerRowMode.CONTRACT,
                        rotationSlot = selTactic?.findSlotForPlayer(p.id),
                        starRank = sRank,
                        onClick = {
                            slots = slots.toMutableList().apply { set(slotIdx, TradeAsset.PlayerAsset(p)) }
                            clearOfferResults()
                            pickingSlotIndex = null
                        },
                        onLongClick = { inspectedPlayer = p }
                    )
                }
                if (teamPicks.isNotEmpty()) {
                    item { Bm15SectionHeader(stringResource(R.string.trade_draft_rounds)) }
                    itemsIndexed(teamPicks.filter { it.id !in usedPickIds }) { _, pick ->
                        val origCode = teamMap[pick.originalTeamId]?.name ?: "?"
                        TextButton(
                            onClick = {
                                slots = slots.toMutableList().apply { set(slotIdx, TradeAsset.PickAsset(pick, origCode)) }
                                clearOfferResults()
                                pickingSlotIndex = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (pick.round == 1) stringResource(R.string.trade_round_1, origCode)
                                else stringResource(R.string.trade_round_2, origCode)
                            )
                        }
                    }
                }
            }
        }
    }

    // Rich Shop Offers Dialog (shows full player rows + tap-to-inspect details)
    if (shopBids.isNotEmpty()) {
        val currentBid = shopBids[bidIndex.coerceIn(0, shopBids.lastIndex)]
        val distinctTeams = remember(shopBids) { shopBids.map { it.partnerTeam.id }.distinct().size }
        val userPlayersOut = slots.filterIsInstance<TradeAsset.PlayerAsset>().map { it.player }
        val userPicksOut = slots.filterIsInstance<TradeAsset.PickAsset>()

        Bm15WideDialog(
            title = "${stringResource(R.string.trade_offers_title)} (${currentBid.partnerTeam.fullName})",
            subtitle = if (shopBids.size > 1) {
                stringResource(R.string.trade_shop_pool_subtitle, bidIndex + 1, shopBids.size, distinctTeams)
            } else null,
            onDismissRequest = { shopBids = emptyList() },
            actions = {
                TextButton(onClick = { shopBids = emptyList() }) {
                    Text(stringResource(R.string.button_cancel))
                }
                if (shopBids.size > 1) {
                    FilledTonalButton(onClick = {
                        if (bidIndex + 1 < shopBids.size) {
                            bidIndex += 1
                        } else {
                            shopBids = reshuffleAvoidingCurrent(shopBids, currentBid)
                            bidIndex = 0
                        }
                    }) {
                        Text(stringResource(R.string.button_try_other))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Button(onClick = {
                    val userId = userTeam?.id ?: return@Button
                    val proposal = TradeProposal(
                        teamAId = userId,
                        teamBId = currentBid.partnerTeam.id,
                        teamAPlayerIds = userPlayersOut.map { it.id },
                        teamADraftPickIds = userPicksOut.map { it.pick.id },
                        teamBPlayerIds = currentBid.offeredPlayers.map { it.id },
                        teamBDraftPickIds = currentBid.offeredDraftPicks.map { it.id },
                        origin = TradeOrigin.SHOP_OFFER
                    )
                    shopBids = emptyList()
                    scope.launch {
                        val res = viewModel.executeTradeProposal(proposal)
                        if (res.isAccepted) {
                            slots = listOf(null, null, null)
                            clearOfferResults()
                            feedbackMessage = tradeDoneMsg
                        } else {
                            feedbackMessage = res.reasonMessage
                        }
                    }
                }) {
                    Text(stringResource(R.string.button_accept))
                }
            }
        ) {
            TradeOfferAssetLists(
                teamALabel = userTeam?.fullName ?: "",
                teamAAccent = userTeam?.let { parseTeamColor(it.colorHex, MaterialTheme.colorScheme.primary) }
                    ?: MaterialTheme.colorScheme.primary,
                teamAPlayers = userPlayersOut,
                teamAPicks = userPicksOut.map { it.pick },
                teamBLabel = currentBid.partnerTeam.fullName,
                teamBAccent = parseTeamColor(currentBid.partnerTeam.colorHex, MaterialTheme.colorScheme.secondary),
                teamBPlayers = currentBid.offeredPlayers,
                teamBPicks = currentBid.offeredDraftPicks,
                teamMap = teamMap,
                allTactics = allTactics,
                onInspectPlayer = { inspectedPlayer = it }
            )
        }
    }

    // Rich Target Inquiry Dialog (shows full player rows + tap-to-inspect details)
    inquiryResult?.let { res ->
        val currentDemand = inquiryOptions.getOrNull(inquiryIndex.coerceIn(0, (inquiryOptions.size - 1).coerceAtLeast(0)))
            ?: CpuTargetDemand(res.demandedPlayers, res.demandedDraftPicks, 0.0, 0, res.message)
        val requestedPlayers = slots.filterIsInstance<TradeAsset.PlayerAsset>().map { it.player }
        val requestedPicks = slots.filterIsInstance<TradeAsset.PickAsset>().map { it.pick }

        Bm15WideDialog(
            title = "${stringResource(R.string.trade_offers_title)} (${res.targetTeam.fullName})",
            subtitle = if (inquiryOptions.size > 1) {
                stringResource(R.string.trade_inquiry_pool_subtitle, inquiryIndex + 1, inquiryOptions.size)
            } else null,
            onDismissRequest = {
                inquiryResult = null
                inquiryOptions = emptyList()
            },
            actions = {
                TextButton(onClick = {
                    inquiryResult = null
                    inquiryOptions = emptyList()
                }) {
                    Text(stringResource(R.string.button_cancel))
                }
                if (inquiryOptions.size > 1) {
                    FilledTonalButton(onClick = {
                        if (inquiryIndex + 1 < inquiryOptions.size) {
                            inquiryIndex += 1
                        } else {
                            inquiryOptions = reshuffleAvoidingCurrent(inquiryOptions, currentDemand)
                            inquiryIndex = 0
                        }
                    }) {
                        Text(stringResource(R.string.button_try_other))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Button(onClick = {
                    val userId = userTeam?.id ?: return@Button
                    val proposal = TradeProposal(
                        teamAId = userId,
                        teamBId = res.targetTeam.id,
                        teamAPlayerIds = currentDemand.demandedPlayers.map { it.id },
                        teamADraftPickIds = currentDemand.demandedDraftPicks.map { it.id },
                        teamBPlayerIds = requestedPlayers.map { it.id },
                        teamBDraftPickIds = requestedPicks.map { it.id },
                        origin = TradeOrigin.TARGET_INQUIRY
                    )
                    inquiryResult = null
                    inquiryOptions = emptyList()
                    scope.launch {
                        val exec = viewModel.executeTradeProposal(proposal)
                        if (exec.isAccepted) {
                            slots = listOf(null, null, null)
                            clearOfferResults()
                            feedbackMessage = tradeDoneMsg
                        } else {
                            feedbackMessage = exec.reasonMessage
                        }
                    }
                }) {
                    Text(stringResource(R.string.button_accept))
                }
            }
        ) {
            TradeOfferAssetLists(
                teamALabel = userTeam?.fullName ?: "",
                teamAAccent = userTeam?.let { parseTeamColor(it.colorHex, MaterialTheme.colorScheme.primary) }
                    ?: MaterialTheme.colorScheme.primary,
                teamAPlayers = currentDemand.demandedPlayers,
                teamAPicks = currentDemand.demandedDraftPicks,
                teamBLabel = res.targetTeam.fullName,
                teamBAccent = parseTeamColor(res.targetTeam.colorHex, MaterialTheme.colorScheme.secondary),
                teamBPlayers = requestedPlayers,
                teamBPicks = requestedPicks,
                teamMap = teamMap,
                allTactics = allTactics,
                onInspectPlayer = { inspectedPlayer = it }
            )
        }
    }

    // Quick Player Detail Dialog (layered cleanly over picker or offer dialog)
    inspectedPlayer?.let { player ->
        val pTeam = player.teamId?.let { teamMap[it] }
        Bm15PlayerQuickDetailDialog(
            player = player,
            team = pTeam,
            stats = statsMap[player.id],
            onDismiss = { inspectedPlayer = null }
        )
    }

    feedbackMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { feedbackMessage = null },
            title = { Text(stringResource(R.string.notice_trade), fontWeight = FontWeight.Bold) },
            text = { Text(msg) },
            confirmButton = {
                Button(onClick = { feedbackMessage = null }) {
                    Text(stringResource(R.string.button_accept))
                }
            }
        )
    }
}

private fun <T> reshuffleAvoidingCurrent(items: List<T>, current: T): List<T> {
    if (items.size <= 1) return items
    val shuffled = items.shuffled().toMutableList()
    if (shuffled.first() == current) {
        val swapIdx = (1 until shuffled.size).firstOrNull { shuffled[it] != current }
        if (swapIdx != null) {
            val tmp = shuffled[0]
            shuffled[0] = shuffled[swapIdx]
            shuffled[swapIdx] = tmp
        }
    }
    return shuffled
}

@Composable
private fun TradeOfferAssetLists(
    teamALabel: String,
    teamAAccent: androidx.compose.ui.graphics.Color,
    teamAPlayers: List<Player>,
    teamAPicks: List<DraftPick>,
    teamBLabel: String,
    teamBAccent: androidx.compose.ui.graphics.Color,
    teamBPlayers: List<Player>,
    teamBPicks: List<DraftPick>,
    teamMap: Map<Long, Team>,
    allTactics: Map<Long, Tactic>,
    onInspectPlayer: (Player) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxWidth()) {
        item { Bm15SectionHeader(teamALabel, accentColor = teamAAccent) }
        itemsIndexed(teamAPlayers) { idx, p ->
            val tactic = p.teamId?.let { allTactics[it] }
            val sRank = when (p.id) {
                tactic?.starOnePlayerId -> 1
                tactic?.starTwoPlayerId -> 2
                tactic?.starThreePlayerId -> 3
                else -> null
            }
            Bm15PlayerRow(
                player = p,
                index = idx,
                mode = PlayerRowMode.CONTRACT,
                rotationSlot = tactic?.findSlotForPlayer(p.id),
                starRank = sRank,
                onClick = { onInspectPlayer(p) }
            )
        }
        itemsIndexed(teamAPicks) { idx, pick ->
            val origCode = teamMap[pick.originalTeamId]?.name ?: "?"
            TradePickRow(pick = pick, originalCode = origCode, index = teamAPlayers.size + idx)
        }

        item { Bm15SectionHeader(teamBLabel, accentColor = teamBAccent) }
        itemsIndexed(teamBPlayers) { idx, p ->
            val tactic = p.teamId?.let { allTactics[it] }
            val sRank = when (p.id) {
                tactic?.starOnePlayerId -> 1
                tactic?.starTwoPlayerId -> 2
                tactic?.starThreePlayerId -> 3
                else -> null
            }
            Bm15PlayerRow(
                player = p,
                index = idx,
                mode = PlayerRowMode.CONTRACT,
                rotationSlot = tactic?.findSlotForPlayer(p.id),
                starRank = sRank,
                onClick = { onInspectPlayer(p) }
            )
        }
        itemsIndexed(teamBPicks) { idx, pick ->
            val origCode = teamMap[pick.originalTeamId]?.name ?: "?"
            TradePickRow(pick = pick, originalCode = origCode, index = teamBPlayers.size + idx)
        }
    }
}

@Composable
private fun TradePickRow(pick: DraftPick, originalCode: String, index: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(zebraBackground(index))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (pick.round == 1) stringResource(R.string.trade_round_1, originalCode)
                else stringResource(R.string.trade_round_2, originalCode),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            if (pick.position != null) {
                Text(
                    text = "#${pick.position}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    }
}
