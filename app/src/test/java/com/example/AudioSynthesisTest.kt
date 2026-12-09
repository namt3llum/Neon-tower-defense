package com.example

import com.example.audio.MusicMood
import com.example.audio.MusicSynthesizer
import com.example.audio.SoundBankGenerator
import com.example.audio.SoundEffect
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure JVM unit tests verifying procedural SFX synthesis, RIFF/WAVE encoding,
 * and real-time procedural music synthesis across all [SoundEffect] and [MusicMood] values.
 */
class AudioSynthesisTest {

    @Test
    fun `every sound effect generates audible deterministic unclipped PCM`() {
        val maxAllowedSample = (Short.MAX_VALUE * SoundBankGenerator.MAX_HEADROOM).toInt()
        val signatures = mutableMapOf<SoundEffect, ShortArray>()

        for (effect in SoundEffect.entries) {
            val pcm = SoundBankGenerator.generatePcm(effect)
            assertTrue("$effect PCM must be non-empty", pcm.isNotEmpty())

            // Verify determinism
            val pcmSecond = SoundBankGenerator.generatePcm(effect)
            assertArrayEquals("$effect PCM must be deterministic", pcm, pcmSecond)

            // Verify audible RMS energy and bounded headroom (<= 0.88, no harsh clipping)
            var sumSq = 0.0
            var peak = 0
            for (sample in pcm) {
                val absVal = abs(sample.toInt())
                if (absVal > peak) peak = absVal
                val norm = sample.toDouble() / Short.MAX_VALUE
                sumSq += norm * norm
            }
            val rms = sqrt(sumSq / pcm.size)

            assertTrue(
                "$effect RMS ($rms) should be clearly audible (>= 0.04)",
                rms >= 0.04
            )
            assertTrue(
                "$effect peak ($peak) must stay within <= 0.88 headroom ($maxAllowedSample)",
                peak <= maxAllowedSample
            )
            assertTrue(
                "$effect peak ($peak) should have healthy loudness (>= 0.45)",
                peak >= (Short.MAX_VALUE * 0.45).toInt()
            )
            assertTrue(
                "$effect start sample (${pcm.first()}) should fade cleanly from near zero",
                abs(pcm.first().toInt()) <= 64
            )
            assertTrue(
                "$effect end sample (${pcm.last()}) should fade cleanly to near zero",
                abs(pcm.last().toInt()) <= 64
            )

            signatures[effect] = pcm
        }

        // Verify expected relative durations & distinct waveforms
        assertEquals(19, SoundEffect.entries.size)
        val clickSamples = signatures.getValue(SoundEffect.UI_CLICK).size
        val hornSamples = signatures.getValue(SoundEffect.WAVE_HORN).size
        val victorySamples = signatures.getValue(SoundEffect.VICTORY_FANFARE).size
        val defeatSamples = signatures.getValue(SoundEffect.DEFEAT_DIRGE).size
        val pyreSamples = signatures.getValue(SoundEffect.PYRE_BURN).size
        val overchargeSamples = signatures.getValue(SoundEffect.OVERCHARGE_CAST).size
        val warCrySamples = signatures.getValue(SoundEffect.WAR_CRY_CAST).size
        val bossSpawnSamples = signatures.getValue(SoundEffect.BOSS_SPAWN).size

        assertTrue("UI_CLICK should be ~45ms", clickSamples in 900..1100)
        assertTrue("WAVE_HORN should be ~780ms", hornSamples in 16_500..18_000)
        assertTrue("VICTORY_FANFARE should be ~1.3s", victorySamples in 28_000..29_500)
        assertTrue("DEFEAT_DIRGE should be ~1.2s", defeatSamples in 25_500..27_500)
        assertTrue("PYRE_BURN should be ~260ms", pyreSamples in 5_300..6_200)
        assertTrue("OVERCHARGE_CAST should be ~540ms", overchargeSamples in 11_400..12_500)
        assertTrue("WAR_CRY_CAST should be ~580ms", warCrySamples in 12_200..13_400)
        assertTrue("BOSS_SPAWN should be ~900ms", bossSpawnSamples in 19_200..20_500)

        for (a in SoundEffect.entries) {
            for (b in SoundEffect.entries) {
                if (a.ordinal < b.ordinal) {
                    assertFalse(
                        "$a and $b must synthesize distinct waveforms",
                        signatures.getValue(a).contentEquals(signatures.getValue(b))
                    )
                }
            }
        }
    }

