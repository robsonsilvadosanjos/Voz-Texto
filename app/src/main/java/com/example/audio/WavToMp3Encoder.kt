package com.example.audio

import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.PsyModel
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.VbrMode
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Java Android-safe WAV (PCM) to MP3 converter backed by Jump3r's core LAME modules.
 * Avoids desktop-only classes (java.beans / javax.sound.sampled) in Jump3r's wrapper layer.
 */
object WavToMp3Encoder {

    private const val DEFAULT_BITRATE_KBPS = 320
    private const val CHUNK_SAMPLES = 4096

    suspend fun convert(
        wavFile: File,
        mp3File: File,
        bitrateKbps: Int = DEFAULT_BITRATE_KBPS,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val wavBytes = wavFile.readBytes()
            val wavInfo = parseWavHeader(wavBytes)

            val lame = Lame()
            val ga = GainAnalysis()
            val bs = BitStream()
            val p = Presets()
            val qupvt = QuantizePVT()
            val qu = Quantize()
            val vbr = VBRTag()
            val ver = Version()
            val id3 = ID3Tag()
            val rv = Reservoir()
            val tak = Takehiro()
            val mpg = MPGLib()
            val intf = Interface()
            val common = Common()
            val psy = PsyModel()

            lame.setModules(ga, bs, p, qupvt, qu, vbr, ver, id3, mpg)
            bs.setModules(ga, mpg, ver, vbr)
            id3.setModules(bs, ver)
            p.setModules(lame)
            qu.setModules(bs, rv, qupvt, tak)
            qupvt.setModules(tak, rv, psy)
            rv.setModules(bs)
            tak.setModules(qupvt)
            vbr.setModules(lame, bs, ver)
            mpg.setModules(intf, common)
            intf.setModules(vbr, common)

            val gfp = lame.lame_init()
                ?: throw IllegalStateException("Não foi possível inicializar o codificador MP3.")
            id3.id3tag_init(gfp)

            try {
                // MPEG-1 Layer III supports 320 kbps only at 32/44.1/48 kHz.
                // Resample lower-rate TTS outputs (e.g. 22.05/24 kHz) to 44.1 kHz.
                val targetOutSampleRate = when {
                    bitrateKbps > 160 && wavInfo.sampleRate < 32000 -> 44100
                    else -> wavInfo.sampleRate
                }
                gfp.num_channels = wavInfo.channels
                gfp.in_samplerate = wavInfo.sampleRate
                gfp.out_samplerate = targetOutSampleRate
                gfp.brate = bitrateKbps
                gfp.quality = 5 // Balanced speed and crisp voice quality on mobile
                gfp.mode = if (wavInfo.channels == 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
                gfp.VBR = VbrMode.vbr_off
                gfp.bWriteVbrTag = false

                val initStatus = lame.lame_init_params(gfp)
                if (initStatus < 0) {
                    throw IllegalStateException("Parâmetros de áudio inválidos para conversão MP3 ($initStatus).")
                }

                val bytesPerSample = (wavInfo.bitsPerSample / 8).coerceAtLeast(1)
                val frameBytes = bytesPerSample * wavInfo.channels
                val totalFrames = (wavInfo.dataLength / frameBytes).coerceAtLeast(0)
                if (totalFrames == 0) {
                    throw IllegalStateException("O áudio sintetizado não contém amostras válidas.")
                }

                val leftSamples = IntArray(CHUNK_SAMPLES)
                val rightSamples = IntArray(CHUNK_SAMPLES)
                val mp3Buffer = ByteArray((1.25 * CHUNK_SAMPLES + 7200).toInt())
                val pcmBuffer = ByteBuffer.wrap(wavBytes, wavInfo.dataOffset, wavInfo.dataLength)
                    .order(ByteOrder.LITTLE_ENDIAN)

                BufferedOutputStream(FileOutputStream(mp3File)).use { out ->
                    var remainingFrames = totalFrames
                    while (remainingFrames > 0) {
                        val batch = remainingFrames.coerceAtMost(CHUNK_SAMPLES)
                        for (i in 0 until batch) {
                            val left = readSampleAsInt32(pcmBuffer, wavInfo.bitsPerSample, wavInfo.audioFormat)
                            leftSamples[i] = left
                            rightSamples[i] = if (wavInfo.channels >= 2) {
                                readSampleAsInt32(pcmBuffer, wavInfo.bitsPerSample, wavInfo.audioFormat)
                            } else {
                                left
                            }
                        }

                        val encoded = lame.lame_encode_buffer_int(
                            gfp,
                            leftSamples,
                            rightSamples,
                            batch,
                            mp3Buffer,
                            0,
                            mp3Buffer.size,
                        )
                        if (encoded < 0) {
                            throw IllegalStateException("Erro durante a codificação MP3 ($encoded).")
                        }
                        if (encoded > 0) {
                            out.write(mp3Buffer, 0, encoded)
                        }
                        remainingFrames -= batch
                    }

                    val flushed = lame.lame_encode_flush(gfp, mp3Buffer, 0, mp3Buffer.size)
                    if (flushed > 0) {
                        out.write(mp3Buffer, 0, flushed)
                    }
                    out.flush()
                }

                if (!mp3File.exists() || mp3File.length() == 0L) {
                    throw IllegalStateException("Falha ao gerar o arquivo MP3.")
                }
                mp3File
            } finally {
                lame.lame_close(gfp)
            }
        }
    }

