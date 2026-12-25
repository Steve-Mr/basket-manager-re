package top.maary.basketmanager.re.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import top.maary.basketmanager.re.BasketManagerApplication
import top.maary.basketmanager.re.domain.engine.CpuTargetInquiryResult
import top.maary.basketmanager.re.domain.engine.CpuTradeBid
import top.maary.basketmanager.re.domain.engine.TradeEvaluationResult
import top.maary.basketmanager.re.domain.model.*
import top.maary.basketmanager.re.domain.repository.GameRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.InputStream

data class PlayerSeasonStats(
    val player: Player,
    val gamesPlayed: Int = 0,
    val mpg: Double = 0.0,
    val ppg: Double = 0.0,
    val rpg: Double = 0.0,
    val apg: Double = 0.0,
    val spg: Double = 0.0,
    val bpg: Double = 0.0,
    val topg: Double = 0.0,
    val pfpg: Double = 0.0,
    val fgPercentage: Double = 0.0,
    val fgMadePerGame: Double = 0.0,
    val fgAttPerGame: Double = 0.0,
    val threePtPercentage: Double = 0.0,
    val threePtMadePerGame: Double = 0.0,
    val threePtAttPerGame: Double = 0.0,
    val ftPercentage: Double = 0.0,
    val ftMadePerGame: Double = 0.0,
    val ftAttPerGame: Double = 0.0,
    val avgPer: Double = 0.0,
    val isPlayoffs: Boolean = false
)

class MainViewModel(
    private val repository: GameRepository = BasketManagerApplication.instance.gameRepository
) : ViewModel() {

    private val _savedGames = MutableStateFlow<List<GameSession>>(emptyList())
    val savedGames: StateFlow<List<GameSession>> = _savedGames.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        loadSavedGames()
    }

    fun loadSavedGames() {
        viewModelScope.launch {
            _savedGames.value = repository.getAllGames()
        }
    }

    fun createNewGame(name: String, userTeamName: String, rosterStream: InputStream, onCreated: (GameSession) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            val game = repository.createNewGame(name, userTeamName, rosterStream)
            loadSavedGames()
            _isLoading.value = false
            onCreated(game)
        }
    }

    fun deleteGame(gameId: Long) {
        viewModelScope.launch {
            repository.deleteGame(gameId)
            loadSavedGames()
        }
    }
}