    @Test
    fun `encodeWav produces valid RIFF WAVE header and exact little endian payload`() {
        val samples = shortArrayOf(0, 1234, -1234, 16384, -16384, 28000, -28000)
        val sampleRate = SoundBankGenerator.SAMPLE_RATE
        val wav = SoundBankGenerator.encodeWav(samples, sampleRate)

        assertEquals(44 + samples.size * 2, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals(36 + samples.size * 2, readIntLE(wav, 4))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals(16, readIntLE(wav, 16)) // PCM sub-chunk size
        assertEquals(1, readShortLE(wav, 20)) // PCM format
        assertEquals(1, readShortLE(wav, 22)) // Mono
        assertEquals(sampleRate, readIntLE(wav, 24))
        assertEquals(sampleRate * 2, readIntLE(wav, 28)) // Byte rate
        assertEquals(2, readShortLE(wav, 32)) // Block align
        assertEquals(16, readShortLE(wav, 34)) // Bits per sample
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
        assertEquals(samples.size * 2, readIntLE(wav, 40))

        // Verify exact little-endian PCM round-trip
        for (i in samples.indices) {
            val decoded = readShortLE(wav, 44 + i * 2).toShort()
            assertEquals("Mismatch at sample $i", samples[i], decoded)
        }

        // Verify generateWav for all SoundEffect entries
        for (effect in SoundEffect.entries) {
            val pcm = SoundBankGenerator.generatePcm(effect)
            val effectWav = SoundBankGenerator.generateWav(effect)
            assertEquals("$effect WAV size mismatch", 44 + pcm.size * 2, effectWav.size)
            assertEquals("RIFF", String(effectWav, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(effectWav, 8, 4, Charsets.US_ASCII))
        }
    }

    @Test
    fun `music synthesizer renders exact silence for SILENT mood`() {
        val synth = MusicSynthesizer()
        val frame = ShortArray(1024) { 777 }

        synth.renderFrame(frame, MusicMood.SILENT, gain = 1f)

        for (i in frame.indices) {
            assertEquals("SILENT sample $i must be 0", 0.toShort(), frame[i])
        }
    }

    @Test
    fun `music synthesizer renders smooth bounded audible audio for every active mood`() {
        val activeMoods = listOf(
            MusicMood.WAR_ROOM,
            MusicMood.BATTLE_CALM,
            MusicMood.BATTLE_INTENSE
        )
        val maxAllowedSample = (Short.MAX_VALUE * SoundBankGenerator.MAX_HEADROOM).toInt()
        val maxAllowedJump = (Short.MAX_VALUE * 0.45).toInt()

        for (mood in activeMoods) {
            val synth = MusicSynthesizer()
            val frame = ShortArray(1024)
            var sumSq = 0.0
            var totalSamples = 0
            var peak = 0
            var maxDelta = 0
            var prevSample = 0

            // Render ~3 seconds (65 frames @ 1024 samples / 22050 Hz) across multiple beats/bars
            repeat(65) {
                synth.renderFrame(frame, mood, gain = 1f)
                for (sample in frame) {
                    val s = sample.toInt()
                    val absS = abs(s)
                    if (absS > peak) peak = absS
                    val delta = abs(s - prevSample)
                    if (delta > maxDelta) maxDelta = delta
                    prevSample = s

                    val norm = s.toDouble() / Short.MAX_VALUE
                    sumSq += norm * norm
                    totalSamples++
                }
            }

            val rms = sqrt(sumSq / totalSamples)
            assertTrue("$mood RMS ($rms) must be clearly audible (>= 0.05)", rms >= 0.05)
            assertTrue(
                "$mood peak ($peak) must stay bounded within headroom ($maxAllowedSample)",
                peak <= maxAllowedSample
            )
            assertTrue(
                "$mood max sample-to-sample jump ($maxDelta) must stay smooth and click-free",
                maxDelta <= maxAllowedJump
            )
        }
    }

    @Test
    fun `music synthesizer supports smooth ducking and click-free mood transitions to silence`() {
        val synth = MusicSynthesizer()
        val frame = ShortArray(1024)
        val maxAllowedJump = (Short.MAX_VALUE * 0.45).toInt()

        // Warm up at full gain in WAR_ROOM, then transition across moods and duck to 35%
        val fullRms = measureRmsAfterWarmup(synth, MusicMood.BATTLE_CALM, gain = 1.0f, warmupFrames = 8, measureFrames = 24)
        val duckedRms = measureRmsAfterWarmup(synth, MusicMood.BATTLE_CALM, gain = 0.35f, warmupFrames = 8, measureFrames = 24)

        assertTrue(
            "Ducked RMS ($duckedRms) must be substantially lower than full RMS ($fullRms)",
            duckedRms < fullRms * 0.60 && duckedRms > 0.01
        )

        // Transition BATTLE_CALM -> BATTLE_INTENSE -> SILENT without abrupt clicks
        synth.renderFrame(frame, MusicMood.BATTLE_CALM, gain = 1.0f)
        var prevSample = frame.last().toInt()

        var maxTransitionDelta = 0
        val sequence = listOf(
            MusicMood.BATTLE_INTENSE to 1.0f,
            MusicMood.BATTLE_INTENSE to 0.35f,
            MusicMood.WAR_ROOM to 1.0f,
            MusicMood.SILENT to 0f,
            MusicMood.SILENT to 0f,
            MusicMood.SILENT to 0f
        )
        for ((mood, gain) in sequence) {
            synth.renderFrame(frame, mood, gain)
            for (sample in frame) {
                val s = sample.toInt()
                val delta = abs(s - prevSample)
                if (delta > maxTransitionDelta) maxTransitionDelta = delta
                prevSample = s
            }
        }

        assertTrue(
            "Transitions must remain click-free (max delta $maxTransitionDelta <= $maxAllowedJump)",
            maxTransitionDelta <= maxAllowedJump
        )
        // After multiple SILENT frames, output must have ramped cleanly to exact zero
        for (sample in frame) {
            assertEquals("Post-fade SILENT sample must be 0", 0.toShort(), sample)
        }
    }

    private fun measureRmsAfterWarmup(
        synth: MusicSynthesizer,
        mood: MusicMood,
        gain: Float,
        warmupFrames: Int,
        measureFrames: Int
    ): Double {
        val frame = ShortArray(1024)
        repeat(warmupFrames) {
            synth.renderFrame(frame, mood, gain)
        }
        var sumSq = 0.0
        var count = 0
        repeat(measureFrames) {
            synth.renderFrame(frame, mood, gain)
            for (sample in frame) {
                val norm = sample.toDouble() / Short.MAX_VALUE
                sumSq += norm * norm
                count++
            }
        }
        return sqrt(sumSq / count)
    }

    private fun readShortLE(bytes: ByteArray, offset: Int): Int {
        val lo = bytes[offset].toInt() and 0xFF
        val hi = bytes[offset + 1].toInt() and 0xFF
        return lo or (hi shl 8)
    }

    private fun readIntLE(bytes: ByteArray, offset: Int): Int {
        val b0 = bytes[offset].toInt() and 0xFF
        val b1 = bytes[offset + 1].toInt() and 0xFF
        val b2 = bytes[offset + 2].toInt() and 0xFF
        val b3 = bytes[offset + 3].toInt() and 0xFF
        return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
    }
}
