package top.maary.basketmanager.re.domain.engine

import top.maary.basketmanager.re.domain.model.*
import kotlin.random.Random

/**
 * Modern basketball rookie archetypes used strictly by [DraftEngine] so rookie generation
 * remains decoupled from [Player.getBaseOfPosition] (OVR & Rulete weights).
 */
enum class DraftArchetype(
    val position: Position,
    val displayName: String,
    val offsets: Map<Int, Int>
) {
    // PG
    FLOOR_GENERAL(Position.POINT_GUARD, "Floor General", mapOf(5 to 8, 3 to 5, 7 to 2, 2 to -6, 4 to -5)),
    SCORING_GUARD(Position.POINT_GUARD, "Scoring Guard", mapOf(7 to 7, 6 to 5, 8 to 4, 2 to -6, 4 to -5)),
    THREE_AND_D_GUARD(Position.POINT_GUARD, "3&D Guard", mapOf(7 to 6, 3 to 6, 1 to 4, 6 to -4, 4 to -6)),
    SLASHER_GUARD(Position.POINT_GUARD, "Slasher Guard", mapOf(6 to 8, 1 to 6, 8 to 4, 7 to -4, 2 to -6)),

    // SG
    SHARPSHOOTER(Position.SHOOTING_GUARD, "Sharpshooter", mapOf(7 to 9, 8 to 6, 5 to 2, 2 to -6, 4 to -5)),
    TWO_WAY_WING(Position.SHOOTING_GUARD, "Two-Way Wing", mapOf(3 to 6, 1 to 5, 7 to 4, 5 to -4, 4 to -5)),
    SLASHER_SG(Position.SHOOTING_GUARD, "Slasher", mapOf(6 to 8, 1 to 6, 8 to 3, 2 to -5, 5 to -5)),
    COMBO_GUARD(Position.SHOOTING_GUARD, "Combo Guard", mapOf(5 to 7, 7 to 5, 6 to 3, 2 to -6, 4 to -5)),

    // SF
    THREE_AND_D_WING(Position.SMALL_FORWARD, "3&D Wing", mapOf(7 to 6, 3 to 6, 2 to 4, 5 to -5, 6 to -4)),
    POINT_FORWARD(Position.SMALL_FORWARD, "Point Forward", mapOf(5 to 9, 6 to 5, 4 to 2, 2 to -6, 3 to -4)),
    TWO_WAY_SCORER(Position.SMALL_FORWARD, "Two-Way Scorer", mapOf(6 to 6, 7 to 6, 1 to 3, 4 to -5, 2 to -4)),
    ATHLETIC_FINISHER(Position.SMALL_FORWARD, "Athletic Finisher", mapOf(1 to 7, 6 to 6, 4 to 5, 7 to -6, 5 to -5)),

    // PF
    STRETCH_FOUR(Position.POWER_FORWARD, "Stretch Four", mapOf(7 to 10, 8 to 6, 2 to 2, 6 to -4, 3 to -6)),
    RIM_RUNNER(Position.POWER_FORWARD, "Rim Runner", mapOf(6 to 7, 4 to 6, 2 to 5, 7 to -6, 5 to -6)),
    DEFENSIVE_ANCHOR_PF(Position.POWER_FORWARD, "Defensive Anchor", mapOf(2 to 8, 4 to 7, 1 to 5, 7 to -7, 5 to -6)),
    POINT_FOUR(Position.POWER_FORWARD, "Point Four", mapOf(5 to 8, 6 to 5, 4 to 4, 2 to -5, 3 to -5)),

    // C
    RIM_PROTECTOR(Position.CENTER, "Rim Protector", mapOf(2 to 9, 4 to 7, 1 to 5, 7 to -7, 5 to -6)),
    POST_SCORER(Position.CENTER, "Post Scorer", mapOf(6 to 9, 4 to 6, 8 to 4, 7 to -7, 3 to -6)),
    STRETCH_FIVE(Position.CENTER, "Stretch Five", mapOf(7 to 12, 8 to 7, 2 to 2, 3 to -6, 6 to -4)),
    PLAYMAKING_CENTER(Position.CENTER, "Playmaking Center", mapOf(5 to 10, 6 to 5, 4 to 5, 7 to -5, 3 to -6));

    companion object {
        fun randomFor(pos: Position, random: Random = Random.Default): DraftArchetype {
            val candidates = entries.filter { it.position == pos }
            return if (candidates.isNotEmpty()) candidates.random(random) else THREE_AND_D_WING
        }
    }
}

