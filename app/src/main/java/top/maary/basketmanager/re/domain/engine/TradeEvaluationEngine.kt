package top.maary.basketmanager.re.domain.engine

import top.maary.basketmanager.re.domain.model.DraftPick
import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.Position
import top.maary.basketmanager.re.domain.model.Team
import kotlin.math.abs

data class TradeEvaluationResult(
    val isAccepted: Boolean,
    val reasonMessage: String,
    val valueTeamA: Double,
    val valueTeamB: Double,
    val salaryDiffTeamA: Int,
    val salaryDiffTeamB: Int
)

data class CpuTradeBid(
    val partnerTeam: Team,
    val offeredPlayers: List<Player>,
    val offeredDraftPicks: List<DraftPick>,
    val valueOffered: Double,
    val salaryNetChange: Int,
    val summaryNote: String
)

data class CpuTargetInquiryResult(
    val isPossible: Boolean,
    val targetTeam: Team,
    val demandedPlayers: List<Player>,
    val demandedDraftPicks: List<DraftPick>,
    val message: String
)

object TradeEvaluationEngine {

    const val PICK_VALUE_R1 = 25.0
    const val PICK_VALUE_R2 = 8.0

    fun pickMarketValue(pick: DraftPick): Double {
        return if (pick.marketValue > 0.0) pick.marketValue
        else if (pick.round == 1) PICK_VALUE_R1 else PICK_VALUE_R2
    }

    /**
     * Authentic BM15 team weighted average: top 3 players * 10, 4..6 * 5, 7..10 * 2, 11+ * 0.
     */
    fun calculateTeamWeightedAverage(roster: List<Player>): Double {
        if (roster.isEmpty()) return 0.0
        val sorted = roster.sortedByDescending { it.value }
        var sum = 0.0
        var weight = 0
        sorted.forEachIndexed { index, player ->
            val w = when {
                index < 3 -> 10
                index < 6 -> 5
                index < 10 -> 2
                else -> 0
            }
            if (w > 0) {
                sum += player.value * w
                weight += w
            }
        }
        return if (weight > 0) sum / weight else 0.0
    }

    /**
     * Computes dynamic Round 1 and Round 2 market values per original team:
     * - In-season (draftOrderByPosition == null): strongest -> weakest team gets R1 = 1..88 (+3 step), R2 = 25% of R1.
     * - Draft order locked (Day 230+): Pick 1 -> 30 gets R1 = 130..14 (-4 step), R2 = 25% of R1.
     */
    fun calculateDynamicPickMarketValues(
        teams: List<Team>,
        teamPlayersMap: Map<Long, List<Player>>,
        draftOrderByPosition: Map<Long, Int>? = null
    ): Map<Long, Pair<Double, Double>> {
        val result = mutableMapOf<Long, Pair<Double, Double>>()
        if (draftOrderByPosition != null) {
            teams.forEach { team ->
                val pos = draftOrderByPosition[team.id] ?: 15
                val r1 = (130.0 - 4.0 * (pos - 1)).coerceAtLeast(14.0)
                val r2 = (r1 * 0.25).coerceAtLeast(3.0)
                result[team.id] = r1 to r2
            }
        } else {
            val sortedTeams = teams.sortedByDescending { calculateTeamWeightedAverage(teamPlayersMap[it.id].orEmpty()) }
            sortedTeams.forEachIndexed { idx, team ->
                val r1 = 1.0 + (3.0 * idx)
                val r2 = (r1 * 0.25).coerceAtLeast(2.0)
                result[team.id] = r1 to r2
            }
        }
        return result
    }

    /**
     * Authentic BM15 positional depth protection: AI keeps > 2 players at both primary and secondary
     * positions of every outgoing player after applying the trade.
     */
    fun hasPositionalDepthAfterTrade(
        roster: List<Player>,
        outgoing: List<Player>,
        incoming: List<Player>
    ): Boolean {
        if (outgoing.isEmpty()) return true
        val outgoingIds = outgoing.map { it.id }.toSet()
        val postRoster = roster.filterNot { it.id in outgoingIds } + incoming
        return outgoing.all { p ->
            val primaryOk = postRoster.count {
                it.positionFirst == p.positionFirst || it.positionSecond == p.positionFirst
            } > 2
            val secondaryOk = p.positionSecond == Position.NONE || postRoster.count {
                it.positionFirst == p.positionSecond || it.positionSecond == p.positionSecond
            } > 2
            primaryOk && secondaryOk
        }
    }

