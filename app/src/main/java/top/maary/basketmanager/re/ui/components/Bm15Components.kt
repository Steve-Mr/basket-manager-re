package top.maary.basketmanager.re.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.model.*
import top.maary.basketmanager.re.ui.theme.RatingBlue
import top.maary.basketmanager.re.ui.theme.RatingGreen
import top.maary.basketmanager.re.ui.theme.RatingOrange
import top.maary.basketmanager.re.ui.theme.RatingRed
import kotlin.math.roundToInt

enum class PlayerRowMode {
    STATS,      // AGE | FOR | ENE | RAT
    CONTRACT    // AGE | YRS | SAL | RAT
}

@DrawableRes
fun playerStarDrawable(player: Player): Int {
    if (player.stateInjury > 0) return R.drawable.news_injured
    return when {
        player.potential >= 9 -> R.drawable.star6
        player.potential >= 7 -> R.drawable.star5
        player.potential >= 5 -> R.drawable.star4
        player.potential >= 3 -> R.drawable.star3
        player.potential >= 1 -> R.drawable.star2
        else -> R.drawable.star1
    }
}

@DrawableRes
fun teamStarDrawable(avgPotential: Double, maxSix: Boolean = false): Int {
    return when {
        maxSix && avgPotential >= 9.0 -> R.drawable.star6
        avgPotential >= 9.0 -> R.drawable.star5
        avgPotential >= 7.0 -> R.drawable.star5
        avgPotential >= 5.0 -> R.drawable.star4
        avgPotential >= 3.0 -> R.drawable.star3
        avgPotential >= 1.5 -> R.drawable.star2
        else -> R.drawable.star1
    }
}

@DrawableRes
fun newsIconDrawable(type: NewsType): Int {
    return when (type) {
        NewsType.ADVICE -> R.drawable.news_advice
        NewsType.INFO -> R.drawable.news_info
        NewsType.WON -> R.drawable.news_won
        NewsType.LOST -> R.drawable.news_lost
        NewsType.MVP -> R.drawable.news_mvp
        NewsType.INJURED -> R.drawable.news_injured
        NewsType.RECOVERY -> R.drawable.news_recovery
        NewsType.TRADE -> R.drawable.news_trade
        NewsType.TROPHY -> R.drawable.news_trophy
        NewsType.PLAYOFFS -> R.drawable.news_playoffs
        NewsType.WORLD_FINAL -> R.drawable.news_world_final
        NewsType.IMPROVE -> R.drawable.news_improve
        NewsType.DECLINE -> R.drawable.news_decline
    }
}

fun parseTeamColor(colorHex: String, fallback: Color): Color {
    return try {
        Color(android.graphics.Color.parseColor(colorHex))
    } catch (_: Exception) {
        fallback
    }
}

@Composable
fun ratingTextColor(value: Int): Color {
    return when {
        value >= 85 -> RatingGreen
        value >= 75 -> RatingBlue
        value >= 65 -> MaterialTheme.colorScheme.onSurface
        value >= 55 -> RatingOrange
        else -> RatingRed
    }
}

