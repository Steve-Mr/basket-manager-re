package top.maary.basketmanager.re.ui.screens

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
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import top.maary.basketmanager.re.R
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

    val teamMap = remember(allTeams) { allTeams.associateBy { it.id } }
    var selectedTeamId by remember(userTeam?.id) { mutableStateOf(userTeam?.id ?: -1L) }
    val selectedTeam = teamMap[selectedTeamId] ?: userTeam

    var slots by remember(selectedTeamId) { mutableStateOf<List<TradeAsset?>>(listOf(null, null, null)) }
    var showTeamPicker by remember { mutableStateOf(false) }
    var pickingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var isSearching by remember { mutableStateOf(false) }

    // Offer results
    var shopBids by remember { mutableStateOf<List<CpuTradeBid>>(emptyList()) }
    var bidIndex by remember { mutableIntStateOf(0) }
    var inquiryResult by remember { mutableStateOf<CpuTargetInquiryResult?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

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
        AlertDialog(
            onDismissRequest = { showTeamPicker = false },
            title = { Text(stringResource(R.string.trade_select_team), fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    itemsIndexed(allTeams) { idx, t ->
                        TextButton(
                            onClick = {
                                selectedTeamId = t.id
                                showTeamPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (t.id == userTeam?.id) "${t.fullName} (*)" else t.fullName,
                                fontWeight = if (t.id == selectedTeamId) FontWeight.ExtraBold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTeamPicker = false }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        )
    }

    // Asset Picker Dialog (dialog_team_players style: Players + Draft rounds)
    pickingSlotIndex?.let { slotIdx ->
        val usedIds = slots.mapIndexedNotNull { i, a ->
            if (i != slotIdx && a is TradeAsset.PlayerAsset) a.player.id else null
        }.toSet()
        val usedPickIds = slots.mapIndexedNotNull { i, a ->
            if (i != slotIdx && a is TradeAsset.PickAsset) a.pick.id else null
        }.toSet()

        AlertDialog(
            onDismissRequest = { pickingSlotIndex = null },
            title = {
                Text(
                    stringResource(R.string.trade_elements, selectedTeam?.name ?: ""),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    item { Bm15SectionHeader(stringResource(R.string.trade_players)) }
                    itemsIndexed(teamPlayers.filter { it.id !in usedIds }) { idx, p ->
                        Bm15PlayerRow(
                            player = p,
                            index = idx,
                            mode = PlayerRowMode.CONTRACT,
                            onClick = {
                                slots = slots.toMutableList().apply { set(slotIdx, TradeAsset.PlayerAsset(p)) }
                                pickingSlotIndex = null
                            },
                            onLongClick = {
                                pickingSlotIndex = null
                                onNavigateToPlayer(p.id)
                            }
                        )
                    }
                    if (teamPicks.isNotEmpty()) {
                        item { Bm15SectionHeader(stringResource(R.string.trade_draft_rounds)) }
                        itemsIndexed(teamPicks.filter { it.id !in usedPickIds }) { _, pick ->
                            val origCode = teamMap[pick.originalTeamId]?.name ?: "?"
                            TextButton(
                                onClick = {
                                    slots = slots.toMutableList().apply { set(slotIdx, TradeAsset.PickAsset(pick, origCode)) }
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
            },
            confirmButton = {
                if (slots[slotIdx] != null) {
                    TextButton(onClick = {
                        slots = slots.toMutableList().apply { set(slotIdx, null) }
                        pickingSlotIndex = null
                    }) {
                        Text(stringResource(R.string.button_remove))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingSlotIndex = null }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        )
    }

    // Shop Offers Dialog (Accept / Try other / Cancel)
    if (shopBids.isNotEmpty()) {
        val currentBid = shopBids[bidIndex.coerceIn(0, shopBids.lastIndex)]
        val offeredSummary = slots.mapNotNull { a ->
            when (a) {
                is TradeAsset.PlayerAsset -> a.player.shortName
                is TradeAsset.PickAsset -> "R${a.pick.round} (${a.originalTeamCode})"
                null -> null
            }
        }.joinToString(", ")
        val receivedSummary = buildList {
            currentBid.offeredPlayers.forEach { add("${it.shortName} (${it.overallRating})") }
            currentBid.offeredDraftPicks.forEach {
                val orig = teamMap[it.originalTeamId]?.name ?: "?"
                add("R${it.round} ($orig)")
            }
        }.joinToString(", ")

        AlertDialog(
            onDismissRequest = { shopBids = emptyList() },
            title = {
                Text("${stringResource(R.string.trade_offers_title)} (${currentBid.partnerTeam.name})", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(stringResource(R.string.warning_trade_block, offeredSummary, receivedSummary))
            },
            confirmButton = {
                Button(onClick = {
                    val userId = userTeam?.id ?: return@Button
                    val proposal = TradeProposal(
                        teamAId = userId,
                        teamBId = currentBid.partnerTeam.id,
                        teamAPlayerIds = slots.filterIsInstance<TradeAsset.PlayerAsset>().map { it.player.id },
                        teamADraftPickIds = slots.filterIsInstance<TradeAsset.PickAsset>().map { it.pick.id },
                        teamBPlayerIds = currentBid.offeredPlayers.map { it.id },
                        teamBDraftPickIds = currentBid.offeredDraftPicks.map { it.id }
                    )
                    shopBids = emptyList()
                    scope.launch {
                        val res = viewModel.executeTradeProposal(proposal)
                        if (res.isAccepted) {
                            slots = listOf(null, null, null)
                            feedbackMessage = tradeDoneMsg
                        } else {
                            feedbackMessage = res.reasonMessage
                        }
                    }
                }) {
                    Text(stringResource(R.string.button_accept))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { shopBids = emptyList() }) {
                        Text(stringResource(R.string.button_cancel))
                    }
                    if (shopBids.size > 1) {
                        FilledTonalButton(onClick = {
                            bidIndex = (bidIndex + 1) % shopBids.size
                        }) {
                            Text(stringResource(R.string.button_try_other))
                        }
                    }
                }
            }
        )
    }

    // Target Inquiry Dialog
    inquiryResult?.let { res ->
        val requestedSummary = slots.mapNotNull { a ->
            when (a) {
                is TradeAsset.PlayerAsset -> a.player.shortName
                is TradeAsset.PickAsset -> "R${a.pick.round} (${a.originalTeamCode})"
                null -> null
            }
        }.joinToString(", ")
        val demandedSummary = buildList {
            res.demandedPlayers.forEach { add("${it.shortName} (${it.overallRating})") }
            res.demandedDraftPicks.forEach {
                val orig = teamMap[it.originalTeamId]?.name ?: "?"
                add("R${it.round} ($orig)")
            }
        }.joinToString(", ")

        AlertDialog(
            onDismissRequest = { inquiryResult = null },
            title = { Text("${stringResource(R.string.trade_offers_title)} (${res.targetTeam.name})", fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.warning_trade_block, demandedSummary, requestedSummary)) },
            confirmButton = {
                Button(onClick = {
                    val userId = userTeam?.id ?: return@Button
                    val proposal = TradeProposal(
                        teamAId = userId,
                        teamBId = res.targetTeam.id,
                        teamAPlayerIds = res.demandedPlayers.map { it.id },
                        teamADraftPickIds = res.demandedDraftPicks.map { it.id },
                        teamBPlayerIds = slots.filterIsInstance<TradeAsset.PlayerAsset>().map { it.player.id },
                        teamBDraftPickIds = slots.filterIsInstance<TradeAsset.PickAsset>().map { it.pick.id }
                    )
                    inquiryResult = null
                    scope.launch {
                        val exec = viewModel.executeTradeProposal(proposal)
                        if (exec.isAccepted) {
                            slots = listOf(null, null, null)
                            feedbackMessage = tradeDoneMsg
                        } else {
                            feedbackMessage = exec.reasonMessage
                        }
                    }
                }) {
                    Text(stringResource(R.string.button_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { inquiryResult = null }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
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
