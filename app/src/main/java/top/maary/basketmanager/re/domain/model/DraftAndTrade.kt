package top.maary.basketmanager.re.domain.model

data class DraftPick(
    val id: Long = 0,
    val gameId: Long = 0,
    val originalTeamId: Long,
    val currentTeamId: Long,
    val round: Int, // 1 or 2
    val position: Int? = null,
    val marketValue: Double = 0.0
)

enum class TradeOrigin {
    MANUAL,
    SHOP_OFFER,
    TARGET_INQUIRY
}

data class TradeProposal(
    val teamAId: Long,
    val teamBId: Long,
    val teamAPlayerIds: List<Long> = emptyList(),
    val teamBPlayerIds: List<Long> = emptyList(),
    val teamADraftPickIds: List<Long> = emptyList(),
    val teamBDraftPickIds: List<Long> = emptyList(),
    val origin: TradeOrigin = TradeOrigin.MANUAL
)

data class GameSession(
    val id: Long = 0,
    val name: String,
    val currentSeason: Int = 1,
    val currentMatchday: Int = 1,
    val userTeamId: Long = 0,
    val autoLineupEnabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = System.currentTimeMillis()
)

data class ChallengeAchievement(
    val id: Long = 0,
    val teamName: String,
    val completed: Boolean = false,
    val completedSeason: Int? = null
)