data class ProspectScoutingReport(
    val archetype: String,
    val accuracyPct: Int,
    val halfWidth: Int,
    val overallRange: IntRange,
    val attackRange: IntRange,
    val defenseRange: IntRange,
    val potentialGrade: String,
    val skillRanges: Map<Int, IntRange>
)

object DraftEngine {

    const val DRAFT_CLASS_SIZE = 90
    const val MAX_UNDRAFTED_KEPT = 15
    const val PRE_SEASON_SKILL_OFFSET = -2
    val MID_SEASON_SCOUTING_DAYS = setOf(25, 50, 75, 100, 125, 150)

    /**
     * Balanced rookie baseline by position (decoupled from [Player.getBaseOfPosition]).
     */
    fun getRookieBaseSkill(pos: Int, skill: Int): Int {
        return when (skill) {
            1 -> when (pos) { // Physique
                1 -> 25; 2 -> 26; 3 -> 28; 4 -> 31; else -> 32
            }
            2 -> when (pos) { // Block
                1 -> 14; 2 -> 16; 3 -> 24; 4 -> 30; else -> 32
            }
            3 -> when (pos) { // Steal
                1 -> 29; 2 -> 27; 3 -> 26; 4 -> 19; else -> 14
            }
            4 -> when (pos) { // Rebound
                1 -> 17; 2 -> 20; 3 -> 26; 4 -> 31; else -> 34
            }
            5 -> when (pos) { // Pass
                1 -> 34; 2 -> 28; 3 -> 26; 4 -> 21; else -> 21
            }
            6 -> when (pos) { // Shot Interior
                1 -> 24; 2 -> 26; 3 -> 28; 4 -> 32; else -> 34
            }
            7 -> when (pos) { // Shot Exterior
                1 -> 30; 2 -> 32; 3 -> 28; 4 -> 25; else -> 21
            }
            8 -> when (pos) { // Free Throw
                1 -> 30; 2 -> 30; 3 -> 28; 4 -> 24; else -> 22
            }
            else -> 22
        }
    }

    fun generateDraftProspects(
        gameId: Long,
        count: Int = DRAFT_CLASS_SIZE,
        isPreSeasonPreview: Boolean = false,
        draftClassSeason: Int? = null,
        random: Random = Random.Default
    ): List<Player> {
        val prospects = mutableListOf<Player>()
        for (i in 0 until count) {
            val isSpecial = (i < 2 && random.nextInt(20) == 0)
            val pos1 = Position.fromId(random.nextInt(1, 6))
            val pos2 = if (random.nextInt(5) < 2) {
                when (pos1) {
                    Position.POINT_GUARD -> Position.SHOOTING_GUARD
                    Position.SHOOTING_GUARD -> if (random.nextBoolean()) Position.POINT_GUARD else Position.SMALL_FORWARD
                    Position.SMALL_FORWARD -> if (random.nextBoolean()) Position.SHOOTING_GUARD else Position.POWER_FORWARD
                    Position.POWER_FORWARD -> if (random.nextBoolean()) Position.SMALL_FORWARD else Position.CENTER
                    Position.CENTER -> Position.POWER_FORWARD
                    else -> Position.NONE
                }
            } else Position.NONE

            val potential = if (isSpecial) {
                10
            } else {
                when (random.nextInt(100)) {
                    in 0..9 -> 4
                    in 10..29 -> 5
                    in 30..57 -> 6
                    in 58..81 -> 7
                    in 82..94 -> 8
                    else -> 9
                }
            }
            val draftAge = if (isSpecial) 18 else random.nextInt(18, 22)
            val age = if (isPreSeasonPreview) draftAge - 1 else draftAge
            val baseBonus = if (isSpecial) 16 else (potential * 2)
            val archetype = DraftArchetype.randomFor(pos1, random)

            val name = if (isSpecial) {
                getSpecialProspectName(pos1, random)
            } else {
                ProceduralNames.getRandomFullName(random)
            }

            val previewOffset = if (isPreSeasonPreview) PRE_SEASON_SKILL_OFFSET else 0

            fun genSkill(skillType: Int): Int {
                val base = getRookieBaseSkill(pos1.id, skillType)
                val offset = if (isSpecial) {
                    (archetype.offsets[skillType] ?: 0).coerceAtLeast(0)
                } else {
                    archetype.offsets[skillType] ?: 0
                }
                return (base + offset + baseBonus + previewOffset + random.nextInt(15, 30)).coerceIn(40, 95)
            }

            prospects.add(
                Player(
                    id = 0,
                    gameId = gameId,
                    teamId = null, // In draft pool
                    name = name,
                    age = age,
                    potential = potential,
                    yearsContract = 0,
                    salary = 0,
                    loyalty = random.nextInt(1, 6),
                    yearsExperience = 0,
                    positionFirst = pos1,
                    positionSecond = pos2,
                    skillPhysique = genSkill(1),
                    skillBlock = genSkill(2),
                    skillSteal = genSkill(3),
                    skillRebound = genSkill(4),
                    skillPass = genSkill(5),
                    skillShotInterior = genSkill(6),
                    skillShotExterior = genSkill(7),
                    skillShotFree = genSkill(8),
                    stateEnergy = 99,
                    stateForm = random.nextInt(40, 75),
                    stateInjury = 0,
                    playerStatus = PlayerStatus.DRAFT_PROSPECT,
                    draftClassSeason = draftClassSeason
                )
            )
        }
        return prospects.sortedByDescending { it.overallRating }
    }

