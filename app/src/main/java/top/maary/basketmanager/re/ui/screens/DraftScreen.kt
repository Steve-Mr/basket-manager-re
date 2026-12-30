package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.engine.DraftEngine
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.Position
import top.maary.basketmanager.re.ui.components.*
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

@Composable
fun DraftScreen(
    viewModel: GameDashboardViewModel,
    onAdvanceRound: () -> Unit
) {
    val game by viewModel.game.collectAsState()
    val userTeam by viewModel.userTeam.collectAsState()
    val allTeams by viewModel.allTeams.collectAsState()
    val draftPicks by viewModel.draftPicks.collectAsState()
    val prospects by viewModel.draftProspects.collectAsState()

    val currentSeason = game?.currentSeason ?: 1
    val currentDay = game?.currentMatchday ?: 1
    val isLiveDraft = currentDay in 231..232
    val isPostDraftOffseason = currentDay >= 233
    val round = if (currentDay <= 231) 1 else 2
    val userTeamId = userTeam?.id ?: -1L
    val teamMap = remember(allTeams) { allTeams.associateBy { it.id } }

    LaunchedEffect(game?.id, currentDay) {
        if (isLiveDraft) {
            viewModel.ensureDraftReady()
        } else if (currentDay < 231) {
            viewModel.ensureSeasonProspects()
        }
    }

    var positionFilter by remember { mutableStateOf<Position?>(null) }
    var showFilterDialog by remember { mutableStateOf(false) }

    val filteredProspects = remember(prospects, positionFilter) {
        if (positionFilter == null) prospects
        else prospects.filter { it.positionFirst == positionFilter || it.positionSecond == positionFilter }
    }

    val roundPicks = remember(draftPicks, round) {
        draftPicks.filter { it.round == round }.sortedBy { it.position ?: 99 }
    }
    val currentPick = remember(roundPicks, isLiveDraft) {
        if (!isLiveDraft) null else roundPicks.firstOrNull()
    }
    val isUserTurn = isLiveDraft && currentPick != null && currentPick.currentTeamId == userTeamId

    var prospectToConfirm by remember { mutableStateOf<Player?>(null) }
    var scoutingProspect by remember { mutableStateOf<Player?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header: Live Draft Bar (Days 231..232) OR Scouting Board Header (Regular/Playoffs)
        Surface(
            color = if (isUserTurn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (isPostDraftOffseason) {
                        Text(
                            text = stringResource(R.string.draft_offseason_complete_title, currentSeason),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.draft_offseason_complete_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (!isLiveDraft) {
                        Text(
                            text = stringResource(R.string.draft_scouting_title, currentSeason),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.draft_scouting_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (currentPick != null) {
                        val pickTeamCode = teamMap[currentPick.currentTeamId]?.name ?: "?"
                        Text(
                            text = stringResource(
                                R.string.draft_current_pick,
                                round,
                                currentPick.position ?: 1,
                                pickTeamCode
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (isUserTurn) {
                            Text(
                                text = stringResource(R.string.draft_your_turn),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.draft_complete),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isLiveDraft) {
                        if (currentPick != null && !isUserTurn) {
                            FilledTonalButton(
                                onClick = { viewModel.simulateDraftUntilUser {} },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(stringResource(R.string.sim_to_my_pick), fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = { viewModel.executeCpuDraftPick(currentPick.id) {} },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(stringResource(R.string.auto_pick_round), fontSize = 11.sp)
                            }
                        } else if (currentPick == null) {
                            Button(
                                onClick = onAdvanceRound,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(stringResource(R.string.button_continue), fontSize = 12.sp)
                            }
                        }
                    }
                    FilledTonalButton(
                        onClick = { showFilterDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = positionFilter?.shortName ?: stringResource(R.string.button_filter),
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary)

        if (isPostDraftOffseason) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.draft_offseason_empty_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
        // Prospects List (faithful to spinner_draft.xml)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(filteredProspects) { idx, prospect ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(zebraBackground(idx))
                        .clickable {
                            scoutingProspect = prospect
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(playerStarDrawable(prospect)),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. ${prospect.name}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val posText = buildString {
                                append(prospect.positionFirst.shortName)
                                if (prospect.positionSecond != Position.NONE) {
                                    append("-${prospect.positionSecond.shortName}")
                                }
                            }
                            Text(
                                text = posText,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        StatMiniCol(
                            label = stringResource(R.string.spinner_player_potential),
                            value = formatScoutPotential(prospect.potential),
                            valueColor = when {
                                prospect.potential > 7 -> MaterialTheme.colorScheme.primary
                                prospect.potential > 4 -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        StatMiniCol(stringResource(R.string.spinner_player_age), "${prospect.age}")
                        StatMiniCol(
                            label = stringResource(R.string.spinner_draft_average_attack),
                            value = formatScoutRating(prospect.attackRating)
                        )
                        StatMiniCol(
                            label = stringResource(R.string.spinner_draft_average_defense),
                            value = formatScoutRating(prospect.defenseRating)
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }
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

    scoutingProspect?.let { prospect ->
        ProspectScoutingReportDialog(
            prospect = prospect,
            currentMatchday = currentDay,
            canDraft = isUserTurn,
            onDraft = {
                scoutingProspect = null
                prospectToConfirm = prospect
            },
            onDismiss = { scoutingProspect = null }
        )
    }

    prospectToConfirm?.let { prospect ->
        AlertDialog(
            onDismissRequest = { prospectToConfirm = null },
            title = { Text(stringResource(R.string.warning_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.warning_draft_select, prospect.name)) },
            confirmButton = {
                Button(onClick = {
                    val pickId = currentPick?.id
                    prospectToConfirm = null
                    if (pickId != null) {
                        viewModel.selectDraftPick(prospect.id, pickId) {}
                    }
                }) {
                    Text(stringResource(R.string.button_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { prospectToConfirm = null }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        )
    }
}

@Composable
private fun ProspectScoutingReportDialog(
    prospect: Player,
    currentMatchday: Int,
    canDraft: Boolean,
    onDraft: () -> Unit,
    onDismiss: () -> Unit
) {
    val report = remember(prospect, currentMatchday) {
        DraftEngine.buildScoutingReport(prospect, currentMatchday)
    }
    val skillLabels = listOf(
        1 to stringResource(R.string.player_skills_physique),
        2 to stringResource(R.string.player_skills_block),
        3 to stringResource(R.string.player_skills_steal),
        4 to stringResource(R.string.player_skills_rebound),
        5 to stringResource(R.string.player_skills_pass),
        6 to stringResource(R.string.player_skills_shot_int),
        7 to stringResource(R.string.player_skills_shot_ext),
        8 to stringResource(R.string.player_skills_shot_fre)
    )
    val posText = buildString {
        append(prospect.positionFirst.shortName)
        if (prospect.positionSecond != Position.NONE) {
            append("-${prospect.positionSecond.shortName}")
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(playerStarDrawable(prospect)),
                        contentDescription = null,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = prospect.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$posText • ${stringResource(R.string.spinner_player_age)} ${prospect.age}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${stringResource(R.string.spinner_player_potential)} ${report.potentialGrade}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.scout_archetype_label, report.archetype),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.scout_accuracy_label, report.accuracyPct),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScoutRangeCard(
                        label = stringResource(R.string.scout_est_overall),
                        range = report.overallRange,
                        modifier = Modifier.weight(1f)
                    )
                    ScoutRangeCard(
                        label = stringResource(R.string.spinner_draft_average_attack),
                        range = report.attackRange,
                        modifier = Modifier.weight(1f)
                    )
                    ScoutRangeCard(
                        label = stringResource(R.string.spinner_draft_average_defense),
                        range = report.defenseRange,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider()

                Text(
                    text = stringResource(R.string.scout_report_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    skillLabels.forEach { (skillIdx, label) ->
                        val range = report.skillRanges[skillIdx] ?: (40..95)
                        val startFrac = (range.first / 100f).coerceIn(0f, 1f)
                        val endFrac = (range.last / 100f).coerceIn(startFrac, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(86.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            BoxWithConstraints(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(5.dp)
                                    )
                            ) {
                                val bandOffset = maxWidth * startFrac
                                val bandWidth = (maxWidth * (endFrac - startFrac)).coerceAtLeast(8.dp)
                                Box(
                                    modifier = Modifier
                                        .offset(x = bandOffset)
                                        .width(bandWidth.coerceAtMost(maxWidth - bandOffset))
                                        .fillMaxHeight()
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                                            RoundedCornerShape(5.dp)
                                        )
                                )
                            }
                            Text(
                                text = "${range.first}-${range.last}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(46.dp)
                            )
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.scout_close))
                    }
                    if (canDraft) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = onDraft) {
                            Text(stringResource(R.string.scout_draft_player))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoutRangeCard(
    label: String,
    range: IntRange,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${range.first}-${range.last}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
