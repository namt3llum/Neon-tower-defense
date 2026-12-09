package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure-Kotlin, low-CPU procedural medieval tabletop soundtrack synthesizer operating at
 * 22,050 Hz mono 16-bit PCM.
 *
 * Composes continuous 16-bar D Dorian arrangements across [MusicMood.WAR_ROOM],
 * [MusicMood.BATTLE_CALM], and [MusicMood.BATTLE_INTENSE], with smooth per-sample volume
 * slewing, click-free voice stealing, Chebyshev harmonic oscillators, and soft `tanh` limiting.
 */
class MusicSynthesizer(
    val sampleRate: Int = SoundBankGenerator.SAMPLE_RATE
) {
    private val twoPiOverSr = (2.0 * PI) / sampleRate
    private val gainSlewPerSample = 1.0 / (sampleRate * 0.035) // ~35ms full-scale fade
    private val maxPcm = 28_834 // floor(32767 * 0.88)

    private var activeMood: MusicMood = MusicMood.SILENT
    private var smoothedGain: Double = 0.0

    // Sequencer state (16 bars * 16 sixteenth-note steps = 256 steps per full loop)
    private var stepAccumulator: Double = 0.0
    private var currentStep: Int = -1

    // Master DC blocker & warm tone filter
    private var dcPrevIn: Double = 0.0
    private var dcPrevOut: Double = 0.0
    private var padLpState: Double = 0.0
    private var bassLpState: Double = 0.0
    private var brassLpState: Double = 0.0
    private var shakerHpPrevIn: Double = 0.0
    private var shakerHpPrevOut: Double = 0.0
    private var lfoPhase: Double = 0.0

    // Deterministic lightweight noise for drum skin & shaker sheen
    private var noiseState: Long = 0x51A7_9023_F11D_3B85L

    // Polyphonic voice pools
    private val padVoices = Array(4) { PadVoice() }
    private val pluckVoices = Array(4) { PluckVoice() }
    private var nextPluckSlot = 0
    private val bassVoices = Array(2) { BassVoice() }
    private var nextBassSlot = 0
    private val brassVoices = Array(4) { BrassVoice() }
    private var nextBrassSlot = 0
    private val drumVoices = Array(2) { DrumVoice() }
    private var nextDrumSlot = 0
    private val shakerVoice = ShakerVoice()

    /** Returns true while master gain is still non-zero (e.g., finishing a fade-out). */
    fun isAudible(): Boolean = smoothedGain > 1e-5

    /**
     * Synthesizes [out.size] mono 16-bit PCM samples for the given [mood] and target [gain] (`0f..1f`).
     * Volume changes and transitions to [MusicMood.SILENT] are smoothly ramped per sample to prevent clicks.
     */
    fun renderFrame(out: ShortArray, mood: MusicMood, gain: Float = 1f) {
        val clampedGain = gain.coerceIn(0f, 1f).toDouble()
        val targetGain = if (mood == MusicMood.SILENT) 0.0 else clampedGain

        // Fast-path exact silence when already faded out
        if (targetGain <= 1e-6 && smoothedGain <= 1e-6) {
            smoothedGain = 0.0
            activeMood = MusicMood.SILENT
            out.fill(0)
            return
        }

        if (mood != MusicMood.SILENT && mood != activeMood) {
            val wasSilent = activeMood == MusicMood.SILENT
            activeMood = mood
            if (wasSilent) {
                // Start cleanly on bar 0 beat 0 on fresh entry from silence
                currentStep = -1
                stepAccumulator = 0.0
            } else {
                // Preserve bar alignment on mid-match mood escalation so transitions feel seamless
                val bar = ((currentStep.coerceAtLeast(0)) / 16) % 16
                currentStep = bar * 16 - 1
                stepAccumulator = 0.0
            }
        }

        val renderMood = if (activeMood != MusicMood.SILENT) activeMood else mood
        val bpm = bpmForMood(renderMood)
        val stepsPerSample = (bpm / 60.0) * 4.0 / sampleRate
        val padLpAlpha = onePoleAlpha(if (renderMood == MusicMood.WAR_ROOM) 780.0 else 1150.0)
        val bassLpAlpha = onePoleAlpha(if (renderMood == MusicMood.BATTLE_INTENSE) 520.0 else 420.0)
        val brassLpAlpha = onePoleAlpha(if (renderMood == MusicMood.BATTLE_INTENSE) 3000.0 else 2250.0)

        for (i in out.indices) {
            // Smooth per-sample gain slewing (click-free fade-in, fade-out, and pause ducking)
            if (smoothedGain < targetGain) {
                smoothedGain = min(targetGain, smoothedGain + gainSlewPerSample)
            } else if (smoothedGain > targetGain) {
                smoothedGain = max(targetGain, smoothedGain - gainSlewPerSample)
            }

            if (smoothedGain <= 1e-6 && targetGain <= 1e-6) {
                smoothedGain = 0.0
                out[i] = 0
                continue
            }

            // Advance 16th-note sequencer grid (triggering step 0 immediately on first sample)
            if (currentStep < 0) {
                currentStep = 0
                stepAccumulator = 0.0
                triggerStep(renderMood, 0)
            } else {
                stepAccumulator += stepsPerSample
                if (stepAccumulator >= 1.0) {
                    stepAccumulator -= 1.0
                    currentStep = (currentStep + 1) % TOTAL_STEPS
                    triggerStep(renderMood, currentStep)
                }
            }

            // Slow LFO for subtle warm ensemble breathing on the pad
            lfoPhase += twoPiOverSr * 0.28
            if (lfoPhase > TWO_PI) lfoPhase -= TWO_PI
            val padDetune = 1.0 + 0.0014 * sin(lfoPhase)

            // 1. Warm string/organ pad
            var padSum = 0.0
            for (v in padVoices) {
                padSum += v.nextSample(twoPiOverSr, padDetune)
            }
            padLpState += padLpAlpha * (padSum - padLpState)

            // 2. Harp / lute plucked arpeggio
            var pluckSum = 0.0
            for (v in pluckVoices) {
                pluckSum += v.nextSample(twoPiOverSr)
            }

            // 3. Marched cello / bassline
            var bassSum = 0.0
            for (v in bassVoices) {
                bassSum += v.nextSample(twoPiOverSr)
            }
            bassLpState += bassLpAlpha * (bassSum - bassLpState)

            // 4. Noble brass lead & harmony
            var brassSum = 0.0
            for (v in brassVoices) {
                brassSum += v.nextSample(twoPiOverSr, sampleRate)
            }
            brassLpState += brassLpAlpha * (brassSum - brassLpState)

            // 5. Bodhrán / war drum + delicate frame-drum rim/shaker
            val white = nextNoise()
            var drumSum = 0.0
            for (v in drumVoices) {
                drumSum += v.nextSample(twoPiOverSr, white)
            }
            val hpNoise = white - shakerHpPrevIn + 0.82 * shakerHpPrevOut
            shakerHpPrevIn = white
            shakerHpPrevOut = hpNoise
            val shaker = shakerVoice.nextSample(hpNoise)

            val rawMix = padLpState * 0.34 +
                pluckSum * 0.34 +
                bassLpState * 0.38 +
                brassLpState * 0.34 +
                drumSum * 0.42 +
                shaker * 0.14

            // Gentle DC blocker
            val dcBlocked = rawMix - dcPrevIn + 0.995 * dcPrevOut
            dcPrevIn = rawMix
            dcPrevOut = dcBlocked

            // Soft analog-style saturation & safe peak headroom (<= 0.85)
            val shaped = tanh(dcBlocked * 1.15) * 0.84 * smoothedGain
            val pcm = (shaped * Short.MAX_VALUE).roundToInt().coerceIn(-maxPcm, maxPcm)
            out[i] = pcm.toShort()
        }
    }

    // -------------------------------------------------------------------------
    // Musical Arrangement Sequencer (16 Bars in D Dorian)
    // -------------------------------------------------------------------------

    private fun triggerStep(mood: MusicMood, step: Int) {
        val bar = (step / 16) % 16
        val beatStep = step % 16
        when (mood) {
            MusicMood.WAR_ROOM -> triggerWarRoomStep(bar, beatStep)
            MusicMood.BATTLE_CALM -> triggerBattleCalmStep(bar, beatStep)
            MusicMood.BATTLE_INTENSE -> triggerBattleIntenseStep(bar, beatStep)
            MusicMood.SILENT -> Unit
        }
    }

    /** WAR_ROOM (~90 BPM): lush D Dorian fifth pad, gentle harp/lute arpeggio, soft heartbeat bodhrán. */
    private fun triggerWarRoomStep(bar: Int, beatStep: Int) {
        val chord = WAR_ROOM_CHORDS[bar]

        // Update warm sustained fifth pad on bar boundaries
        if (beatStep == 0) {
            val padAmps = doubleArrayOf(0.42, 0.36, 0.24, 0.20)
            for (k in 0..3) {
                padVoices[k].setTarget(midiToHz(chord[k]), padAmps[k])
            }
        }

        // Gentle harp/lute arpeggio pattern (8th-note grid with musical breathing rests)
        if (beatStep % 2 == 0) {
            val eighth = beatStep / 2
            val pattern = if (bar % 2 == 0) WAR_ROOM_ARP_EVEN else WAR_ROOM_ARP_ODD
            val noteOffset = pattern[eighth]
            if (noteOffset >= 0) {
                val baseMidi = chord[noteOffset % 4] + if (noteOffset >= 4) 24 else 12
                val accent = if (eighth == 0 || eighth == 4) 0.34 else 0.24
                triggerPluck(midiToHz(baseMidi), amp = accent, decayPerSec = 2.6)
            }
        }

        // Delicate high medieval lute melody notes on select bars for gentle narrative progression
        val melodyMidi = WAR_ROOM_MELODY[bar * 8 + (beatStep / 2)]
        if (beatStep % 2 == 0 && melodyMidi > 0) {
            triggerPluck(midiToHz(melodyMidi), amp = 0.30, decayPerSec = 2.1)
        }

        // Subtle soft heartbeat bodhrán pulse (beat 1 and gentle ghost on beat 3.5)
        when (beatStep) {
            0 -> triggerDrum(startHz = 84.0, endHz = 50.0, amp = 0.22, decayPerSec = 10.5, skinMix = 0.08)
            10 -> triggerDrum(startHz = 76.0, endHz = 48.0, amp = 0.13, decayPerSec = 13.0, skinMix = 0.05)
        }
    }

    /** BATTLE_CALM (~120 BPM): driving frame-drum, marched D Dorian bassline, noble brass & lute arpeggio. */
    private fun triggerBattleCalmStep(bar: Int, beatStep: Int) {
        val chord = BATTLE_CALM_CHORDS[bar]
        val bassRoot = BATTLE_CALM_BASS[bar]

        // Sustained low fifth pad for harmonic glue
        if (beatStep == 0) {
            padVoices[0].setTarget(midiToHz(chord[0]), 0.26)
            padVoices[1].setTarget(midiToHz(chord[1]), 0.22)
            padVoices[2].setTarget(midiToHz(chord[2]), 0.14)
            padVoices[3].setTarget(midiToHz(chord[3]), 0.10)
        }

        // Marched bassline (D2-D2-F2-G2-A2-G2-F2-C2 core motif + 16-bar expansion)
        when (beatStep) {
            0 -> triggerBass(midiToHz(bassRoot), amp = 0.56, durSec = 0.34)
            4 -> triggerBass(midiToHz(bassRoot), amp = 0.42, durSec = 0.22)
            6 -> triggerBass(midiToHz(bassRoot + 12), amp = 0.30, durSec = 0.16)
            8 -> triggerBass(midiToHz(bassRoot), amp = 0.52, durSec = 0.32)
            12 -> triggerBass(midiToHz(bassRoot + 7), amp = 0.40, durSec = 0.22)
            14 -> triggerBass(midiToHz(bassRoot + 5), amp = 0.30, durSec = 0.16)
        }

        // Lute counter-arpeggio on 8th notes
        if (beatStep % 2 == 0) {
            val eighth = beatStep / 2
            val idx = BATTLE_ARP_PATTERN[eighth]
            if (idx >= 0) {
                val midi = chord[idx % 4] + 12
                triggerPluck(midiToHz(midi), amp = 0.22, decayPerSec = 4.2)
            }
        }

        // Noble brass melody across full 16-bar heroic arc (8th-note resolution)
        if (beatStep % 2 == 0) {
            val slotIdx = bar * 8 + (beatStep / 2)
            val melodyMidi = BATTLE_CALM_MELODY[slotIdx]
            if (melodyMidi > 0) {
                val durSteps = BATTLE_CALM_MELODY_DUR[slotIdx]
                val durSec = durSteps * (60.0 / 120.0) * 0.5 * 0.92
                triggerBrass(midiToHz(melodyMidi), amp = 0.42, durSec = durSec, vibratoDepth = 0.0045)
            }
        }

        // Driving medieval frame-drum marching cadence + subtle rim/shaker pulse
        when (beatStep) {
            0 -> triggerDrum(startHz = 104.0, endHz = 54.0, amp = 0.48, decayPerSec = 13.0, skinMix = 0.16)
            4 -> triggerDrum(startHz = 152.0, endHz = 96.0, amp = 0.24, decayPerSec = 18.0, skinMix = 0.22)
            6 -> triggerDrum(startHz = 96.0, endHz = 52.0, amp = 0.32, decayPerSec = 15.0, skinMix = 0.12)
            8 -> triggerDrum(startHz = 102.0, endHz = 54.0, amp = 0.44, decayPerSec = 13.5, skinMix = 0.16)
            10 -> triggerDrum(startHz = 148.0, endHz = 94.0, amp = 0.20, decayPerSec = 19.0, skinMix = 0.20)
            12 -> triggerDrum(startHz = 160.0, endHz = 100.0, amp = 0.28, decayPerSec = 18.0, skinMix = 0.24)
            14 -> triggerDrum(startHz = 94.0, endHz = 52.0, amp = 0.34, decayPerSec = 15.0, skinMix = 0.14)
        }
        if (beatStep % 2 == 0) {
            val accent = if (beatStep % 4 == 2) 0.28 else 0.14
            shakerVoice.trigger(amp = accent, decayPerSec = 48.0, sr = sampleRate)
        }
    }

    /** BATTLE_INTENSE (~136 BPM): escalated double-time percussion, energetic bass ostinato, high lead + tension harmonies. */
    private fun triggerBattleIntenseStep(bar: Int, beatStep: Int) {
        val chord = BATTLE_INTENSE_CHORDS[bar]
        val bassRoot = BATTLE_INTENSE_BASS[bar]

        // Tense sustained harmony pad (including suspended / minor-6th tension in bars 12-15)
        if (beatStep == 0) {
            padVoices[0].setTarget(midiToHz(chord[0]), 0.24)
            padVoices[1].setTarget(midiToHz(chord[1]), 0.22)
            padVoices[2].setTarget(midiToHz(chord[2]), 0.16)
            padVoices[3].setTarget(midiToHz(chord[3]), 0.15)
        }

        // Energetic driving 8th-note bass ostinato with octave drive
        if (beatStep % 2 == 0) {
            val eighth = beatStep / 2
            val note = when (eighth) {
                0, 4 -> bassRoot
                1, 5 -> bassRoot + 12
                2, 6 -> bassRoot
                3 -> bassRoot + 7
                else -> if (bar % 2 == 1) bassRoot + 10 else bassRoot + 12
            }
            val accent = if (eighth % 4 == 0) 0.58 else 0.42
            triggerBass(midiToHz(note), amp = accent, durSec = 0.18)
        }

        // Urgent rapid lute ostinato on 16th-note pulse
        val arpIdx = INTENSE_ARP_PATTERN[beatStep]
        if (arpIdx >= 0) {
            val octaveLift = if (beatStep % 4 == 2) 24 else 12
            val midi = chord[arpIdx % 4] + octaveLift
            triggerPluck(midiToHz(midi), amp = 0.20, decayPerSec = 5.4)
        }

        // Dramatic high-octave brass lead + tense harmony voice underneath
        if (beatStep % 2 == 0) {
            val slotIdx = bar * 8 + (beatStep / 2)
            val leadMidi = BATTLE_INTENSE_MELODY[slotIdx]
            if (leadMidi > 0) {
                val durSteps = BATTLE_INTENSE_MELODY_DUR[slotIdx]
                val durSec = durSteps * (60.0 / 136.0) * 0.5 * 0.92
                // High octave heroic lead
                triggerBrass(midiToHz(leadMidi), amp = 0.36, durSec = durSec, vibratoDepth = 0.006)
                // Harmony voice (lower third/fifth/tension interval)
                val harmOffset = if (bar >= 12) -4 else -5
                triggerBrass(midiToHz(leadMidi + harmOffset), amp = 0.24, durSec = durSec, vibratoDepth = 0.004)
            }
        }

        // Escalated double-time war percussion
        when (beatStep) {
            0 -> triggerDrum(startHz = 114.0, endHz = 48.0, amp = 0.56, decayPerSec = 13.0, skinMix = 0.20)
            2 -> triggerDrum(startHz = 165.0, endHz = 104.0, amp = 0.24, decayPerSec = 22.0, skinMix = 0.25)
            3 -> triggerDrum(startHz = 98.0, endHz = 52.0, amp = 0.30, decayPerSec = 17.0, skinMix = 0.15)
            4 -> triggerDrum(startHz = 174.0, endHz = 106.0, amp = 0.38, decayPerSec = 19.0, skinMix = 0.28)
            6 -> triggerDrum(startHz = 108.0, endHz = 50.0, amp = 0.42, decayPerSec = 15.0, skinMix = 0.18)
            8 -> triggerDrum(startHz = 112.0, endHz = 48.0, amp = 0.52, decayPerSec = 13.5, skinMix = 0.20)
            10 -> triggerDrum(startHz = 162.0, endHz = 100.0, amp = 0.28, decayPerSec = 20.0, skinMix = 0.25)
            11 -> triggerDrum(startHz = 96.0, endHz = 52.0, amp = 0.32, decayPerSec = 17.0, skinMix = 0.16)
            12 -> triggerDrum(startHz = 178.0, endHz = 108.0, amp = 0.42, decayPerSec = 18.0, skinMix = 0.30)
            14 -> triggerDrum(startHz = 108.0, endHz = 50.0, amp = 0.44, decayPerSec = 15.0, skinMix = 0.18)
            15 -> triggerDrum(startHz = 152.0, endHz = 92.0, amp = 0.26, decayPerSec = 22.0, skinMix = 0.24)
        }
        // Double-time crisp 16th-note shaker/rim pulse
        val rimAmp = when {
            beatStep % 4 == 2 -> 0.34
            beatStep % 2 == 0 -> 0.20
            else -> 0.12
        }
        shakerVoice.trigger(amp = rimAmp, decayPerSec = 55.0, sr = sampleRate)
    }

    // -------------------------------------------------------------------------
    // Voice Trigger Helpers
    // -------------------------------------------------------------------------

    private fun triggerPluck(freqHz: Double, amp: Double, decayPerSec: Double) {
        val voice = pluckVoices[nextPluckSlot]
        nextPluckSlot = (nextPluckSlot + 1) % pluckVoices.size
        voice.trigger(freqHz, amp, decayPerSec, sampleRate)
    }

    private fun triggerBass(freqHz: Double, amp: Double, durSec: Double) {
        val voice = bassVoices[nextBassSlot]
        nextBassSlot = (nextBassSlot + 1) % bassVoices.size
        voice.trigger(freqHz, amp, durSec, sampleRate)
    }

    private fun triggerBrass(freqHz: Double, amp: Double, durSec: Double, vibratoDepth: Double) {
        val voice = brassVoices[nextBrassSlot]
        nextBrassSlot = (nextBrassSlot + 1) % brassVoices.size
        voice.trigger(freqHz, amp, durSec, vibratoDepth, sampleRate)
    }

    private fun triggerDrum(startHz: Double, endHz: Double, amp: Double, decayPerSec: Double, skinMix: Double) {
        val voice = drumVoices[nextDrumSlot]
        nextDrumSlot = (nextDrumSlot + 1) % drumVoices.size
        voice.trigger(startHz, endHz, amp, decayPerSec, skinMix, sampleRate)
    }

    private fun bpmForMood(mood: MusicMood): Double = when (mood) {
        MusicMood.WAR_ROOM -> 90.0
        MusicMood.BATTLE_CALM -> 120.0
        MusicMood.BATTLE_INTENSE -> 136.0
        MusicMood.SILENT -> 90.0
    }

    private fun onePoleAlpha(cutoffHz: Double): Double =
        1.0 - exp(-2.0 * PI * cutoffHz.coerceIn(20.0, sampleRate * 0.45) / sampleRate)

    private fun nextNoise(): Double {
        var x = noiseState
        x = x xor (x shl 13)
        x = x xor (x ushr 7)
        x = x xor (x shl 17)
        noiseState = x
        val unit = ((x ushr 11).toDouble()) * (1.0 / (1L shl 53).toDouble())
        return unit * 2.0 - 1.0
    }

    // -------------------------------------------------------------------------
    // Low-CPU Click-Free Voice Classes (Chebyshev Harmonics)
    // -------------------------------------------------------------------------

    private class PadVoice {
        private var phase: Double = 0.0
        private var freq: Double = 73.416
        private var targetFreq: Double = 73.416
        private var amp: Double = 0.0
        private var targetAmp: Double = 0.0

        fun setTarget(freqHz: Double, ampLevel: Double) {
            if (amp <= 1e-5) {
                freq = freqHz
            }
            targetFreq = freqHz
            targetAmp = ampLevel
        }

        fun nextSample(twoPiOverSr: Double, detune: Double): Double {
            freq += (targetFreq - freq) * 0.0035
            amp += (targetAmp - amp) * 0.0018
            if (amp <= 1e-6) return 0.0

            phase += twoPiOverSr * freq * detune
            if (phase > TWO_PI) phase -= TWO_PI
            val s = sin(phase)
            val c = cos(phase)
            val s2 = 2.0 * s * c
            val s3 = s * (3.0 - 4.0 * s * s)
            val s4 = 4.0 * s * c * (1.0 - 2.0 * s * s)
            return (0.60 * s + 0.25 * s2 + 0.11 * s3 + 0.04 * s4) * amp
        }
    }

    private class PluckVoice {
        private var phase: Double = 0.0
        private var freq: Double = 293.665
        private var amp: Double = 0.0
        private var env: Double = 0.0
        private var attackStep: Double = 0.0
        private var decayMult: Double = 0.999
        private var inAttack: Boolean = false
        private var residual: Double = 0.0
        private var lastOut: Double = 0.0

        fun trigger(freqHz: Double, ampLevel: Double, decayPerSec: Double, sr: Int) {
            // Smoothly fade out any tiny residual from previous note so voice stealing never clicks
            residual += lastOut
            freq = freqHz
            amp = ampLevel
            phase = 0.0
            env = 0.0
            inAttack = true
            attackStep = 1.0 / (sr * 0.0045) // 4.5ms smooth pluck attack
            decayMult = exp(-decayPerSec / sr)
        }

        fun nextSample(twoPiOverSr: Double): Double {
            residual *= 0.92
            if (env <= 1e-5 && !inAttack) {
                lastOut = residual
                return residual
            }
            if (inAttack) {
                env += attackStep
                if (env >= 1.0) {
                    env = 1.0
                    inAttack = false
                }
            } else {
                env *= decayMult
            }

            phase += twoPiOverSr * freq
            if (phase > TWO_PI) phase -= TWO_PI
            val s = sin(phase)
            val c = cos(phase)
            val s2 = 2.0 * s * c
            val s3 = s * (3.0 - 4.0 * s * s)
            // Brighter harmonics decay faster than fundamental — warm medieval harp/lute color
            val e2 = env * env
            val e3 = e2 * env
            val tone = 0.62 * s * env + 0.26 * s2 * e2 + 0.12 * s3 * e3
            val out = tone * amp + residual
            lastOut = out
            return out
        }
    }

    private class BassVoice {
        private var phase: Double = 0.0
        private var freq: Double = 73.416
        private var amp: Double = 0.0
        private var env: Double = 0.0
        private var samplesRemaining: Int = 0
        private var attackStep: Double = 0.0
        private var releaseMult: Double = 0.998
        private var inAttack: Boolean = false
        private var residual: Double = 0.0
        private var lastOut: Double = 0.0

        fun trigger(freqHz: Double, ampLevel: Double, durSec: Double, sr: Int) {
            residual += lastOut
            freq = freqHz
            amp = ampLevel
            phase = 0.0
            env = 0.0
            inAttack = true
            attackStep = 1.0 / (sr * 0.009) // 9ms warm bowed attack
            samplesRemaining = (durSec * sr).roundToInt().coerceAtLeast(1)
            releaseMult = exp(-14.0 / sr)
        }

        fun nextSample(twoPiOverSr: Double): Double {
            residual *= 0.92
            if (env <= 1e-5 && !inAttack) {
                lastOut = residual
                return residual
            }
            if (inAttack) {
                env += attackStep
                if (env >= 1.0) {
                    env = 1.0
                    inAttack = false
                }
            } else if (samplesRemaining > 0) {
                samplesRemaining--
                env *= 0.99992 // subtle natural hold taper
            } else {
                env *= releaseMult
            }

            phase += twoPiOverSr * freq
            if (phase > TWO_PI) phase -= TWO_PI
            val s = sin(phase)
            val c = cos(phase)
            val s2 = 2.0 * s * c
            val s3 = s * (3.0 - 4.0 * s * s)
            val out = (0.56 * s + 0.30 * s2 + 0.14 * s3) * env * amp + residual
            lastOut = out
            return out
        }
    }

    private class BrassVoice {
        private var phase: Double = 0.0
        private var vibPhase: Double = 0.0
        private var freq: Double = 293.665
        private var amp: Double = 0.0
        private var vibDepth: Double = 0.004
        private var env: Double = 0.0
        private var ageSamples: Int = 0
        private var holdSamples: Int = 0
        private var attackStep: Double = 0.0
        private var releaseMult: Double = 0.998
        private var inAttack: Boolean = false
        private var residual: Double = 0.0
        private var lastOut: Double = 0.0

        fun trigger(freqHz: Double, ampLevel: Double, durSec: Double, vibratoDepth: Double, sr: Int) {
            residual += lastOut
            freq = freqHz
            amp = ampLevel
            vibDepth = vibratoDepth
            phase = 0.0
            vibPhase = 0.0
            env = 0.0
            ageSamples = 0
            inAttack = true
            attackStep = 1.0 / (sr * 0.024) // 24ms noble brass attack
            holdSamples = (max(0.04, durSec - 0.065) * sr).roundToInt()
            releaseMult = exp(-12.5 / sr)
        }

        fun nextSample(twoPiOverSr: Double, sr: Int): Double {
            residual *= 0.93
            if (env <= 1e-5 && !inAttack) {
                lastOut = residual
                return residual
            }
            ageSamples++
            if (inAttack) {
                env += attackStep
                if (env >= 1.0) {
                    env = 1.0
                    inAttack = false
                }
            } else if (holdSamples > 0) {
                holdSamples--
                env *= 0.99994
            } else {
                env *= releaseMult
            }

            vibPhase += twoPiOverSr * 5.1
            if (vibPhase > TWO_PI) vibPhase -= TWO_PI
            val vibRamp = min(1.0, ageSamples.toDouble() / (sr * 0.16))
            val instFreq = freq * (1.0 + vibDepth * vibRamp * sin(vibPhase))

            phase += twoPiOverSr * instFreq
            if (phase > TWO_PI) phase -= TWO_PI
            val s = sin(phase)
            val c = cos(phase)
            val s2 = 2.0 * s * c
            val s3 = s * (3.0 - 4.0 * s * s)
            val s4 = 4.0 * s * c * (1.0 - 2.0 * s * s)

            val bright = env * env
            val tone = 0.52 * s + 0.28 * s2 * (0.4 + 0.6 * bright) + 0.14 * s3 * bright + 0.06 * s4 * bright
            val out = tone * env * amp + residual
            lastOut = out
            return out
        }
    }

    private class DrumVoice {
        private var phase: Double = 0.0
        private var startHz: Double = 100.0
        private var endHz: Double = 52.0
        private var pitchEnv: Double = 0.0
        private var pitchDecay: Double = 0.99
        private var amp: Double = 0.0
        private var env: Double = 0.0
        private var attackStep: Double = 0.0
        private var decayMult: Double = 0.998
        private var skinMix: Double = 0.15
        private var skinEnv: Double = 0.0
        private var skinDecay: Double = 0.98
        private var skinLp: Double = 0.0
        private var inAttack: Boolean = false
        private var residual: Double = 0.0
        private var lastOut: Double = 0.0

        fun trigger(startFreq: Double, endFreq: Double, ampLevel: Double, decayPerSec: Double, skin: Double, sr: Int) {
            residual += lastOut
            startHz = startFreq
            endHz = endFreq
            amp = ampLevel
            skinMix = skin
            phase = 0.0
            env = 0.0
            pitchEnv = 1.0
            skinEnv = 1.0
            inAttack = true
            attackStep = 1.0 / (sr * 0.0022)
            decayMult = exp(-decayPerSec / sr)
            pitchDecay = exp(-42.0 / sr)
            skinDecay = exp(-70.0 / sr)
        }

        fun nextSample(twoPiOverSr: Double, whiteNoise: Double): Double {
            residual *= 0.90
            if (env <= 1e-5 && !inAttack) {
                lastOut = residual
                return residual
            }
            if (inAttack) {
                env += attackStep
                if (env >= 1.0) {
                    env = 1.0
                    inAttack = false
                }
            } else {
                env *= decayMult
            }
            pitchEnv *= pitchDecay
            skinEnv *= skinDecay

            val instFreq = endHz + (startHz - endHz) * pitchEnv
            phase += twoPiOverSr * instFreq
            if (phase > TWO_PI) phase -= TWO_PI

            skinLp += 0.16 * (whiteNoise - skinLp)
            val body = sin(phase) * env + skinLp * skinEnv * skinMix
            val out = body * amp + residual
            lastOut = out
            return out
        }
    }

    private class ShakerVoice {
        private var env: Double = 0.0
        private var decayMult: Double = 0.995
        private var lp: Double = 0.0

        fun trigger(amp: Double, decayPerSec: Double, sr: Int = SoundBankGenerator.SAMPLE_RATE) {
            env = max(env, amp)
            decayMult = exp(-decayPerSec / sr)
        }

        fun nextSample(hpNoise: Double): Double {
            if (env <= 1e-5) return 0.0
            env *= decayMult
            lp += 0.38 * (hpNoise - lp)
            return lp * env
        }
    }

    companion object {
        private const val TWO_PI = 2.0 * PI
        private const val TOTAL_STEPS = 256 // 16 bars * 16 sixteenth-note steps

        private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69.0) / 12.0)

        // D Dorian MIDI note helpers
        private const val C2 = 36
        private const val D2 = 38
        private const val F2 = 41
        private const val G2 = 43
        private const val A2 = 45
        private const val BB2 = 46
        private const val C3 = 48
        private const val D3 = 50
        private const val E3 = 52
        private const val F3 = 53
        private const val G3 = 55
        private const val A3 = 57
        private const val BB3 = 58
        private const val B3 = 59
        private const val C4 = 60
        private const val D4 = 62
        private const val E4 = 64
        private const val F4 = 65
        private const val G4 = 67
        private const val A4 = 69
        private const val B4 = 71
        private const val C5 = 72
        private const val D5 = 74
        private const val E5 = 76
        private const val F5 = 77
        private const val G5 = 79
        private const val A5 = 81
        private const val BB5 = 82
        private const val B5 = 83
        private const val C6 = 84
        private const val D6 = 86

        // 16-bar WAR_ROOM lush D Dorian chord voicings (anchored by D2/A2/F3/C3)
        private val WAR_ROOM_CHORDS = arrayOf(
            intArrayOf(D2, A2, F3, C3),
            intArrayOf(D2, A2, G3, C3),
            intArrayOf(D2, A2, F3, E3),
            intArrayOf(A2, E3, G3, C4),
            intArrayOf(G2, D3, F3, A3),
            intArrayOf(D2, A2, F3, C3),
            intArrayOf(C3, G3, E3, C4),
            intArrayOf(A2, E3, D3, A3),
            intArrayOf(D2, A2, F3, C3),
            intArrayOf(F2, C3, A3, E3),
            intArrayOf(G2, D3, B3, G3),
            intArrayOf(D2, A2, F3, C3),
            intArrayOf(C3, G3, E3, B3),
            intArrayOf(G2, D3, B3, F3),
            intArrayOf(A2, E3, C4, G3),
            intArrayOf(D2, A2, F3, C3)
        )

        private val WAR_ROOM_ARP_EVEN = intArrayOf(0, 1, 2, -1, 3, 2, 1, -1)
        private val WAR_ROOM_ARP_ODD = intArrayOf(0, 2, 3, 1, -1, 2, 3, -1)

        // 16 bars * 8 eighth-note slots = 128 lyrical harp notes in WAR_ROOM (0 = rest)
        private val WAR_ROOM_MELODY = intArrayOf(
            // Bars 1-4
            0, 0, A4, 0, F4, 0, G4, 0,
            A4, 0, 0, G4, F4, 0, E4, 0,
            D4, 0, 0, E4, F4, 0, A4, 0,
            G4, 0, E4, 0, 0, 0, 0, 0,
            // Bars 5-8
            0, 0, G4, 0, A4, 0, C5, 0,
            A4, 0, F4, 0, D4, 0, 0, 0,
            E4, 0, G4, 0, C5, 0, G4, 0,
            A4, 0, 0, 0, 0, 0, 0, 0,
            // Bars 9-12
            0, 0, D5, 0, C5, 0, A4, 0,
            A4, 0, G4, 0, F4, 0, E4, 0,
            G4, 0, B4, 0, A4, 0, G4, 0,
            F4, 0, E4, 0, D4, 0, 0, 0,
            // Bars 13-16
            0, 0, E4, 0, G4, 0, A4, 0,
            B4, 0, A4, 0, G4, 0, F4, 0,
            E4, 0, G4, 0, F4, 0, E4, 0,
            D4, 0, 0, 0, 0, 0, 0, 0
        )

        // 16-bar BATTLE_CALM marched bassline (first 8 bars: D2-D2-F2-G2-A2-G2-F2-C2)
        private val BATTLE_CALM_BASS = intArrayOf(
            D2, D2, F2, G2, A2, G2, F2, C2,
            D2, F2, G2, A2, F2, G2, A2, C2
        )

        private val BATTLE_CALM_CHORDS = arrayOf(
            intArrayOf(D2, A2, F3, D3),
            intArrayOf(D2, A2, F3, C3),
            intArrayOf(F2, C3, A3, F3),
            intArrayOf(G2, D3, B3, G3),
            intArrayOf(A2, E3, C4, A3),
            intArrayOf(G2, D3, B3, G3),
            intArrayOf(F2, C3, A3, F3),
            intArrayOf(C3, G3, E3, C4),
            intArrayOf(D2, A2, F3, D3),
            intArrayOf(F2, C3, A3, F3),
            intArrayOf(G2, D3, B3, G3),
            intArrayOf(A2, E3, C4, A3),
            intArrayOf(F2, C3, A3, F3),
            intArrayOf(G2, D3, B3, G3),
            intArrayOf(A2, E3, C4, G3),
            intArrayOf(C3, G3, E3, D3)
        )

        private val BATTLE_ARP_PATTERN = intArrayOf(0, 1, 2, 3, 1, 2, 3, 2)

        // 16-bar noble brass melody (128 eighth-note slots, 0 = rest/hold)
        private val BATTLE_CALM_MELODY = intArrayOf(
            // Bars 1-4 (Heroic Call)
            D4, 0, 0, F4, A4, 0, G4, 0,
            F4, 0, E4, 0, D4, 0, 0, 0,
            F4, 0, A4, 0, C5, 0, A4, 0,
            G4, 0, B4, 0, A4, 0, G4, 0,
            // Bars 5-8 (Dorian Answer)
            A4, 0, 0, G4, A4, 0, C5, 0,
            B4, 0, A4, 0, G4, 0, 0, 0,
            F4, 0, G4, 0, A4, 0, F4, 0,
            E4, 0, G4, 0, C4, 0, 0, 0,
            // Bars 9-12 (Soaring Bridge)
            D4, 0, A4, 0, D5, 0, C5, 0,
            A4, 0, 0, F4, A4, 0, C5, 0,
            B4, 0, G4, 0, B4, 0, D5, 0,
            C5, 0, A4, 0, E4, 0, 0, 0,
            // Bars 13-16 (Resolute Cadence)
            F4, 0, A4, 0, C5, 0, A4, 0,
            G4, 0, B4, 0, A4, 0, G4, 0,
            A4, 0, G4, 0, F4, 0, E4, 0,
            E4, 0, G4, 0, D4, 0, 0, 0
        )

        private val BATTLE_CALM_MELODY_DUR = intArrayOf(
            3, 0, 0, 1, 2, 0, 2, 0,
            2, 0, 2, 0, 3, 0, 0, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            3, 0, 0, 1, 2, 0, 2, 0,
            2, 0, 2, 0, 3, 0, 0, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 3, 0, 0, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            3, 0, 0, 1, 2, 0, 2, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 3, 0, 0, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 4, 0, 0, 0
        )

        // 16-bar BATTLE_INTENSE bassline & tense harmonies (Overtime / Low HP climax)
        private val BATTLE_INTENSE_BASS = intArrayOf(
            D2, D2, F2, G2, A2, G2, F2, C2,
            D2, G2, A2, C2, BB2, G2, A2, A2
        )

        private val BATTLE_INTENSE_CHORDS = arrayOf(
            intArrayOf(D2, A2, F3, D3),
            intArrayOf(D2, A2, F3, C3),
            intArrayOf(F2, C3, A3, F3),
            intArrayOf(G2, D3, B3, G3),
            intArrayOf(A2, E3, C4, A3),
            intArrayOf(G2, D3, B3, G3),
            intArrayOf(F2, C3, A3, F3),
            intArrayOf(C3, G3, E3, C4),
            intArrayOf(D2, A2, F3, D3),
            intArrayOf(G2, D3, B3, G3),
            intArrayOf(A2, E3, C4, A3),
            intArrayOf(C3, G3, E3, C4),
            // Bars 13-16: dramatic Bb / A tension turnaround
            intArrayOf(BB2, F3, D4, BB3),
            intArrayOf(G2, D3, BB3, G3),
            intArrayOf(A2, E3, D4, A3),
            intArrayOf(A2, E3, C4, G3)
        )

        private val INTENSE_ARP_PATTERN = intArrayOf(
            0, -1, 1, 2, 3, -1, 2, 1,
            0, -1, 2, 3, 1, -1, 3, 2
        )

        // High-octave dramatic brass lead for BATTLE_INTENSE (128 eighth-note slots)
        private val BATTLE_INTENSE_MELODY = intArrayOf(
            // Bars 1-4
            D5, 0, A5, 0, G5, 0, F5, 0,
            E5, 0, F5, 0, D5, 0, 0, 0,
            F5, 0, A5, 0, C6, 0, A5, 0,
            G5, 0, B5, 0, A5, 0, G5, 0,
            // Bars 5-8
            A5, 0, C6, 0, D6, 0, C6, 0,
            B5, 0, A5, 0, G5, 0, F5, 0,
            A5, 0, G5, 0, F5, 0, E5, 0,
            G5, 0, E5, 0, C5, 0, 0, 0,
            // Bars 9-12
            D5, 0, F5, 0, A5, 0, D6, 0,
            B5, 0, G5, 0, B5, 0, D6, 0,
            C6, 0, A5, 0, E5, 0, A5, 0,
            C6, 0, B5, 0, G5, 0, 0, 0,
            // Bars 13-16 (Dramatic Overtime tension)
            BB5, 0, A5, 0, G5, 0, F5, 0,
            G5, 0, A5, 0, BB5, 0, G5, 0,
            A5, 0, 0, G5, A5, 0, C6, 0,
            A5, 0, G5, 0, E5, 0, 0, 0
        )

        private val BATTLE_INTENSE_MELODY_DUR = intArrayOf(
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 3, 0, 0, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 3, 0, 0, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 3, 0, 0, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            2, 0, 2, 0, 2, 0, 2, 0,
            3, 0, 0, 1, 2, 0, 2, 0,
            2, 0, 2, 0, 3, 0, 0, 0
        )
    }
}