    fun reconcileDraftClassProspects(
        gameId: Long,
        currentSeason: Int,
        currentMatchday: Int,
        existingProspectsForSeason: List<Player>,
        remainingPicksCount: Int = 60,
        random: Random = Random.Default
    ): List<Player> {
        val missingCount = when {
            currentMatchday < 231 -> (DRAFT_CLASS_SIZE - existingProspectsForSeason.size).coerceAtLeast(0)
            currentMatchday in 231..232 -> {
                if (remainingPicksCount <= 0) 0
                else {
                    val draftedCount = (60 - remainingPicksCount).coerceAtLeast(0)
                    val expectedRemaining = (DRAFT_CLASS_SIZE - draftedCount).coerceAtLeast(0)
                    (expectedRemaining - existingProspectsForSeason.size).coerceAtLeast(0)
                }
            }
            else -> 0
        }
        if (missingCount <= 0) return emptyList()
        val isPreSeason = currentMatchday < 226
        var generated = generateDraftProspects(
            gameId = gameId,
            count = missingCount,
            isPreSeasonPreview = isPreSeason,
            draftClassSeason = currentSeason,
            random = random
        )
        if (isPreSeason) {
            val ticksPassed = MID_SEASON_SCOUTING_DAYS.count { it <= currentMatchday }
            repeat(ticksPassed) {
                generated = evolveDraftProspectsMidSeason(generated, random)
            }
        }
        return generated.sortedByDescending { it.overallRating }
    }

    fun evolveDraftProspectsMidSeason(
        prospects: List<Player>,
        random: Random = Random.Default
    ): List<Player> {
        fun pickWeightedSkill(posId: Int): Int {
            val weights = (1..8).map { it to getRookieBaseSkill(posId, it).coerceAtLeast(1) }
            val total = weights.sumOf { it.second }
            var r = random.nextInt(total)
            for ((skillIdx, w) in weights) {
                if (r < w) return skillIdx
                r -= w
            }
            return 1
        }

        fun applySkillDelta(player: Player, skillIdx: Int, delta: Int): Player {
            return when (skillIdx) {
                1 -> player.copy(skillPhysique = (player.skillPhysique + delta).coerceIn(40, 95))
                2 -> player.copy(skillBlock = (player.skillBlock + delta).coerceIn(40, 95))
                3 -> player.copy(skillSteal = (player.skillSteal + delta).coerceIn(40, 95))
                4 -> player.copy(skillRebound = (player.skillRebound + delta).coerceIn(40, 95))
                5 -> player.copy(skillPass = (player.skillPass + delta).coerceIn(40, 95))
                6 -> player.copy(skillShotInterior = (player.skillShotInterior + delta).coerceIn(40, 95))
                7 -> player.copy(skillShotExterior = (player.skillShotExterior + delta).coerceIn(40, 95))
                8 -> player.copy(skillShotFree = (player.skillShotFree + delta).coerceIn(40, 95))
                else -> player
            }
        }

        return prospects.map { p ->
            val riserThreshold = (52 + (p.potential - 6) * 3).coerceIn(40, 66)
            val roll = random.nextInt(100)
            var updated = p
            val direction: Int
            when {
                roll < riserThreshold -> {
                    direction = 1
                    repeat(6) {
                        updated = applySkillDelta(updated, pickWeightedSkill(p.positionFirst.id), 1)
                    }
                }
                roll < riserThreshold + 14 -> {
                    direction = 0
                    if (random.nextBoolean()) {
                        updated = applySkillDelta(updated, pickWeightedSkill(p.positionFirst.id), 1)
                        updated = applySkillDelta(updated, pickWeightedSkill(p.positionFirst.id), -1)
                    }
                }
                else -> {
                    direction = -1
                    repeat(2) {
                        updated = applySkillDelta(updated, pickWeightedSkill(p.positionFirst.id), -1)
                    }
                }
            }

            if (updated.potential < 10 && random.nextInt(100) < 3) {
                val potDelta = when {
                    direction > 0 -> 1
                    direction < 0 -> -1
                    random.nextBoolean() -> 1
                    else -> -1
                }
                updated = updated.copy(potential = (updated.potential + potDelta).coerceIn(3, 9))
            }
            updated
        }
    }