@Composable
fun RatingBadge(
    rating: Int,
    modifier: Modifier = Modifier
) {
    val tint = ratingTextColor(rating)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.14f)
    ) {
        Text(
            text = "$rating",
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun stateTextColor(value: Int): Color {
    return when {
        value >= 80 -> RatingGreen
        value >= 60 -> MaterialTheme.colorScheme.onSurface
        value >= 40 -> RatingOrange
        else -> RatingRed
    }
}

fun formatCompactMoney(amount: Int): String {
    return when {
        amount >= 1_000_000 -> "${String.format("%.1f", amount / 1_000_000.0)}M"
        amount >= 1_000 -> "${amount / 1_000}K"
        else -> amount.toString()
    }
}

fun formatCurrencyMoney(amount: Int): String {
    return when {
        amount >= 1_000_000 -> "$${String.format("%.2f", amount / 1_000_000.0)}M"
        amount >= 1_000 -> "$${amount / 1_000}K"
        else -> "$$amount"
    }
}

fun formatScoutPotential(potential: Int): String {
    return when {
        potential > 7 -> "A"
        potential > 4 -> "B"
        else -> "C"
    }
}

fun formatScoutRating(rating: Int): String {
    val bucket = (rating / 5) * 5
    return bucket.coerceIn(40, 90).toString()
}

@Composable
fun conferenceDisplayName(conference: Conference): String {
    return when (conference) {
        Conference.EAST -> stringResource(R.string.conference_east)
        Conference.WEST -> stringResource(R.string.conference_west)
    }
}

@Composable
fun divisionDisplayName(division: Division): String {
    return when (division) {
        Division.E1_ATLANTIC -> stringResource(R.string.division_e1)
        Division.E2_CENTRAL -> stringResource(R.string.division_e2)
        Division.E3_SOUTHEAST -> stringResource(R.string.division_e3)
        Division.W1_SOUTHWEST -> stringResource(R.string.division_w1)
        Division.W2_NORTHWEST -> stringResource(R.string.division_w2)
        Division.W3_PACIFIC -> stringResource(R.string.division_w3)
    }
}

@Composable
fun zebraBackground(index: Int): Color {
    return if (index % 2 == 0) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
}

/**
 * Faithful to layout_title.xml: compact section title with a 2dp colored bottom line.
 */
@Composable
fun Bm15SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = accentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
        HorizontalDivider(thickness = 2.dp, color = accentColor)
    }
}

/**
 * Faithful to layout_team.xml: pinned team banner with star rating, conference/division,
 * Starters/Substitutes/Rest averages, and team-colored bottom divider.
 */
@Composable
fun Bm15TeamHeader(
    team: Team,
    players: List<Player>,
    tactic: Tactic?,
    modifier: Modifier = Modifier
) {
    val teamColor = parseTeamColor(team.colorHex, MaterialTheme.colorScheme.primary)
    val playerMap = players.associateBy { it.id }

    val starterPlayers = tactic?.starterIds?.mapNotNull { playerMap[it] } ?: emptyList()
    val reservePlayers = tactic?.reserveIds?.mapNotNull { playerMap[it] } ?: emptyList()
    val rotationSet = (tactic?.rotationIds ?: emptyList()).toSet()
    val restPlayers = players.filter { it.id !in rotationSet }

    val starterAvg = if (starterPlayers.isNotEmpty()) starterPlayers.map { it.overallRating }.average().roundToInt() else 0
    val reserveAvg = if (reservePlayers.isNotEmpty()) reservePlayers.map { it.overallRating }.average().roundToInt() else 0
    val restAvg = if (restPlayers.isNotEmpty()) restPlayers.map { it.overallRating }.average().roundToInt() else 0

    val top10AvgPot = players.sortedByDescending { it.overallRating }.take(10)
        .takeIf { it.isNotEmpty() }?.map { it.potential }?.average() ?: 5.0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(teamStarDrawable(top10AvgPot)),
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.team_titular),
                        style = MaterialTheme.typography.labelSmall,
                        color = RatingBlue
                    )
                    Text(
                        text = "$starterAvg",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = RatingBlue
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.team_reserve),
                        style = MaterialTheme.typography.labelSmall,
                        color = RatingGreen
                    )
                    Text(
                        text = "$reserveAvg",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = RatingGreen
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.team_remain),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$restAvg",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        HorizontalDivider(thickness = 2.dp, color = teamColor)
    }
}

/**
 * Faithful to layout_player.xml: pinned player header with star/injury icon, name,
 * positions/injury status, AGE | FOR | ENE | RAT, and team-colored bottom divider.
 */
