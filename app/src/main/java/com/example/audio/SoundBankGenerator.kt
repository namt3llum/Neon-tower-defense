package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure-Kotlin, deterministic procedural sound-effect synthesizer and RIFF/WAVE encoder.
 *
 * All cues are synthesized at 22,050 Hz, 16-bit signed mono PCM using ADSR envelopes,
 * harmonic additive synthesis, fractional-delay Karplus-Strong plucked strings, pitch
 * glides, and resonant low/band-pass filtered noise. Every cue is soft-clipped with
 * `tanh` and bounded below [MAX_HEADROOM] (`0.88`) to prevent harsh digital clipping.
 */
object SoundBankGenerator {
    const val SAMPLE_RATE: Int = 22_050
    const val MAX_HEADROOM: Double = 0.88

    private const val TWO_PI: Double = 2.0 * PI
    private const val MAX_PCM_AMPLITUDE: Int = 28_834 // floor(32767 * 0.88)

    // Standard equal-temperament frequencies (A4 = 440 Hz)
    private const val NOTE_D2 = 73.416
    private const val NOTE_A2 = 110.000
    private const val NOTE_D3 = 146.832
    private const val NOTE_A3 = 220.000
    private const val NOTE_BB3 = 233.082
    private const val NOTE_C4 = 261.626
    private const val NOTE_D4 = 293.665
    private const val NOTE_F4 = 349.228
    private const val NOTE_FS4 = 369.994
    private const val NOTE_A4 = 440.000
    private const val NOTE_D5 = 587.330
    private const val NOTE_FS5 = 739.989
    private const val NOTE_A5 = 880.000
    private const val NOTE_D6 = 1174.659
    private const val NOTE_E6 = 1318.510
    private const val NOTE_F6 = 1396.913
    private const val NOTE_FS6 = 1479.978

    fun generatePcm(effect: SoundEffect): ShortArray = when (effect) {
        SoundEffect.UI_CLICK -> synthesizeUiClick()
        SoundEffect.TOWER_BUILD -> synthesizeTowerBuild()
        SoundEffect.TOWER_UPGRADE -> synthesizeTowerUpgrade()
        SoundEffect.TOWER_SELL -> synthesizeTowerSell()
        SoundEffect.ARROW_FIRE -> synthesizeArrowFire()
        SoundEffect.ARCANE_ZAP -> synthesizeArcaneZap()
        SoundEffect.FROST_PULSE -> synthesizeFrostPulse()
        SoundEffect.BOMBARD_BLAST -> synthesizeBombardBlast()
        SoundEffect.TROOP_SUMMON -> synthesizeTroopSummon()
        SoundEffect.KILL_BOUNTY -> synthesizeKillBounty()
        SoundEffect.INCOME_PAYOUT -> synthesizeIncomePayout()
        SoundEffect.WAVE_HORN -> synthesizeWaveHorn()
        SoundEffect.CASTLE_HIT -> synthesizeCastleHit()
        SoundEffect.VICTORY_FANFARE -> synthesizeVictoryFanfare()
        SoundEffect.DEFEAT_DIRGE -> synthesizeDefeatDirge()
        SoundEffect.PYRE_BURN -> synthesizePyreBurn()
        SoundEffect.OVERCHARGE_CAST -> synthesizeOverchargeCast()
        SoundEffect.WAR_CRY_CAST -> synthesizeWarCryCast()
        SoundEffect.BOSS_SPAWN -> synthesizeBossSpawn()
    }

    fun generateWav(effect: SoundEffect): ByteArray = encodeWav(generatePcm(effect), SAMPLE_RATE)

    /**
     * Encodes mono 16-bit signed PCM samples into a standard 44-byte header RIFF/WAVE byte array.
     */
    fun encodeWav(samples: ShortArray, sampleRate: Int = SAMPLE_RATE): ByteArray {
        val numChannels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * numChannels * (bitsPerSample / 8)
        val blockAlign = numChannels * (bitsPerSample / 8)
        val dataSize = samples.size * 2
        val chunkSize = 36 + dataSize

        val out = ByteArray(44 + dataSize)
        // RIFF chunk descriptor
        writeAscii(out, 0, "RIFF")
        writeIntLE(out, 4, chunkSize)
        writeAscii(out, 8, "WAVE")
        // fmt sub-chunk
        writeAscii(out, 12, "fmt ")
        writeIntLE(out, 16, 16) // PCM sub-chunk size
        writeShortLE(out, 20, 1) // AudioFormat = 1 (PCM)
        writeShortLE(out, 22, numChannels)
        writeIntLE(out, 24, sampleRate)
        writeIntLE(out, 28, byteRate)
        writeShortLE(out, 32, blockAlign)
        writeShortLE(out, 34, bitsPerSample)
        // data sub-chunk
        writeAscii(out, 36, "data")
        writeIntLE(out, 40, dataSize)

        var offset = 44
        for (sample in samples) {
            val v = sample.toInt()
            out[offset] = (v and 0xFF).toByte()
            out[offset + 1] = ((v ushr 8) and 0xFF).toByte()
            offset += 2
        }
        return out
    }

    // -------------------------------------------------------------------------
    // Individual Sound Effect Synthesizers
    // -------------------------------------------------------------------------

