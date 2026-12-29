package com.example

import com.example.audio.WavToMp3Encoder
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class WavToMp3EncoderTest {

    @Test
    fun convertsPcmWavToValidMp3File() = runTest {
        val sampleRate = 22050
        val channels = 1
        val numSamples = sampleRate / 4 // 0.25s tone
        val dataSize = numSamples * channels * 2

        val wavBytes = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(sampleRate * channels * 2)
            putShort((channels * 2).toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
            for (i in 0 until numSamples) {
                val sample = (sin(2.0 * PI * 440.0 * i / sampleRate) * 16000.0).toInt().toShort()
                putShort(sample)
            }
        }.array()

        val tempWav = File.createTempFile("test_in_", ".wav")
        val tempMp3 = File.createTempFile("test_out_", ".mp3")
        try {
            tempWav.writeBytes(wavBytes)
            val result = WavToMp3Encoder.convert(tempWav, tempMp3)
            assertTrue("MP3 conversion failed: ${result.exceptionOrNull()}", result.isSuccess)
            assertTrue("MP3 output is empty", tempMp3.length() > 100L)
            val header = tempMp3.readBytes()
            val b0 = header[0].toInt() and 0xFF
            val b1 = header[1].toInt() and 0xFF
            val b2 = header[2].toInt() and 0xFF
            val mpegVersionBits = (b1 shr 3) and 0x03 // 3 == MPEG-1
            val layerBits = (b1 shr 1) and 0x03       // 1 == Layer III
            val bitrateIndex = (b2 shr 4) and 0x0F    // 14 == 320 kbps in MPEG-1 Layer III
            assertTrue(
                "Expected MPEG sync frame header (0xFFEx/0xFFFx), got 0x${b0.toString(16)} 0x${b1.toString(16)}",
                b0 == 0xFF && (b1 and 0xE0) == 0xE0,
            )
            assertTrue(
                "Expected MPEG-1 Layer III 320 kbps (ver=3, layer=1, brIdx=14), got ver=$mpegVersionBits, layer=$layerBits, brIdx=$bitrateIndex",
                mpegVersionBits == 3 && layerBits == 1 && bitrateIndex == 14,
            )
        } finally {
            tempWav.delete()
            tempMp3.delete()
        }
    }
}