    /**
     * Authentic BM15 salary cap rule: a team may exceed the cap if it sheds salary (salaryIn <= salaryOut),
     * otherwise post-trade payroll must stay within salaryCap.
     */
    fun isSalaryCapValid(
        teamCap: Int,
        currentSalary: Int,
        salaryOut: Int,
        salaryIn: Int
    ): Boolean {
        return salaryIn <= salaryOut || (currentSalary - salaryOut + salaryIn) <= teamCap
    }

    private fun minRosterSizeForDay(currentMatchday: Int): Int {
        return if (currentMatchday == 230 || currentMatchday == 231) 7 else 13
    }

    fun evaluateTrade(
        teamA: Team,
        teamB: Team,
        teamAPlayers: List<Player>,
        teamBPlayers: List<Player>,
        teamADraftPicks: List<DraftPick>,
        teamBDraftPicks: List<DraftPick>,
        teamARoster: List<Player>,
        teamBRoster: List<Player>,
        currentMatchday: Int = 1
    ): TradeEvaluationResult {
        if (teamAPlayers.isEmpty() && teamADraftPicks.isEmpty()) {
            return TradeEvaluationResult(false, "Your team must include at least one player or draft pick.", 0.0, 0.0, 0, 0)
        }
        if (teamBPlayers.isEmpty() && teamBDraftPicks.isEmpty()) {
            return TradeEvaluationResult(false, "${teamB.name} must include at least one player or draft pick.", 0.0, 0.0, 0, 0)
        }

        val minRoster = minRosterSizeForDay(currentMatchday)
        val newRosterSizeA = teamARoster.size - teamAPlayers.size + teamBPlayers.size
        val newRosterSizeB = teamBRoster.size - teamBPlayers.size + teamAPlayers.size

        if (newRosterSizeA < minRoster || newRosterSizeA > 20) {
            return TradeEvaluationResult(false, "${teamA.name} roster size after trade ($newRosterSizeA) must be between $minRoster and 20.", 0.0, 0.0, 0, 0)
        }
        if (newRosterSizeB < minRoster || newRosterSizeB > 20) {
            return TradeEvaluationResult(false, "${teamB.name} roster size after trade ($newRosterSizeB) must be between $minRoster and 20.", 0.0, 0.0, 0, 0)
        }

        // Salary Matching (allow salary dumps even if over cap)
        val salaryAOut = teamAPlayers.sumOf { it.salary }
        val salaryBOut = teamBPlayers.sumOf { it.salary }

        val currentSalaryA = teamARoster.sumOf { it.salary }
        val currentSalaryB = teamBRoster.sumOf { it.salary }

        val newSalaryA = currentSalaryA - salaryAOut + salaryBOut
        val newSalaryB = currentSalaryB - salaryBOut + salaryAOut

        if (!isSalaryCapValid(teamA.salaryCap, currentSalaryA, salaryAOut, salaryBOut)) {
            return TradeEvaluationResult(false, "${teamA.name} exceeds salary cap ($${newSalaryA / 1_000_000}M / $${teamA.salaryCap / 1_000_000}M).", 0.0, 0.0, salaryBOut - salaryAOut, salaryAOut - salaryBOut)
        }
        if (!isSalaryCapValid(teamB.salaryCap, currentSalaryB, salaryBOut, salaryAOut)) {
            return TradeEvaluationResult(false, "${teamB.name} exceeds salary cap ($${newSalaryB / 1_000_000}M / $${teamB.salaryCap / 1_000_000}M).", 0.0, 0.0, salaryBOut - salaryAOut, salaryAOut - salaryBOut)
        }

        // AI positional depth protection
        if (!hasPositionalDepthAfterTrade(teamBRoster, teamBPlayers, teamAPlayers)) {
            return TradeEvaluationResult(
                false,
                "${teamB.name} declined: Trading those player(s) would leave insufficient positional depth.",
                0.0, 0.0, salaryBOut - salaryAOut, salaryAOut - salaryBOut
            )
        }

        // Value comparison (authentic BM15: AI requires at least +3% value surplus)
        val valueA = teamAPlayers.sumOf { it.marketValue } + teamADraftPicks.sumOf { pickMarketValue(it) }
        val valueB = teamBPlayers.sumOf { it.marketValue } + teamBDraftPicks.sumOf { pickMarketValue(it) }

        val requiredMinA = if (valueB > 0.0) valueB * 1.03 else 0.0
        val isAccepted = valueA >= requiredMinA

        val ratio = if (valueB > 0) valueA / valueB else 1.0
        val reason = if (isAccepted) {
            "Trade accepted by ${teamB.name} front office!"
        } else {
            "${teamB.name} declined: Offered value (${String.format("%.1f", valueA)}) is below their minimum demand (${String.format("%.1f", requiredMinA)}, ${(ratio * 100).toInt()}%)."
        }

        return TradeEvaluationResult(
            isAccepted = isAccepted,
            reasonMessage = reason,
            valueTeamA = valueA,
            valueTeamB = valueB,
            salaryDiffTeamA = salaryBOut - salaryAOut,
            salaryDiffTeamB = salaryAOut - salaryBOut
        )
    }

