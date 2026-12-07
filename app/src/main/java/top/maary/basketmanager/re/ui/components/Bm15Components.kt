package top.maary.basketmanager.re.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.domain.model.*
import top.maary.basketmanager.re.ui.theme.RatingBlue
import top.maary.basketmanager.re.ui.theme.RatingGreen
import top.maary.basketmanager.re.ui.theme.RatingOrange
import top.maary.basketmanager.re.ui.theme.RatingRed
import top.maary.basketmanager.re.ui.viewmodel.PlayerSeasonStats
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
    widthDp: Int = 34,
    valueFontSize: TextUnit = 14.sp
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
            softWrap = false,
            overflow = TextOverflow.Clip
        )
        Text(
            text = value,
            fontSize = valueFontSize,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            softWrap = false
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
    rotationSlot: LineupSlot? = null,
    starRank: Int? = null,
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
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(playerStarDrawable(player)),
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (rotationSlot != null) {
                        val isStarter = rotationSlot.isStarter
                        val roleShort = stringResource(
                            if (isStarter) R.string.role_starter_short else R.string.role_reserve_short
                        )
                        val pillBg = if (isStarter) RatingBlue.copy(alpha = 0.14f) else RatingGreen.copy(alpha = 0.14f)
                        val pillFg = if (isStarter) RatingBlue else RatingGreen
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = pillBg
                        ) {
                            Text(
                                text = "$roleShort·${rotationSlot.position.shortName}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = pillFg,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (starRank != null && starRank in 1..3) {
                        val bonusLabel = when (starRank) {
                            1 -> "+3"
                            2 -> "+2"
                            else -> "+1"
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = RatingOrange.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = bonusLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = RatingOrange,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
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
                    StatMiniCol(stringResource(R.string.spinner_player_age), "${player.age}", widthDp = 32)
                    StatMiniCol(stringResource(R.string.spinner_player_form), "${player.stateForm}", stateTextColor(player.stateForm), widthDp = 34)
                    StatMiniCol(stringResource(R.string.spinner_player_energy), "${player.stateEnergy}", stateTextColor(player.stateEnergy), widthDp = 34)
                    StatMiniCol(stringResource(R.string.spinner_player_average_all), "${player.overallRating}", ratingTextColor(player.overallRating), widthDp = 34)
                }
                PlayerRowMode.CONTRACT -> {
                    StatMiniCol(stringResource(R.string.spinner_player_age), "${player.age}", widthDp = 30)
                    StatMiniCol(stringResource(R.string.spinner_player_years_contract), "${player.yearsContract}", widthDp = 28)
                    StatMiniCol(stringResource(R.string.spinner_player_salary), formatCompactMoney(player.salary), widthDp = 50, valueFontSize = 13.sp)
                    StatMiniCol(stringResource(R.string.spinner_player_average_all), "${player.overallRating}", ratingTextColor(player.overallRating), widthDp = 34)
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

/**
 * Wide M3E dialog (~94% screen width) so dense player pickers and trade offer lists
 * render without cramped columns or clipped names/salaries.
 */
@Composable
fun Bm15WideDialog(
    title: String,
    subtitle: String? = null,
    onDismissRequest: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    content = content
                )
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        }
    }
}

/**
 * Compact player skills + contract + season stats inspector shown inside dialogs
 * (e.g. tapping an offered player in TradeScreen) without losing dialog state.
 */
@Composable
fun Bm15PlayerQuickDetailDialog(
    player: Player,
    team: Team?,
    stats: PlayerSeasonStats?,
    onDismiss: () -> Unit
) {
    Bm15WideDialog(
        title = player.name,
        subtitle = team?.fullName ?: stringResource(R.string.free_agent),
        onDismissRequest = onDismiss,
        actions = {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.button_close))
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Bm15PlayerHeader(player = player, team = team)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Contract & Market Value
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${stringResource(R.string.free_agent_salary)}: ${formatCurrencyMoney(player.salary)} (${player.yearsContract} ${stringResource(R.string.free_agent_years_contract)})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.market_value_label, String.format("%.1f", player.marketValue)),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Season Stats line if played
                if (stats != null && stats.gamesPlayed > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatMiniCol(stringResource(R.string.spinner_match_result_matches), "${stats.gamesPlayed}", widthDp = 36)
                            StatMiniCol(stringResource(R.string.spinner_match_result_minutes), String.format("%.1f", stats.mpg), widthDp = 40)
                            StatMiniCol(stringResource(R.string.spinner_match_result_points), String.format("%.1f", stats.ppg), widthDp = 40)
                            StatMiniCol(stringResource(R.string.spinner_match_result_rebound), String.format("%.1f", stats.rpg), widthDp = 40)
                            StatMiniCol(stringResource(R.string.spinner_match_result_pass), String.format("%.1f", stats.apg), widthDp = 40)
                            StatMiniCol(stringResource(R.string.spinner_match_result_per), String.format("%.1f", stats.avgPer), MaterialTheme.colorScheme.primary, widthDp = 42)
                        }
                    }
                }

                // Attack Skills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.player_skills_attack),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${player.attackRating}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = ratingTextColor(player.attackRating)
                    )
                }
                QuickSkillRow(stringResource(R.string.player_skills_pass), player.skillPass)
                QuickSkillRow(stringResource(R.string.player_skills_shot_int), player.skillShotInterior)
                QuickSkillRow(stringResource(R.string.player_skills_shot_ext), player.skillShotExterior)
                QuickSkillRow(stringResource(R.string.player_skills_shot_fre), player.skillShotFree)

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                // Defense Skills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.player_skills_defense),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${player.defenseRating}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = ratingTextColor(player.defenseRating)
                    )
                }
                QuickSkillRow(stringResource(R.string.player_skills_physique), player.skillPhysique)
                QuickSkillRow(stringResource(R.string.player_skills_block), player.skillBlock)
                QuickSkillRow(stringResource(R.string.player_skills_rebound), player.skillRebound)
                QuickSkillRow(stringResource(R.string.player_skills_steal), player.skillSteal)
            }
        }
    }
}

@Composable
private fun QuickSkillRow(label: String, value: Int) {
    val progress = ((value - 40).coerceIn(0, 59)) / 59f
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(96.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .weight(1f)
                .height(7.dp),
            color = ratingTextColor(value),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        Text(
            text = "$value",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = ratingTextColor(value),
            textAlign = TextAlign.End,
            modifier = Modifier.width(30.dp)
        )
    }
}

data class Bm15SelectionOption<out T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
    val accentHex: String? = null
)

/**
 * Clean M3E wide selection list dialog for position filters, sort keys, and team pickers.
 */
@Composable
fun <T> Bm15SelectionListDialog(
    title: String,
    options: List<Bm15SelectionOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    Bm15WideDialog(
        title = title,
        onDismissRequest = onDismiss,
        actions = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.button_cancel))
            }
        }
    ) {
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            itemsIndexed(options) { idx, opt ->
                val isSelected = opt.value == selectedValue
                val bg = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else zebraBackground(idx)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bg)
                        .clickable { onSelect(opt.value) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!opt.accentHex.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .height(22.dp)
                                    .background(parseTeamColor(opt.accentHex, MaterialTheme.colorScheme.primary), RoundedCornerShape(2.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = opt.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (!opt.subtitle.isNullOrBlank()) {
                                Text(
                                    text = opt.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isSelected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }
        }
    }
}
