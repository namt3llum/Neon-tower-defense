package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioSettings
import com.example.audio.BastionAudioController
import com.example.audio.MusicMood
import com.example.audio.NoOpAudioController
import com.example.audio.SoundEffect
import com.example.data.CareerStats
import com.example.data.MatchRecordEntity
import com.example.data.MatchRepository
import com.example.game.engine.MatchCommand
import com.example.game.engine.MatchSimulation
import com.example.game.engine.OpponentController
import com.example.game.engine.TacticalAiCommander
import com.example.game.model.AiDifficulty
import com.example.game.model.BattleMap
import com.example.game.model.BattleState
import com.example.game.model.CommanderPower
import com.example.game.model.EffectKind
import com.example.game.model.GameCatalog
import com.example.game.model.MatchOutcome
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
    private val repository: MatchRepository,
    private val audio: BastionAudioController = NoOpAudioController
) : ViewModel() {

    private val simulation = MatchSimulation()
    private var opponentController: OpponentController? = null
    private var loopJob: Job? = null
    private var persistedCurrentMatch: Boolean = false
    private var lastMusicMood: MusicMood? = null
    private var lastMusicDucked: Boolean? = null

    val audioSettings: StateFlow<AudioSettings> = audio.settings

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

    private val _selectedMap = MutableStateFlow(BattleMap.KINGSROAD_CROSSING)
    val selectedMap: StateFlow<BattleMap> = _selectedMap.asStateFlow()

    private val _battleState = MutableStateFlow<BattleState?>(null)
    val battleState: StateFlow<BattleState?> = _battleState.asStateFlow()

    init {
        syncMusicMood(null)
    }

    fun selectMap(map: BattleMap) {
        if (_selectedMap.value != map) {
            _selectedMap.value = map
            audio.playSfx(SoundEffect.UI_CLICK)
        }
    }

    fun toggleMusic() {
        val nextEnabled = !audio.settings.value.musicEnabled
        audio.setMusicEnabled(nextEnabled)
        audio.playSfx(SoundEffect.UI_CLICK)
    }

    fun toggleSfx() {
        val nextEnabled = !audio.settings.value.sfxEnabled
        audio.setSfxEnabled(nextEnabled)
        if (nextEnabled) {
            audio.playSfx(SoundEffect.UI_CLICK)
        }
    }

    fun onAppPaused() {
        audio.onAppPaused()
    }

    fun onAppResumed() {
        audio.onAppResumed()
        syncMusicMood(_battleState.value)
    }

    fun startMatch(difficulty: AiDifficulty, map: BattleMap = _selectedMap.value) {
        stopLoop()
        persistedCurrentMatch = false
        opponentController = TacticalAiCommander(difficulty)
        val initial = simulation.createInitialState(difficulty, map)
        _battleState.value = initial
        audio.playSfx(SoundEffect.UI_CLICK)
        syncMusicMood(initial)
        startLoop()
    }

    fun restartMatch() {
        val current = _battleState.value
        val currentDifficulty = current?.difficulty ?: AiDifficulty.EASY
        val currentMap = current?.map ?: _selectedMap.value
        startMatch(currentDifficulty, currentMap)
    }

    fun exitMatch() {
        stopLoop()
        opponentController = null
        _battleState.value = null
        syncMusicMood(null)
    }

    fun setPaused(paused: Boolean) {
        var updatedState: BattleState? = null
        _battleState.update { state ->
            val next = state?.takeIf { !it.isFinished }?.copy(isPaused = paused) ?: state
            updatedState = next
            next
        }
        syncMusicMood(updatedState)
    }

    fun toggleSpeed() {
        var toggled = false
        _battleState.update { state ->
            toggled = false
            if (state == null) return@update null
            toggled = true
            val nextSpeed = when (state.speedMultiplier) {
                1 -> 2
                2 -> 3
                else -> 1
            }
            state.copy(speedMultiplier = nextSpeed)
        }
        if (toggled) {
            audio.playSfx(SoundEffect.UI_CLICK)
        }
    }

    fun activatePower(power: CommanderPower) {
        var activated = false
        _battleState.update { state ->
            activated = false
            if (state == null || state.isFinished || state.isPaused) return@update state
            val wasReady = state.player.isPowerReady(power)
            val updated = simulation.applyCommand(state, MatchCommand.ActivatePower(Side.PLAYER, power))
            if (wasReady && !updated.player.isPowerReady(power)) {
                activated = true
            }
            updated
        }
        if (activated) {
            val sfx = when (power) {
                CommanderPower.OVERCHARGE -> SoundEffect.OVERCHARGE_CAST
                CommanderPower.WAR_CRY -> SoundEffect.WAR_CRY_CAST
            }
            audio.playSfx(sfx)
        }
    }

    fun selectPlot(plotIndex: Int?) {
        var selectedPlot = false
        _battleState.update { state ->
            selectedPlot = false
            if (state == null || state.isFinished || state.isPaused) return@update state
            if (plotIndex == null || plotIndex == state.selectedPlotIndex) {
                state.copy(selectedPlotIndex = null, previewTowerType = null)
            } else {
                selectedPlot = true
                val isEmpty = plotIndex !in state.player.towers
                state.copy(
                    selectedPlotIndex = plotIndex,
                    previewTowerType = if (isEmpty) TowerType.ARCHER else null
                )
            }
        }
        if (selectedPlot) {
            audio.playSfx(SoundEffect.UI_CLICK)
        }
    }

    fun previewTower(towerType: TowerType?) {
        var changed = false
        _battleState.update { state ->
            changed = false
            if (state == null || state.isFinished || state.isPaused) return@update state
            if (towerType != null && state.previewTowerType != towerType) {
                changed = true
            }
            state.copy(previewTowerType = towerType)
        }
        if (changed) {
            audio.playSfx(SoundEffect.UI_CLICK, volumeScale = 0.8f)
        }
    }

    fun buildTowerOnSelectedPlot(towerType: TowerType) {
        var built = false
        _battleState.update { state ->
            built = false
            if (state == null || state.isFinished || state.isPaused) return@update state
            val plot = state.selectedPlotIndex ?: return@update state
            val updated = simulation.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, plot, towerType))
            if (plot in updated.player.towers && plot !in state.player.towers) {
                built = true
                updated.copy(selectedPlotIndex = null, previewTowerType = null)
            } else {
                updated
            }
        }
        if (built) {
            audio.playSfx(SoundEffect.TOWER_BUILD)
        }
    }

    fun upgradeSelectedTower(branch: com.example.game.model.TowerBranch = com.example.game.model.TowerBranch.A) {
        var upgradedLevel: Int? = null
        _battleState.update { state ->
            upgradedLevel = null
            if (state == null || state.isFinished || state.isPaused) return@update state
            val plot = state.selectedPlotIndex ?: return@update state
            val prevLevel = state.player.towers[plot]?.level
            val updated = simulation.applyCommand(state, MatchCommand.UpgradeTower(Side.PLAYER, plot, branch))
            val newLevel = updated.player.towers[plot]?.level
            if (prevLevel != null && newLevel != null && newLevel > prevLevel) {
                upgradedLevel = newLevel
            }
            updated
        }
        upgradedLevel?.let { level ->
            audio.playSfx(SoundEffect.TOWER_UPGRADE, pitchScale = 0.95f + level * 0.06f)
        }
    }

    fun sellSelectedTower() {
        var sold = false
        _battleState.update { state ->
            sold = false
            if (state == null || state.isFinished || state.isPaused) return@update state
            val plot = state.selectedPlotIndex ?: return@update state
            val hadTower = plot in state.player.towers
            val updated = simulation.applyCommand(state, MatchCommand.SellTower(Side.PLAYER, plot))
            if (hadTower && plot !in updated.player.towers) {
                sold = true
            }
            updated
        }
        if (sold) {
            audio.playSfx(SoundEffect.TOWER_SELL)
        }
    }

    fun cycleSelectedTowerTargeting() {
        var cycled = false
        _battleState.update { state ->
            cycled = false
            if (state == null || state.isFinished || state.isPaused) return@update state
            val plot = state.selectedPlotIndex ?: return@update state
            val prevMode = state.player.towers[plot]?.targetingMode
            val updated = simulation.applyCommand(state, MatchCommand.CycleTargeting(Side.PLAYER, plot))
            val nextMode = updated.player.towers[plot]?.targetingMode
            if (prevMode != null && nextMode != null && nextMode != prevMode) {
                cycled = true
            }
            updated
        }
        if (cycled) {
            audio.playSfx(SoundEffect.UI_CLICK)
        }
    }

    fun summonTroop(troopType: TroopType) {
        var summoned = false
        _battleState.update { state ->
            summoned = false
            if (state == null || state.isFinished || state.isPaused) return@update state
            val updated = simulation.applyCommand(state, MatchCommand.SummonTroop(Side.PLAYER, troopType))
            if (updated.player.totalTroopsSent > state.player.totalTroopsSent) {
                summoned = true
            }
            updated
        }
        if (summoned) {
            audio.playSfx(SoundEffect.TROOP_SUMMON)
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
                    dispatchSimulationAudio(current, next)
                    syncMusicMood(next)
                    val summary = next.matchSummary
                    if (summary != null && !persistedCurrentMatch) {
                        persistedCurrentMatch = true
                        launch { repository.recordMatch(summary) }
                    }
                }
            }
        }
    }

    private fun dispatchSimulationAudio(previous: BattleState, next: BattleState) {
        if (next.player.castleHp < previous.player.castleHp) {
            audio.playSfx(SoundEffect.CASTLE_HIT)
        }

        val summary = next.matchSummary
        if (previous.matchSummary == null && summary != null) {
            when (summary.outcome) {
                MatchOutcome.VICTORY -> audio.playSfx(SoundEffect.VICTORY_FANFARE)
                MatchOutcome.DEFEAT,
                MatchOutcome.DRAW -> audio.playSfx(SoundEffect.DEFEAT_DIRGE)
            }
            return
        }

        if (next.currentRound > previous.currentRound) {
            val waveSpec = GameCatalog.roundWaveSpec(next.currentRound)
            if (waveSpec.hasBoss) {
                audio.playSfx(SoundEffect.BOSS_SPAWN)
            } else {
                val urgencyPitch = if (waveSpec.isOvertime) 1.08f else 1.0f
                audio.playSfx(SoundEffect.WAVE_HORN, pitchScale = urgencyPitch)
            }
        }

        if (next.player.totalPassiveGoldEarned > previous.player.totalPassiveGoldEarned) {
            audio.playSfx(SoundEffect.INCOME_PAYOUT)
        }

        if (next.player.totalTroopsKilled > previous.player.totalTroopsKilled) {
            audio.playSfx(SoundEffect.KILL_BOUNTY)
        }

        val minNewId = previous.nextEntityId
        val newPlayerEffects = next.player.effects.filter { it.id >= minNewId }
        val newRivalEffects = next.rival.effects.filter { it.id >= minNewId }
        val newPlayerProjectiles = next.player.projectiles.filter { it.id >= minNewId }

        if (newPlayerEffects.any { it.kind == EffectKind.FROST_NOVA }) {
            audio.playSfx(SoundEffect.FROST_PULSE)
        }
        if (newPlayerEffects.any { it.kind == EffectKind.BOMBARD_BLAST }) {
            audio.playSfx(SoundEffect.BOMBARD_BLAST)
        }
        if (newPlayerEffects.any { it.kind == EffectKind.PYRE_FLARE }) {
            audio.playSfx(SoundEffect.PYRE_BURN)
        }
        if (
            newPlayerEffects.any { it.kind == EffectKind.ARCANE_CHAIN } ||
            newPlayerProjectiles.any { it.sourceTowerType == TowerType.ARCANE }
        ) {
            audio.playSfx(SoundEffect.ARCANE_ZAP)
        }
        if (newPlayerProjectiles.any { it.sourceTowerType == TowerType.ARCHER }) {
            audio.playSfx(SoundEffect.ARROW_FIRE, volumeScale = 0.55f)
        }

        // Subtle distant cues when the rival triggers a Commander Power during step()
        if (newRivalEffects.any { it.kind == EffectKind.OVERCHARGE_PULSE }) {
            audio.playSfx(SoundEffect.OVERCHARGE_CAST, volumeScale = 0.55f)
        }
        if (
            newPlayerEffects.any { it.kind == EffectKind.WAR_CRY_BURST } ||
            newRivalEffects.any { it.kind == EffectKind.WAR_CRY_BURST }
        ) {
            audio.playSfx(SoundEffect.WAR_CRY_CAST, volumeScale = 0.55f)
        }
    }

    private fun syncMusicMood(state: BattleState?) {
        val mood = when {
            state == null -> MusicMood.WAR_ROOM
            state.currentRound >= 11 || state.player.castleHp <= 6 || state.rival.castleHp <= 6 ->
                MusicMood.BATTLE_INTENSE
            else -> MusicMood.BATTLE_CALM
        }
        val ducked = state != null && (state.isPaused || state.isFinished)
        if (mood != lastMusicMood || ducked != lastMusicDucked) {
            lastMusicMood = mood
            lastMusicDucked = ducked
            audio.setMusicMood(mood, ducked)
        }
    }

    private fun stopLoop() {
        loopJob?.cancel()
        loopJob = null
    }

    override fun onCleared() {
        stopLoop()
        audio.release()
        super.onCleared()
    }

    class Factory private constructor(
        private val repository: MatchRepository,
        private val audioFactory: () -> BastionAudioController
    ) : ViewModelProvider.Factory {

        constructor(
            repository: MatchRepository,
            audio: BastionAudioController = NoOpAudioController
        ) : this(repository, { audio })

        companion object {
            fun withAudioFactory(
                repository: MatchRepository,
                audioFactory: () -> BastionAudioController
            ): Factory = Factory(repository, audioFactory)
        }

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BastionViewModel(repository, audioFactory()) as T
        }
    }
}
