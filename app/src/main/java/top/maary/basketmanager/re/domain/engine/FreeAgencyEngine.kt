package top.maary.basketmanager.re.domain.engine

import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.Position
import top.maary.basketmanager.re.domain.model.Team
import kotlin.random.Random

object FreeAgencyEngine {

    private const val MIN_SALARY_EXCEPTION = 1_000_000

    fun calculateExpectedSalary(player: Player): Int {
        return ContractEngine.calculateMarketDemandSalary(player, isHomeTeamRenewal = false).second
    }

    fun evaluateCpuSignings(
        teams: List<Team>,
        freeAgents: List<Player>,
        teamPlayersMap: Map<Long, List<Player>>,
        userTeamId: Long
    ): List<Pair<Player, Team>> {
        val signings = mutableListOf<Pair<Player, Team>>()
        val availableAgents = freeAgents.sortedByDescending { it.value }.toMutableList()

        for (team in teams.filter { it.id != userTeamId }.sortedBy { it.name }) {
            val roster = (teamPlayersMap[team.id] ?: emptyList()).toMutableList()
            val minTarget = Random.nextInt(14, 16)
            val maxRoster = 18

            while (roster.size < maxRoster) {
                val positionCounts = Position.entries.filter { it != Position.NONE }.associateWith { pos ->
                    roster.count { it.positionFirst == pos || it.positionSecond == pos }
                }
                val hasPositionalNeed = positionCounts.values.any { it < 3 }
                if (roster.size >= minTarget && !hasPositionalNeed) break

                val needPos = positionCounts.minByOrNull { it.value }?.key ?: Position.POINT_GUARD
                val currentPayroll = roster.filter { it.yearsContract > 0 }.sumOf { it.salary }
                val capSpace = team.salaryCap - currentPayroll

                val target = availableAgents.firstOrNull { fa ->
                    (fa.positionFirst == needPos || fa.positionSecond == needPos) &&
                        run {
                            val expected = calculateExpectedSalary(fa)
                            expected <= capSpace || expected < MIN_SALARY_EXCEPTION
                        }
                } ?: break

                val baseSalary = calculateExpectedSalary(target)
                val variance = Random.nextInt(-15, 16)
                val salary = (((baseSalary + (baseSalary.toLong() * variance) / 100L).toInt() / 50_000) * 50_000)
                    .coerceAtLeast(500_000)
                val years = when {
                    target.age <= 25 -> Random.nextInt(2, 5)
                    target.age <= 30 -> Random.nextInt(1, 5)
                    target.age <= 34 -> Random.nextInt(1, 4)
                    else -> Random.nextInt(1, 3)
                }
                val signedPlayer = target.copy(
                    teamId = team.id,
                    salary = salary,
                    yearsContract = years
                )
                signings.add(signedPlayer to team)
                roster.add(signedPlayer)
                availableAgents.remove(target)
            }
        }
        return signings
    }
}
