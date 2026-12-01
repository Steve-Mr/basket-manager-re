package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import top.maary.basketmanager.re.BasketManagerApplication
import top.maary.basketmanager.re.domain.engine.CpuTargetInquiryResult
import top.maary.basketmanager.re.domain.engine.CpuTradeBid
import top.maary.basketmanager.re.domain.engine.TradeEvaluationEngine
import top.maary.basketmanager.re.domain.engine.TradeEvaluationResult
import top.maary.basketmanager.re.domain.model.DraftPick
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.Team
import top.maary.basketmanager.re.domain.model.TradeProposal
import top.maary.basketmanager.re.ui.components.M3PlayerCard
import top.maary.basketmanager.re.ui.components.PlayerDetailBottomSheet
import top.maary.basketmanager.re.ui.components.formatCompactSalary
import top.maary.basketmanager.re.ui.theme.RatingGreen
import top.maary.basketmanager.re.ui.theme.RatingRed
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradeScreen(
    viewModel: GameDashboardViewModel
) {
    val repository = remember { BasketManagerApplication.instance.gameRepository }
    val scope = rememberCoroutineScope()

    val game by viewModel.game.collectAsState()
    val userTeam by viewModel.userTeam.collectAsState()
    val allTeams by viewModel.allTeams.collectAsState()
    val userRoster by viewModel.userRoster.collectAsState()

    var selectedPartnerTeam by remember { mutableStateOf<Team?>(null) }
    var partnerRoster by remember { mutableStateOf<List<Player>>(emptyList()) }
    var userDraftPicks by remember { mutableStateOf<List<DraftPick>>(emptyList()) }
    var partnerDraftPicks by remember { mutableStateOf<List<DraftPick>>(emptyList()) }

    // Multi-Asset Selections
    val selectedUserPlayers = remember { mutableStateListOf<Long>() }
    val selectedPartnerPlayers = remember { mutableStateListOf<Long>() }
    val selectedUserDraftPicks = remember { mutableStateListOf<Long>() }
    val selectedPartnerDraftPicks = remember { mutableStateListOf<Long>() }
    var pendingPartnerSelection by remember { mutableStateOf<Pair<List<Long>, List<Long>>?>(null) }

    // 0 = Your Assets, 1 = Partner Assets
    var activeAssetTab by remember { mutableIntStateOf(0) }
    var selectedPlayerForDetail by remember { mutableStateOf<Player?>(null) }

    // Async Inquiry / Shop States
    var cpuBids by remember { mutableStateOf<List<CpuTradeBid>?>(null) }
    var isSearchingShopOffers by remember { mutableStateOf(false) }

    var targetInquiryResult by remember { mutableStateOf<CpuTargetInquiryResult?>(null) }
    var isSearchingTargetDemand by remember { mutableStateOf(false) }

    var tradeResult by remember { mutableStateOf<TradeEvaluationResult?>(null) }
    var showResultDialog by remember { mutableStateOf(false) }

    fun refreshPicks() {
        val uTeam = userTeam ?: return
        scope.launch {
            userDraftPicks = repository.getTeamDraftPicks(uTeam.id)
            selectedPartnerTeam?.let {
                partnerDraftPicks = repository.getTeamDraftPicks(it.id)
            }
        }
    }

    LaunchedEffect(allTeams, userTeam) {
        if (selectedPartnerTeam == null && allTeams.isNotEmpty()) {
            selectedPartnerTeam = allTeams.firstOrNull { it.id != userTeam?.id }
        }
        userTeam?.let { refreshPicks() }
    }

    LaunchedEffect(selectedPartnerTeam) {
        val partner = selectedPartnerTeam
        if (partner != null) {
            partnerRoster = repository.getTeamPlayers(partner.id)
            partnerDraftPicks = repository.getTeamDraftPicks(partner.id)
            selectedPartnerPlayers.clear()
            selectedPartnerDraftPicks.clear()
            val pending = pendingPartnerSelection
            if (pending != null) {
                selectedPartnerPlayers.addAll(pending.first)
                selectedPartnerDraftPicks.addAll(pending.second)
                pendingPartnerSelection = null
            }
            targetInquiryResult = null
        }
    }

    val userSelectedCount = selectedUserPlayers.size + selectedUserDraftPicks.size
    val partnerSelectedCount = selectedPartnerPlayers.size + selectedPartnerDraftPicks.size

    val userTradePlayers = userRoster.filter { selectedUserPlayers.contains(it.id) }
    val partnerTradePlayers = partnerRoster.filter { selectedPartnerPlayers.contains(it.id) }
    val userTradePicks = userDraftPicks.filter { selectedUserDraftPicks.contains(it.id) }
    val partnerTradePicks = partnerDraftPicks.filter { selectedPartnerDraftPicks.contains(it.id) }

    val userOutSalary = userTradePlayers.sumOf { it.salary }
    val partnerOutSalary = partnerTradePlayers.sumOf { it.salary }
    val userOutValue = userTradePlayers.sumOf { it.marketValue } +
        userTradePicks.sumOf { TradeEvaluationEngine.pickMarketValue(it) }
    val partnerOutValue = partnerTradePlayers.sumOf { it.marketValue } +
        partnerTradePicks.sumOf { TradeEvaluationEngine.pickMarketValue(it) }

    val userTeamObj = userTeam
    val partnerTeamObj = selectedPartnerTeam

    val activeRoster = if (activeAssetTab == 0) userRoster else partnerRoster
    val activeDraftPicks = if (activeAssetTab == 0) userDraftPicks else partnerDraftPicks
    val activeSelectedPlayers = if (activeAssetTab == 0) selectedUserPlayers else selectedPartnerPlayers
    val activeSelectedPicks = if (activeAssetTab == 0) selectedUserDraftPicks else selectedPartnerDraftPicks

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trade Machine",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Select assets to propose, shop, or inquire",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (userSelectedCount > 0 || partnerSelectedCount > 0) {
                    TextButton(
                        onClick = {
                            selectedUserPlayers.clear()
                            selectedUserDraftPicks.clear()
                            selectedPartnerPlayers.clear()
                            selectedPartnerDraftPicks.clear()
                            cpuBids = null
                            targetInquiryResult = null
                        }
                    ) {
                        Text("Reset", fontSize = 12.sp)
                    }
                }
            }
        }

        // Partner Team Selector Bar
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Trade Partner",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                    var partnerExpanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(
                            onClick = { partnerExpanded = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = partnerTeamObj?.name ?: "Select Team",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(
                            expanded = partnerExpanded,
                            onDismissRequest = { partnerExpanded = false }
                        ) {
                            allTeams.filter { it.id != userTeamObj?.id }.forEach { team ->
                                DropdownMenuItem(
                                    text = { Text("${team.name} (${team.division.name.takeLast(2)})") },
                                    onClick = {
                                        selectedPartnerTeam = team
                                        partnerExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact Trade Summary Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userTeamObj?.name ?: "Your Team",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$userSelectedCount sel · ${formatCompactSalary(userOutSalary)} · Val ${userOutValue.toInt()}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = partnerTeamObj?.name ?: "Partner",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$partnerSelectedCount sel · ${formatCompactSalary(partnerOutSalary)} · Val ${partnerOutValue.toInt()}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // DYNAMIC SMART ACTION BUTTON
        item {
            when {
                userSelectedCount > 0 && partnerSelectedCount > 0 -> {
                    Button(
                        onClick = {
                            val uTeam = userTeamObj ?: return@Button
                            val pTeam = partnerTeamObj ?: return@Button
                            val proposal = TradeProposal(
                                teamAId = uTeam.id,
                                teamBId = pTeam.id,
                                teamAPlayerIds = selectedUserPlayers.toList(),
                                teamBPlayerIds = selectedPartnerPlayers.toList(),
                                teamADraftPickIds = selectedUserDraftPicks.toList(),
                                teamBDraftPickIds = selectedPartnerDraftPicks.toList()
                            )
                            scope.launch {
                                val result = repository.executeTrade(proposal)
                                tradeResult = result
                                showResultDialog = true
                                if (result.isAccepted) {
                                    selectedUserPlayers.clear()
                                    selectedPartnerPlayers.clear()
                                    selectedUserDraftPicks.clear()
                                    selectedPartnerDraftPicks.clear()
                                    refreshPicks()
                                    game?.let { viewModel.loadGame(it.id) }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Propose Trade ($userSelectedCount for $partnerSelectedCount)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                userSelectedCount > 0 && partnerSelectedCount == 0 -> {
                    Button(
                        onClick = {
                            val uTeam = userTeamObj ?: return@Button
                            isSearchingShopOffers = true
                            cpuBids = null
                            scope.launch {
                                val offers = repository.findShopTradeOffers(
                                    userTeamId = uTeam.id,
                                    offeredPlayerIds = selectedUserPlayers.toList(),
                                    offeredDraftPickIds = selectedUserDraftPicks.toList()
                                )
                                cpuBids = offers
                                isSearchingShopOffers = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00897B)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isSearchingShopOffers) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Searching League Offers...")
                        } else {
                            Text("Shop Assets Across League", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                userSelectedCount == 0 && partnerSelectedCount > 0 -> {
                    Button(
                        onClick = {
                            val uTeam = userTeamObj ?: return@Button
                            val pTeam = partnerTeamObj ?: return@Button
                            isSearchingTargetDemand = true
                            targetInquiryResult = null
                            scope.launch {
                                val result = repository.askTargetTradeDemand(
                                    userTeamId = uTeam.id,
                                    targetTeamId = pTeam.id,
                                    requestedPlayerIds = selectedPartnerPlayers.toList(),
                                    requestedDraftPickIds = selectedPartnerDraftPicks.toList()
                                )
                                targetInquiryResult = result
                                isSearchingTargetDemand = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6A1B9A)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isSearchingTargetDemand) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Inquiring Price...")
                        } else {
                            Text(
                                text = "Inquire ${partnerTeamObj?.name ?: "Partner"} Demand",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                else -> {
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Select Assets to Propose, Shop, or Inquire", fontSize = 12.sp)
                    }
                }
            }
        }

        // RESULTS SECTION 1: SHOP ASSET OFFERS
        if (cpuBids != null) {
            item {
                Text(
                    text = "Incoming League Offers (${cpuBids!!.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (cpuBids!!.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "No teams are currently interested or able to match the salary for this package.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(cpuBids!!, key = { it.partnerTeam.id }) { bid ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bid.partnerTeam.name,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${bid.offeredPlayers.size} Players · ${bid.offeredDraftPicks.size} Picks",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            bid.offeredPlayers.forEach { p ->
                                M3PlayerCard(
                                    player = p,
                                    showReadiness = false,
                                    subtitle = "${formatCompactSalary(p.salary)} · ${p.yearsContract}y · Val ${p.marketValue.toInt()}",
                                    onClick = { selectedPlayerForDetail = p }
                                )
                            }

                            bid.offeredDraftPicks.forEach { dp ->
                                Text(
                                    text = "Round ${dp.round} Draft Pick · Val ${TradeEvaluationEngine.pickMarketValue(dp).toInt()}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = RatingGreen
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val playerIds = bid.offeredPlayers.map { it.id }
                                        val pickIds = bid.offeredDraftPicks.map { it.id }
                                        if (selectedPartnerTeam?.id == bid.partnerTeam.id) {
                                            selectedPartnerPlayers.clear()
                                            selectedPartnerDraftPicks.clear()
                                            selectedPartnerPlayers.addAll(playerIds)
                                            selectedPartnerDraftPicks.addAll(pickIds)
                                        } else {
                                            pendingPartnerSelection = playerIds to pickIds
                                            selectedPartnerTeam = bid.partnerTeam
                                        }
                                        cpuBids = null
                                        activeAssetTab = 1
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Load into Trade Machine", fontSize = 11.sp)
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Button(
                                    onClick = {
                                        val uTeam = userTeamObj ?: return@Button
                                        val proposal = TradeProposal(
                                            teamAId = uTeam.id,
                                            teamBId = bid.partnerTeam.id,
                                            teamAPlayerIds = selectedUserPlayers.toList(),
                                            teamBPlayerIds = bid.offeredPlayers.map { it.id },
                                            teamADraftPickIds = selectedUserDraftPicks.toList(),
                                            teamBDraftPickIds = bid.offeredDraftPicks.map { it.id }
                                        )
                                        scope.launch {
                                            val result = repository.executeTrade(proposal)
                                            tradeResult = result
                                            showResultDialog = true
                                            if (result.isAccepted) {
                                                selectedUserPlayers.clear()
                                                selectedUserDraftPicks.clear()
                                                cpuBids = null
                                                refreshPicks()
                                                game?.let { viewModel.loadGame(it.id) }
                                            }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Accept Offer", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // RESULTS SECTION 2: TARGET INQUIRY DEMAND
        if (targetInquiryResult != null) {
            val res = targetInquiryResult!!
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (res.isPossible) {
                            MaterialTheme.colorScheme.surfaceContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                        }
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (res.isPossible) "Counter-Offer from ${res.targetTeam.name}" else "Inquiry Declined by ${res.targetTeam.name}",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (res.isPossible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                        )
                        Text(res.message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        if (res.isPossible) {
                            Text("Demanded from Your Roster:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            res.demandedPlayers.forEach { p ->
                                M3PlayerCard(
                                    player = p,
                                    showReadiness = false,
                                    subtitle = "${formatCompactSalary(p.salary)} · ${p.yearsContract}y · Val ${p.marketValue.toInt()}",
                                    onClick = { selectedPlayerForDetail = p }
                                )
                            }
                            res.demandedDraftPicks.forEach { dp ->
                                Text(
                                    text = "Round ${dp.round} Draft Pick · Val ${TradeEvaluationEngine.pickMarketValue(dp).toInt()}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = RatingGreen
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        selectedUserPlayers.clear()
                                        selectedUserDraftPicks.clear()
                                        res.demandedPlayers.forEach { selectedUserPlayers.add(it.id) }
                                        res.demandedDraftPicks.forEach { selectedUserDraftPicks.add(it.id) }
                                        targetInquiryResult = null
                                        activeAssetTab = 0
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Load into Trade Machine", fontSize = 11.sp)
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Button(
                                    onClick = {
                                        val uTeam = userTeamObj ?: return@Button
                                        val proposal = TradeProposal(
                                            teamAId = uTeam.id,
                                            teamBId = res.targetTeam.id,
                                            teamAPlayerIds = res.demandedPlayers.map { it.id },
                                            teamBPlayerIds = selectedPartnerPlayers.toList(),
                                            teamADraftPickIds = res.demandedDraftPicks.map { it.id },
                                            teamBDraftPickIds = selectedPartnerDraftPicks.toList()
                                        )
                                        scope.launch {
                                            val tradeRes = repository.executeTrade(proposal)
                                            tradeResult = tradeRes
                                            showResultDialog = true
                                            if (tradeRes.isAccepted) {
                                                selectedPartnerPlayers.clear()
                                                selectedPartnerDraftPicks.clear()
                                                targetInquiryResult = null
                                                refreshPicks()
                                                game?.let { viewModel.loadGame(it.id) }
                                            }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Accept Counter-Offer", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2-Segment Asset Switcher
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeAssetTab == 0,
                    onClick = { activeAssetTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Your Assets ($userSelectedCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = activeAssetTab == 1,
                    onClick = { activeAssetTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text(
                        text = "${partnerTeamObj?.name ?: "Partner"} ($partnerSelectedCount)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Active Side Draft Picks
        if (activeDraftPicks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Draft Picks",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeDraftPicks.forEach { dp ->
                            val isSel = activeSelectedPicks.contains(dp.id)
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    if (isSel) activeSelectedPicks.remove(dp.id) else activeSelectedPicks.add(dp.id)
                                    cpuBids = null
                                    targetInquiryResult = null
                                },
                                label = {
                                    Text(
                                        text = "R${dp.round} · Val ${TradeEvaluationEngine.pickMarketValue(dp).toInt()}",
                                        fontSize = 11.sp
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // Active Side Roster Header
        item {
            Text(
                text = "Roster (${activeRoster.size}) · Tap card for details, check box to select",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Active Side Roster (Full-Width M3PlayerCards)
        items(activeRoster, key = { it.id }) { player ->
            val isSel = activeSelectedPlayers.contains(player.id)
            M3PlayerCard(
                player = player,
                selected = isSel,
                showReadiness = false,
                subtitle = "${formatCompactSalary(player.salary)} · ${player.yearsContract}y · Val ${player.marketValue.toInt()}",
                leadingContent = {
                    Checkbox(
                        checked = isSel,
                        onCheckedChange = {
                            if (isSel) activeSelectedPlayers.remove(player.id) else activeSelectedPlayers.add(player.id)
                            cpuBids = null
                            targetInquiryResult = null
                        },
                        modifier = Modifier.size(28.dp)
                    )
                },
                onClick = { selectedPlayerForDetail = player }
            )
        }
    }

    // Trade Evaluation Result Dialog
    if (showResultDialog && tradeResult != null) {
        val result = tradeResult!!
        AlertDialog(
            onDismissRequest = { showResultDialog = false },
            title = {
                Text(
                    text = if (result.isAccepted) "Trade Approved" else "Trade Rejected",
                    color = if (result.isAccepted) RatingGreen else RatingRed,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(result.reasonMessage, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                Button(onClick = { showResultDialog = false }) {
                    Text("OK")
                }
            }
        )
    }

    // Player Detail Bottom Sheet
    selectedPlayerForDetail?.let { player ->
        val isUserPlayer = userRoster.any { it.id == player.id }
        PlayerDetailBottomSheet(
            player = player,
            stats = viewModel.getPlayerSeasonStats(player.id),
            playoffStats = viewModel.getPlayerPlayoffStats(player.id),
            onSwapPosition = if (isUserPlayer) {
                { viewModel.swapPlayerPositions(it) }
            } else {
                null
            },
            onDismiss = { selectedPlayerForDetail = null }
        )
    }
}
