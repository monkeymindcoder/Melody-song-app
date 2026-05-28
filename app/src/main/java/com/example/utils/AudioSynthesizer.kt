package com.example.utils

import java.io.File
import java.io.FileOutputStream
import java.io.BufferedOutputStream
import kotlin.math.sin
import kotlin.math.abs
import kotlin.math.PI

object AudioSynthesizer {

    private const val SAMPLE_RATE = 22050 // High enough for pleasant tones, small enough for instant CPU generation

    // Frequencies of a relaxing pentatonic scale in Hz
    private val CHORDS = listOf(
        listOf(261.63, 311.13, 392.00, 466.16), // EbMajor7 / CMinor7 feel
        listOf(233.08, 293.66, 349.23, 440.00), // Bb Major 7
        listOf(220.00, 261.63, 329.63, 392.00), // A minor 7
        listOf(196.00, 246.94, 293.66, 392.00)  // G Major add9
    )

    private val PENTATONIC_MELODY = listOf(261.63, 293.66, 329.63, 392.00, 440.00, 523.25, 587.33, 659.25)

    fun generateWavFile(file: File, durationSeconds: Double, style: Int): Int {
        val totalSamples = (SAMPLE_RATE * durationSeconds).toInt()
        val totalAudioBytes = totalSamples * 2 // 16-bit mono = 2 bytes per sample

        FileOutputStream(file).use { fos ->
            BufferedOutputStream(fos).use { bos ->
                // 1. Write WAV Header
                writeWavHeader(bos, totalAudioBytes, SAMPLE_RATE)

                // 2. Synthesize & Write Samples directly
                val buffer = ByteArray(2)
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / SAMPLE_RATE
                    var sampleVal = 0.0

                    when (style) {
                        0 -> { // Lucid Dreams (Pastel Green Pad)
                            // Clean lush ambient chords changing slowly
                            val chordIndex = (t / 3.0).toInt() % CHORDS.size
                            val currentChord = CHORDS[chordIndex]
                            
                            // Blend 4 frequencies
                            for (freq in currentChord) {
                                sampleVal += sin(2.0 * PI * freq * t)
                            }
                            sampleVal /= currentChord.size // Normalize

                            // Slow amplitude swelling (tremolo envelope)
                            val cyclePosition = (t % 3.0) / 3.0
                            val envelope = if (cyclePosition < 0.2) {
                                cyclePosition / 0.2 // Fade in
                            } else if (cyclePosition > 0.8) {
                                (1.0 - cyclePosition) / 0.2 // Fade out
                            } else {
                                1.0 // Sustain
                            }
                            sampleVal *= envelope * 0.7
                        }

                        1 -> { // Meadow Harp (Lite Green Breeze)
                            // Plucky triangle wave arp melody changing quick
                            val chordIndex = (t / 4.0).toInt() % CHORDS.size
                            val currentChord = CHORDS[chordIndex]
                            val measureT = t % 4.0
                            val beatIndex = (measureT / 0.5).toInt() // 8 notes per measure

                            // Pick a note from chord or pentatonic based on beat index
                            val noteFreq = currentChord[beatIndex % currentChord.size]
                            
                            // Pluck envelope
                            val beatT = measureT % 0.5
                            val envelope = Math.exp(-9.0 * beatT) // Quick pluck decay

                            // Plucky bass note on beat 0
                            var bassVal = 0.0
                            if (measureT < 1.0) {
                                val bassFreq = currentChord[0] / 2.0
                                val bassDecay = Math.exp(-2.5 * measureT)
                                bassVal = sin(2.0 * PI * bassFreq * t) * bassDecay * 0.4
                            }

                            // Pluck shape (soft triangle wave)
                            val angle = 2.0 * PI * noteFreq * t
                            val triangleSample = (abs((angle % (2.0 * PI)) - PI) / PI * 2.0) - 1.0

                            sampleVal = (triangleSample * envelope * 0.5) + bassVal
                        }

                        2 -> { // Forest Meditation (Deep Hum & Tremolo Pulse)
                            // Heavy droning wave with sweeping phase
                            val bassFreq1 = 110.0 // A2
                            val bassFreq2 = 110.3 // Sweeping interference beat
                            
                            // Pulse/shimmer treble frequency
                            val chordIndex = (t / 8.0).toInt() % CHORDS.size
                            val highFreq = CHORDS[chordIndex][2] // Play a high harmonic

                            val bassVal = sin(2.0 * PI * bassFreq1 * t) + sin(2.0 * PI * bassFreq2 * t)
                            
                            // Tremolo modulator
                            val mod = 0.5 + 0.5 * sin(2.0 * PI * 1.5 * t) // 1.5Hz light pulse
                            val highVal = sin(2.0 * PI * highFreq * t) * mod * 0.25

                            sampleVal = (bassVal * 0.3) + highVal
                        }

                        else -> { // Neon Sunset (Cosmic Warm Pad)
                            // A dense vintage synth pad utilizing basic square/sawtooth approximation
                            val chordIndex = (t / 4.0).toInt() % CHORDS.size
                            val currentChord = CHORDS[chordIndex]
                            
                            // Draw saw waves and sum them
                            for ((idx, freq) in currentChord.withIndex()) {
                                val sawSample = (((2.0 * PI * freq * t) % (2.0 * PI)) / PI * 2.0 - 1.0)
                                val subHarmonic = sin(2.0 * PI * (freq / 2.0) * t) * 0.3
                                sampleVal += (sawSample * 0.5) + subHarmonic
                            }
                            sampleVal /= currentChord.size
                            
                            // Low pass filtering mathematically (moving average) to smooth the harsh sawtooth
                            // Sweet gentle swell
                            val swell = sin(PI * (t % 4.0) / 4.0)
                            sampleVal *= swell * 0.4
                        }
                    }

                    // Strict hard limiting/clipping safety guard
                    val sampleClamped = sampleVal.coerceIn(-1.0, 1.0)
                    val shortVal = (sampleClamped * 32767.0).toInt().toShort()

                    // Convert to Little-Endian bytes
                    buffer[0] = (shortVal.toInt() and 0xFF).toByte()
                    buffer[1] = ((shortVal.toInt() shr 8) and 0xFF).toByte()

                    bos.write(buffer)
                }
                bos.flush()
            }
        }
        return style
    }

    private fun writeWavHeader(bos: BufferedOutputStream, totalAudioBytes: Int, sampleRate: Int) {
        val totalDataLen = totalAudioBytes + 36
        val byteRate = sampleRate * 2 // 16-bit mono = 2 bytes per sample

        val header = ByteArray(44)
        header[0] = 'R'.code.toByte() // RIFF
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()

        header[4] = (totalDataLen and 0xff).toByte()
        header[5] = ((totalDataLen shr 8) and 0xff).toByte()
        header[6] = ((totalDataLen shr 16) and 0xff).toByte()
        header[7] = ((totalDataLen shr 24) and 0xff).toByte()

        header[8] = 'W'.code.toByte() // WAVE
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()

        header[12] = 'f'.code.toByte() // fmt 
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()

        header[16] = 16 // Subchunk1Size = 16 for PCM
        header[17] = 0
        header[18] = 0
        header[19] = 0

        header[20] = 1 // AudioFormat = 1 (PCM)
        header[21] = 0

        header[22] = 1 // NumChannels = 1 (Mono)
        header[23] = 0

        header[24] = (sampleRate and 0xff).toByte()
        header[25] = ((sampleRate shr 8) and 0xff).toByte()
        header[26] = ((sampleRate shr 16) and 0xff).toByte()
        header[27] = ((sampleRate shr 24) and 0xff).toByte()

        header[28] = (byteRate and 0xff).toByte()
        header[29] = ((byteRate shr 8) and 0xff).toByte()
        header[30] = ((byteRate shr 16) and 0xff).toByte()
        header[31] = ((byteRate shr 24) and 0xff).toByte()

        header[32] = 2 // BlockAlign = 2
        header[33] = 0

        header[34] = 16 // BitsPerSample = 16
        header[35] = 0

        header[36] = 'd'.code.toByte() // data
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()

        header[40] = (totalAudioBytes and 0xff).toByte()
        header[41] = ((totalAudioBytes shr 8) and 0xff).toByte()
        header[42] = ((totalAudioBytes shr 16) and 0xff).toByte()
        header[43] = ((totalAudioBytes shr 24) and 0xff).toByte()

        bos.write(header, 0, 44)
    }
}
