package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.model.Tactic
import top.maary.basketmanager.re.ui.components.Bm15TeamHeader
import top.maary.basketmanager.re.ui.components.formatCompactMoney
import top.maary.basketmanager.re.ui.components.zebraBackground
import top.maary.basketmanager.re.ui.theme.RatingGreen
import top.maary.basketmanager.re.ui.theme.RatingRed
import top.maary.basketmanager.re.ui.viewmodel.GameDashboardViewModel

@Composable
fun FinancesScreen(
    teamId: Long,
    viewModel: GameDashboardViewModel,
    onNavigateToPlayer: (Long) -> Unit
) {
    val userTeam by viewModel.userTeam.collectAsState()
    val allTeams by viewModel.allTeams.collectAsState()
    val allPlayers by viewModel.allPlayers.collectAsState()
    val userRoster by viewModel.userRoster.collectAsState()
    val userTactic by viewModel.userTactic.collectAsState()

    val isUser = teamId == userTeam?.id
    val team = remember(teamId, userTeam, allTeams) {
        if (isUser) userTeam else allTeams.find { it.id == teamId }
    }
    val players = remember(teamId, isUser, userRoster, allPlayers) {
        val list = if (isUser) userRoster else allPlayers.filter { it.teamId == teamId }
        list.sortedByDescending { it.salary }
    }

    var otherTactic by remember(teamId) { mutableStateOf<Tactic?>(null) }
    LaunchedEffect(teamId, isUser) {
        if (!isUser) otherTactic = viewModel.getTeamTactic(teamId)
    }
    val tactic = if (isUser) userTactic else otherTactic

    if (team == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val showYear5 = remember(players) { players.any { it.yearsContract >= 5 } }

    val totalY1 = players.filter { it.yearsContract >= 1 }.sumOf { it.salary }
    val totalY2 = players.filter { it.yearsContract >= 2 }.sumOf { it.salary }
    val totalY3 = players.filter { it.yearsContract >= 3 }.sumOf { it.salary }
    val totalY4 = players.filter { it.yearsContract >= 4 }.sumOf { it.salary }
    val totalY5 = players.filter { it.yearsContract >= 5 }.sumOf { it.salary }
    val cap = team.salaryCap

    Column(modifier = Modifier.fillMaxSize()) {
        Bm15TeamHeader(team = team, players = players, tactic = tactic)

        // Header Row (spinner_finance.xml)
        FinanceRow(
            name = stringResource(R.string.name),
            y1 = stringResource(R.string.spinner_finance_year1),
            y2 = stringResource(R.string.spinner_finance_year2),
            y3 = stringResource(R.string.spinner_finance_year3),
            y4 = stringResource(R.string.spinner_finance_year4),
            y5 = if (showYear5) stringResource(R.string.spinner_finance_year5) else null,
            isHeader = true
        )

        LazyColumn(modifier = Modifier.weight(1f)) {
            itemsIndexed(players) { idx, p ->
                FinanceRow(
                    name = p.shortName,
                    y1 = if (p.yearsContract >= 1) formatCompactMoney(p.salary) else "-",
                    y2 = if (p.yearsContract >= 2) formatCompactMoney(p.salary) else "-",
                    y3 = if (p.yearsContract >= 3) formatCompactMoney(p.salary) else "-",
                    y4 = if (p.yearsContract >= 4) formatCompactMoney(p.salary) else "-",
                    y5 = if (showYear5) (if (p.yearsContract >= 5) formatCompactMoney(p.salary) else "-") else null,
                    index = idx,
                    onClick = { onNavigateToPlayer(p.id) }
                )
            }
        }

        HorizontalDivider(thickness = 1.dp)
        FinanceRow(
            name = stringResource(R.string.spinner_finance_total),
            y1 = formatCompactMoney(totalY1),
            y2 = formatCompactMoney(totalY2),
            y3 = formatCompactMoney(totalY3),
            y4 = formatCompactMoney(totalY4),
            y5 = if (showYear5) formatCompactMoney(totalY5) else null,
            isSummary = true
        )
        FinanceRow(
            name = stringResource(R.string.spinner_team_salary_cap),
            y1 = formatCompactMoney(cap),
            y2 = formatCompactMoney(cap),
            y3 = formatCompactMoney(cap),
            y4 = formatCompactMoney(cap),
            y5 = if (showYear5) formatCompactMoney(cap) else null,
            isSummary = true
        )
        FinanceRow(
            name = stringResource(R.string.spinner_team_salary_available),
            y1 = formatCompactMoney(cap - totalY1),
            y2 = formatCompactMoney(cap - totalY2),
            y3 = formatCompactMoney(cap - totalY3),
            y4 = formatCompactMoney(cap - totalY4),
            y5 = if (showYear5) formatCompactMoney(cap - totalY5) else null,
            isSummary = true,
            highlightPositive = true,
            rawY1 = cap - totalY1
        )
    }
}

@Composable
private fun FinanceRow(
    name: String,
    y1: String,
    y2: String,
    y3: String,
    y4: String,
    y5: String?,
    isHeader: Boolean = false,
    isSummary: Boolean = false,
    highlightPositive: Boolean = false,
    rawY1: Int = 0,
    index: Int = 0,
    onClick: (() -> Unit)? = null
) {
    val bg = when {
        isHeader -> MaterialTheme.colorScheme.primaryContainer
        isSummary -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
        else -> zebraBackground(index)
    }
    val fg = when {
        isHeader -> MaterialTheme.colorScheme.onPrimaryContainer
        highlightPositive -> if (rawY1 >= 0) RatingGreen else RatingRed
        isSummary -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val weight = if (isHeader || isSummary) FontWeight.Bold else FontWeight.Normal

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(1.6f),
            fontSize = 11.sp,
            fontWeight = if (isHeader || isSummary) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        listOfNotNull(y1, y2, y3, y4, y5).forEach { cell ->
            Text(
                text = cell,
                modifier = Modifier.weight(1f),
                fontSize = 11.sp,
                fontWeight = weight,
                color = fg,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
}
