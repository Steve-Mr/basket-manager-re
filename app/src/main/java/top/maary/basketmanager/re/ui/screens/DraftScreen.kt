package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.maary.basketmanager.re.R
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

    val currentDay = game?.currentMatchday ?: 231
    val round = if (currentDay <= 231) 1 else 2
    val userTeamId = userTeam?.id ?: -1L
    val teamMap = remember(allTeams) { allTeams.associateBy { it.id } }

    LaunchedEffect(currentDay) {
        viewModel.ensureDraftReady()
    }

    val totalPicked = (90 - prospects.size).coerceAtLeast(0)
    val roundPicks = remember(draftPicks, round) {
        draftPicks.filter { it.round == round }.sortedBy { it.position ?: 99 }
    }
    val roundOffset = if (round == 1) 0 else 30
    val currentPick = remember(roundPicks, totalPicked, roundOffset) {
        roundPicks.firstOrNull { (it.position ?: 99) + roundOffset > totalPicked }
    }
    val isUserTurn = currentPick != null && currentPick.currentTeamId == userTeamId

    var prospectToConfirm by remember { mutableStateOf<Player?>(null) }
    var noMorePicksAlert by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Pick Status Bar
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
                    if (currentPick != null) {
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
            }
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary)

        // Prospects List (faithful to spinner_draft.xml)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(prospects) { idx, prospect ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(zebraBackground(idx))
                        .clickable {
                            if (currentPick == null) {
                                noMorePicksAlert = true
                            } else if (isUserTurn) {
                                prospectToConfirm = prospect
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = prospect.name,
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

    if (noMorePicksAlert) {
        AlertDialog(
            onDismissRequest = { noMorePicksAlert = false },
            title = { Text(stringResource(R.string.warning_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.warning_draft_no_more_picks)) },
            confirmButton = {
                Button(onClick = { noMorePicksAlert = false }) {
                    Text(stringResource(R.string.button_accept))
                }
            }
        )
    }
}