/**
 * Real-time background streaming engine driving [MusicSynthesizer] through Android [AudioTrack]
 * (`USAGE_GAME`, `CONTENT_TYPE_MUSIC`, `MODE_STREAM`).
 *
 * All [AudioTrack] operations are guarded in `runCatching` so Robolectric and devices without
 * audio focus remain completely crash-free. Suspends cleanly with zero CPU usage while paused,
 * muted, or set to [MusicMood.SILENT].
 */
class ProceduralMusicEngine(
    private val synthesizer: MusicSynthesizer = MusicSynthesizer()
) {
    private data class PlaybackState(
        val mood: MusicMood = MusicMood.SILENT,
        val enabled: Boolean = true,
        val ducked: Boolean = false,
        val appPaused: Boolean = false,
        val released: Boolean = false
    ) {
        val shouldPlay: Boolean
            get() = !released && enabled && !appPaused && mood != MusicMood.SILENT
    }

    private val state = MutableStateFlow(PlaybackState())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        scope.launch {
            runStreamingLoop()
        }
    }

    fun setMood(mood: MusicMood, ducked: Boolean = false) {
        state.update { it.copy(mood = mood, ducked = ducked) }
    }

    fun setEnabled(enabled: Boolean) {
        state.update { it.copy(enabled = enabled) }
    }

    fun onAppPaused() {
        state.update { it.copy(appPaused = true) }
    }

    fun onAppResumed() {
        state.update { it.copy(appPaused = false) }
    }

    fun release() {
        state.update { it.copy(released = true) }
        scope.cancel()
    }

    private suspend fun runStreamingLoop() {
        var audioTrack: AudioTrack? = null
        val frameBuffer = ShortArray(FRAME_SAMPLES)

        try {
            while (scope.isActive) {
                val activeState = state.first { it.shouldPlay || it.released }
                if (activeState.released) break

                val track = audioTrack ?: createAudioTrack()?.also { audioTrack = it }
                if (track == null) {
                    // AudioTrack unavailable (e.g. Robolectric / headless host): park until next state change
                    val snapshot = state.value
                    state.first { it != snapshot }
                    continue
                }

                val started = runCatching {
                    track.play()
                    track.playState == AudioTrack.PLAYSTATE_PLAYING
                }.getOrDefault(false)

                if (!started) {
                    runCatching { track.release() }
                    audioTrack = null
                    val snapshot = state.value
                    state.first { it != snapshot }
                    continue
                }

                // Stream frames while active OR while gracefully ramping out to silence
                var fadeOutFrames = 0
                while (scope.isActive) {
                    val current = state.value
                    if (current.released) break

                    val effectiveMood = if (current.shouldPlay) current.mood else MusicMood.SILENT
                    val targetGain = when {
                        !current.shouldPlay -> 0f
                        current.ducked -> DUCKED_GAIN
                        else -> FULL_GAIN
                    }

                    synthesizer.renderFrame(frameBuffer, effectiveMood, targetGain)

                    val written = runCatching {
                        track.write(frameBuffer, 0, frameBuffer.size, AudioTrack.WRITE_BLOCKING)
                    }.getOrDefault(-1)

                    if (written < 0) {
                        runCatching { track.release() }
                        audioTrack = null
                        break
                    } else if (written == 0) {
                        // Guard against non-blocking mocked/shadowed AudioTrack busy loops
                        delay(FRAME_DURATION_MS)
                    }

                    if (!current.shouldPlay) {
                        fadeOutFrames++
                        if (!synthesizer.isAudible() || fadeOutFrames >= MAX_FADE_OUT_FRAMES) {
                            runCatching {
                                track.pause()
                                track.flush()
                            }
                            break
                        }
                    } else {
                        fadeOutFrames = 0
                    }
                }
            }
        } catch (_: CancellationException) {
            // Expected on release()
        } finally {
            runCatching { audioTrack?.pause() }
            runCatching { audioTrack?.flush() }
            runCatching { audioTrack?.stop() }
            runCatching { audioTrack?.release() }
        }
    }

    private fun createAudioTrack(): AudioTrack? = runCatching {
        val sampleRate = synthesizer.sampleRate
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes <= 0) return@runCatching null

        val bufferSizeBytes = max(minBufBytes * 2, FRAME_SAMPLES * 2 * 4)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferSizeBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            null
        } else {
            track
        }
    }.getOrNull()

    companion object {
        private const val FRAME_SAMPLES = 1024 // ~46.4ms at 22,050 Hz
        private const val FRAME_DURATION_MS = 46L
        private const val FULL_GAIN = 1.0f
        private const val DUCKED_GAIN = 0.35f
        private const val MAX_FADE_OUT_FRAMES = 3
    }
}