    /** Crisp wooden/stone tap (45ms). */
    private fun synthesizeUiClick(): ShortArray {
        val buf = allocMs(45)
        val rng = DeterministicNoise(0x101A_4501L)
        val svf = StateVariableFilter(SAMPLE_RATE)
        var bodyPhase = 0.0
        var overtonePhase = 0.0

        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val bodyFreq = 310.0 + 470.0 * exp(-t * 210.0)
            bodyPhase += TWO_PI * bodyFreq / SAMPLE_RATE
            overtonePhase += TWO_PI * 1420.0 / SAMPLE_RATE

            val bodyEnv = exp(-t * 95.0) * smoothAttack(t, 0.0012)
            val overtoneEnv = exp(-t * 165.0) * smoothAttack(t, 0.0008)
            val clickEnv = exp(-t * 320.0) * smoothAttack(t, 0.0005)

            val tapNoise = svf.bandPass(rng.nextDouble(), cutoffHz = 2500.0, resonance = 1.8)
            buf[i] = 0.65 * sin(bodyPhase) * bodyEnv +
                0.28 * sin(overtonePhase) * overtoneEnv +
                0.45 * tapNoise * clickEnv
        }
        return finalizeBuffer(buf, targetPeak = 0.62, fadeInMs = 0.8, fadeOutMs = 5.0, drive = 1.05)
    }

    /** Deep stone placement thud + wooden latch + warm fifth chime (260ms). */
    private fun synthesizeTowerBuild(): ShortArray {
        val buf = allocMs(260)
        val rng = DeterministicNoise(0x202B_2602L)
        val stoneLp = OnePoleLowPass(SAMPLE_RATE)
        val latchSvf = StateVariableFilter(SAMPLE_RATE)
        var thudPhase = 0.0
        var subPhase = 0.0

        // Layer 1 & 2: Heavy stone placement thud + stone grit + wooden latch click
        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val thudFreq = 48.0 + 92.0 * exp(-t * 36.0)
            thudPhase += TWO_PI * thudFreq / SAMPLE_RATE
            subPhase += TWO_PI * (thudFreq * 2.0) / SAMPLE_RATE

            val thudEnv = smoothAttack(t, 0.0025) * exp(-t * 18.0)
            val gritEnv = smoothAttack(t, 0.002) * exp(-t * 28.0)
            val stoneGrit = stoneLp.process(rng.nextDouble(), cutoffHz = 420.0 + 480.0 * exp(-t * 20.0))

            var sample = (0.85 * sin(thudPhase) + 0.25 * sin(subPhase)) * thudEnv +
                0.35 * stoneGrit * gritEnv

            // Wooden latch click at 38ms
            val latchT = t - 0.038
            if (latchT >= 0.0) {
                val latchEnv = smoothAttack(latchT, 0.001) * exp(-latchT * 90.0)
                val knock = sin(TWO_PI * 620.0 * latchT) * 0.55 + sin(TWO_PI * 1190.0 * latchT) * 0.30
                val click = latchSvf.bandPass(rng.nextDouble(), cutoffHz = 1800.0, resonance = 1.6) * 0.45
                sample += (knock + click) * latchEnv * 0.65
            }
            buf[i] += sample
        }

        // Layer 3: Warm resonant fifth chime (D4 + A4 + soft D5)
        addPluckedString(buf, startSec = 0.062, durSec = 0.195, freqHz = NOTE_D4, amp = 0.42, damping = 0.994, seed = 0x201L)
        addPluckedString(buf, startSec = 0.078, durSec = 0.180, freqHz = NOTE_A4, amp = 0.36, damping = 0.994, seed = 0x202L)
        addWarmBell(buf, startSec = 0.088, durSec = 0.170, freqHz = NOTE_D5, amp = 0.22, decayRate = 11.0)

        return finalizeBuffer(buf, targetPeak = 0.82, fadeInMs = 1.5, fadeOutMs = 14.0, drive = 1.25)
    }

    /** Rising heroic brass/harp triad arpeggio (D5-F#5-A5-D6) + bright anvil shimmer (480ms). */
    private fun synthesizeTowerUpgrade(): ShortArray {
        val buf = allocMs(480)

        // Forging anvil strike + subtle hammer body at onset
        addMetallicClink(buf, startSec = 0.0, durSec = 0.16, baseFreqHz = 1760.0, amp = 0.32, decayRate = 22.0)
        addWarmToneBurst(buf, startSec = 0.0, durSec = 0.09, startFreq = 260.0, endFreq = 120.0, amp = 0.28)

        // Warm brass foundation underneath (D4 + A4)
        addBrassNote(buf, startSec = 0.02, durSec = 0.42, freqHz = NOTE_D4, amp = 0.26, attackSec = 0.045, vibratoHz = 5.0, vibratoDepth = 0.004)
        addBrassNote(buf, startSec = 0.08, durSec = 0.36, freqHz = NOTE_A4, amp = 0.24, attackSec = 0.040, vibratoHz = 5.2, vibratoDepth = 0.004)

        // Heroic rising harp + brass-accented D major triad arpeggio: D5 - F#5 - A5 - D6
        addPluckedString(buf, startSec = 0.005, durSec = 0.36, freqHz = NOTE_D5, amp = 0.44, damping = 0.995, seed = 0x301L)
        addPluckedString(buf, startSec = 0.075, durSec = 0.34, freqHz = NOTE_FS5, amp = 0.44, damping = 0.995, seed = 0x302L)
        addPluckedString(buf, startSec = 0.145, durSec = 0.31, freqHz = NOTE_A5, amp = 0.46, damping = 0.996, seed = 0x303L)
        addPluckedString(buf, startSec = 0.215, durSec = 0.26, freqHz = NOTE_D6, amp = 0.50, damping = 0.996, seed = 0x304L)

        // Bright anvil / golden shimmer crown on the top D6
        addWarmBell(buf, startSec = 0.215, durSec = 0.26, freqHz = NOTE_D6, amp = 0.30, decayRate = 8.5)
        addMetallicClink(buf, startSec = 0.220, durSec = 0.25, baseFreqHz = 2349.3, amp = 0.22, decayRate = 11.5)

        return finalizeBuffer(buf, targetPeak = 0.84, fadeInMs = 1.5, fadeOutMs = 20.0, drive = 1.15)
    }

    /** Triple sparkling gold coin clink cascade (320ms). */
    private fun synthesizeTowerSell(): ShortArray {
        val buf = allocMs(320)

        // Subtle tactile leather pouch bounce
        addWarmToneBurst(buf, startSec = 0.0, durSec = 0.045, startFreq = 210.0, endFreq = 115.0, amp = 0.20)

        // Triple sparkling gold coin cascade with crisp micro-bounces
        addMetallicClink(buf, startSec = 0.004, durSec = 0.15, baseFreqHz = 2480.0, amp = 0.52, decayRate = 19.0)
        addMetallicClink(buf, startSec = 0.042, durSec = 0.09, baseFreqHz = 2640.0, amp = 0.22, decayRate = 28.0)

        addMetallicClink(buf, startSec = 0.082, durSec = 0.16, baseFreqHz = 2960.0, amp = 0.56, decayRate = 18.0)
        addMetallicClink(buf, startSec = 0.125, durSec = 0.10, baseFreqHz = 3180.0, amp = 0.24, decayRate = 26.0)

        addMetallicClink(buf, startSec = 0.165, durSec = 0.15, baseFreqHz = 3520.0, amp = 0.62, decayRate = 16.0)
        addWarmBell(buf, startSec = 0.165, durSec = 0.15, freqHz = NOTE_A5, amp = 0.20, decayRate = 15.0)

        return finalizeBuffer(buf, targetPeak = 0.76, fadeInMs = 1.2, fadeOutMs = 14.0, drive = 1.08)
    }

    /** Tight bowstring twang + soft airy whoosh (110ms). */
    private fun synthesizeArrowFire(): ShortArray {
        val buf = allocMs(110)
        val rng = DeterministicNoise(0x505E_1105L)
        val svf = StateVariableFilter(SAMPLE_RATE)

        // Plucked bowstring twang via Karplus-Strong
        addPluckedString(buf, startSec = 0.0, durSec = 0.082, freqHz = 245.0, amp = 0.62, damping = 0.986, seed = 0x501L)

        var twangPhase = 0.0
        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            // Tight pitch-snapping string fundamental + wood bow grip knock
            val twangFreq = 205.0 + 75.0 * exp(-t * 75.0)
            twangPhase += TWO_PI * twangFreq / SAMPLE_RATE
            val twangEnv = smoothAttack(t, 0.0015) * exp(-t * 48.0)
            val gripKnock = sin(TWO_PI * 520.0 * t) * exp(-t * 145.0) * 0.25

            // Soft airy fletching whoosh sweeping downward 3200Hz -> 1300Hz
            val whooshT = t - 0.008
            var whoosh = 0.0
            if (whooshT >= 0.0) {
                val u = (whooshT / 0.095).coerceIn(0.0, 1.0)
                val whooshEnv = sin(PI * u).pow(1.4)
                val cutoff = 3200.0 - 1900.0 * u
                whoosh = svf.bandPass(rng.nextDouble(), cutoffHz = cutoff, resonance = 1.5) * whooshEnv * 0.72
            }

            buf[i] += 0.42 * sin(twangPhase) * twangEnv + gripKnock + whoosh
        }
        return finalizeBuffer(buf, targetPeak = 0.70, fadeInMs = 1.0, fadeOutMs = 8.0, drive = 1.15)
    }

    /** Crystalline violet harmonic sweep + high sparkle buzz (180ms). */
    private fun synthesizeArcaneZap(): ShortArray {
        val buf = allocMs(180)
        val rng = DeterministicNoise(0x606F_1806L)
        val svf = StateVariableFilter(SAMPLE_RATE)

        var carrierPhase = 0.0
        var modPhase = 0.0
        var sparklePhaseA = 0.0
        var sparklePhaseB = 0.0

        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = t / 0.180

            // Smooth downward crystalline sweep 1280Hz -> 460Hz with gentle FM shimmer
            val baseFreq = 460.0 + 820.0 * exp(-t * 16.5)
            carrierPhase += TWO_PI * baseFreq / SAMPLE_RATE
            modPhase += TWO_PI * (baseFreq * 1.5) / SAMPLE_RATE

            val fmIndex = 1.35 * exp(-t * 14.0)
            val sweepEnv = smoothAttack(t, 0.004) * exp(-t * 11.5)
            val crystal = sin(carrierPhase + fmIndex * sin(modPhase)) * 0.58 +
                sin(carrierPhase * 2.0) * 0.22 * exp(-t * 16.0)

            // High violet sparkle harmonics + soft airy electric shimmer
            val shimmerFreqA = 2350.0 + 420.0 * sin(TWO_PI * 26.0 * t)
            val shimmerFreqB = 3420.0 - 380.0 * u
            sparklePhaseA += TWO_PI * shimmerFreqA / SAMPLE_RATE
            sparklePhaseB += TWO_PI * shimmerFreqB / SAMPLE_RATE

            val sparkleEnv = smoothAttack(t, 0.008) * exp(-t * 15.0) * (0.75 + 0.25 * sin(TWO_PI * 44.0 * t))
            val buzz = svf.bandPass(rng.nextDouble(), cutoffHz = 3800.0 - 1200.0 * u, resonance = 2.0) *
                smoothAttack(t, 0.003) * exp(-t * 20.0)

            buf[i] = crystal * sweepEnv +
                (0.24 * sin(sparklePhaseA) + 0.16 * sin(sparklePhaseB)) * sparkleEnv +
                0.28 * buzz
        }
        return finalizeBuffer(buf, targetPeak = 0.74, fadeInMs = 1.5, fadeOutMs = 12.0, drive = 1.15)
    }

    /** Ethereal glacial bell chord + filtered frosty breeze sweep (320ms). */
    private fun synthesizeFrostPulse(): ShortArray {
        val buf = allocMs(320)
        val rng = DeterministicNoise(0x707A_3207L)
        val svf = StateVariableFilter(SAMPLE_RATE)

        // Ethereal icy bell chord (D5 + A5 + E6 + subtle F6 crystalline overtone)
        addGlacialBell(buf, startSec = 0.0, durSec = 0.315, freqHz = NOTE_D5, amp = 0.36, decayRate = 6.5)
        addGlacialBell(buf, startSec = 0.015, durSec = 0.300, freqHz = NOTE_A5, amp = 0.32, decayRate = 7.2)
        addGlacialBell(buf, startSec = 0.032, durSec = 0.280, freqHz = NOTE_E6, amp = 0.24, decayRate = 8.5)
        addGlacialBell(buf, startSec = 0.048, durSec = 0.260, freqHz = NOTE_F6, amp = 0.14, decayRate = 10.5)

        // Filtered frosty breeze sweep (resonant bandpass 900Hz -> 3400Hz -> 1200Hz)
        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = (t / 0.320).coerceIn(0.0, 1.0)
            val breezeEnv = sin(PI * u).pow(1.25) * (0.88 + 0.12 * sin(TWO_PI * 14.0 * t))
            val sweepHz = 900.0 + 2500.0 * sin(PI * u).pow(1.5)
            val wind = svf.bandPass(rng.nextDouble(), cutoffHz = sweepHz, resonance = 2.2)
            buf[i] += wind * breezeEnv * 0.42
        }
        return finalizeBuffer(buf, targetPeak = 0.78, fadeInMs = 3.0, fadeOutMs = 20.0, drive = 1.10)
    }

    /** Punchy sub-bass mortar boom (110Hz->38Hz pitch drop) + low-passed rumble explosion (380ms). */
    private fun synthesizeBombardBlast(): ShortArray {
        val buf = allocMs(380)
        val rng = DeterministicNoise(0x808B_3808L)
        val rumbleLp = OnePoleLowPass(SAMPLE_RATE)
        val crackSvf = StateVariableFilter(SAMPLE_RATE)

        var subPhase = 0.0
        var punchPhase = 0.0
        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE

            // Sub-bass mortar pitch drop: 110Hz -> 38Hz
            val subFreq = 38.0 + 72.0 * exp(-t * 18.0)
            subPhase += TWO_PI * subFreq / SAMPLE_RATE
            punchPhase += TWO_PI * (subFreq * 2.0) / SAMPLE_RATE

            val subEnv = smoothAttack(t, 0.0025) * exp(-t * 7.8)
            val punchEnv = smoothAttack(t, 0.0018) * exp(-t * 19.0)

            // Initial mortar powder ignition crack
            val crackEnv = smoothAttack(t, 0.001) * exp(-t * 95.0)
            val crack = crackSvf.bandPass(rng.nextDouble(), cutoffHz = 1250.0, resonance = 1.3)

            // Low-passed rolling explosion rumble sweeping 1100Hz -> 160Hz
            val rumbleCutoff = 160.0 + 940.0 * exp(-t * 9.0)
            val rumbleEnv = smoothAttack(t, 0.004) * exp(-t * 6.5)
            val rumble = rumbleLp.process(rng.nextDouble(), cutoffHz = rumbleCutoff)

            buf[i] = 0.85 * sin(subPhase) * subEnv +
                0.35 * sin(punchPhase) * punchEnv +
                0.42 * crack * crackEnv +
                0.78 * rumble * rumbleEnv
        }
        return finalizeBuffer(buf, targetPeak = 0.86, fadeInMs = 1.5, fadeOutMs = 22.0, drive = 1.45)
    }

    /** Bold war-drum hit + brisk horn fifth + crisp eco chime (240ms). */
    private fun synthesizeTroopSummon(): ShortArray {
        val buf = allocMs(240)
        val rng = DeterministicNoise(0x909C_2409L)
        val skinLp = OnePoleLowPass(SAMPLE_RATE)

        // Layer 1: Bold war-drum strike (145Hz -> 62Hz)
        var drumPhase = 0.0
        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 62.0 + 83.0 * exp(-t * 38.0)
            drumPhase += TWO_PI * freq / SAMPLE_RATE
            val env = smoothAttack(t, 0.0018) * exp(-t * 21.0)
            val skin = skinLp.process(rng.nextDouble(), cutoffHz = 520.0) * exp(-t * 58.0)
            buf[i] = (0.78 * sin(drumPhase) + 0.22 * sin(drumPhase * 2.0) * exp(-t * 35.0)) * env +
                0.32 * skin
        }

        // Layer 2: Brisk rally horn fifth (D4 + A4)
        addBrassNote(buf, startSec = 0.018, durSec = 0.190, freqHz = NOTE_D4, amp = 0.42, attackSec = 0.022, vibratoHz = 5.5, vibratoDepth = 0.004)
        addBrassNote(buf, startSec = 0.030, durSec = 0.180, freqHz = NOTE_A4, amp = 0.36, attackSec = 0.022, vibratoHz = 5.5, vibratoDepth = 0.004)

        // Layer 3: Crisp eco income chime (A5 + D6)
        addWarmBell(buf, startSec = 0.088, durSec = 0.150, freqHz = NOTE_A5, amp = 0.26, decayRate = 14.0)
        addWarmBell(buf, startSec = 0.112, durSec = 0.125, freqHz = NOTE_D6, amp = 0.30, decayRate = 15.0)

        return finalizeBuffer(buf, targetPeak = 0.82, fadeInMs = 1.5, fadeOutMs = 14.0, drive = 1.25)
    }

    /** Light bright coin clink (120ms, pleasant and non-fatiguing). */
    private fun synthesizeKillBounty(): ShortArray {
        val buf = allocMs(120)

        // Warm musical foundation + gentle bright gold clink (kept below 4.5kHz to avoid ear fatigue)
        addWarmBell(buf, startSec = 0.0, durSec = 0.115, freqHz = NOTE_A5, amp = 0.28, decayRate = 22.0)
        addMetallicClink(buf, startSec = 0.002, durSec = 0.115, baseFreqHz = 2640.0, amp = 0.48, decayRate = 25.0)
        addMetallicClink(buf, startSec = 0.028, durSec = 0.090, baseFreqHz = 3140.0, amp = 0.32, decayRate = 28.0)

        return finalizeBuffer(buf, targetPeak = 0.64, fadeInMs = 1.0, fadeOutMs = 10.0, drive = 1.05)
    }

    /** Warm royal treasury cadence + rapid coin shimmer (420ms). */
    private fun synthesizeIncomePayout(): ShortArray {
        val buf = allocMs(420)

        // Warm low harp foundation (D4) + rising royal treasury cadence (A4 -> D5 -> F#5 -> A5)
        addPluckedString(buf, startSec = 0.0, durSec = 0.40, freqHz = NOTE_D4, amp = 0.30, damping = 0.995, seed = 0xB01L)
        addPluckedString(buf, startSec = 0.005, durSec = 0.30, freqHz = NOTE_A4, amp = 0.36, damping = 0.995, seed = 0xB02L)
        addPluckedString(buf, startSec = 0.068, durSec = 0.30, freqHz = NOTE_D5, amp = 0.38, damping = 0.995, seed = 0xB03L)
        addPluckedString(buf, startSec = 0.130, durSec = 0.28, freqHz = NOTE_FS5, amp = 0.40, damping = 0.995, seed = 0xB04L)
        addWarmBell(buf, startSec = 0.192, durSec = 0.225, freqHz = NOTE_A5, amp = 0.38, decayRate = 9.5)

        // Rapid shimmering gold coin cascade
        val shimmerTimes = doubleArrayOf(0.085, 0.145, 0.205, 0.260, 0.312)
        val shimmerFreqs = doubleArrayOf(2420.0, 2740.0, 3060.0, 3380.0, 3720.0)
        val shimmerAmps = doubleArrayOf(0.18, 0.22, 0.25, 0.22, 0.16)
        for (k in shimmerTimes.indices) {
            addMetallicClink(
                buf = buf,
                startSec = shimmerTimes[k],
                durSec = 0.10,
                baseFreqHz = shimmerFreqs[k],
                amp = shimmerAmps[k],
                decayRate = 24.0
            )
        }

        return finalizeBuffer(buf, targetPeak = 0.78, fadeInMs = 2.0, fadeOutMs = 18.0, drive = 1.12)
    }

    /** Deep medieval brass warhorn fifth (D3 + A3 with gentle attack & vibrato, 780ms). */
    private fun synthesizeWaveHorn(): ShortArray {
        val buf = allocMs(780)
        val rng = DeterministicNoise(0xC0CD_780CL)
        val breathLp = OnePoleLowPass(SAMPLE_RATE)

        // Deep noble fifth (D3 + A3) with subtle warm D4 octave bloom
        addBrassNote(
            buf = buf,
            startSec = 0.0,
            durSec = 0.76,
            freqHz = NOTE_D3,
            amp = 0.62,
            attackSec = 0.105,
            vibratoHz = 5.2,
            vibratoDepth = 0.007,
            scoopCents = -45.0
        )
        addBrassNote(
            buf = buf,
            startSec = 0.025,
            durSec = 0.73,
            freqHz = NOTE_A3,
            amp = 0.48,
            attackSec = 0.115,
            vibratoHz = 5.3,
            vibratoDepth = 0.007,
            scoopCents = -35.0
        )
        addBrassNote(
            buf = buf,
            startSec = 0.060,
            durSec = 0.68,
            freqHz = NOTE_D4,
            amp = 0.20,
            attackSec = 0.140,
            vibratoHz = 5.2,
            vibratoDepth = 0.006,
            scoopCents = -20.0
        )

        // Subtle warm brass breath texture
        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = adsr(t, attack = 0.11, decay = 0.16, sustain = 0.55, release = 0.22, totalDur = 0.76)
            val breath = breathLp.process(rng.nextDouble(), cutoffHz = 560.0)
            buf[i] += breath * env * 0.09
        }

        return finalizeBuffer(buf, targetPeak = 0.85, fadeInMs = 6.0, fadeOutMs = 35.0, drive = 1.28)
    }

    /** Heavy fortress gate crunch + ominous low impact boom (360ms). */
    private fun synthesizeCastleHit(): ShortArray {
        val buf = allocMs(360)
        val rng = DeterministicNoise(0xD0DE_360DL)
        val boomLp = OnePoleLowPass(SAMPLE_RATE)
        val woodSvf = StateVariableFilter(SAMPLE_RATE)
        val splinterSvf = StateVariableFilter(SAMPLE_RATE)

        var subPhase = 0.0
        var dissonantA = 0.0
        var dissonantB = 0.0

        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE

            // Heavy ominous sub impact boom: 95Hz -> 34Hz
            val subFreq = 34.0 + 61.0 * exp(-t * 17.0)
            subPhase += TWO_PI * subFreq / SAMPLE_RATE
            dissonantA += TWO_PI * NOTE_D2 / SAMPLE_RATE
            dissonantB += TWO_PI * (NOTE_D2 * 1.06) / SAMPLE_RATE // dark minor-second bronze tremor

            val boomEnv = smoothAttack(t, 0.002) * exp(-t * 7.5)
            val tremorEnv = smoothAttack(t, 0.006) * exp(-t * 9.5)

            // Multi-burst fortress timber/stone crunch at 0ms, 28ms, 62ms
            val crunchBurst = exp(-t * 50.0) +
                0.70 * if (t >= 0.028) exp(-(t - 0.028) * 58.0) else 0.0 +
                0.48 * if (t >= 0.062) exp(-(t - 0.062) * 45.0) else 0.0

            val noise = rng.nextDouble()
            val woodBody = woodSvf.bandPass(noise, cutoffHz = 380.0, resonance = 1.7)
            val splinter = splinterSvf.bandPass(rng.nextDouble(), cutoffHz = 1150.0, resonance = 1.5)
            val debrisRumble = boomLp.process(noise, cutoffHz = 280.0 + 420.0 * exp(-t * 10.0)) * exp(-t * 7.2)

            buf[i] = 0.85 * sin(subPhase) * boomEnv +
                0.24 * (sin(dissonantA) + sin(dissonantB)) * tremorEnv +
                (0.55 * woodBody + 0.42 * splinter) * crunchBurst * smoothAttack(t, 0.001) +
                0.48 * debrisRumble
        }
        return finalizeBuffer(buf, targetPeak = 0.86, fadeInMs = 1.5, fadeOutMs = 20.0, drive = 1.48)
    }

    /** Triumphant medieval major fanfare melody (D4-A4-D5-F#5-A5, 1.3s). */
    private fun synthesizeVictoryFanfare(): ShortArray {
        val buf = allocMs(1300)

        // Heroic brass melody: D4 - A4 - D5 - F#5 - A5
        addBrassNote(buf, startSec = 0.00, durSec = 0.17, freqHz = NOTE_D4, amp = 0.46, attackSec = 0.020, vibratoHz = 5.0, vibratoDepth = 0.003)
        addBrassNote(buf, startSec = 0.15, durSec = 0.17, freqHz = NOTE_A4, amp = 0.50, attackSec = 0.020, vibratoHz = 5.0, vibratoDepth = 0.003)
        addBrassNote(buf, startSec = 0.30, durSec = 0.21, freqHz = NOTE_D5, amp = 0.54, attackSec = 0.022, vibratoHz = 5.2, vibratoDepth = 0.004)
        addBrassNote(buf, startSec = 0.48, durSec = 0.19, freqHz = NOTE_FS5, amp = 0.56, attackSec = 0.022, vibratoHz = 5.4, vibratoDepth = 0.004)
        addBrassNote(buf, startSec = 0.64, durSec = 0.63, freqHz = NOTE_A5, amp = 0.58, attackSec = 0.032, vibratoHz = 5.6, vibratoDepth = 0.007)

        // Triumphant D major brass harmony chord swelling under the final A5
        addBrassNote(buf, startSec = 0.64, durSec = 0.63, freqHz = NOTE_D3, amp = 0.34, attackSec = 0.055, vibratoHz = 4.8, vibratoDepth = 0.004)
        addBrassNote(buf, startSec = 0.64, durSec = 0.63, freqHz = NOTE_A3, amp = 0.30, attackSec = 0.055, vibratoHz = 4.8, vibratoDepth = 0.004)
        addBrassNote(buf, startSec = 0.64, durSec = 0.63, freqHz = NOTE_D4, amp = 0.28, attackSec = 0.050, vibratoHz = 5.0, vibratoDepth = 0.004)
        addBrassNote(buf, startSec = 0.64, durSec = 0.63, freqHz = NOTE_FS4, amp = 0.26, attackSec = 0.050, vibratoHz = 5.2, vibratoDepth = 0.005)

        // Celebratory harp sparkle flourish on apex
        addPluckedString(buf, startSec = 0.62, durSec = 0.55, freqHz = NOTE_D5, amp = 0.22, damping = 0.996, seed = 0xE01L)
        addPluckedString(buf, startSec = 0.66, durSec = 0.52, freqHz = NOTE_FS5, amp = 0.22, damping = 0.996, seed = 0xE02L)
        addPluckedString(buf, startSec = 0.70, durSec = 0.50, freqHz = NOTE_A5, amp = 0.24, damping = 0.996, seed = 0xE03L)
        addWarmBell(buf, startSec = 0.74, durSec = 0.52, freqHz = NOTE_D6, amp = 0.22, decayRate = 5.2)

        // Regal timpani accents on D5 and A5
        addTimpaniHit(buf, startSec = 0.30, durSec = 0.26, freqHz = NOTE_A2, amp = 0.34)
        addTimpaniHit(buf, startSec = 0.64, durSec = 0.45, freqHz = NOTE_D2, amp = 0.46)

        return finalizeBuffer(buf, targetPeak = 0.86, fadeInMs = 3.0, fadeOutMs = 45.0, drive = 1.25)
    }

    /** Dramatic minor brass/bell cadence (D4-C4-Bb3-A3, 1.2s). */
    private fun synthesizeDefeatDirge(): ShortArray {
        val buf = allocMs(1200)

        // Solemn descending minor brass melody: D4 - C4 - Bb3 - A3
        addBrassNote(buf, startSec = 0.00, durSec = 0.27, freqHz = NOTE_D4, amp = 0.48, attackSec = 0.035, vibratoHz = 4.4, vibratoDepth = 0.004)
        addBrassNote(buf, startSec = 0.24, durSec = 0.27, freqHz = NOTE_C4, amp = 0.48, attackSec = 0.035, vibratoHz = 4.4, vibratoDepth = 0.004)
        addBrassNote(buf, startSec = 0.48, durSec = 0.28, freqHz = NOTE_BB3, amp = 0.50, attackSec = 0.035, vibratoHz = 4.5, vibratoDepth = 0.005)
        addBrassNote(buf, startSec = 0.72, durSec = 0.46, freqHz = NOTE_A3, amp = 0.54, attackSec = 0.045, vibratoHz = 4.6, vibratoDepth = 0.007)

        // Dark sustained low drone underneath (D2 -> A2)
        addBrassNote(buf, startSec = 0.00, durSec = 0.72, freqHz = NOTE_D3, amp = 0.26, attackSec = 0.080, vibratoHz = 4.0, vibratoDepth = 0.003)
        addBrassNote(buf, startSec = 0.72, durSec = 0.46, freqHz = NOTE_A2, amp = 0.34, attackSec = 0.060, vibratoHz = 4.0, vibratoDepth = 0.004)

        // Deep somber cathedral bells tolling on D4 and A3
        addCathedralBell(buf, startSec = 0.00, durSec = 0.65, freqHz = NOTE_D3, amp = 0.34, decayRate = 3.6)
        addCathedralBell(buf, startSec = 0.72, durSec = 0.46, freqHz = NOTE_A2, amp = 0.38, decayRate = 3.2)

        return finalizeBuffer(buf, targetPeak = 0.84, fadeInMs = 4.0, fadeOutMs = 48.0, drive = 1.22)
    }

    /** Alchemical flame ignition whoosh + bright crackling ember burst (260ms). */
    private fun synthesizePyreBurn(): ShortArray {
        val buf = allocMs(260)
        val rng = DeterministicNoise(0xF1AE_260AL)
        val bodyLp = OnePoleLowPass(SAMPLE_RATE)
        val whooshSvf = StateVariableFilter(SAMPLE_RATE)
        val searSvf = StateVariableFilter(SAMPLE_RATE)

        var ignitePhase = 0.0
        var overtonePhase = 0.0

        // Layer 1: Alchemical ignition "fwoom" + turbulent roaring flame sweep
        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = (t / 0.260).coerceIn(0.0, 1.0)

            // Warm gas-ignition thump (195Hz -> 76Hz) for tactile impact distinct from Bombard sub-bass
            val igniteFreq = 76.0 + 119.0 * exp(-t * 34.0)
            ignitePhase += TWO_PI * igniteFreq / SAMPLE_RATE
            overtonePhase += TWO_PI * (igniteFreq * 2.0) / SAMPLE_RATE
            val igniteEnv = smoothAttack(t, 0.0025) * exp(-t * 24.0)
            val ignitePop = (0.72 * sin(ignitePhase) + 0.28 * sin(overtonePhase) * exp(-t * 32.0)) * igniteEnv

            val noiseA = rng.nextDouble()
            val noiseB = rng.nextDouble()

            // Organic flame-tongue flutter modulation
            val flutter = 0.78 + 0.14 * sin(TWO_PI * 31.0 * t) + 0.08 * sin(TWO_PI * 53.0 * t + 1.1)

            // Resonant flame whoosh sweeping briskly up on ignition (480Hz -> 1950Hz) then curling down (1950Hz -> 640Hz)
            val whooshEnv = smoothAttack(t, 0.010) * exp(-t * 7.8) * flutter
            val whooshHz = if (t < 0.048) {
                480.0 + 1470.0 * (t / 0.048)
            } else {
                640.0 + 1310.0 * exp(-(t - 0.048) * 11.5)
            }
            val flameWhoosh = whooshSvf.bandPass(noiseA, cutoffHz = whooshHz, resonance = 1.65) * whooshEnv

            // Warm roaring mid-low combustion core (920Hz -> 300Hz)
            val coreCutoff = 300.0 + 620.0 * exp(-t * 8.5)
            val coreEnv = smoothAttack(t, 0.008) * exp(-t * 9.0)
            val flameCore = bodyLp.process(noiseA, cutoffHz = coreCutoff) * coreEnv

            // Bright alchemical sear/sizzle sheen (2000Hz -> 3300Hz -> 2000Hz)
            val searEnv = smoothAttack(t, 0.014) * sin(PI * u).pow(1.1) * exp(-t * 4.5)
            val searHz = 2000.0 + 1300.0 * sin(PI * u)
            val alchemicalSear = searSvf.bandPass(noiseB, cutoffHz = searHz, resonance = 1.75) * searEnv

            buf[i] = 0.48 * ignitePop +
                0.82 * flameWhoosh +
                0.56 * flameCore +
                0.38 * alchemicalSear
        }

        // Layer 2: Bright crackling ember burst (cluster of crisp deterministic micro-pops & sparks)
        val crackleTimes = doubleArrayOf(0.018, 0.036, 0.058, 0.079, 0.104, 0.128, 0.155, 0.184, 0.214)
        val crackleFreqs = doubleArrayOf(2050.0, 2780.0, 2320.0, 3140.0, 2180.0, 2940.0, 2490.0, 3020.0, 2120.0)
        val crackleAmps = doubleArrayOf(0.36, 0.44, 0.34, 0.48, 0.40, 0.36, 0.32, 0.26, 0.20)
        for (k in crackleTimes.indices) {
            addEmberCracklePop(
                buf = buf,
                startSec = crackleTimes[k],
                durSec = 0.028,
                sparkFreqHz = crackleFreqs[k],
                amp = crackleAmps[k],
                seed = 0xF100L + k * 37L
            )
        }

        return finalizeBuffer(buf, targetPeak = 0.80, fadeInMs = 1.5, fadeOutMs = 18.0, drive = 1.32)
    }

    /** Heroic surging golden-electric brass chord + shimmering arpeggio swell (540ms). */
    private fun synthesizeOverchargeCast(): ShortArray {
        val buf = allocMs(540)
        val rng = DeterministicNoise(0x0CAE_540BL)
        val surgeSvf = StateVariableFilter(SAMPLE_RATE)

        // Layer 1: Rising golden-electric energy surge (FM harmonic charge sweep + filtered shimmer)
        var carrierPhase = 0.0
        var modPhase = 0.0
        var shimmerPhase = 0.0
        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = (t / 0.540).coerceIn(0.0, 1.0)

            // Smooth surging pitch lift D4 -> D5 stabilizing into radiant electric shimmer
            val riseFrac = 1.0 - exp(-t * 9.5)
            val chargeFreq = NOTE_D4 + (NOTE_D5 - NOTE_D4) * riseFrac
            carrierPhase += TWO_PI * chargeFreq / SAMPLE_RATE
            modPhase += TWO_PI * (chargeFreq * 2.0) / SAMPLE_RATE
            shimmerPhase += TWO_PI * (chargeFreq * 3.0) / SAMPLE_RATE

            val surgeEnv = adsr(t, attack = 0.065, decay = 0.14, sustain = 0.52, release = 0.18, totalDur = 0.52)
            val electricTrem = 0.84 + 0.16 * sin(TWO_PI * 26.0 * t)
            val fmIndex = 0.95 * (1.0 - 0.55 * u)
            val arcTone = (0.58 * sin(carrierPhase + fmIndex * sin(modPhase)) +
                0.24 * sin(shimmerPhase) * (0.4 + 0.6 * riseFrac)) * surgeEnv * electricTrem

            // Upward golden current sweep 700Hz -> 3600Hz -> 1900Hz
            val whooshEnv = sin(PI * u).pow(1.2) * (0.85 + 0.15 * sin(TWO_PI * 34.0 * t))
            val whooshHz = 700.0 + 2900.0 * sin(PI * min(u * 1.15, 1.0)).pow(1.3)
            val currentWhoosh = surgeSvf.bandPass(rng.nextDouble(), cutoffHz = whooshHz, resonance = 2.0) * whooshEnv

            buf[i] = 0.42 * arcTone + 0.30 * currentWhoosh
        }

        // Layer 2: Heroic surging golden brass chord (D major: D3 + A3 + D4 + F#4 + A4)
        addBrassNote(buf, startSec = 0.015, durSec = 0.51, freqHz = NOTE_D3, amp = 0.38, attackSec = 0.075, vibratoHz = 5.4, vibratoDepth = 0.005, scoopCents = -32.0)
        addBrassNote(buf, startSec = 0.025, durSec = 0.50, freqHz = NOTE_A3, amp = 0.34, attackSec = 0.075, vibratoHz = 5.5, vibratoDepth = 0.005, scoopCents = -28.0)
        addBrassNote(buf, startSec = 0.040, durSec = 0.48, freqHz = NOTE_D4, amp = 0.34, attackSec = 0.070, vibratoHz = 5.6, vibratoDepth = 0.005, scoopCents = -24.0)
        addBrassNote(buf, startSec = 0.055, durSec = 0.47, freqHz = NOTE_FS4, amp = 0.30, attackSec = 0.065, vibratoHz = 5.7, vibratoDepth = 0.006, scoopCents = -20.0)
        addBrassNote(buf, startSec = 0.075, durSec = 0.45, freqHz = NOTE_A4, amp = 0.30, attackSec = 0.065, vibratoHz = 5.8, vibratoDepth = 0.006, scoopCents = -18.0)

        // Layer 3: Shimmering ascending golden arpeggio swell (D5 -> F#5 -> A5 -> D6 -> E6 -> F#6)
        addPluckedString(buf, startSec = 0.035, durSec = 0.38, freqHz = NOTE_D5, amp = 0.34, damping = 0.996, seed = 0x1301L)
        addPluckedString(buf, startSec = 0.085, durSec = 0.36, freqHz = NOTE_FS5, amp = 0.36, damping = 0.996, seed = 0x1302L)
        addPluckedString(buf, startSec = 0.135, durSec = 0.34, freqHz = NOTE_A5, amp = 0.38, damping = 0.996, seed = 0x1303L)
        addWarmBell(buf, startSec = 0.135, durSec = 0.32, freqHz = NOTE_A5, amp = 0.18, decayRate = 8.0)

        addPluckedString(buf, startSec = 0.185, durSec = 0.32, freqHz = NOTE_D6, amp = 0.40, damping = 0.996, seed = 0x1304L)
        addGlacialBell(buf, startSec = 0.185, durSec = 0.33, freqHz = NOTE_D6, amp = 0.24, decayRate = 7.2)
        addGlacialBell(buf, startSec = 0.235, durSec = 0.29, freqHz = NOTE_E6, amp = 0.24, decayRate = 7.5)
        addWarmBell(buf, startSec = 0.285, durSec = 0.25, freqHz = NOTE_FS6, amp = 0.28, decayRate = 6.8)
        addMetallicClink(buf, startSec = 0.288, durSec = 0.23, baseFreqHz = 2960.0, amp = 0.18, decayRate = 12.5)

        return finalizeBuffer(buf, targetPeak = 0.85, fadeInMs = 3.0, fadeOutMs = 28.0, drive = 1.22)
    }

    /** Ferocious battle warhorn double-blast + rolling war-drum thunder (580ms). */
    private fun synthesizeWarCryCast(): ShortArray {
        val buf = allocMs(580)
        val rng = DeterministicNoise(0xFA8C_580CL)
        val raspSvf = StateVariableFilter(SAMPLE_RATE)
        val thunderLp = OnePoleLowPass(SAMPLE_RATE)

        // Layer 1: Rolling war-drum thunder cadence (rapid triplet pickup -> massive downbeat -> thunder tail)
        addWarDrumHit(buf, startSec = 0.000, durSec = 0.13, startFreq = 152.0, endFreq = 58.0, amp = 0.44, seed = 0x1401L)
        addWarDrumHit(buf, startSec = 0.072, durSec = 0.13, startFreq = 162.0, endFreq = 62.0, amp = 0.48, seed = 0x1402L)
        addWarDrumHit(buf, startSec = 0.142, durSec = 0.14, startFreq = 170.0, endFreq = 64.0, amp = 0.54, seed = 0x1403L)
        addWarDrumHit(buf, startSec = 0.215, durSec = 0.28, startFreq = 148.0, endFreq = 48.0, amp = 0.78, seed = 0x1404L)
        addWarDrumHit(buf, startSec = 0.355, durSec = 0.21, startFreq = 132.0, endFreq = 50.0, amp = 0.42, seed = 0x1405L)
        addWarDrumHit(buf, startSec = 0.455, durSec = 0.12, startFreq = 122.0, endFreq = 48.0, amp = 0.28, seed = 0x1406L)

        // Layer 2: Ferocious battle warhorn double-blast (staccato charge call -> roaring D Dorian surge)
        // Blast 1 (0.015s..0.180s): punchy call (D3 + A3 + D4)
        addFierceHornNote(buf, startSec = 0.015, durSec = 0.165, freqHz = NOTE_D3, amp = 0.50, attackSec = 0.018, vibratoHz = 6.5, vibratoDepth = 0.005, scoopCents = -60.0)
        addFierceHornNote(buf, startSec = 0.018, durSec = 0.162, freqHz = NOTE_A3, amp = 0.46, attackSec = 0.018, vibratoHz = 6.5, vibratoDepth = 0.005, scoopCents = -55.0)
        addFierceHornNote(buf, startSec = 0.022, durSec = 0.158, freqHz = NOTE_D4, amp = 0.36, attackSec = 0.018, vibratoHz = 6.8, vibratoDepth = 0.006, scoopCents = -48.0)

        // Blast 2 (0.215s..0.560s): ferocious sustained roar leaping into D minor/Dorian battle chord (D3 + A3 + F4 + A4)
        addFierceHornNote(buf, startSec = 0.215, durSec = 0.345, freqHz = NOTE_D3, amp = 0.52, attackSec = 0.024, vibratoHz = 7.0, vibratoDepth = 0.008, scoopCents = -55.0)
        addFierceHornNote(buf, startSec = 0.218, durSec = 0.342, freqHz = NOTE_A3, amp = 0.48, attackSec = 0.024, vibratoHz = 7.1, vibratoDepth = 0.008, scoopCents = -50.0)
        addFierceHornNote(buf, startSec = 0.222, durSec = 0.338, freqHz = NOTE_F4, amp = 0.40, attackSec = 0.026, vibratoHz = 7.2, vibratoDepth = 0.009, scoopCents = -42.0)
        addFierceHornNote(buf, startSec = 0.228, durSec = 0.330, freqHz = NOTE_A4, amp = 0.34, attackSec = 0.028, vibratoHz = 7.4, vibratoDepth = 0.009, scoopCents = -36.0)

        // Layer 3: Battle-brass breath rasp + rolling low war-drum thunder wash
        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val noise = rng.nextDouble()
            val blast1Env = adsr(t - 0.015, attack = 0.018, decay = 0.04, sustain = 0.65, release = 0.035, totalDur = 0.165)
            val blast2Env = adsr(t - 0.215, attack = 0.024, decay = 0.07, sustain = 0.72, release = 0.11, totalDur = 0.345)
            val rasp = raspSvf.bandPass(noise, cutoffHz = 980.0, resonance = 1.6) * (blast1Env + blast2Env)
            val thunderEnv = smoothAttack(t, 0.04) * exp(-max(0.0, t - 0.215) * 4.8)
            val thunder = thunderLp.process(noise, cutoffHz = 230.0) * thunderEnv
            buf[i] += 0.16 * rasp + 0.24 * thunder
        }

        return finalizeBuffer(buf, targetPeak = 0.86, fadeInMs = 2.0, fadeOutMs = 26.0, drive = 1.42)
    }

    /** Ominous deep resonant bronze gong + heavy low medieval brass fifth (900ms). */
    private fun synthesizeBossSpawn(): ShortArray {
        val buf = allocMs(900)
        val rng = DeterministicNoise(0xB055_900DL)
        val malletLp = OnePoleLowPass(SAMPLE_RATE)
        val bronzeSvf = StateVariableFilter(SAMPLE_RATE)
        val rumbleLp = OnePoleLowPass(SAMPLE_RATE)

        // Layer 1: Deep resonant hammered bronze gong (mallet strike + nonlinear shimmer bloom)
        val gongBase = NOTE_D2 // 73.416 Hz
        val gongRatios = doubleArrayOf(0.75, 1.0, 1.414, 1.50, 2.02, 2.76, 3.58, 4.82, 6.14, 7.85)
        val gongWeights = doubleArrayOf(0.32, 0.44, 0.24, 0.26, 0.22, 0.18, 0.14, 0.11, 0.08, 0.05)
        val gongDecays = doubleArrayOf(1.6, 1.8, 2.3, 2.1, 2.6, 3.0, 3.4, 4.0, 4.6, 5.4)
        val gongBloomWeights = doubleArrayOf(0.0, 0.05, 0.20, 0.10, 0.28, 0.40, 0.50, 0.58, 0.62, 0.65)
        val nyquistLimit = SAMPLE_RATE * 0.44

        var malletPhase = 0.0
        for (i in buf.indices) {
            val t = i.toDouble() / SAMPLE_RATE

            // Deep padded-mallet impact thud (98Hz -> 40Hz)
            val malletFreq = 40.0 + 58.0 * exp(-t * 24.0)
            malletPhase += TWO_PI * malletFreq / SAMPLE_RATE
            val malletEnv = smoothAttack(t, 0.003) * exp(-t * 12.5)
            val noiseA = rng.nextDouble()
            val malletSkin = malletLp.process(noiseA, cutoffHz = 280.0) * smoothAttack(t, 0.002) * exp(-t * 22.0)

            // Hammered bronze gong partials with analytical strike-sag phase integral & secondary bloom (~110ms)
            val strikeAtk = smoothAttack(t, 0.004)
            val bloomCurve = (1.0 - exp(-t * 14.0)) * exp(-t * 2.6)
            val slowBeat = 0.88 + 0.12 * sin(TWO_PI * 4.3 * t)
            val fastShimmer = 0.90 + 0.10 * sin(TWO_PI * 11.7 * t)
            val effectiveTime = t - (0.012 / 18.0) * (1.0 - exp(-18.0 * t))

            var gongSum = 0.0
            for (k in gongRatios.indices) {
                val freq = gongBase * gongRatios[k]
                if (freq < nyquistLimit) {
                    val primaryEnv = strikeAtk * exp(-t * gongDecays[k])
                    val bloomEnv = bloomCurve * gongBloomWeights[k] * fastShimmer
                    gongSum += gongWeights[k] * sin(TWO_PI * freq * effectiveTime) * (primaryEnv + bloomEnv)
                }
            }

            // Shimmering bronze crash wash (resonant bandpass sweeping 2100Hz -> 620Hz with gong bloom)
            val washHz = 620.0 + 1480.0 * exp(-t * 4.2)
            val washEnv = smoothAttack(t, 0.006) * exp(-t * 7.5) + 0.72 * bloomCurve
            val bronzeWash = bronzeSvf.bandPass(rng.nextDouble(), cutoffHz = washHz, resonance = 1.85) * washEnv

            // Ominous subterranean rumble beneath the bronze strike
            val rumbleEnv = smoothAttack(t, 0.015) * exp(-t * 3.2)
            val rumble = rumbleLp.process(noiseA, cutoffHz = 165.0) * rumbleEnv

            buf[i] = 0.56 * sin(malletPhase) * malletEnv +
                0.24 * malletSkin +
                0.78 * gongSum * slowBeat +
                0.28 * bronzeWash +
                0.22 * rumble
        }

        // Layer 2: Heavy ominous low medieval brass fifth (D2 + A2 + D3 + dark A3 bloom)
        addBrassNote(buf, startSec = 0.050, durSec = 0.82, freqHz = NOTE_D2, amp = 0.56, attackSec = 0.100, vibratoHz = 3.8, vibratoDepth = 0.005, scoopCents = -42.0)
        addBrassNote(buf, startSec = 0.065, durSec = 0.80, freqHz = NOTE_A2, amp = 0.50, attackSec = 0.110, vibratoHz = 4.0, vibratoDepth = 0.005, scoopCents = -36.0)
        addBrassNote(buf, startSec = 0.085, durSec = 0.78, freqHz = NOTE_D3, amp = 0.38, attackSec = 0.125, vibratoHz = 4.1, vibratoDepth = 0.006, scoopCents = -28.0)
        addBrassNote(buf, startSec = 0.120, durSec = 0.72, freqHz = NOTE_A3, amp = 0.18, attackSec = 0.145, vibratoHz = 4.2, vibratoDepth = 0.006, scoopCents = -22.0)

        return finalizeBuffer(buf, targetPeak = 0.86, fadeInMs = 2.5, fadeOutMs = 45.0, drive = 1.35)
    }

    // -------------------------------------------------------------------------
    // Reusable DSP Synthesis Primitives
    // -------------------------------------------------------------------------

    private fun allocMs(durationMs: Int): DoubleArray {
        val count = ((durationMs.toLong() * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
        return DoubleArray(count)
    }

    private fun smoothAttack(t: Double, attackSec: Double): Double {
        if (t <= 0.0) return 0.0
        if (t >= attackSec || attackSec <= 0.0) return 1.0
        val u = t / attackSec
        return 0.5 * (1.0 - cos(PI * u))
    }

    private fun adsr(
        t: Double,
        attack: Double,
        decay: Double,
        sustain: Double,
        release: Double,
        totalDur: Double
    ): Double {
        if (t < 0.0 || t >= totalDur) return 0.0
        val releaseStart = max(attack + decay, totalDur - release)
        return when {
            t < attack -> smoothAttack(t, attack)
            t < attack + decay -> {
                val u = (t - attack) / max(decay, 1e-6)
                1.0 - (1.0 - sustain) * u
            }
            t < releaseStart -> sustain
            else -> {
                val u = ((t - releaseStart) / max(totalDur - releaseStart, 1e-6)).coerceIn(0.0, 1.0)
                sustain * 0.5 * (1.0 + cos(PI * u))
            }
        }
    }

    /**
     * Warm additive medieval brass/horn tone with upper-harmonic bloom envelope,
     * gentle pitch scoop on onset, and delayed expressive vibrato.
     */
    private fun addBrassNote(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        freqHz: Double,
        amp: Double,
        attackSec: Double,
        vibratoHz: Double,
        vibratoDepth: Double,
        scoopCents: Double = -18.0
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val endIdx = min(buf.size, startIdx + (durSec * SAMPLE_RATE).roundToInt())
        if (startIdx >= endIdx) return

        val releaseSec = min(durSec * 0.38, 0.16)
        val decaySec = min(durSec * 0.25, 0.10)
        var phase = 0.0

        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val env = adsr(t, attack = attackSec, decay = decaySec, sustain = 0.78, release = releaseSec, totalDur = durSec)
            if (env <= 1e-6) continue

            // Gentle breathy pitch scoop into tune over first ~55ms
            val scoopRatio = 2.0.pow((scoopCents * exp(-t * 42.0)) / 1200.0)
            val vibRamp = ((t - attackSec * 0.9) / 0.12).coerceIn(0.0, 1.0)
            val vib = 1.0 + vibratoDepth * vibRamp * sin(TWO_PI * vibratoHz * t)
            val instFreq = freqHz * scoopRatio * vib

            phase += TWO_PI * instFreq / SAMPLE_RATE
            val s = sin(phase)
            val c = cos(phase)
            val s2 = 2.0 * s * c
            val s3 = s * (3.0 - 4.0 * s * s)
            val s4 = 4.0 * s * c * (1.0 - 2.0 * s * s)
            val s5 = s * (5.0 - 20.0 * s * s + 16.0 * s * s * s * s)

            // Brass brightness blooms slightly behind fundamental amplitude
            val bright = env * env
            val tone = 0.50 * s +
                0.28 * s2 * (0.45 + 0.55 * bright) +
                0.16 * s3 * bright +
                0.09 * s4 * bright +
                0.04 * s5 * bright * bright

            buf[i] += tone * env * amp
        }
    }

    /**
     * Fractional-delay Karplus-Strong plucked string synthesizer (harp / lute / bowstring).
     */
    private fun addPluckedString(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        freqHz: Double,
        amp: Double,
        damping: Double,
        seed: Long
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val endIdx = min(buf.size, startIdx + (durSec * SAMPLE_RATE).roundToInt())
        if (startIdx >= endIdx) return

        val exactPeriod = (SAMPLE_RATE.toDouble() / freqHz).coerceAtLeast(4.0)
        val intDelay = exactPeriod.toInt()
        val frac = exactPeriod - intDelay
        val ringLen = intDelay + 2
        val ring = DoubleArray(ringLen)

        // Warm low-pass-filtered noise excitation burst (zero-mean)
        val rng = DeterministicNoise(seed)
        val lp = OnePoleLowPass(SAMPLE_RATE)
        var mean = 0.0
        for (k in 0 until ringLen) {
            val v = lp.process(rng.nextDouble(), cutoffHz = min(freqHz * 4.2, 4200.0))
            ring[k] = v
            mean += v
        }
        mean /= ringLen
        for (k in 0 until ringLen) {
            ring[k] -= mean
        }

        var readPtr = 0
        val tailSamples = min((0.025 * SAMPLE_RATE).toInt(), (endIdx - startIdx) / 2)
        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val nextPtr = (readPtr + 1) % ringLen
            val prevPtr = (readPtr + ringLen - 1) % ringLen

            // Fractional interpolation for accurate musical pitch
            val current = ring[readPtr] * (1.0 - frac) + ring[nextPtr] * frac
            val averaged = 0.5 * (ring[readPtr] + ring[prevPtr]) * damping
            ring[readPtr] = averaged
            readPtr = nextPtr

            val attackEnv = smoothAttack(local.toDouble() / SAMPLE_RATE, 0.0025)
            val tailRem = endIdx - 1 - i
            val tailEnv = if (tailRem < tailSamples && tailSamples > 0) {
                0.5 * (1.0 - cos(PI * tailRem / tailSamples))
            } else {
                1.0
            }
            buf[i] += current * amp * attackEnv * tailEnv
        }
    }

    /** Sparkling metallic coin / anvil clink using authentic inharmonic partials. */
    private fun addMetallicClink(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        baseFreqHz: Double,
        amp: Double,
        decayRate: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val endIdx = min(buf.size, startIdx + (durSec * SAMPLE_RATE).roundToInt())
        if (startIdx >= endIdx) return

        val ratios = doubleArrayOf(1.0, 1.54, 2.13, 2.86)
        val weights = doubleArrayOf(0.50, 0.28, 0.14, 0.08)
        val decayMults = doubleArrayOf(1.0, 1.35, 1.9, 2.6)
        val nyquistLimit = SAMPLE_RATE * 0.44

        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val atk = smoothAttack(t, 0.0012)
            var sum = 0.0
            for (k in ratios.indices) {
                val f = baseFreqHz * ratios[k]
                if (f < nyquistLimit) {
                    sum += weights[k] * sin(TWO_PI * f * t) * exp(-t * decayRate * decayMults[k])
                }
            }
            buf[i] += sum * atk * amp
        }
    }

    /** Warm musical bell chime (harmonic + gentle bell shimmer). */
    private fun addWarmBell(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        freqHz: Double,
        amp: Double,
        decayRate: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val endIdx = min(buf.size, startIdx + (durSec * SAMPLE_RATE).roundToInt())
        if (startIdx >= endIdx) return

        val nyquistLimit = SAMPLE_RATE * 0.44
        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val atk = smoothAttack(t, 0.002)
            var sum = 0.62 * sin(TWO_PI * freqHz * t) * exp(-t * decayRate)
            if (freqHz * 2.0 < nyquistLimit) {
                sum += 0.26 * sin(TWO_PI * freqHz * 2.0 * t) * exp(-t * decayRate * 1.45)
            }
            if (freqHz * 3.0 < nyquistLimit) {
                sum += 0.12 * sin(TWO_PI * freqHz * 3.0 * t) * exp(-t * decayRate * 2.1)
            }
            buf[i] += sum * atk * amp
        }
    }

    /** Crystalline glacial bell with glassy partials and subtle glittering tremolo. */
    private fun addGlacialBell(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        freqHz: Double,
        amp: Double,
        decayRate: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val endIdx = min(buf.size, startIdx + (durSec * SAMPLE_RATE).roundToInt())
        if (startIdx >= endIdx) return

        val nyquistLimit = SAMPLE_RATE * 0.44
        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val atk = smoothAttack(t, 0.004)
            val shimmer = 0.86 + 0.14 * sin(TWO_PI * 13.5 * t)
            var sum = 0.56 * sin(TWO_PI * freqHz * t) * exp(-t * decayRate)
            if (freqHz * 2.756 < nyquistLimit) {
                sum += 0.26 * sin(TWO_PI * freqHz * 2.756 * t) * exp(-t * decayRate * 1.6)
            }
            if (freqHz * 4.07 < nyquistLimit) {
                sum += 0.14 * sin(TWO_PI * freqHz * 4.07 * t) * exp(-t * decayRate * 2.4)
            }
            buf[i] += sum * atk * shimmer * amp
        }
    }

    /** Dark solemn medieval cathedral bell (minor-third partial color). */
    private fun addCathedralBell(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        freqHz: Double,
        amp: Double,
        decayRate: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val endIdx = min(buf.size, startIdx + (durSec * SAMPLE_RATE).roundToInt())
        if (startIdx >= endIdx) return

        // Classic European church bell partial ratios (hum, prime, minor third, fifth, nominal)
        val ratios = doubleArrayOf(0.5, 1.0, 1.189, 1.5, 2.0, 2.51)
        val weights = doubleArrayOf(0.32, 0.36, 0.18, 0.14, 0.16, 0.07)
        val decays = doubleArrayOf(0.75, 1.0, 1.35, 1.5, 1.85, 2.4)
        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val atk = smoothAttack(t, 0.004)
            var sum = 0.0
            for (k in ratios.indices) {
                sum += weights[k] * sin(TWO_PI * freqHz * ratios[k] * t) * exp(-t * decayRate * decays[k])
            }
            buf[i] += sum * atk * amp
        }
    }

    /** Pitch-gliding resonant percussive body burst. */
    private fun addWarmToneBurst(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        startFreq: Double,
        endFreq: Double,
        amp: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val endIdx = min(buf.size, startIdx + (durSec * SAMPLE_RATE).roundToInt())
        if (startIdx >= endIdx) return

        var phase = 0.0
        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val freq = endFreq + (startFreq - endFreq) * exp(-t * 48.0)
            phase += TWO_PI * freq / SAMPLE_RATE
            val env = smoothAttack(t, 0.0015) * exp(-t * (4.5 / max(durSec, 0.02)))
            buf[i] += sin(phase) * env * amp
        }
    }

    /** Celebratory timpani strike for victory fanfare. */
    private fun addTimpaniHit(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        freqHz: Double,
        amp: Double
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val endIdx = min(buf.size, startIdx + (durSec * SAMPLE_RATE).roundToInt())
        if (startIdx >= endIdx) return

        var phase = 0.0
        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val freq = freqHz * (1.0 + 0.35 * exp(-t * 32.0))
            phase += TWO_PI * freq / SAMPLE_RATE
            val env = smoothAttack(t, 0.003) * exp(-t * 6.5)
            val tone = 0.72 * sin(phase) + 0.24 * sin(phase * 1.5) * exp(-t * 14.0) +
                0.12 * sin(phase * 2.0) * exp(-t * 20.0)
            buf[i] += tone * env * amp
        }
    }

    /** Crisp, bright crackling ember micro-pop combining a transient snap and rapid spark overtone. */
    private fun addEmberCracklePop(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        sparkFreqHz: Double,
        amp: Double,
        seed: Long
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val endIdx = min(buf.size, startIdx + (durSec * SAMPLE_RATE).roundToInt())
        if (startIdx >= endIdx) return

        val rng = DeterministicNoise(seed)
        val svf = StateVariableFilter(SAMPLE_RATE)
        val overtoneHz = min(sparkFreqHz * 1.38, 4450.0)

        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val atk = smoothAttack(t, 0.0010)
            val snapEnv = atk * exp(-t * 165.0)
            val sparkEnv = atk * exp(-t * 110.0)
            val snap = svf.bandPass(rng.nextDouble(), cutoffHz = sparkFreqHz.coerceAtMost(3600.0), resonance = 1.9)
            val spark = 0.65 * sin(TWO_PI * sparkFreqHz * t) + 0.35 * sin(TWO_PI * overtoneHz * t)
            buf[i] += (0.68 * snap * snapEnv + 0.42 * spark * sparkEnv) * amp
        }
    }

    /** Punchy war-drum strike with tight membrane pitch drop and resonant drum-skin body. */
    private fun addWarDrumHit(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        startFreq: Double,
        endFreq: Double,
        amp: Double,
        seed: Long
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val endIdx = min(buf.size, startIdx + (durSec * SAMPLE_RATE).roundToInt())
        if (startIdx >= endIdx) return

        val rng = DeterministicNoise(seed)
        val skinLp = OnePoleLowPass(SAMPLE_RATE)
        var phase = 0.0
        val decayRate = 4.2 / max(durSec, 0.06)

        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val freq = endFreq + (startFreq - endFreq) * exp(-t * 36.0)
            phase += TWO_PI * freq / SAMPLE_RATE
            val bodyEnv = smoothAttack(t, 0.0018) * exp(-t * decayRate)
            val skinEnv = smoothAttack(t, 0.0010) * exp(-t * 52.0)
            val body = 0.78 * sin(phase) + 0.24 * sin(phase * 1.98) * exp(-t * 24.0)
            val skin = skinLp.process(rng.nextDouble(), cutoffHz = 560.0)
            buf[i] += (body * bodyEnv + 0.36 * skin * skinEnv) * amp
        }
    }

    /**
     * Aggressive battle warhorn tone with bright brassy upper harmonics, raw snarling drive,
     * brisk bite attack, and pronounced pitch scoop.
     */
    private fun addFierceHornNote(
        buf: DoubleArray,
        startSec: Double,
        durSec: Double,
        freqHz: Double,
        amp: Double,
        attackSec: Double,
        vibratoHz: Double,
        vibratoDepth: Double,
        scoopCents: Double = -50.0
    ) {
        val startIdx = (startSec * SAMPLE_RATE).roundToInt().coerceAtLeast(0)
        val endIdx = min(buf.size, startIdx + (durSec * SAMPLE_RATE).roundToInt())
        if (startIdx >= endIdx) return

        val releaseSec = min(durSec * 0.32, 0.11)
        val decaySec = min(durSec * 0.20, 0.07)
        var phase = 0.0

        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / SAMPLE_RATE
            val env = adsr(t, attack = attackSec, decay = decaySec, sustain = 0.84, release = releaseSec, totalDur = durSec)
            if (env <= 1e-6) continue

            val scoopRatio = 2.0.pow((scoopCents * exp(-t * 55.0)) / 1200.0)
            val vibRamp = ((t - attackSec * 0.7) / 0.08).coerceIn(0.0, 1.0)
            val vib = 1.0 + vibratoDepth * vibRamp * sin(TWO_PI * vibratoHz * t)
            val instFreq = freqHz * scoopRatio * vib

            phase += TWO_PI * instFreq / SAMPLE_RATE
            val s = sin(phase)
            val c = cos(phase)
            val s2 = 2.0 * s * c
            val s3 = s * (3.0 - 4.0 * s * s)
            val s4 = 4.0 * s * c * (1.0 - 2.0 * s * s)
            val s5 = s * (5.0 - 20.0 * s * s + 16.0 * s * s * s * s)
            val s6 = 2.0 * s3 * (c * (4.0 * c * c - 3.0))

            // Brighter, fiercer brassy harmonic blend with mild tanh snarl
            val bright = env
            val rawTone = 0.42 * s +
                0.30 * s2 +
                0.24 * s3 * (0.55 + 0.45 * bright) +
                0.16 * s4 * bright +
                0.10 * s5 * bright +
                0.06 * s6 * bright * bright
            val snarled = tanh(rawTone * 1.45)

            buf[i] += snarled * env * amp
        }
    }

    /**
     * Removes DC offset, normalizes & soft-clips via `tanh`, applies smooth cosine edge fades
     * to prevent boundary clicks, and quantizes to 16-bit PCM bounded strictly within [MAX_HEADROOM].
     */
    private fun finalizeBuffer(
        raw: DoubleArray,
        targetPeak: Double,
        fadeInMs: Double,
        fadeOutMs: Double,
        drive: Double
    ): ShortArray {
        val n = raw.size
        if (n == 0) return ShortArray(0)

        // 1. Remove tiny DC offset
        var sum = 0.0
        for (v in raw) sum += v
        val mean = sum / n
        var peak = 0.0
        for (i in 0 until n) {
            val centered = raw[i] - mean
            raw[i] = centered
            val a = abs(centered)
            if (a > peak) peak = a
        }

        val out = ShortArray(n)
        if (peak <= 1e-9) return out

        // 2. Soft-clip with tanh and bound strictly below MAX_HEADROOM (0.88)
        val safeTargetPeak = targetPeak.coerceIn(0.05, MAX_HEADROOM - 0.015)
        val normDrive = max(drive, 0.5)
        val tanhNorm = tanh(normDrive)
        val fadeInSamples = ((fadeInMs / 1000.0) * SAMPLE_RATE).roundToInt().coerceIn(1, max(1, n / 4))
        val fadeOutSamples = ((fadeOutMs / 1000.0) * SAMPLE_RATE).roundToInt().coerceIn(1, max(1, n / 3))

        for (i in 0 until n) {
            val normalized = raw[i] / peak
            var sample = (tanh(normalized * normDrive) / tanhNorm) * safeTargetPeak

            if (i < fadeInSamples) {
                sample *= 0.5 * (1.0 - cos(PI * i / fadeInSamples))
            }
            val rem = n - 1 - i
            if (rem < fadeOutSamples) {
                sample *= 0.5 * (1.0 - cos(PI * rem / fadeOutSamples))
            }

            val pcm = (sample * Short.MAX_VALUE).roundToInt()
                .coerceIn(-MAX_PCM_AMPLITUDE, MAX_PCM_AMPLITUDE)
            out[i] = pcm.toShort()
        }
        return out
    }

    // -------------------------------------------------------------------------
    // Lightweight Deterministic Noise & Filters
    // -------------------------------------------------------------------------

    private class DeterministicNoise(seed: Long) {
        private var state: Long = if (seed != 0L) seed else 0x5E37_79B9_7F4A_7C15L

        fun nextDouble(): Double {
            var x = state
            x = x xor (x shl 13)
            x = x xor (x ushr 7)
            x = x xor (x shl 17)
            state = x
            // Convert top 53 bits to [-1.0, 1.0]
            val unit = ((x ushr 11).toDouble()) * (1.0 / (1L shl 53).toDouble())
            return unit * 2.0 - 1.0
        }
    }

    private class OnePoleLowPass(private val sampleRate: Int) {
        private var z1: Double = 0.0

        fun process(input: Double, cutoffHz: Double): Double {
            val clamped = cutoffHz.coerceIn(20.0, sampleRate * 0.45)
            val alpha = 1.0 - exp(-TWO_PI * clamped / sampleRate)
            z1 += alpha * (input - z1)
            return z1
        }
    }

    /** Stable Chamberlin state-variable filter for smooth resonant bandpass/lowpass sweeps. */
    private class StateVariableFilter(private val sampleRate: Int) {
        private var low: Double = 0.0
        private var band: Double = 0.0

        fun bandPass(input: Double, cutoffHz: Double, resonance: Double): Double {
            val fc = cutoffHz.coerceIn(30.0, sampleRate * 0.24)
            val f = 2.0 * sin(PI * fc / sampleRate)
            val q = (1.0 / resonance.coerceIn(0.6, 5.0)).coerceIn(0.2, 1.8)
            low += f * band
            val high = input - low - q * band
            band += f * high
            return band
        }
    }

    // -------------------------------------------------------------------------
    // Little-Endian Binary Helpers for RIFF/WAVE
    // -------------------------------------------------------------------------

    private fun writeAscii(dst: ByteArray, offset: Int, text: String) {
        for (i in text.indices) {
            dst[offset + i] = text[i].code.toByte()
        }
    }

    private fun writeShortLE(dst: ByteArray, offset: Int, value: Int) {
        dst[offset] = (value and 0xFF).toByte()
        dst[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    private fun writeIntLE(dst: ByteArray, offset: Int, value: Int) {
        dst[offset] = (value and 0xFF).toByte()
        dst[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        dst[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        dst[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }
}
