package com.example.audio

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

/**
 * Production Android implementation of [BastionAudioController].
 *
 * Manages both:
 * 1. Procedural low-latency sound effects via [SoundPool] backed by lazily synthesized WAV files
 *    cached once in `cacheDir/sfx_bank_v2` on [Dispatchers.IO], with per-effect cooldown throttling
 *    and subtle natural pitch variation.
 * 2. Real-time procedural medieval soundtrack playback via [ProceduralMusicEngine].
 *
 * Persists user toggles in [SharedPreferences] (`"bastion_audio_prefs"`) and guards all Android
 * audio framework calls with `runCatching` so Robolectric and headless hosts never crash.
 */
class BastionAudioManager(context: Context) : BastionAudioController {

    private val appContext: Context = context.applicationContext ?: context
    private val prefs: SharedPreferences? = runCatching {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }.getOrNull()

    private val _settings = MutableStateFlow(
        AudioSettings(
            musicEnabled = runCatching { prefs?.getBoolean(KEY_MUSIC_ENABLED, true) }.getOrNull() ?: true,
            sfxEnabled = runCatching { prefs?.getBoolean(KEY_SFX_ENABLED, true) }.getOrNull() ?: true
        )
    )
    override val settings: StateFlow<AudioSettings> = _settings.asStateFlow()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val musicEngine = ProceduralMusicEngine()

    private val released = AtomicBoolean(false)
    private val appPaused = AtomicBoolean(false)
    private val sfxLoadInitiated = AtomicBoolean(false)

    @Volatile
    private var soundPool: SoundPool? = null
    private val soundIds = ConcurrentHashMap<SoundEffect, Int>()
    private val loadedSampleIds = ConcurrentHashMap.newKeySet<Int>()

    private val throttleLock = Any()
    private val lastPlayedMs = LongArray(SoundEffect.entries.size) { Long.MIN_VALUE }

    init {
        musicEngine.setEnabled(_settings.value.musicEnabled)
        if (_settings.value.sfxEnabled) {
            ensureSfxBankLoaded()
        }
    }

    override fun playSfx(effect: SoundEffect, volumeScale: Float, pitchScale: Float) {
        if (released.get() || appPaused.get() || !_settings.value.sfxEnabled) return
        ensureSfxBankLoaded()

        val nowMs = System.nanoTime() / 1_000_000L
        val cooldown = cooldownMsFor(effect)
        synchronized(throttleLock) {
            val idx = effect.ordinal
            val previous = lastPlayedMs[idx]
            if (previous != Long.MIN_VALUE && (nowMs - previous) < cooldown) {
                return
            }
            lastPlayedMs[idx] = nowMs
        }

        val pool = soundPool ?: return
        val sampleId = soundIds[effect] ?: return
        if (!loadedSampleIds.contains(sampleId)) return

        val volume = (baseVolumeFor(effect) * volumeScale).coerceIn(0f, 1f)
        if (volume <= 0f) return

        val jitterSpan = pitchJitterFor(effect)
        val jitter = if (jitterSpan > 0f) {
            1f + ((Random.nextFloat() * 2f) - 1f) * jitterSpan
        } else {
            1f
        }
        val rate = (pitchScale * jitter).coerceIn(0.5f, 2.0f)

        runCatching {
            pool.play(sampleId, volume, volume, priorityFor(effect), 0, rate)
        }
    }

    override fun setMusicMood(mood: MusicMood, ducked: Boolean) {
        if (released.get()) return
        musicEngine.setMood(mood, ducked)
    }

    override fun setMusicEnabled(enabled: Boolean) {
        _settings.update { it.copy(musicEnabled = enabled) }
        runCatching {
            prefs?.edit()?.putBoolean(KEY_MUSIC_ENABLED, enabled)?.apply()
        }
        if (!released.get()) {
            musicEngine.setEnabled(enabled)
        }
    }

