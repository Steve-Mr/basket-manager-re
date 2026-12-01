package top.maary.basketmanager.re.domain.engine

import top.maary.basketmanager.re.domain.model.Player
import top.maary.basketmanager.re.domain.model.Position
import top.maary.basketmanager.re.domain.model.Tactic

enum class SynergyCategory {
    OFFENSE,
    DEFENSE,
    PACE
}

data class SynergyTag(
    val label: String,
    val delta: Int,
    val category: SynergyCategory
)

data class LineupSynergyReport(
    val interiorAttackBonus: Int = 0,
    val exteriorAttackBonus: Int = 0,
    val otherTeammatesAttackPenalty: Int = 0,
    val liabilityPlayerIds: Set<Long> = emptySet(),
    val assistChanceDelta: Int = 0,
    val turnoverChanceDelta: Int = 0,
    val opponentInteriorPenalty: Int = 0,
    val blockChanceDelta: Int = 0,
    val opponentExteriorPenalty: Int = 0,
    val stealChanceDelta: Int = 0,
    val reboundEdgeBonus: Int = 0,
    val paceAttackBonus: Int = 0,
    val paceEnergyDrainDelta: Int = 0,
    val teamAttackMod: Int = 0,
    val teamDefenseMod: Int = 0,
    val tags: List<SynergyTag> = emptyList()
)

/**
 * Pure, stateless modern basketball lineup synergy engine.
 * Evaluates spacing, inside-out gravity, playmaking hubs, 4v5 offensive liabilities,
 * rim/POA defense, glass control, and pace-age alignment with bounded modifiers.
 */
object LineupSynergyEngine {

    fun dynamicAssistBonusPercent(passerSkillPass: Int): Int {
        return when {
            passerSkillPass >= 92 -> 9
            passerSkillPass >= 85 -> 7
            passerSkillPass >= 78 -> 6
            passerSkillPass >= 70 -> 5
            passerSkillPass >= 62 -> 4
            else -> 3
        }
    }

