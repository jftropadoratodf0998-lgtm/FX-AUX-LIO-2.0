package com.auxiliofx.app

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.content.ContextCompat
import java.io.File

/**
 * Grava a tela (com a voz do microfone) em MP4.
 * Android 10+ salva em Filmes/AuxilioFX; versões antigas usam a pasta do app.
 * Cada gravação nova pede a autorização do sistema de novo — é o Android que exige.
 */
object ScreenRecorder {

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var recorder: MediaRecorder? = null
    private var pendingUri: Uri? = null
    private var appContext: Context? = null

    fun isRecording(): Boolean = recorder != null

    fun start(context: Context, resultCode: Int, data: Intent): String {
        if (recorder != null) return "Já estou gravando"
        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val mediaProjection = runCatching { manager.getMediaProjection(resultCode, data) }.getOrNull()
            ?: return "Gravação não autorizada"

        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val name = "auxilio-fx-" + System.currentTimeMillis() + ".mp4"

        var descriptor: ParcelFileDescriptor? = null
        var file: File? = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/AuxilioFX")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                descriptor = runCatching { context.contentResolver.openFileDescriptor(uri, "w") }.getOrNull()
                pendingUri = uri
            }
        }

        if (descriptor == null) {
            val folder = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "AuxilioFX")
            if (!folder.exists()) folder.mkdirs()
            file = File(folder, name)
        }

        val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        val targetFd = descriptor
        val targetFile = file

        return runCatching {
            if (mic) mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (mic) {
                mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                mediaRecorder.setAudioEncodingBitRate(128000)
                mediaRecorder.setAudioSamplingRate(44100)
            }
            mediaRecorder.setVideoSize(width, height)
            mediaRecorder.setVideoFrameRate(30)
            mediaRecorder.setVideoEncodingBitRate(8000000)
            if (targetFd != null) {
                mediaRecorder.setOutputFile(targetFd.fileDescriptor)
            } else if (targetFile != null) {
                mediaRecorder.setOutputFile(targetFile.absolutePath)
            } else {
                return "Sem espaço para salvar o vídeo"
            }
            mediaRecorder.prepare()

            val virtualDisplay = mediaProjection.createVirtualDisplay(
                "AuxilioFX",
                width,
                height,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                mediaRecorder.surface,
                null,
                null
            )

            mediaRecorder.start()
            recorder = mediaRecorder
            display = virtualDisplay
            projection = mediaProjection
            appContext = context.applicationContext
            if (mic) "Gravando a tela com a sua voz" else "Gravando a tela (sem microfone)"
        }.getOrElse { error ->
            runCatching { mediaRecorder.release() }
            runCatching { mediaProjection.stop() }
            pendingUri = null
            "Não deu para gravar: " + (error.message ?: "erro desconhecido")
        }
    }

    fun stop(): String {
        val mediaRecorder = recorder ?: return "Não estou gravando"
        recorder = null
        runCatching { mediaRecorder.stop() }
        runCatching { mediaRecorder.reset() }
        runCatching { mediaRecorder.release() }
        runCatching { display?.release() }
        display = null
        runCatching { projection?.stop() }
        projection = null

        val uri = pendingUri
        pendingUri = null
        if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            runCatching { appContext?.contentResolver?.update(uri, values, null, null) }
        }
        appContext = null
        return "Vídeo salvo em Filmes/AuxilioFX"
    }
}