class GameDashboardViewModel(
    private val repository: GameRepository = BasketManagerApplication.instance.gameRepository
) : ViewModel() {

    private val _game = MutableStateFlow<GameSession?>(null)
    val game: StateFlow<GameSession?> = _game.asStateFlow()

    private val _userTeam = MutableStateFlow<Team?>(null)
    val userTeam: StateFlow<Team?> = _userTeam.asStateFlow()

    private val _allTeams = MutableStateFlow<List<Team>>(emptyList())
    val allTeams: StateFlow<List<Team>> = _allTeams.asStateFlow()

    private val _userRoster = MutableStateFlow<List<Player>>(emptyList())
    val userRoster: StateFlow<List<Player>> = _userRoster.asStateFlow()

    private val _userTactic = MutableStateFlow<Tactic?>(null)
    val userTactic: StateFlow<Tactic?> = _userTactic.asStateFlow()

    private val _standings = MutableStateFlow<List<StandingsItem>>(emptyList())
    val standings: StateFlow<List<StandingsItem>> = _standings.asStateFlow()

    private val _todayMatches = MutableStateFlow<List<Match>>(emptyList())
    val todayMatches: StateFlow<List<Match>> = _todayMatches.asStateFlow()

    private val _scheduleMatches = MutableStateFlow<List<Match>>(emptyList())
    val scheduleMatches: StateFlow<List<Match>> = _scheduleMatches.asStateFlow()

    private val _news = MutableStateFlow<List<NewsItem>>(emptyList())
    val news: StateFlow<List<NewsItem>> = _news.asStateFlow()

    private val _allPlayers = MutableStateFlow<List<Player>>(emptyList())
    val allPlayers: StateFlow<List<Player>> = _allPlayers.asStateFlow()

    private val _playerStatsList = MutableStateFlow<List<PlayerSeasonStats>>(emptyList())
    val playerStatsList: StateFlow<List<PlayerSeasonStats>> = _playerStatsList.asStateFlow()

    private val _playerPlayoffStatsList = MutableStateFlow<List<PlayerSeasonStats>>(emptyList())
    val playerPlayoffStatsList: StateFlow<List<PlayerSeasonStats>> = _playerPlayoffStatsList.asStateFlow()

    private val _playoffSeries = MutableStateFlow<List<PlayoffSeries>>(emptyList())
    val playoffSeries: StateFlow<List<PlayoffSeries>> = _playoffSeries.asStateFlow()

    private val _freeAgents = MutableStateFlow<List<Player>>(emptyList())
    val freeAgents: StateFlow<List<Player>> = _freeAgents.asStateFlow()

    private val _pendingOffers = MutableStateFlow<List<PendingOffer>>(emptyList())
    val pendingOffers: StateFlow<List<PendingOffer>> = _pendingOffers.asStateFlow()

    private val _draftPicks = MutableStateFlow<List<DraftPick>>(emptyList())
    val draftPicks: StateFlow<List<DraftPick>> = _draftPicks.asStateFlow()

    private val _draftProspects = MutableStateFlow<List<Player>>(emptyList())
    val draftProspects: StateFlow<List<Player>> = _draftProspects.asStateFlow()

    private val _challenges = MutableStateFlow<List<ChallengeAchievement>>(emptyList())
    val challenges: StateFlow<List<ChallengeAchievement>> = _challenges.asStateFlow()

    private val _userTeamSchedule = MutableStateFlow<List<Match>>(emptyList())
    val userTeamSchedule: StateFlow<List<Match>> = _userTeamSchedule.asStateFlow()

    private val _allTactics = MutableStateFlow<Map<Long, Tactic>>(emptyMap())
    val allTactics: StateFlow<Map<Long, Tactic>> = _allTactics.asStateFlow()

    private val _allMatches = MutableStateFlow<List<Match>>(emptyList())
    val allMatches: StateFlow<List<Match>> = _allMatches.asStateFlow()

    private val _newsScrollVersion = MutableStateFlow(0)
    val newsScrollVersion: StateFlow<Int> = _newsScrollVersion.asStateFlow()

    private val _isSimulating = MutableStateFlow(false)
    val isSimulating: StateFlow<Boolean> = _isSimulating.asStateFlow()

    private val _simulationProgressText = MutableStateFlow("")
    val simulationProgressText: StateFlow<String> = _simulationProgressText.asStateFlow()

    fun loadGame(gameId: Long) {
        viewModelScope.launch {
            val g = repository.getGame(gameId) ?: return@launch
            _game.value = g

            val teams = repository.getTeams(gameId)
            _allTeams.value = teams
            _userTeam.value = teams.find { it.id == g.userTeamId }

            refreshGameData(g)
        }
    }

    suspend fun refreshGameData(g: GameSession) {
        val teams = repository.getTeams(g.id)
        _allTeams.value = teams
        _userTeam.value = teams.find { it.id == g.userTeamId }
        _userRoster.value = repository.getTeamPlayers(g.userTeamId)
        _userTactic.value = repository.getTactic(g.userTeamId)
        _standings.value = repository.getStandings(g.id)
        _todayMatches.value = repository.getMatchesForDay(g.id, g.currentMatchday)
        _scheduleMatches.value = repository.getMatchesForDay(g.id, g.currentMatchday)
        _news.value = repository.getNews(g.id)
        _freeAgents.value = repository.getFreeAgents(g.id)
        _pendingOffers.value = repository.getPendingOffers(g.id)
        _draftPicks.value = repository.getDraftPicks(g.id)
        _draftProspects.value = repository.getDraftProspects(g.id)
        _playoffSeries.value = repository.getPlayoffSeries(g.id)
        _challenges.value = repository.getChallenges()
        _userTeamSchedule.value = repository.getTeamMatches(g.id, g.userTeamId)
        _allTactics.value = repository.getAllTactics(g.id)
        _allMatches.value = repository.getAllMatches(g.id)

        val players = repository.getPlayers(g.id)
        _allPlayers.value = players

        // Helper function for full statistical aggregation
        fun aggregateStats(player: Player, pStats: List<MatchResult>, isPlayoffs: Boolean): PlayerSeasonStats {
            val gp = pStats.size
            if (gp == 0) return PlayerSeasonStats(player = player, gamesPlayed = 0, isPlayoffs = isPlayoffs)
            val mpg = pStats.sumOf { it.minutesPlayed }.toDouble() / gp
            val ppg = pStats.sumOf { it.points }.toDouble() / gp
            val rpg = pStats.sumOf { it.rebounds }.toDouble() / gp
            val apg = pStats.sumOf { it.passesOk }.toDouble() / gp
            val spg = pStats.sumOf { it.steals }.toDouble() / gp
            val bpg = pStats.sumOf { it.blocks }.toDouble() / gp
            val topg = pStats.sumOf { it.passesKo }.toDouble() / gp
            val pfpg = pStats.sumOf { it.fouls }.toDouble() / gp

            val totalFgM = pStats.sumOf { it.totalFgMade }
            val totalFgA = pStats.sumOf { it.totalFgAttempted }
            val fgPct = if (totalFgA > 0) (totalFgM.toDouble() / totalFgA) * 100.0 else 0.0
            val fgMPerGame = totalFgM.toDouble() / gp
            val fgAPerGame = totalFgA.toDouble() / gp

            val total3PM = pStats.sumOf { it.shotsExteriorTripleOk }
            val total3PA = pStats.sumOf { it.total3PtAttempted }
            val threePtPct = if (total3PA > 0) (total3PM.toDouble() / total3PA) * 100.0 else 0.0
            val threePtMPerGame = total3PM.toDouble() / gp
            val threePtAPerGame = total3PA.toDouble() / gp

            val totalFtM = pStats.sumOf { it.shotsFreeOk }
            val totalFtA = pStats.sumOf { it.totalFtAttempted }
            val ftPct = if (totalFtA > 0) (totalFtM.toDouble() / totalFtA) * 100.0 else 0.0
            val ftMPerGame = totalFtM.toDouble() / gp
            val ftAPerGame = totalFtA.toDouble() / gp

            val avgPer = pStats.sumOf { it.per }.toDouble() / gp

            return PlayerSeasonStats(
                player = player,
                gamesPlayed = gp,
                mpg = mpg,
                ppg = ppg,
                rpg = rpg,
                apg = apg,
                spg = spg,
                bpg = bpg,
                topg = topg,
                pfpg = pfpg,
                fgPercentage = fgPct,
                fgMadePerGame = fgMPerGame,
                fgAttPerGame = fgAPerGame,
                threePtPercentage = threePtPct,
                threePtMadePerGame = threePtMPerGame,
                threePtAttPerGame = threePtAPerGame,
                ftPercentage = ftPct,
                ftMadePerGame = ftMPerGame,
                ftAttPerGame = ftAPerGame,
                avgPer = avgPer,
                isPlayoffs = isPlayoffs
            )
        }

        // 1. Regular Season Statistics (matchday <= 166)
        val regularMap = repository.getAllPlayerRegularStats(g.id)
        val regularList = players.map { p -> aggregateStats(p, regularMap[p.id] ?: emptyList(), isPlayoffs = false) }
        _playerStatsList.value = regularList

        // 2. Playoff Statistics (matchday > 166)
        val playoffMap = repository.getAllPlayerPlayoffStats(g.id)
        val playoffList = players.map { p -> aggregateStats(p, playoffMap[p.id] ?: emptyList(), isPlayoffs = true) }
        _playerPlayoffStatsList.value = playoffList
    }

    fun getPlayerSeasonStats(playerId: Long): PlayerSeasonStats? {
        return _playerStatsList.value.find { it.player.id == playerId }
    }

    fun getPlayerPlayoffStats(playerId: Long): PlayerSeasonStats? {
        return _playerPlayoffStatsList.value.find { it.player.id == playerId }
    }

    fun getTeamPlayerStats(teamId: Long, isPlayoffs: Boolean): List<PlayerSeasonStats> {
        val statsList = if (isPlayoffs) _playerPlayoffStatsList.value else _playerStatsList.value
        return statsList.filter { it.player.teamId == teamId }
    }

    fun swapPlayerPositions(player: Player) {
        if (player.positionSecond == Position.NONE || player.positionSecond == player.positionFirst) return
        val updated = player.copy(
            positionFirst = player.positionSecond,
            positionSecond = player.positionFirst
        )
        viewModelScope.launch {
            repository.updatePlayer(updated)
            _game.value?.let { refreshGameData(it) }
        }
    }

    suspend fun getTeamRoster(teamId: Long): List<Player> {
        return repository.getTeamPlayers(teamId)
    }

    suspend fun getTeamSchedule(teamId: Long): List<Match> {
        val gId = _game.value?.id ?: return emptyList()
        return repository.getTeamMatches(gId, teamId)
    }

    suspend fun getTeamTactic(teamId: Long): Tactic? {
        return repository.getTactic(teamId)
    }

    fun toggleAutoLineup(enabled: Boolean) {
        val currentGame = _game.value ?: return
        val updated = currentGame.copy(autoLineupEnabled = enabled)
        _game.value = updated
        viewModelScope.launch {
            repository.updateGame(updated)
        }
    }

    fun getInjuredStartingPlayers(): List<Player> {
        val tactic = _userTactic.value ?: return emptyList()
        val rosterMap = _userRoster.value.associateBy { it.id }
        return tactic.rotationIds.mapNotNull { rosterMap[it] }.filter { it.stateInjury > 0 }
    }

    fun advanceDay(
        autoAdjustIfInjured: Boolean = false,
        onHaltOnInjury: (List<Player>) -> Unit = {},
        onFinished: () -> Unit = {}
    ) {
        val currentGame = _game.value ?: return
        val isOffseason = currentGame.currentMatchday >= 226
        val injuredRotation = if (isOffseason) emptyList() else getInjuredStartingPlayers()

        if (!isOffseason && injuredRotation.isNotEmpty() && !autoAdjustIfInjured) {
            onHaltOnInjury(injuredRotation)
            return
        }

        viewModelScope.launch {
            _isSimulating.value = true
            // Ensure single-day simulation ALWAYS runs in manual mode unless user explicitly requested auto-adjust
            if (!isOffseason && autoAdjustIfInjured) {
                val tactic = _userTactic.value
                if (tactic != null) {
                    val optimized = top.maary.basketmanager.re.domain.engine.LineupOptimizer.optimizeLineup(_userRoster.value, tactic)
                    repository.updateTactic(optimized)
                    _userTactic.value = optimized
                }
            }
            if (currentGame.autoLineupEnabled) {
                val manualGame = currentGame.copy(autoLineupEnabled = false)
                repository.updateGame(manualGame)
                _game.value = manualGame
            }
            _simulationProgressText.value = "Simulating Day ${currentGame.currentMatchday}..."
            val updated = repository.advanceMatchday(currentGame.id)
            _game.value = updated
            refreshGameData(updated)
            _newsScrollVersion.value += 1
            _isSimulating.value = false
            onFinished()
        }
    }

    fun launchNewSeason(onComplete: () -> Unit = {}) {
        val currentGame = _game.value ?: return
        viewModelScope.launch {
            _isSimulating.value = true
            _simulationProgressText.value = "Generating Season ${currentGame.currentSeason + 1} fixtures & starting campaign..."
            val updated = repository.advanceMatchday(currentGame.id)
            _game.value = updated
            refreshGameData(updated)
            _newsScrollVersion.value += 1
            _isSimulating.value = false
            onComplete()
        }
    }

    fun autoSimulateToMatchday(
        targetDay: Int,
        autoLineup: Boolean = false,
        onPaused: (String) -> Unit = {},
        onFinished: (String) -> Unit = {}
    ) {
        val currentGame = _game.value ?: return
        viewModelScope.launch {
            _isSimulating.value = true
            // Persist exact user choice (Auto vs Manual) synchronously before repository simulation
            val configuredGame = currentGame.copy(autoLineupEnabled = autoLineup)
            repository.updateGame(configuredGame)
            _game.value = configuredGame

            if (autoLineup) {
                val tactic = _userTactic.value
                if (tactic != null) {
                    val optimized = top.maary.basketmanager.re.domain.engine.LineupOptimizer.optimizeLineup(_userRoster.value, tactic)
                    repository.updateTactic(optimized)
                    _userTactic.value = optimized
                }
            }

            var lastMsg = "Simulation Complete"
            var updated = repository.autoSimulateTo(currentGame.id, targetDay) { _, msg ->
                _simulationProgressText.value = msg
                lastMsg = msg
            }

            // Restore manual lineup mode after multi-day batch so future single-day plays never force auto-lineup
            if (updated.autoLineupEnabled) {
                updated = updated.copy(autoLineupEnabled = false)
                repository.updateGame(updated)
            }

            _game.value = updated
            refreshGameData(updated)
            _newsScrollVersion.value += 1
            _isSimulating.value = false

            if (lastMsg.startsWith("PAUSED")) {
                onPaused(lastMsg)
            } else {
                onFinished(lastMsg)
            }
        }
    }

    fun updateTactic(tactic: Tactic) {
        viewModelScope.launch {
            repository.updateTactic(tactic)
            _userTactic.value = tactic
            _allTactics.value = _allTactics.value.toMutableMap().apply { put(tactic.teamId, tactic) }
        }
    }

    fun ensureSeasonProspects() {
        val g = _game.value ?: return
        viewModelScope.launch {
            repository.ensureSeasonProspects(g.id)
            _draftProspects.value = repository.getDraftProspects(g.id)
        }
    }

    fun optimizeUserLineup() {
        val tactic = _userTactic.value ?: return
        val roster = _userRoster.value
        val optimized = top.maary.basketmanager.re.domain.engine.LineupOptimizer.optimizeLineup(roster, tactic)
        updateTactic(optimized)
    }

    fun signFreeAgent(playerId: Long, salary: Int, years: Int, onComplete: (Boolean) -> Unit) {
        val team = _userTeam.value ?: return
        viewModelScope.launch {
            val success = repository.signFreeAgent(playerId, team.id, salary, years)
            if (success) {
                _game.value?.let { refreshGameData(it) }
            }
            onComplete(success)
        }
    }

    fun extendContract(playerId: Long, years: Int, salary: Int, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = repository.extendContract(playerId, years, salary)
            if (success) {
                _game.value?.let { refreshGameData(it) }
            }
            onComplete(success)
        }
    }

    fun submitContractOffer(
        playerId: Long,
        salary: Int,
        years: Int,
        isRenewal: Boolean,
        onComplete: (OfferSubmissionResult) -> Unit
    ) {
        val team = _userTeam.value ?: return
        viewModelScope.launch {
            val result = repository.submitContractOffer(playerId, team.id, salary, years, isRenewal)
            if (result.success) {
                _game.value?.let { refreshGameData(it) }
            }
            onComplete(result)
        }
    }

    fun withdrawOffer(offerId: Long, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repository.withdrawOffer(offerId)
            if (ok) {
                _game.value?.let { refreshGameData(it) }
            }
            onComplete(ok)
        }
    }

    fun selectDraftPick(prospectId: Long, pickId: Long, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = repository.selectDraftPick(prospectId, pickId)
            if (success) {
                _game.value?.let { refreshGameData(it) }
            }
            onComplete(success)
        }
    }

    fun finalizeContractPhaseAndProceedToDraft(onComplete: () -> Unit) {
        viewModelScope.launch {
            val g = _game.value ?: return@launch
            val updated = repository.autoSimulateTo(g.id, 230) { _, _ -> }
            _game.value = updated
            refreshGameData(updated)
            onComplete()
        }
    }

    fun ensureDraftReady(onReady: () -> Unit = {}) {
        viewModelScope.launch {
            val g = _game.value ?: return@launch
            repository.ensureDraftInitialized(g.id)
            refreshGameData(g)
            onReady()
        }
    }

    fun getDraftProspects(onLoaded: (List<Player>) -> Unit) {
        viewModelScope.launch {
            val gameId = _game.value?.id ?: return@launch
            val prospects = repository.getDraftProspects(gameId)
            onLoaded(prospects)
        }
    }

    fun executeCpuDraftPick(pickId: Long, onComplete: (Player?) -> Unit) {
        viewModelScope.launch {
            val gameId = _game.value?.id ?: return@launch
            val player = repository.executeCpuDraftPick(gameId, pickId)
            if (player != null) {
                _game.value?.let { refreshGameData(it) }
            }
            onComplete(player)
        }
    }

    fun simulateDraftUntilUser(onComplete: (List<Pair<DraftPick, Player>>) -> Unit) {
        viewModelScope.launch {
            val game = _game.value ?: return@launch
            val results = repository.simulateDraftUntilUser(game.id, game.userTeamId)
            refreshGameData(game)
            onComplete(results)
        }
    }

    suspend fun getMatchBoxScores(matchId: Long): List<MatchResult> {
        return repository.getMatchResults(matchId)
    }

    suspend fun getMatchesForDay(day: Int): List<Match> {
        val gId = _game.value?.id ?: return emptyList()
        return repository.getMatchesForDay(gId, day)
    }

    suspend fun getTeamDraftPicks(teamId: Long): List<DraftPick> {
        return repository.getTeamDraftPicks(teamId)
    }

    fun clearUserLineup() {
        val tactic = _userTactic.value ?: return
        val cleared = tactic.copy(
            starterPgId = null,
            starterSgId = null,
            starterSfId = null,
            starterPfId = null,
            starterCId = null,
            reservePgId = null,
            reserveSgId = null,
            reserveSfId = null,
            reservePfId = null,
            reserveCId = null
        )
        updateTactic(cleared)
    }

    fun validateUserLineup(): Boolean {
        val tactic = _userTactic.value ?: return false
        val rotation = tactic.rotationIds
        if (rotation.size != 10 || rotation.distinct().size != 10) return false
        val rosterMap = _userRoster.value.associateBy { it.id }
        return rotation.all { id ->
            val p = rosterMap[id]
            p != null && p.stateInjury <= 0
        }
    }

    suspend fun findShopOffers(
        offeredPlayerIds: List<Long>,
        offeredPickIds: List<Long>
    ): List<CpuTradeBid> {
        val userTeamId = _userTeam.value?.id ?: return emptyList()
        return repository.findShopTradeOffers(userTeamId, offeredPlayerIds, offeredPickIds)
    }

    suspend fun inquireTargetTeam(
        targetTeamId: Long,
        requestedPlayerIds: List<Long>,
        requestedPickIds: List<Long>
    ): CpuTargetInquiryResult {
        val userTeam = _userTeam.value ?: return CpuTargetInquiryResult(
            isPossible = false,
            targetTeam = Team(name = "?", conference = Conference.EAST, division = Division.E1_ATLANTIC, salaryCap = 70_000_000),
            demandedPlayers = emptyList(),
            demandedDraftPicks = emptyList(),
            message = "No user team loaded"
        )
        return repository.askTargetTradeDemand(userTeam.id, targetTeamId, requestedPlayerIds, requestedPickIds)
    }

    suspend fun executeTradeProposal(proposal: TradeProposal): TradeEvaluationResult {
        val result = repository.executeTrade(proposal)
        if (result.isAccepted) {
            _game.value?.let { refreshGameData(it) }
        }
        return result
    }
}