    override fun setSfxEnabled(enabled: Boolean) {
        _settings.update { it.copy(sfxEnabled = enabled) }
        runCatching {
            prefs?.edit()?.putBoolean(KEY_SFX_ENABLED, enabled)?.apply()
        }
        if (enabled && !released.get()) {
            ensureSfxBankLoaded()
        }
    }

    override fun onAppPaused() {
        appPaused.set(true)
        if (!released.get()) {
            musicEngine.onAppPaused()
            runCatching { soundPool?.autoPause() }
        }
    }

    override fun onAppResumed() {
        appPaused.set(false)
        if (!released.get()) {
            musicEngine.onAppResumed()
            runCatching { soundPool?.autoResume() }
        }
    }

    override fun release() {
        if (!released.compareAndSet(false, true)) return
        ioScope.cancel()
        musicEngine.release()
        val pool = soundPool
        soundPool = null
        soundIds.clear()
        loadedSampleIds.clear()
        runCatching { pool?.release() }
    }

    private fun ensureSfxBankLoaded() {
        if (released.get() || !sfxLoadInitiated.compareAndSet(false, true)) return

        ioScope.launch {
            val pool = createSoundPool() ?: return@launch
            if (released.get()) {
                runCatching { pool.release() }
                return@launch
            }
            soundPool = pool

            val bankDir = resolveCacheBankDir() ?: return@launch
            for (effect in SoundEffect.entries) {
                if (!isActive || released.get()) break
                val wavFile = ensureWavCached(bankDir, effect) ?: continue
                if (!isActive || released.get()) break

                val sampleId = runCatching {
                    pool.load(wavFile.absolutePath, 1)
                }.getOrDefault(0)
                if (sampleId > 0) {
                    soundIds[effect] = sampleId
                }
            }
        }
    }

