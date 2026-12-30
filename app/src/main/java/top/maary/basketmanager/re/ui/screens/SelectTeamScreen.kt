package top.maary.basketmanager.re.ui.screens

import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.engine.RosterParser
import top.maary.basketmanager.re.domain.model.Division
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.Team
import top.maary.basketmanager.re.ui.components.Bm15PlayerRow
import top.maary.basketmanager.re.ui.components.Bm15SelectTeamRow
import top.maary.basketmanager.re.ui.components.PlayerRowMode
import top.maary.basketmanager.re.ui.components.conferenceDisplayName
import top.maary.basketmanager.re.ui.components.divisionDisplayName
import top.maary.basketmanager.re.ui.components.formatCurrencyMoney
import top.maary.basketmanager.re.ui.components.parseTeamColor
import top.maary.basketmanager.re.ui.components.teamStarDrawable
import top.maary.basketmanager.re.ui.theme.RatingGreen
import top.maary.basketmanager.re.ui.theme.RatingRed
import top.maary.basketmanager.re.ui.viewmodel.MainViewModel
import kotlin.math.roundToInt

private data class TeamSeedPreview(
    val team: Team,
    val roster: List<Player>,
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
    var teamPendingConfirm by remember { mutableStateOf<TeamSeedPreview?>(null) }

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
                val squad = allRosterPlayers
                    .filter { it.teamCode == code }
                    .map { it.player }
                    .sortedByDescending { it.overallRating }
                val team = Team(
                    name = code,
                    fullName = code,
                    conference = division.conference,
                    division = division,
                    salaryCap = Team.getDefaultSalaryCap(code),
                    colorHex = Team.getTeamColor(code)
                )
                val top10 = squad.take(10)
                val avgAge = if (squad.isNotEmpty()) squad.map { it.age }.average().roundToInt() else 25
                val avgAtt = if (top10.isNotEmpty()) top10.map { it.attackRating }.average().roundToInt() else 70
                val avgDef = if (top10.isNotEmpty()) top10.map { it.defenseRating }.average().roundToInt() else 70
                val avgOvr = if (top10.isNotEmpty()) top10.map { it.overallRating }.average().roundToInt() else 70
                val avgPot = if (top10.isNotEmpty()) top10.map { it.potential }.average() else 5.0
                TeamSeedPreview(team, squad, avgAge, avgAtt, avgDef, avgOvr, avgPot)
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
                        onClick = { teamPendingConfirm = preview }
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

    teamPendingConfirm?.let { preview ->
        val team = preview.team
        val teamColor = parseTeamColor(team.colorHex, MaterialTheme.colorScheme.primary)
        val payroll = preview.roster.filter { it.yearsContract > 0 }.sumOf { it.salary }
        val space = team.salaryCap - payroll
        Dialog(
            onDismissRequest = { teamPendingConfirm = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .fillMaxHeight(0.84f),
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 6.dp
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(teamColor)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(teamStarDrawable(preview.avgPotential)),
                                contentDescription = null,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = team.fullName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${conferenceDisplayName(team.conference)} - ${divisionDisplayName(team.division)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("AGE", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${preview.avgAge}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("ATT", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${preview.avgAttack}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("DEF", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${preview.avgDefense}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("OVR", fontSize = 9.sp, color = MaterialTheme.colorScheme.primary)
                                    Text("${preview.avgOverall}", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        Text(
                            text = stringResource(
                                R.string.select_team_payroll_summary,
                                formatCurrencyMoney(team.salaryCap),
                                formatCurrencyMoney(payroll),
                                formatCurrencyMoney(space)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (space >= 0) RatingGreen else RatingRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.select_team_roster_preview, preview.roster.size),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        itemsIndexed(preview.roster) { idx, player ->
                            Bm15PlayerRow(
                                player = player,
                                index = idx,
                                mode = PlayerRowMode.CONTRACT,
                                onClick = {}
                            )
                        }
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { teamPendingConfirm = null }) {
                            Text(stringResource(R.string.button_cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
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
                            Text(stringResource(R.string.select_team_confirm_button))
                        }
                    }
                }
            }
        }
    }
}