@Composable
fun Bm15PlayerHeader(
    player: Player,
    team: Team?,
    assignedSlot: LineupSlot? = null,
    modifier: Modifier = Modifier
) {
    val accent = if (team != null) parseTeamColor(team.colorHex, MaterialTheme.colorScheme.primary)
    else MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(playerStarDrawable(player)),
                contentDescription = null,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = player.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val posLabel = buildString {
                    append(player.positionFirst.shortName)
                    if (player.positionSecond != Position.NONE) {
                        append(" - ${player.positionSecond.shortName}")
                    }
                    if (team != null) {
                        append(" • ${team.name}")
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = posLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (assignedSlot != null && assignedSlot.position != player.positionFirst) {
                        Text(
                            text = assignedSlot.position.shortName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = RatingRed
                        )
                    }
                    if (player.stateInjury > 0) {
                        Text(
                            text = stringResource(R.string.injured_days_short, player.stateInjury),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = RatingRed
                        )
                    } else if (player.stateInjury == -1) {
                        Text(
                            text = stringResource(R.string.sore_short),
                            style = MaterialTheme.typography.labelSmall,
                            color = RatingOrange
                        )
                    }
                }
            }
            StatMiniCol(stringResource(R.string.spinner_player_age), "${player.age}")
            StatMiniCol(stringResource(R.string.spinner_player_form), "${player.stateForm}", stateTextColor(player.stateForm))
            StatMiniCol(stringResource(R.string.spinner_player_energy), "${player.stateEnergy}", stateTextColor(player.stateEnergy))
            StatMiniCol(stringResource(R.string.spinner_player_average_all), "${player.overallRating}", ratingTextColor(player.overallRating))
        }
        HorizontalDivider(thickness = 2.dp, color = accent)
    }
}

@Composable
fun StatMiniCol(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    widthDp: Int = 38
) {
    Column(
        modifier = Modifier.width(widthDp.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            lineHeight = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
        Text(
            text = value,
            fontSize = 15.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1
        )
    }
}

/**
 * High-density compact player row faithful to spinner_player.xml.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Bm15PlayerRow(
    player: Player,
    index: Int,
    mode: PlayerRowMode = PlayerRowMode.STATS,
    teamCode: String? = null,
    assignedSlot: LineupSlot? = null,
    subtitleOverride: String? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val bg = zebraBackground(index)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(playerStarDrawable(player)),
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = player.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = subtitleOverride ?: buildString {
                    if (teamCode != null) append("($teamCode) ")
                    append(player.positionFirst.shortName)
                    if (player.positionSecond != Position.NONE) {
                        append("-${player.positionSecond.shortName}")
                    }
                    if (player.stateInjury > 0) {
                        append(" • ${player.stateInjury}d")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = sub,
                        fontSize = 11.sp,
                        color = if (player.stateInjury > 0) RatingRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (assignedSlot != null && assignedSlot.position != player.positionFirst) {
                        Text(
                            text = "- ${assignedSlot.position.shortName}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = RatingRed
                        )
                    }
                }
            }

            when (mode) {
                PlayerRowMode.STATS -> {
                    StatMiniCol(stringResource(R.string.spinner_player_age), "${player.age}")
                    StatMiniCol(stringResource(R.string.spinner_player_form), "${player.stateForm}", stateTextColor(player.stateForm))
                    StatMiniCol(stringResource(R.string.spinner_player_energy), "${player.stateEnergy}", stateTextColor(player.stateEnergy))
                    StatMiniCol(stringResource(R.string.spinner_player_average_all), "${player.overallRating}", ratingTextColor(player.overallRating))
                }
                PlayerRowMode.CONTRACT -> {
                    StatMiniCol(stringResource(R.string.spinner_player_age), "${player.age}")
                    StatMiniCol(stringResource(R.string.spinner_player_years_contract), "${player.yearsContract}")
                    StatMiniCol(stringResource(R.string.spinner_player_salary), formatCompactMoney(player.salary), widthDp = 46)
                    StatMiniCol(stringResource(R.string.spinner_player_average_all), "${player.overallRating}", ratingTextColor(player.overallRating))
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    }
}

/**
 * Faithful to spinner_team.xml used in Standings / Classification.
 */
@Composable
fun Bm15TeamStandingRow(
    rank: Int,
    item: StandingsItem,
    teamColorHex: String,
    isUserTeam: Boolean,
    index: Int,
    onClick: () -> Unit
) {
    val bg = if (isUserTeam) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else zebraBackground(index)
    val flagColor = parseTeamColor(teamColorHex, MaterialTheme.colorScheme.primary)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$rank",
            modifier = Modifier.width(26.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (rank <= 8) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(26.dp)
                .background(flagColor, RoundedCornerShape(2.dp))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = item.teamName,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isUserTeam) FontWeight.ExtraBold else FontWeight.SemiBold
        )
        StatMiniCol(stringResource(R.string.spinner_team_matches_won), "${item.gamesWon}", widthDp = 38)
        StatMiniCol(stringResource(R.string.spinner_team_matches_lost), "${item.gamesLost}", widthDp = 38)
        StatMiniCol(stringResource(R.string.spinner_team_points_scored), "${item.pointsScored}", widthDp = 44)
        StatMiniCol(stringResource(R.string.spinner_team_points_allowed), "${item.pointsAllowed}", widthDp = 44)
    }
}

