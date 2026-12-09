package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CareerStats
import com.example.data.MatchRecordEntity
import com.example.data.MatchRepository
import com.example.game.engine.MatchCommand
import com.example.game.engine.MatchSimulation
import com.example.game.engine.OpponentController
import com.example.game.engine.TacticalAiCommander
import com.example.game.model.AiDifficulty
import com.example.game.model.BattleState
import com.example.game.model.Side
import com.example.game.model.TowerType
import com.example.game.model.TroopType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BastionViewModel(
    private val repository: MatchRepository
) : ViewModel() {

    private val simulation = MatchSimulation()
    private var opponentController: OpponentController? = null
    private var loopJob: Job? = null
    private var persistedCurrentMatch: Boolean = false

    val careerStats: StateFlow<CareerStats> = repository.careerStats.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CareerStats()
    )

    val matchHistory: StateFlow<List<MatchRecordEntity>> = repository.allRecords.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    private val _battleState = MutableStateFlow<BattleState?>(null)
    val battleState: StateFlow<BattleState?> = _battleState.asStateFlow()

    fun startMatch(difficulty: AiDifficulty) {
        stopLoop()
        persistedCurrentMatch = false
        opponentController = TacticalAiCommander(difficulty)
        _battleState.value = simulation.createInitialState(difficulty)
        startLoop()
    }

    fun restartMatch() {
        val currentDifficulty = _battleState.value?.difficulty ?: AiDifficulty.EASY
        startMatch(currentDifficulty)
    }

    fun exitMatch() {
        stopLoop()
        opponentController = null
        _battleState.value = null
    }

    fun setPaused(paused: Boolean) {
        _battleState.update { state ->
            state?.takeIf { !it.isFinished }?.copy(isPaused = paused) ?: state
        }
    }

    fun toggleSpeed() {
        _battleState.update { state ->
            state?.copy(speedMultiplier = if (state.speedMultiplier == 1) 2 else 1)
        }
    }

    fun selectPlot(plotIndex: Int?) {
        _battleState.update { state ->
            if (state == null || state.isFinished || state.isPaused) return@update state
            if (plotIndex == null || plotIndex == state.selectedPlotIndex) {
                state.copy(selectedPlotIndex = null, previewTowerType = null)
            } else {
                val isEmpty = plotIndex !in state.player.towers
                state.copy(
                    selectedPlotIndex = plotIndex,
                    previewTowerType = if (isEmpty) TowerType.ARCHER else null
                )
            }
        }
    }

    fun previewTower(towerType: TowerType?) {
        _battleState.update { state ->
            if (state == null || state.isFinished || state.isPaused) return@update state
            state.copy(previewTowerType = towerType)
        }
    }

    fun buildTowerOnSelectedPlot(towerType: TowerType) {
        _battleState.update { state ->
            if (state == null || state.isFinished || state.isPaused) return@update state
            val plot = state.selectedPlotIndex ?: return@update state
            val updated = simulation.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, plot, towerType))
            if (plot in updated.player.towers && plot !in state.player.towers) {
                updated.copy(selectedPlotIndex = null, previewTowerType = null)
            } else {
                updated
            }
        }
    }

    fun upgradeSelectedTower() {
        _battleState.update { state ->
            if (state == null || state.isFinished || state.isPaused) return@update state
            val plot = state.selectedPlotIndex ?: return@update state
            simulation.applyCommand(state, MatchCommand.UpgradeTower(Side.PLAYER, plot))
        }
    }

    fun sellSelectedTower() {
        _battleState.update { state ->
            if (state == null || state.isFinished || state.isPaused) return@update state
            val plot = state.selectedPlotIndex ?: return@update state
            simulation.applyCommand(state, MatchCommand.SellTower(Side.PLAYER, plot))
        }
    }

    fun cycleSelectedTowerTargeting() {
        _battleState.update { state ->
            if (state == null || state.isFinished || state.isPaused) return@update state
            val plot = state.selectedPlotIndex ?: return@update state
            simulation.applyCommand(state, MatchCommand.CycleTargeting(Side.PLAYER, plot))
        }
    }

    fun summonTroop(troopType: TroopType) {
        _battleState.update { state ->
            if (state == null || state.isFinished || state.isPaused) return@update state
            simulation.applyCommand(state, MatchCommand.SummonTroop(Side.PLAYER, troopType))
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    private fun startLoop() {
        loopJob = viewModelScope.launch {
            var lastNanos = System.nanoTime()
            while (isActive) {
                delay(16L)
                val now = System.nanoTime()
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now

                val current = _battleState.value ?: break
                if (!current.isPaused && !current.isFinished) {
                    val next = simulation.step(current, dt, opponentController)
                    _battleState.value = next
                    val summary = next.matchSummary
                    if (summary != null && !persistedCurrentMatch) {
                        persistedCurrentMatch = true
                        launch { repository.recordMatch(summary) }
                    }
                }
            }
        }
    }

    private fun stopLoop() {
        loopJob?.cancel()
        loopJob = null
    }

    override fun onCleared() {
        stopLoop()
        super.onCleared()
    }

    class Factory(private val repository: MatchRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BastionViewModel(repository) as T
        }
    }
}