    private fun createSoundPool(): SoundPool? = runCatching {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        SoundPool.Builder()
            .setMaxStreams(MAX_SFX_STREAMS)
            .setAudioAttributes(attributes)
            .build()
            .apply {
                setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0 && !released.get()) {
                        loadedSampleIds.add(sampleId)
                    }
                }
            }
    }.getOrNull()

    private fun resolveCacheBankDir(): File? = runCatching {
        val base = appContext.cacheDir ?: return@runCatching null
        val dir = File(base, SFX_CACHE_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        dir
    }.getOrNull()

    private fun ensureWavCached(bankDir: File, effect: SoundEffect): File? = runCatching {
        val fileName = "${effect.name.lowercase(Locale.US)}.wav"
        val target = File(bankDir, fileName)
        if (target.exists() && target.length() > WAV_HEADER_BYTES) {
            return@runCatching target
        }

        val wavBytes = SoundBankGenerator.generateWav(effect)
        val tempFile = File(bankDir, "$fileName.tmp")
        tempFile.writeBytes(wavBytes)
        if (!tempFile.renameTo(target)) {
            target.writeBytes(wavBytes)
            tempFile.delete()
        }
        target
    }.getOrNull()

    private fun cooldownMsFor(effect: SoundEffect): Long = when (effect) {
        SoundEffect.UI_CLICK -> 40L
        SoundEffect.TOWER_BUILD -> 90L
        SoundEffect.TOWER_UPGRADE -> 120L
        SoundEffect.TOWER_SELL -> 100L
        SoundEffect.ARROW_FIRE -> 85L
        SoundEffect.ARCANE_ZAP -> 110L
        SoundEffect.FROST_PULSE -> 160L
        SoundEffect.BOMBARD_BLAST -> 140L
        SoundEffect.PYRE_BURN -> 150L
        SoundEffect.TROOP_SUMMON -> 100L
        SoundEffect.KILL_BOUNTY -> 75L
        SoundEffect.INCOME_PAYOUT -> 250L
        SoundEffect.WAVE_HORN -> 400L
        SoundEffect.CASTLE_HIT -> 180L
        SoundEffect.VICTORY_FANFARE -> 600L
        SoundEffect.DEFEAT_DIRGE -> 600L
        SoundEffect.OVERCHARGE_CAST -> 500L
        SoundEffect.WAR_CRY_CAST -> 500L
        SoundEffect.BOSS_SPAWN -> 700L
    }

    private fun pitchJitterFor(effect: SoundEffect): Float = when (effect) {
        SoundEffect.ARROW_FIRE,
        SoundEffect.ARCANE_ZAP,
        SoundEffect.FROST_PULSE,
        SoundEffect.BOMBARD_BLAST,
        SoundEffect.PYRE_BURN,
        SoundEffect.KILL_BOUNTY,
        SoundEffect.TOWER_SELL,
        SoundEffect.CASTLE_HIT,
        SoundEffect.TROOP_SUMMON -> COMBAT_PITCH_JITTER
        SoundEffect.UI_CLICK -> UI_PITCH_JITTER
        // Preserve musical pitch accuracy on harmonic fanfares, horns, powers, boss stings, and chimes
        SoundEffect.TOWER_BUILD,
        SoundEffect.TOWER_UPGRADE,
        SoundEffect.INCOME_PAYOUT,
        SoundEffect.WAVE_HORN,
        SoundEffect.VICTORY_FANFARE,
        SoundEffect.DEFEAT_DIRGE,
        SoundEffect.OVERCHARGE_CAST,
        SoundEffect.WAR_CRY_CAST,
        SoundEffect.BOSS_SPAWN -> 0f
    }

    private fun baseVolumeFor(effect: SoundEffect): Float = when (effect) {
        SoundEffect.UI_CLICK -> 0.55f
        SoundEffect.KILL_BOUNTY -> 0.58f
        SoundEffect.ARROW_FIRE -> 0.62f
        SoundEffect.ARCANE_ZAP -> 0.68f
        SoundEffect.FROST_PULSE -> 0.72f
        SoundEffect.TOWER_SELL -> 0.74f
        SoundEffect.INCOME_PAYOUT -> 0.76f
        SoundEffect.PYRE_BURN -> 0.78f
        SoundEffect.TOWER_BUILD -> 0.82f
        SoundEffect.TROOP_SUMMON -> 0.82f
        SoundEffect.TOWER_UPGRADE -> 0.85f
        SoundEffect.BOMBARD_BLAST -> 0.86f
        SoundEffect.CASTLE_HIT -> 0.90f
        SoundEffect.WAVE_HORN -> 0.92f
        SoundEffect.OVERCHARGE_CAST -> 0.92f
        SoundEffect.DEFEAT_DIRGE -> 0.92f
        SoundEffect.WAR_CRY_CAST -> 0.94f
        SoundEffect.VICTORY_FANFARE -> 0.95f
        SoundEffect.BOSS_SPAWN -> 0.95f
    }

    private fun priorityFor(effect: SoundEffect): Int = when (effect) {
        SoundEffect.VICTORY_FANFARE,
        SoundEffect.DEFEAT_DIRGE,
        SoundEffect.WAVE_HORN,
        SoundEffect.CASTLE_HIT,
        SoundEffect.OVERCHARGE_CAST,
        SoundEffect.WAR_CRY_CAST,
        SoundEffect.BOSS_SPAWN -> 3
        SoundEffect.TOWER_BUILD,
        SoundEffect.TOWER_UPGRADE,
        SoundEffect.TOWER_SELL,
        SoundEffect.TROOP_SUMMON,
        SoundEffect.INCOME_PAYOUT -> 2
        else -> 1
    }

    companion object {
        private const val PREFS_NAME = "bastion_audio_prefs"
        private const val KEY_MUSIC_ENABLED = "music_enabled"
        private const val KEY_SFX_ENABLED = "sfx_enabled"
        private const val SFX_CACHE_DIR = "sfx_bank_v2"
        private const val MAX_SFX_STREAMS = 10
        private const val WAV_HEADER_BYTES = 44L
        private const val COMBAT_PITCH_JITTER = 0.04f // +/- 4%
        private const val UI_PITCH_JITTER = 0.02f // +/- 2%
    }
}