/**
 * Faithful to AdapterSelectTeamList: star + team fullName + Cap subtitle + AGE | ATT | DEF | RAT.
 */
@Composable
fun Bm15SelectTeamRow(
    team: Team,
    avgAge: Int,
    avgAttack: Int,
    avgDefense: Int,
    avgOverall: Int,
    avgPotential: Double,
    index: Int,
    onClick: () -> Unit
) {
    val teamColor = parseTeamColor(team.colorHex, MaterialTheme.colorScheme.primary)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(zebraBackground(index))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(34.dp)
                    .background(teamColor, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Image(
                painter = painterResource(teamStarDrawable(avgPotential, maxSix = true)),
                contentDescription = null,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = team.fullName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${stringResource(R.string.spinner_team_cap)}: ${formatCompactMoney(team.salaryCap)}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatMiniCol(stringResource(R.string.spinner_team_average_age), "$avgAge", widthDp = 34)
            StatMiniCol(stringResource(R.string.spinner_team_average_attack), "$avgAttack", widthDp = 34)
            StatMiniCol(stringResource(R.string.spinner_team_average_defense), "$avgDefense", widthDp = 34)
            StatMiniCol(stringResource(R.string.spinner_team_average_all), "$avgOverall", ratingTextColor(avgOverall), widthDp = 36)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    }
}

/**
 * Faithful to spinner_match_result.xml: compact tabular row for TeamStats, Top100/Rookies Stats, and BoxScore.
 */
@Composable
fun Bm15MatchResultRow(
    name: String,
    gamesPlayed: String?,
    minutes: String,
    points: String,
    rebounds: String,
    assists: String,
    blocks: String,
    steals: String,
    per: String,
    isHeader: Boolean = false,
    isTotal: Boolean = false,
    index: Int = 0,
    onClick: (() -> Unit)? = null
) {
    val bg = when {
        isHeader -> MaterialTheme.colorScheme.primaryContainer
        isTotal -> MaterialTheme.colorScheme.secondaryContainer
        else -> zebraBackground(index)
    }
    val fg = when {
        isHeader -> MaterialTheme.colorScheme.onPrimaryContainer
        isTotal -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val weight = if (isHeader || isTotal) FontWeight.Bold else FontWeight.Normal

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(2.2f),
            fontSize = 11.sp,
            fontWeight = if (isHeader || isTotal) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (gamesPlayed != null) {
            TableCell(gamesPlayed, Modifier.weight(0.75f), fg, weight)
        }
        TableCell(minutes, Modifier.weight(0.8f), fg, weight)
        TableCell(points, Modifier.weight(0.85f), fg, weight)
        TableCell(rebounds, Modifier.weight(0.8f), fg, weight)
        TableCell(assists, Modifier.weight(0.8f), fg, weight)
        TableCell(blocks, Modifier.weight(0.75f), fg, weight)
        TableCell(steals, Modifier.weight(0.75f), fg, weight)
        TableCell(per, Modifier.weight(0.85f), fg, weight)
    }
}

@Composable
private fun TableCell(text: String, modifier: Modifier, color: Color, fontWeight: FontWeight) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = 11.sp,
        fontWeight = fontWeight,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1
    )
}