    /**
     * Feature 2: Shop My Assets (League-Wide Bids / Asset Shopping)
     * Finds competitive offers from CPU teams across the league using BM15 3%-12% surplus window.
     */
    fun findTradeOffersForAssets(
        userTeam: Team,
        offeredPlayers: List<Player>,
        offeredPicks: List<DraftPick>,
        userRoster: List<Player>,
        cpuTeams: List<Team>,
        cpuRosters: Map<Long, List<Player>>,
        cpuPicks: Map<Long, List<DraftPick>>,
        currentMatchday: Int = 1
    ): List<CpuTradeBid> {
        val userOutSalary = offeredPlayers.sumOf { it.salary }
        val userOutVal = offeredPlayers.sumOf { it.marketValue } + offeredPicks.sumOf { pickMarketValue(it) }
        val userCurrSalary = userRoster.sumOf { it.salary }
        val minRoster = minRosterSizeForDay(currentMatchday)

        if (userOutVal <= 0.0) return emptyList()

        val v1 = 0.03 * userOutVal
        val v2 = maxOf(0.12 * userOutVal, v1 + 7.0)
        val minOfferVal = userOutVal - v2
        val maxOfferVal = userOutVal - v1

        val bids = mutableListOf<CpuTradeBid>()

        for (cpuTeam in cpuTeams) {
            val cRoster = cpuRosters[cpuTeam.id] ?: continue
            val cPicks = cpuPicks[cpuTeam.id] ?: emptyList()
            val cCurrSalary = cRoster.sumOf { it.salary }

            val validCombos = mutableListOf<CpuTradeBid>()

            // 1. Single player offers from CPU
            for (p in cRoster) {
                if (p.overallRating >= 88 && userOutVal < 60.0) continue

                val pickOptions = listOf(null) + cPicks
                for (pick in pickOptions) {
                    val comboPlayers = listOf(p)
                    val comboPicks = listOfNotNull(pick)

                    if (!hasPositionalDepthAfterTrade(cRoster, comboPlayers, offeredPlayers)) continue

                    val cOutSal = comboPlayers.sumOf { it.salary }
                    val cOutVal = comboPlayers.sumOf { it.marketValue } + comboPicks.sumOf { pickMarketValue(it) }

                    val newUSize = userRoster.size - offeredPlayers.size + comboPlayers.size
                    val newCSize = cRoster.size - comboPlayers.size + offeredPlayers.size
                    if (newUSize !in minRoster..20 || newCSize !in minRoster..20) continue

                    if (!isSalaryCapValid(userTeam.salaryCap, userCurrSalary, userOutSalary, cOutSal)) continue
                    if (!isSalaryCapValid(cpuTeam.salaryCap, cCurrSalary, cOutSal, userOutSalary)) continue

                    if (cOutVal in minOfferVal..maxOfferVal) {
                        validCombos.add(
                            CpuTradeBid(
                                partnerTeam = cpuTeam,
                                offeredPlayers = comboPlayers,
                                offeredDraftPicks = comboPicks,
                                valueOffered = cOutVal,
                                salaryNetChange = cOutSal - userOutSalary,
                                summaryNote = "${cpuTeam.name} offers ${comboPlayers.joinToString { it.shortName }}" +
                                        if (comboPicks.isNotEmpty()) " + Round ${comboPicks[0].round} Pick" else ""
                            )
                        )
                    }
                }
            }

            // 2. 2-player offers from CPU if no single player matches
            if (validCombos.isEmpty() && cRoster.size >= 14) {
                val nonStars = cRoster.filter { it.overallRating < 86 }
                for (i in nonStars.indices) {
                    for (j in (i + 1) until minOf(i + 5, nonStars.size)) {
                        val comboPlayers = listOf(nonStars[i], nonStars[j])
                        if (!hasPositionalDepthAfterTrade(cRoster, comboPlayers, offeredPlayers)) continue

                        val cOutSal = comboPlayers.sumOf { it.salary }
                        val cOutVal = comboPlayers.sumOf { it.marketValue }

                        val newUSize = userRoster.size - offeredPlayers.size + comboPlayers.size
                        val newCSize = cRoster.size - comboPlayers.size + offeredPlayers.size
                        if (newUSize !in minRoster..20 || newCSize !in minRoster..20) continue

                        if (!isSalaryCapValid(userTeam.salaryCap, userCurrSalary, userOutSalary, cOutSal)) continue
                        if (!isSalaryCapValid(cpuTeam.salaryCap, cCurrSalary, cOutSal, userOutSalary)) continue

                        if (cOutVal in minOfferVal..maxOfferVal) {
                            validCombos.add(
                                CpuTradeBid(
                                    partnerTeam = cpuTeam,
                                    offeredPlayers = comboPlayers,
                                    offeredDraftPicks = emptyList(),
                                    valueOffered = cOutVal,
                                    salaryNetChange = cOutSal - userOutSalary,
                                    summaryNote = "${cpuTeam.name} offers 2 players: ${comboPlayers.joinToString { it.shortName }}"
                                )
                            )
                        }
                    }
                }
            }

            if (validCombos.isNotEmpty()) {
                val best = validCombos.maxByOrNull { it.valueOffered }
                if (best != null) bids.add(best)
            }
        }

        return bids.sortedByDescending { it.valueOffered }
    }

