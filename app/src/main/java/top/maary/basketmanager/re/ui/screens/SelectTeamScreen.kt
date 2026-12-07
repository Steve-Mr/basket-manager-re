package top.maary.basketmanager.re.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.engine.RosterParser
import top.maary.basketmanager.re.domain.model.Division
import top.maary.basketmanager.re.domain.model.Team
import top.maary.basketmanager.re.ui.components.Bm15SelectTeamRow
import top.maary.basketmanager.re.ui.viewmodel.MainViewModel
import kotlin.math.roundToInt

private data class TeamSeedPreview(
    val team: Team,
    val avgAge: Int,
    val avgAttack: Int,
    val avgDefense: Int,
    val avgOverall: Int,
    val avgPotential: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectTeamScreen(
    gameName: String,
    customRosterUri: Uri?,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onGameCreated: (Long) -> Unit
) {
    val context = LocalContext.current
    val isLoading by viewModel.isLoading.collectAsState()
    var teamPendingConfirm by remember { mutableStateOf<Team?>(null) }

    val allRosterPlayers = remember(customRosterUri) {
        val stream = if (customRosterUri != null) {
            context.contentResolver.openInputStream(customRosterUri)
                ?: context.resources.openRawResource(R.raw.rosters)
        } else {
            context.resources.openRawResource(R.raw.rosters)
        }
        stream.use { RosterParser.parseRostersCsv(it) }
    }

    val teamPreviews = remember(allRosterPlayers) {
        val divisions = listOf(
            Division.E1_ATLANTIC to listOf("BOS", "BRO", "NYK", "PHI", "TOR"),
            Division.E2_CENTRAL to listOf("CHI", "CLE", "DET", "IND", "MIL"),
            Division.E3_SOUTHEAST to listOf("ATL", "CHA", "MIA", "ORL", "WAS"),
            Division.W1_SOUTHWEST to listOf("DAL", "HOU", "MEM", "NOR", "SAN"),
            Division.W2_NORTHWEST to listOf("DEN", "MIN", "POR", "OKC", "UTA"),
            Division.W3_PACIFIC to listOf("GSW", "LAC", "LAL", "PHO", "SAC")
        )
        divisions.flatMap { (division, codes) ->
            codes.map { code ->
                val squad = allRosterPlayers.filter { it.teamCode == code }.map { it.player }
                val team = Team(
                    name = code,
                    fullName = code,
                    conference = division.conference,
                    division = division,
                    salaryCap = Team.getDefaultSalaryCap(code),
                    colorHex = Team.getTeamColor(code)
                )
                val top10 = squad.sortedByDescending { it.overallRating }.take(10)
                val avgAge = if (squad.isNotEmpty()) squad.map { it.age }.average().roundToInt() else 25
                val avgAtt = if (top10.isNotEmpty()) top10.map { it.attackRating }.average().roundToInt() else 70
                val avgDef = if (top10.isNotEmpty()) top10.map { it.defenseRating }.average().roundToInt() else 70
                val avgOvr = if (top10.isNotEmpty()) top10.map { it.overallRating }.average().roundToInt() else 70
                val avgPot = if (top10.isNotEmpty()) top10.map { it.potential }.average() else 5.0
                TeamSeedPreview(team, avgAge, avgAtt, avgDef, avgOvr, avgPot)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.select_team_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(teamPreviews) { index, preview ->
                    Bm15SelectTeamRow(
                        team = preview.team,
                        avgAge = preview.avgAge,
                        avgAttack = preview.avgAttack,
                        avgDefense = preview.avgDefense,
                        avgOverall = preview.avgOverall,
                        avgPotential = preview.avgPotential,
                        index = index,
                        onClick = { teamPendingConfirm = preview.team }
                    )
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = stringResource(R.string.main_creating_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.main_waiting_text),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    teamPendingConfirm?.let { team ->
        AlertDialog(
            onDismissRequest = { teamPendingConfirm = null },
            title = { Text(stringResource(R.string.select_team_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.select_team_confirm_team, team.fullName)) },
            confirmButton = {
                Button(
                    onClick = {
                        teamPendingConfirm = null
                        val stream = if (customRosterUri != null) {
                            context.contentResolver.openInputStream(customRosterUri)
                                ?: context.resources.openRawResource(R.raw.rosters)
                        } else {
                            context.resources.openRawResource(R.raw.rosters)
                        }
                        viewModel.createNewGame(gameName, team.name, stream) { created ->
                            onGameCreated(created.id)
                        }
                    }
                ) {
                    Text(stringResource(R.string.button_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { teamPendingConfirm = null }) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        )
    }
}
