package com.example.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistent audio preferences exposed to UI controls in War Room and Battle screens.
 */
data class AudioSettings(
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true
)

/**
 * Distinct musical atmospheres managed by [ProceduralMusicEngine].
 */
enum class MusicMood {
    SILENT,
    WAR_ROOM,
    BATTLE_CALM,
    BATTLE_INTENSE
}

/**
 * Sound effect cues synthesized procedurally in [SoundBankGenerator].
 */
enum class SoundEffect {
    UI_CLICK,
    TOWER_BUILD,
    TOWER_UPGRADE,
    TOWER_SELL,
    ARROW_FIRE,
    ARCANE_ZAP,
    FROST_PULSE,
    BOMBARD_BLAST,
    TROOP_SUMMON,
    KILL_BOUNTY,
    INCOME_PAYOUT,
    WAVE_HORN,
    CASTLE_HIT,
    VICTORY_FANFARE,
    DEFEAT_DIRGE,
    PYRE_BURN,
    OVERCHARGE_CAST,
    WAR_CRY_CAST,
    BOSS_SPAWN
}

/**
 * Audio abstraction consumed by [com.example.ui.BastionViewModel] and [com.example.MainActivity]
 * so gameplay simulation and unit tests remain hardware-independent.
 */
interface BastionAudioController {
    val settings: StateFlow<AudioSettings>

    fun playSfx(effect: SoundEffect, volumeScale: Float = 1f, pitchScale: Float = 1f)
    fun setMusicMood(mood: MusicMood, ducked: Boolean = false)
    fun setMusicEnabled(enabled: Boolean)
    fun setSfxEnabled(enabled: Boolean)
    fun onAppPaused()
    fun onAppResumed()
    fun release()
}

/**
 * Safe default controller for pure JVM unit tests or headless contexts.
 */
object NoOpAudioController : BastionAudioController {
    private val _settings = MutableStateFlow(AudioSettings())
    override val settings: StateFlow<AudioSettings> = _settings.asStateFlow()

    override fun playSfx(effect: SoundEffect, volumeScale: Float, pitchScale: Float) = Unit
    override fun setMusicMood(mood: MusicMood, ducked: Boolean) = Unit
    override fun setMusicEnabled(enabled: Boolean) {
        _settings.value = _settings.value.copy(musicEnabled = enabled)
    }

    override fun setSfxEnabled(enabled: Boolean) {
        _settings.value = _settings.value.copy(sfxEnabled = enabled)
    }

    override fun onAppPaused() = Unit
    override fun onAppResumed() = Unit
    override fun release() = Unit
}
