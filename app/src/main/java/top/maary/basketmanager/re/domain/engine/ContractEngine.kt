package top.maary.basketmanager.re.domain.engine

import top.maary.basketmanager.re.domain.model.OfferStatus
import top.maary.basketmanager.re.domain.model.PendingOffer
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.Position
import java.util.Locale
import kotlin.math.pow
import kotlin.random.Random

object ContractEngine {
    const val MIN_CONTRACT_EXCEPTION = 1_000_000
    const val BIRD_RIGHTS_CAP_MULTIPLIER = 1.20

    fun calculateRenewalCapAvailable(
        salaryCap: Int,
        roster: List<Player>,
        targetPlayerId: Long
    ): Int {
        val birdCap = (salaryCap * BIRD_RIGHTS_CAP_MULTIPLIER).toInt()
        val otherCommitted = roster
            .filter { it.id != targetPlayerId && it.yearsContract > 0 }
            .sumOf { it.salary }
        return birdCap - otherCommitted
    }

    fun canAffordRenewal(offeredSalary: Int, renewalCapAvailable: Int): Boolean {
        return offeredSalary < MIN_CONTRACT_EXCEPTION || offeredSalary <= renewalCapAvailable
    }

    fun calculateMarketDemandSalary(
        player: Player,
        isHomeTeamRenewal: Boolean = true
    ): Pair<Int, Int> { // (negotiationBase, openMarketValue)
        val ovr = player.overallRating.toDouble()
        val subAvg = (ovr - 40.0).coerceAtLeast(0.0)
        val age = player.age
        val potential = player.potential
        val pos2Bonus = if (player.positionSecond != Position.NONE) 1.10 else 1.0

        var baseVal = (120.0 * ((subAvg.pow(4) / 400.0) * ((40 - age) + (potential * 2) + 75))) / 100.0
        baseVal *= pos2Bonus
        val rawSalary = (baseVal * 10.0).toInt()
        val openMarketValue = ((rawSalary / 50_000) * 50_000).coerceIn(500_000, 42_000_000)

        val negotiationBase = if (isHomeTeamRenewal) {
            // Authentic BM15 Hometown 80% Discount factor + Loyalty bonus
            val discountFactor = when (player.loyalty) {
                5 -> 0.72 // Super loyal franchise icon
                4 -> 0.76
                3 -> 0.80 // Standard BM15 home discount
                2 -> 0.85
                else -> 0.90
            }
            val discounted = (openMarketValue * discountFactor).toInt()
            ((discounted / 50_000) * 50_000).coerceIn(500_000, 36_000_000)
        } else {
            openMarketValue
        }

        return Pair(negotiationBase, openMarketValue)
    }

    fun calculatePreferredTermRange(player: Player): IntRange {
        return when {
            player.age <= 24 && player.potential >= 7 -> 2..3
            player.age <= 29 -> 3..4
            player.age <= 32 -> 2..3
            else -> 1..2
        }
    }

    fun calculateTermAcceptanceBonusPct(player: Player, offeredYears: Int): Int {
        val preferred = calculatePreferredTermRange(player)
        val years = offeredYears.coerceIn(1, 5)
        return if (years in preferred) {
            when {
                player.age in 25..29 && years == preferred.last -> 8
                player.age >= 35 && years == preferred.first -> 6
                else -> 5
            }
        } else {
            val distance = if (years < preferred.first) preferred.first - years else years - preferred.last
            (-6 * distance).coerceAtLeast(-18)
        }
    }

    fun calculateCompetitiveTermMultiplier(player: Player, offeredYears: Int): Double {
        val bonusPct = calculateTermAcceptanceBonusPct(player, offeredYears)
        return (1.0 + bonusPct * 0.004).coerceIn(0.96, 1.04)
    }

    fun estimateAcceptanceChancePct(
        player: Player,
        offeredSalary: Int,
        offeredYears: Int,
        isHomeTeamRenewal: Boolean = true
    ): Int {
        val (marketBase, _) = calculateMarketDemandSalary(player, isHomeTeamRenewal)
        val ratio = offeredSalary.toDouble() / marketBase.toDouble()
        val isExtension = player.yearsContract > 0

        val tier = when {
            ratio >= 1.20 -> 4
            ratio >= 1.08 -> 3
            ratio >= 0.92 -> 2
            ratio >= 0.80 -> 1
            else -> 0
        }

        val loyaltyPenalty = if (isExtension && player.loyalty <= 2) 1 else 0
        val baseThreshold = (player.loyalty + tier - loyaltyPenalty).coerceIn(1, 9)
        val termBonus = calculateTermAcceptanceBonusPct(player, offeredYears)
        return (baseThreshold * 10 + termBonus).coerceIn(5, 95)
    }