    fun formatPotentialGrade(potential: Int): String {
        return when {
            potential >= 8 -> "A"
            potential >= 5 -> "B"
            else -> "C"
        }
    }

    fun inferArchetype(player: Player): String {
        val candidates = DraftArchetype.entries.filter { it.position == player.positionFirst }
            .ifEmpty { DraftArchetype.entries }
        val skills = mapOf(
            1 to player.skillPhysique,
            2 to player.skillBlock,
            3 to player.skillSteal,
            4 to player.skillRebound,
            5 to player.skillPass,
            6 to player.skillShotInterior,
            7 to player.skillShotExterior,
            8 to player.skillShotFree
        )
        val avg = skills.values.average()
        val best = candidates.maxByOrNull { archetype ->
            archetype.offsets.entries.sumOf { (idx, weight) ->
                ((skills[idx] ?: 0) - avg) * weight
            }
        }
        return best?.displayName ?: "Two-Way Wing"
    }

    fun buildScoutingReport(player: Player, currentMatchday: Int): ProspectScoutingReport {
        val (halfWidth, accuracyPct) = when {
            currentMatchday < 60 -> 4 to 60
            currentMatchday < 120 -> 3 to 75
            currentMatchday < 226 -> 2 to 88
            else -> 2 to 92
        }

        fun boundedRange(value: Int, salt: Int, minCap: Int = 40, maxCap: Int = 99): IntRange {
            val seed = player.id * 31L + player.name.hashCode().toLong() * 17L + salt * 97L + accuracyPct * 13L
            val mixed = ((seed xor (seed ushr 16)).toInt() and 0x7fffffff)
            val maxShift = halfWidth * 2
            val shiftDown = mixed % (maxShift + 1)
            var low = value - shiftDown
            var high = low + maxShift
            if (low < minCap) {
                low = minCap
                high = (low + maxShift).coerceAtMost(maxCap)
            } else if (high > maxCap) {
                high = maxCap
                low = (high - maxShift).coerceAtLeast(minCap)
            }
            return low..high
        }

        val skills = mapOf(
            1 to player.skillPhysique,
            2 to player.skillBlock,
            3 to player.skillSteal,
            4 to player.skillRebound,
            5 to player.skillPass,
            6 to player.skillShotInterior,
            7 to player.skillShotExterior,
            8 to player.skillShotFree
        )
        val potentialGrade = formatPotentialGrade(player.potential)
        return ProspectScoutingReport(
            archetype = inferArchetype(player),
            accuracyPct = accuracyPct,
            halfWidth = halfWidth,
            overallRange = boundedRange(player.overallRating, 10),
            attackRange = boundedRange(player.attackRating, 11),
            defenseRange = boundedRange(player.defenseRating, 12),
            potentialGrade = potentialGrade,
            skillRanges = skills.mapValues { (idx, value) -> boundedRange(value, idx, 40, 95) }
        )
    }

    fun partitionUndraftedProspects(
        undrafted: List<Player>,
        maxKept: Int = MAX_UNDRAFTED_KEPT
    ): Pair<List<Player>, List<Player>> {
        val sorted = undrafted.sortedByDescending { it.value }
        val kept = sorted.take(maxKept).map {
            it.copy(playerStatus = PlayerStatus.UNDRAFTED_FA, draftClassSeason = null)
        }
        val deleted = sorted.drop(maxKept)
        return kept to deleted
    }

