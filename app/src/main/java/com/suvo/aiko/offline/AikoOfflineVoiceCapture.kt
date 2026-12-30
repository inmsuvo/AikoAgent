package com.suvo.aiko.offline

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

data class VoiceCaptureResult(
    val wavPath: String,
    val durationMs: Long,
    val peakRms: Double,
    val speechDetected: Boolean,
)

object AikoOfflineVoiceCapture {
    private const val SAMPLE_RATE = 16_000
    private const val VAD_RMS_THRESHOLD = 450.0

    fun capturesDir(ctx: Context): File =
        File(ctx.applicationContext.filesDir, "voice_captures").apply { mkdirs() }

    fun hasMicPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun listCaptures(ctx: Context): List<File> =
        capturesDir(ctx).listFiles()?.filter { it.isFile && it.name.endsWith(".wav") }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    suspend fun recordClip(ctx: Context, maxDurationMs: Long = 5_000L): Result<VoiceCaptureResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(hasMicPermission(ctx)) { "RECORD_AUDIO permission not granted" }
                val minBuf = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(4096)

                @Suppress("MissingPermission")
                val recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
                require(recorder.state == AudioRecord.STATE_INITIALIZED) { "AudioRecord failed to initialize" }

                val pcmOut = ByteArrayOutputStream()
                val buf = ByteArray(minBuf)
                var peakRms = 0.0
                val start = System.currentTimeMillis()
                try {
                    recorder.startRecording()
                    while (System.currentTimeMillis() - start < maxDurationMs) {
                        val read = recorder.read(buf, 0, buf.size)
                        if (read <= 0) break
                        pcmOut.write(buf, 0, read)
                        val rms = computeRms16(buf, read)
                        if (rms > peakRms) peakRms = rms
                    }
                } finally {
                    runCatching { recorder.stop() }
                    runCatching { recorder.release() }
                }

                val pcm = pcmOut.toByteArray()
                val wavFile = File(capturesDir(ctx), "aiko_voice_${System.currentTimeMillis()}.wav")
                writeWav16Mono(wavFile, pcm, SAMPLE_RATE)
                val duration = (pcm.size / 2L) * 1000L / SAMPLE_RATE
                VoiceCaptureResult(
                    wavPath = wavFile.absolutePath,
                    durationMs = duration,
                    peakRms = peakRms,
                    speechDetected = peakRms >= VAD_RMS_THRESHOLD,
                )
            }
        }

    private fun computeRms16(pcm: ByteArray, len: Int): Double {
        val samples = len / 2
        if (samples <= 0) return 0.0
        var sumSq = 0.0
        var i = 0
        while (i + 1 < len) {
            val s = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)).toShort().toDouble()
            sumSq += s * s
            i += 2
        }
        return sqrt(sumSq / samples)
    }

    private fun writeWav16Mono(file: File, pcm: ByteArray, sampleRate: Int) {
        val byteRate = sampleRate * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + pcm.size)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcm.size)
        }.array()
        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcm)
        }
    }
}