    fun evaluate(
        starters: List<Player>,
        slotPositions: Map<Long, Position>,
        tactic: Tactic
    ): LineupSynergyReport {
        if (starters.isEmpty()) return LineupSynergyReport()

        val tags = mutableListOf<SynergyTag>()

        // 1. Floor Spacing (5-Out / 4-Out-1-In vs Paint Congestion)
        val shootersCount = starters.count { it.skillShotExterior >= 72 }
        val nonShootersCount = starters.count { it.skillShotExterior < 62 }
        val interiorAttackBonus = when {
            shootersCount >= 5 -> {
                tags.add(SynergyTag("5-Out Spacing", +3, SynergyCategory.OFFENSE))
                3
            }
            shootersCount == 4 -> {
                tags.add(SynergyTag("4-Out Spacing", +2, SynergyCategory.OFFENSE))
                2
            }
            nonShootersCount >= 3 -> {
                tags.add(SynergyTag("Paint Crowded", -4, SynergyCategory.OFFENSE))
                -4
            }
            nonShootersCount == 2 -> {
                tags.add(SynergyTag("Tight Spacing", -2, SynergyCategory.OFFENSE))
                -2
            }
            else -> 0
        }.coerceIn(-4, 4)

        // 2. Inside-Out Gravity (Elite paint/post threat frees perimeter shooters)
        val maxInterior = starters.maxOfOrNull { it.skillShotInterior } ?: 0
        val exteriorAttackBonus = when {
            maxInterior >= 88 && shootersCount >= 3 -> {
                tags.add(SynergyTag("Inside-Out Gravity", +3, SynergyCategory.OFFENSE))
                3
            }
            maxInterior >= 85 && shootersCount >= 2 -> {
                tags.add(SynergyTag("Inside-Out Gravity", +2, SynergyCategory.OFFENSE))
                2
            }
            else -> 0
        }.coerceIn(-3, 4)

        // 3. 4v5 Offensive Liability Drag (Extreme non-threat allows help-off double teams)
        val liabilityIds = starters.filter { it.attackRating < 65 }.map { it.id }.toSet()
        val otherTeammatesAttackPenalty = if (liabilityIds.isNotEmpty()) {
            val penalty = (-2 * liabilityIds.size).coerceAtLeast(-4)
            tags.add(SynergyTag("4v5 Offense Drag", penalty, SynergyCategory.OFFENSE))
            penalty
        } else 0

        // 4. Playmaking Hub & Multi-Creator Flow
        val maxPass = starters.maxOfOrNull { it.skillPass } ?: 0
        val creatorsCount = starters.count { it.skillPass >= 78 }
        var assistChanceDelta = 0
        var turnoverChanceDelta = 0
        var playmakingTeamMod = 0

        if (maxPass >= 85) {
            assistChanceDelta = 3
            turnoverChanceDelta = -2
            playmakingTeamMod += 1
            tags.add(SynergyTag("Playmaking Hub", +2, SynergyCategory.OFFENSE))
        } else if (maxPass < 70) {
            assistChanceDelta = -4
            turnoverChanceDelta = 2
            playmakingTeamMod -= 1
            tags.add(SynergyTag("No Lead Creator", -2, SynergyCategory.OFFENSE))
        }

        if (creatorsCount >= 2) {
            playmakingTeamMod += 1
            if (maxPass < 85) {
                tags.add(SynergyTag("Dual Creators", +1, SynergyCategory.OFFENSE))
            }
        }

        // 5. Rim Protection Anchor (Frontcourt PF/C block >= 85)
        val frontcourtStarters = starters.filter { p ->
            val pos = slotPositions[p.id] ?: p.positionFirst
            pos == Position.POWER_FORWARD || pos == Position.CENTER
        }
        val hasRimAnchor = frontcourtStarters.any { it.skillBlock >= 85 }
        val blockChanceDelta = if (hasRimAnchor) 2 else 0
        val opponentInteriorPenalty = if (hasRimAnchor) {
            tags.add(SynergyTag("Rim Anchor", +2, SynergyCategory.DEFENSE))
            -2
        } else 0

        // 6. Point-of-Attack Perimeter Defense (PG/SG/SF steal >= 84)
        val perimeterStarters = starters.filter { p ->
            val pos = slotPositions[p.id] ?: p.positionFirst
            pos == Position.POINT_GUARD || pos == Position.SHOOTING_GUARD || pos == Position.SMALL_FORWARD
        }
        val hasPoaLock = perimeterStarters.any { it.skillSteal >= 84 }
        val stealChanceDelta = if (hasPoaLock) 2 else 0
        val opponentExteriorPenalty = if (hasPoaLock) {
            tags.add(SynergyTag("POA Lockdown", +1, SynergyCategory.DEFENSE))
            -1
        } else 0

        // 7. Glass Control vs Small-Ball Rebound Vulnerability
        val frontcourtAvgReb = if (frontcourtStarters.isNotEmpty()) {
            frontcourtStarters.map { it.skillRebound }.average()
        } else {
            starters.map { it.skillRebound }.average()
        }
        val highRebounders = starters.count { it.skillRebound >= 80 }
        val reboundEdgeBonus = when {
            frontcourtAvgReb < 68.0 -> {
                tags.add(SynergyTag("Small-Ball Glass", -3, SynergyCategory.DEFENSE))
                -3
            }
            highRebounders >= 2 -> {
                tags.add(SynergyTag("Glass Control", +2, SynergyCategory.DEFENSE))
                2
            }
            else -> 0
        }

        // 8. Switchable Defense Bonus
        val avgPhy = starters.map { it.skillPhysique }.average()
        val goodDefenders = starters.count { it.defenseRating >= 76 }
        val switchDefenseMod = if (avgPhy >= 82.0 && goodDefenders >= 3) {
            tags.add(SynergyTag("Switchable D", +1, SynergyCategory.DEFENSE))
            1
        } else 0

        // 9. Pace & Age/Stamina Fit (vs tactic.gameType)
        val avgAge = starters.map { it.age }.average()
        val avgEnergy = starters.map { it.stateEnergy }.average()
        var paceAttackBonus = 0
        var paceEnergyDrainDelta = 0
        when {
            tactic.gameType >= 1 && avgAge <= 27.0 && avgPhy >= 82.0 -> {
                paceAttackBonus = 2
                tags.add(SynergyTag("Transition Pace", +2, SynergyCategory.PACE))
            }
            tactic.gameType >= 1 && (avgAge >= 32.0 || avgEnergy < 60.0) -> {
                paceAttackBonus = -1
                paceEnergyDrainDelta = 2
                tags.add(SynergyTag("Pace Fatigue", -1, SynergyCategory.PACE))
            }
            tactic.gameType <= -1 && avgAge >= 28.0 && (maxPass >= 80 || maxInterior >= 82) -> {
                paceAttackBonus = 1
                tags.add(SynergyTag("Half-Court Execution", +1, SynergyCategory.PACE))
            }
        }

        val teamAttackMod = (playmakingTeamMod + paceAttackBonus).coerceIn(-4, 4)
        val teamDefenseMod = switchDefenseMod.coerceIn(-3, 3)

        return LineupSynergyReport(
            interiorAttackBonus = interiorAttackBonus,
            exteriorAttackBonus = exteriorAttackBonus,
            otherTeammatesAttackPenalty = otherTeammatesAttackPenalty,
            liabilityPlayerIds = liabilityIds,
            assistChanceDelta = assistChanceDelta,
            turnoverChanceDelta = turnoverChanceDelta,
            opponentInteriorPenalty = opponentInteriorPenalty,
            blockChanceDelta = blockChanceDelta,
            opponentExteriorPenalty = opponentExteriorPenalty,
            stealChanceDelta = stealChanceDelta,
            reboundEdgeBonus = reboundEdgeBonus,
            paceAttackBonus = paceAttackBonus,
            paceEnergyDrainDelta = paceEnergyDrainDelta,
            teamAttackMod = teamAttackMod,
            teamDefenseMod = teamDefenseMod,
            tags = tags
        )
    }
}