    /**
     * Feature 3: Target Asset Inquiry (Inquire Target Team Counter-Offer)
     * Ask what the target CPU team demands from user's roster & picks using BM15 3%-12% surplus window.
     */
    fun generateCpuDemandForTargetAssets(
        userTeam: Team,
        userRoster: List<Player>,
        userPicks: List<DraftPick>,
        targetTeam: Team,
        targetPlayers: List<Player>,
        targetPicks: List<DraftPick>,
        targetRoster: List<Player>,
        currentMatchday: Int = 1
    ): CpuTargetInquiryResult {
        val targetOutSalary = targetPlayers.sumOf { it.salary }
        val targetOutVal = targetPlayers.sumOf { it.marketValue } + targetPicks.sumOf { pickMarketValue(it) }
        val targetCurrSalary = targetRoster.sumOf { it.salary }
        val userCurrSalary = userRoster.sumOf { it.salary }
        val minRoster = minRosterSizeForDay(currentMatchday)

        if (targetOutVal <= 0.0) {
            return CpuTargetInquiryResult(false, targetTeam, emptyList(), emptyList(), "Please select target player(s) or pick(s).")
        }

        val v1 = 0.03 * targetOutVal
        val v2 = maxOf(0.12 * targetOutVal, v1 + 7.0)
        val minDemandVal = targetOutVal + v1
        val maxDemandVal = targetOutVal + v2

        val candidates = mutableListOf<Pair<List<Player>, List<DraftPick>>>()

        // 1. Check single player + pick combos from User
        for (p in userRoster) {
            val pickOptions = listOf(null) + userPicks
            for (pick in pickOptions) {
                val comboPlayers = listOf(p)
                val comboPicks = listOfNotNull(pick)

                if (!hasPositionalDepthAfterTrade(targetRoster, targetPlayers, comboPlayers)) continue

                val uOutSal = comboPlayers.sumOf { it.salary }
                val uOutVal = comboPlayers.sumOf { it.marketValue } + comboPicks.sumOf { pickMarketValue(it) }

                val newUSize = userRoster.size - comboPlayers.size + targetPlayers.size
                val newTSize = targetRoster.size - targetPlayers.size + comboPlayers.size
                if (newUSize !in minRoster..20 || newTSize !in minRoster..20) continue

                if (!isSalaryCapValid(userTeam.salaryCap, userCurrSalary, uOutSal, targetOutSalary)) continue
                if (!isSalaryCapValid(targetTeam.salaryCap, targetCurrSalary, targetOutSalary, uOutSal)) continue

                if (uOutVal in minDemandVal..maxDemandVal) {
                    candidates.add(comboPlayers to comboPicks)
                }
            }
        }

        // 2. Check 2-player combos from User if needed
        if (candidates.isEmpty() && userRoster.size >= 14) {
            for (i in userRoster.indices) {
                for (j in (i + 1) until minOf(i + 6, userRoster.size)) {
                    val comboPlayers = listOf(userRoster[i], userRoster[j])
                    if (!hasPositionalDepthAfterTrade(targetRoster, targetPlayers, comboPlayers)) continue

                    val pickOptions = listOf(null) + userPicks
                    for (pick in pickOptions) {
                        val comboPicks = listOfNotNull(pick)
                        val uOutSal = comboPlayers.sumOf { it.salary }
                        val uOutVal = comboPlayers.sumOf { it.marketValue } + comboPicks.sumOf { pickMarketValue(it) }

                        val newUSize = userRoster.size - comboPlayers.size + targetPlayers.size
                        val newTSize = targetRoster.size - targetPlayers.size + comboPlayers.size
                        if (newUSize !in minRoster..20 || newTSize !in minRoster..20) continue

                        if (!isSalaryCapValid(userTeam.salaryCap, userCurrSalary, uOutSal, targetOutSalary)) continue
                        if (!isSalaryCapValid(targetTeam.salaryCap, targetCurrSalary, targetOutSalary, uOutSal)) continue

                        if (uOutVal in minDemandVal..maxDemandVal) {
                            candidates.add(comboPlayers to comboPicks)
                        }
                    }
                }
            }
        }

        if (candidates.isNotEmpty()) {
            val best = candidates.minByOrNull { (pList, pkList) ->
                val valSum = pList.sumOf { it.marketValue } + pkList.sumOf { pickMarketValue(it) }
                abs(valSum - minDemandVal)
            }!!
            val (demandedPlayers, demandedPicks) = best
            val requestedNames = targetPlayers.joinToString { it.shortName }
            val demandNames = demandedPlayers.joinToString { it.name } + if (demandedPicks.isNotEmpty()) " + Round ${demandedPicks[0].round} Pick" else ""

            return CpuTargetInquiryResult(
                isPossible = true,
                targetTeam = targetTeam,
                demandedPlayers = demandedPlayers,
                demandedDraftPicks = demandedPicks,
                message = "${targetTeam.name} front office agrees to part with $requestedNames in exchange for:\n\n$demandNames"
            )
        } else {
            return CpuTargetInquiryResult(
                isPossible = false,
                targetTeam = targetTeam,
                demandedPlayers = emptyList(),
                demandedDraftPicks = emptyList(),
                message = "${targetTeam.name} considers the requested asset(s) untouchable. None of your available packages meet their valuation, positional depth, or salary constraints."
            )
        }
    }
}