    fun calculateRookieSalary(
        round: Int,
        pick: Int,
        random: Random = Random.Default
    ): Pair<Int, Int> {
        // Returns Pair(Salary, YearsContract)
        if (round == 1) {
            val salary = when (pick) {
                1 -> 6_000_000
                2 -> 5_500_000
                3 -> 4_500_000
                4 -> 4_250_000
                5 -> 4_000_000
                6 -> 3_750_000
                7 -> 3_500_000
                8 -> 3_250_000
                9 -> 3_000_000
                10 -> 2_750_000
                11 -> 2_500_000
                12 -> 2_250_000
                13 -> 2_000_000
                14 -> 1_800_000
                15 -> 1_600_000
                16 -> 1_400_000
                17 -> 1_200_000
                18 -> 1_000_000
                19 -> 950_000
                20 -> 900_000
                21 -> 850_000
                22 -> 800_000
                23 -> 750_000
                24 -> 700_000
                25 -> 650_000
                26 -> 600_000
                27 -> 550_000
                28 -> 500_000
                29 -> 450_000
                else -> 400_000
            }
            return salary to 4
        } else {
            val salary = (305_000 - (pick * 5_000)).coerceAtLeast(150_000)
            return salary to random.nextInt(2, 4)
        }
    }

    fun cpuSelectProspect(
        teamRoster: List<Player>,
        availableProspects: List<Player>,
        pickPosition: Int,
        random: Random = Random.Default
    ): Player {
        if (availableProspects.isEmpty()) throw IllegalStateException("No available draft prospects")
        if (pickPosition <= 3) {
            val topPool = availableProspects.take(3)
            return topPool.random(random)
        }

        // Check if team has positions with <= 1 player
        val posCounts = Position.entries.filter { it != Position.NONE }.associateWith { pos ->
            teamRoster.count { it.positionFirst == pos }
        }
        val neededPositions = posCounts.filter { it.value <= 1 }.keys

        val candidatePool = availableProspects.take(4)
        val matchingNeed = candidatePool.find { it.positionFirst in neededPositions }
        if (matchingNeed != null) {
            return matchingNeed
        }

        return candidatePool.take(3).random(random)
    }

    fun calculateDraftOrder(
        standings: List<StandingsItem>,
        random: Random = Random.Default
    ): List<Long> {
        val sorted = standings.sortedBy { it.gamesWon }
        val nonPlayoff = sorted.take(14).map { it.teamId }
        val playoff = sorted.drop(14).map { it.teamId }

        val b1 = nonPlayoff.subList(0, minOf(4, nonPlayoff.size)).shuffled(random)
        val b2 = if (nonPlayoff.size > 4) nonPlayoff.subList(4, minOf(8, nonPlayoff.size)).shuffled(random) else emptyList()
        val b3 = if (nonPlayoff.size > 8) nonPlayoff.subList(8, minOf(12, nonPlayoff.size)).shuffled(random) else emptyList()
        val b4 = if (nonPlayoff.size > 12) nonPlayoff.subList(12, nonPlayoff.size).shuffled(random) else emptyList()

        return b1 + b2 + b3 + b4 + playoff
    }

    private fun getSpecialProspectName(pos: Position, random: Random): String {
        return when (pos) {
            Position.POINT_GUARD -> listOf("Magic Johnson", "Allen Iverson", "John Stockton", "Isiah Thomas", "Oscar Robertson").random(random)
            Position.SHOOTING_GUARD -> listOf("Michael Jordan", "Kobe Bryant", "Dwyane Wade", "Reggie Miller", "Pete Maravich").random(random)
            Position.SMALL_FORWARD -> listOf("Larry Bird", "Scottie Pippen", "Julius Erving", "Dominique Wilkins", "Len Bias").random(random)
            Position.POWER_FORWARD -> listOf("Charles Barkley", "Karl Malone", "Kevin McHale", "Tim Duncan", "Dennis Rodman").random(random)
            Position.CENTER -> listOf("Shaquille O'Neal", "Hakeem Olajuwon", "Wilt Chamberlain", "Kareem Abdul-Jabbar", "Bill Russell").random(random)
            else -> ProceduralNames.getRandomFullName(random)
        }
    }
}
