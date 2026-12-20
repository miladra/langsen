package com.langsen.platform

import android.media.MediaRecorder
import android.os.Build
import java.io.File

actual class AudioRecorder {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var recording = false

    actual fun start() {
        val file = File.createTempFile("voice_", ".m4a", androidAppContext?.cacheDir)
        outputFile = file
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(androidAppContext!!)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioSamplingRate(16000)
        mr.setAudioEncodingBitRate(64000)
        mr.setOutputFile(file.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        recording = true
    }

    actual fun stop(): ByteArray {
        recording = false
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        val file = outputFile ?: return ByteArray(0)
        outputFile = null
        return file.readBytes().also { file.delete() }
    }

    actual fun isRecording(): Boolean = recording
}