    /**
     * Scales PCM samples to 32-bit signed integers matching Jump3r's internal 1 / 65536f factor.
     */
    private fun readSampleAsInt32(
        buffer: ByteBuffer,
        bitsPerSample: Int,
        audioFormat: Int,
    ): Int {
        return when {
            bitsPerSample == 8 -> {
                val unsigned = buffer.get().toInt() and 0xFF
                (unsigned - 128) shl 24
            }
            bitsPerSample == 16 -> {
                buffer.short.toInt() shl 16
            }
            bitsPerSample == 24 -> {
                val b0 = buffer.get().toInt() and 0xFF
                val b1 = buffer.get().toInt() and 0xFF
                val b2 = buffer.get().toInt()
                ((b2 shl 24) or (b1 shl 16) or (b0 shl 8))
            }
            bitsPerSample == 32 && audioFormat == 3 -> { // IEEE float
                val f = buffer.float.coerceIn(-1f, 1f)
                (f * 32767f).toInt() shl 16
            }
            bitsPerSample == 32 -> buffer.int
            else -> buffer.short.toInt() shl 16
        }
    }

    private data class WavInfo(
        val audioFormat: Int,
        val channels: Int,
        val sampleRate: Int,
        val bitsPerSample: Int,
        val dataOffset: Int,
        val dataLength: Int,
    )

    private fun parseWavHeader(bytes: ByteArray): WavInfo {
        if (bytes.size < 44) {
            throw IllegalArgumentException("Arquivo WAV inválido ou incompleto.")
        }
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)
        if (riff != "RIFF" || wave != "WAVE") {
            throw IllegalArgumentException("Cabeçalho WAV não reconhecido.")
        }

        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var offset = 12
        var audioFormat = 1
        var channels = 1
        var sampleRate = 22050
        var bitsPerSample = 16
        var dataOffset = -1
        var dataLength = 0

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = bb.getInt(offset + 4)
            val payloadStart = offset + 8
            if (chunkSize < 0) break

            when (chunkId) {
                "fmt " -> if (payloadStart + 16 <= bytes.size) {
                    audioFormat = bb.getShort(payloadStart).toInt() and 0xFFFF
                    channels = (bb.getShort(payloadStart + 2).toInt() and 0xFFFF).coerceIn(1, 2)
                    sampleRate = bb.getInt(payloadStart + 4).coerceAtLeast(8000)
                    bitsPerSample = bb.getShort(payloadStart + 14).toInt() and 0xFFFF
                }
                "data" -> {
                    dataOffset = payloadStart
                    dataLength = chunkSize.coerceAtMost((bytes.size - payloadStart).coerceAtLeast(0))
                    break
                }
            }

            // Chunks are word-aligned (padded to even byte boundary)
            val paddedSize = chunkSize + (chunkSize and 1)
            offset = payloadStart + paddedSize
        }

        if (dataOffset < 0 || dataLength <= 0) {
            throw IllegalArgumentException("Dados de áudio não encontrados no WAV.")
        }

        return WavInfo(
            audioFormat = audioFormat,
            channels = channels,
            sampleRate = sampleRate,
            bitsPerSample = bitsPerSample,
            dataOffset = dataOffset,
            dataLength = dataLength,
        )
    }
}