    fun maxNegotiationAttempts(player: Player): Int {
        return if (player.loyalty >= 4) 3 else 2
    }

    fun rejectedAttemptsInCurrentWindow(
        offers: List<PendingOffer>,
        teamId: Long,
        playerId: Long,
        isRenewal: Boolean,
        currentMatchday: Int,
        inSeasonCooldownDays: Int = FreeAgencyEngine.REJECTION_COOLDOWN_DAYS
    ): Int {
        return offers.count { o ->
            o.teamId == teamId &&
                o.playerId == playerId &&
                o.status == OfferStatus.REJECTED &&
                o.isRenewal == isRenewal &&
                when {
                    isRenewal -> o.createdMatchday in 227..229
                    currentMatchday >= 233 -> o.createdMatchday >= 233
                    else -> currentMatchday >= o.resolveMatchday &&
                        (currentMatchday - o.resolveMatchday) < inSeasonCooldownDays
                }
        }
    }

    fun remainingNegotiationAttempts(
        offers: List<PendingOffer>,
        player: Player,
        teamId: Long,
        isRenewal: Boolean,
        currentMatchday: Int,
        inSeasonCooldownDays: Int = FreeAgencyEngine.REJECTION_COOLDOWN_DAYS
    ): Int {
        val used = rejectedAttemptsInCurrentWindow(
            offers = offers,
            teamId = teamId,
            playerId = player.id,
            isRenewal = isRenewal,
            currentMatchday = currentMatchday,
            inSeasonCooldownDays = inSeasonCooldownDays
        )
        return (maxNegotiationAttempts(player) - used).coerceAtLeast(0)
    }

    fun evaluateContractOffer(
        player: Player,
        offeredSalary: Int,
        offeredYears: Int,
        isHomeTeamRenewal: Boolean = true,
        random: Random = Random.Default
    ): Pair<Boolean, String> {
        val (marketBase, openMarket) = calculateMarketDemandSalary(player, isHomeTeamRenewal)
        val ratio = offeredSalary.toDouble() / marketBase.toDouble()
        val isExtension = player.yearsContract > 0
        val tier = when {
            ratio >= 1.20 -> 4
            ratio >= 1.08 -> 3
            ratio >= 0.92 -> 2
            ratio >= 0.80 -> 1
            else -> 0
        }
        val termBonus = calculateTermAcceptanceBonusPct(player, offeredYears)
        val preferredTerm = calculatePreferredTermRange(player)
        val chancePct = estimateAcceptanceChancePct(player, offeredSalary, offeredYears, isHomeTeamRenewal)
        val accepted = random.nextInt(0, 100) < chancePct

        fun formatMoney(a: Int) = if (a >= 1_000_000) "$${String.format(Locale.US, "%.2f", a / 1_000_000.0)}M" else "$${a / 1_000}K"

        val msg = if (accepted) {
            val discountNote = if (isHomeTeamRenewal && offeredSalary < openMarket) {
                " (Includes a team-friendly hometown discount from open market value of ${formatMoney(openMarket)}/yr)"
            } else ""
            if (isExtension) {
                "${player.name} has ACCEPTED your early extension offer of ${formatMoney(offeredSalary)}/yr for $offeredYears year(s) (replaces next season's salary)!$discountNote"
            } else if (isHomeTeamRenewal) {
                "${player.name} has ACCEPTED your contract renewal offer of ${formatMoney(offeredSalary)}/yr for $offeredYears year(s)!$discountNote"
            } else {
                "${player.name} has ACCEPTED your Free Agency contract offer of ${formatMoney(offeredSalary)}/yr for $offeredYears year(s)!"
            }
        } else {
            val termHint = if (termBonus < 0) {
                " He prefers a ${preferredTerm.first}-${preferredTerm.last} year contract."
            } else {
                ""
            }
            val demandTip = when {
                isExtension && player.loyalty <= 2 -> "He prefers to play out his remaining contract year and explore Free Agency.$termHint"
                termBonus < 0 && tier >= 2 -> "The salary is competitive, but the contract length does not match his preference.${termHint}"
                tier <= 1 -> "He feels this offer is below his expectations and requests at least ${formatMoney(marketBase)}/yr.$termHint"
                tier == 2 -> "He is leaning towards testing Free Agency (market value ~${formatMoney(openMarket)}/yr) unless offered a better deal.$termHint"
                else -> "Negotiations stalled. Consider adjusting the contract term length or salary.$termHint"
            }
            "${player.name} has REJECTED your contract offer.\n\n$demandTip"
        }

        return Pair(accepted, msg)
    }
}
