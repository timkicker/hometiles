package dev.kicker.hometiles.phone

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * records the running call into Music/HomeTiles. one recording at a time, for the whole
 * call: holding or a second call does not cut it in two.
 */
object CallRecorder {

    private val running = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = running.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var file: ParcelFileDescriptor? = null
    private var entry: Uri? = null

    /** microphone allowed and the accessibility part switched on. */
    fun ready(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
            CallRecordSetup.enabled(context)

    /** false if it could not start; a half-made file is removed again. */
    fun start(context: Context, who: String): Boolean {
        if (recorder != null) return true
        if (!ready(context)) return false
        val name = CallRecording.fileName(LocalDateTime.now(), who)
        return runCatching {
            val out = open(context, name)
            file = out
            // the context-free constructor is deprecated from android 12, the other one
            // does not exist before it.
            @Suppress("DEPRECATION")
            val made = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
            recorder = made
            made.apply {
                // the only source android hands out during a call, and only to an app with an
                // accessibility service. VOICE_CALL needs a system app, MIC gets silence.
                setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(CallRecording.SAMPLE_RATE)
                setAudioEncodingBitRate(CallRecording.BIT_RATE)
                setOutputFile(out.fileDescriptor)
                prepare()
                start()
            }
            running.value = true
        }.onFailure { finish(context, keep = false) }.isSuccess
    }

    fun stop(context: Context) {
        val made = recorder ?: return
        // stop throws when nothing was recorded yet; such a file would not play.
        val kept = runCatching { made.stop() }.isSuccess
        finish(context, keep = kept)
    }

    private fun finish(context: Context, keep: Boolean) {
        recorder?.let { runCatching { it.release() } }
        recorder = null
        file?.let { runCatching { it.close() } }
        file = null
        entry?.let { uri ->
            val resolver = context.contentResolver
            runCatching {
                if (keep) {
                    resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                } else {
                    resolver.delete(uri, null, null)
                }
            }
        }
        entry = null
        running.value = false
    }

    /**
     * android 10 and later: the shared Music folder, no storage permission needed. before
     * that the app's own Music folder, since the shared one would need one.
     */
    private fun open(context: Context, name: String): ParcelFileDescriptor {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "audio/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/${CallRecording.FOLDER}")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("no media entry")
            entry = uri
            return context.contentResolver.openFileDescriptor(uri, "w") ?: error("no file")
        }
        val folder = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), CallRecording.FOLDER)
        folder.mkdirs()
        return ParcelFileDescriptor.open(
            File(folder, name),
            ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE or ParcelFileDescriptor.MODE_WRITE_ONLY,
        )
    }
}
