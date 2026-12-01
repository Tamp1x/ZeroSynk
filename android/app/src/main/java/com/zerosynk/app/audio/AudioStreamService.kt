package com.zerosynk.app.audio

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioPlaybackCaptureConfiguration
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.zerosynk.app.App
import com.zerosynk.app.R
import com.zerosynk.app.data.Prefs
import com.zerosynk.app.design.Design
import com.zerosynk.app.service.ServiceState
import com.zerosynk.app.service.SyncService

/**
 * Streams the phone's sound to the PC (user-consented MediaProjection capture,
 * API 29+). The system consent dialog is shown once when the user flips the
 * «Звук на ПК» toggle — the projection is then held for as long as the service
 * runs, so an "audioState: play" from the PC resumes instantly without another
 * dialog. Frames are only sent while the PC asked for them ([ServiceState.audioPcOn])
 * and the socket is up; the phone's own output is muted meanwhile when the
 * «mute phone» preference says so.
 */
class AudioStreamService : Service() {

    private var projection: MediaProjection? = null
    private var record: AudioRecord? = null
    private var thread: HandlerThread? = null
    @Volatile private var running = false
    private var muted = false
    private var cfgSent = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT, 0) ?: 0
        val resultData = intent?.getParcelableExtra<Intent>(EXTRA_DATA)
        if (resultCode == 0 || resultData == null || Build.VERSION.SDK_INT < 29) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (running) return START_NOT_STICKY // already capturing

        try {
            // FGS of type mediaProjection must be up *before* getMediaProjection().
            val type = if (Build.VERSION.SDK_INT >= 29)
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0
            ServiceCompat.startForeground(this, NOTIF_ID, notification(), type)

            val manager = getSystemService(MediaProjectionManager::class.java)
            val proj = manager.getMediaProjection(resultCode, resultData) ?: throw IllegalStateException("no projection")
            val handlerThread = HandlerThread("ZeroSynkAudioCapture").also { it.start() }
            thread = handlerThread
            val handler = Handler(handlerThread.looper)
            proj.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopSelf() }
            }, handler)
            projection = proj

            val config = AudioPlaybackCaptureConfiguration.Builder(proj)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .addMatchingUsage(AudioAttributes.USAGE_NOTIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .build()
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            )
            val rec = AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.DEFAULT)
                .setAudioFormat(format)
                .setBufferSizeInBytes(maxOf(minBuf, SAMPLE_RATE / 5 * 2)) // ≥200 ms
                .setAudioPlaybackCaptureConfig(config)
                .build()
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                throw IllegalStateException("AudioRecord not initialized")
            }
            record = rec
            running = true
            ServiceState.setAudioLive(true)
            handler.post { readLoop(rec) }
        } catch (e: Exception) {
            android.util.Log.w("ZeroSynk", "audio capture failed: ${e.message}")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    /** Reads PCM16 frames and forwards them to the PC while it wants the sound. */
    private fun readLoop(rec: AudioRecord) {
        val buf = ByteArray(BUFFER_BYTES)
        try {
            rec.startRecording()
        } catch (e: Exception) {
            android.util.Log.w("ZeroSynk", "startRecording failed: ${e.message}")
            runOnMain { stopSelf() }
            return
        }
        while (running) {
            val n = try {
                rec.read(buf, 0, buf.size)
            } catch (_: Exception) {
                -1
            }
            if (n <= 0) {
                if (n < 0) break
                continue
            }
            val wantsAudio = ServiceState.audioPcOn.value &&
                Prefs.get(this).audioToPc &&
                SyncService.isConnected()
            if (wantsAudio) {
                if (!cfgSent) cfgSent = SyncService.sendJson(
                    com.zerosynk.app.net.Protocol.audioCfg(SAMPLE_RATE),
                )
                if (cfgSent) {
                    mutePhone(true)
                    SyncService.sendAudio(buf, n)
                }
            } else {
                cfgSent = false
                mutePhone(false)
            }
        }
        mutePhone(false)
    }

    /**
     * Silences the phone's own output while the PC plays the sound (that is the
     * whole point of the feature — the user's headphones do not auto-switch).
     * Guarded by the «mute phone» setting; best-effort (some OEMs ignore it).
     */
    private fun mutePhone(mute: Boolean) {
        if (!Prefs.get(this).audioMutePhone) {
            if (muted) applyMute(false)
            return
        }
        if (mute == muted) return
        applyMute(mute)
    }

    private fun applyMute(mute: Boolean) {
        try {
            val am = getSystemService(android.media.AudioManager::class.java)
            val flag = if (mute) android.media.AudioManager.ADJUST_MUTE
            else android.media.AudioManager.ADJUST_UNMUTE
            am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, flag, 0)
            muted = mute
        } catch (_: Exception) {
        }
    }

    private fun runOnMain(block: () -> Unit) {
        Handler(getMainLooper()).post { block() }
    }

    private fun notification(): Notification {
        val openApp = android.app.PendingIntent.getActivity(
            this, 0,
            Intent(this, com.zerosynk.app.MainActivity::class.java),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, App.CHANNEL_SYNC)
            .setSmallIcon(R.drawable.ic_stat_sync)
            .setContentTitle("Звук телефона → ПК")
            .setContentText("Звук с телефона передаётся на ПК")
            .setContentIntent(openApp)
            .setOngoing(true)
            .setSilent(true)
            .setColor(Design.accent())
            .build()
    }

    override fun onDestroy() {
        running = false
        ServiceState.setAudioLive(false)
        // ServiceState.audioPcOn stays as-is: it mirrors the PC's wish, so a
        // restarted session resumes without waiting for the next "audioState".
        try { record?.stop() } catch (_: Exception) {}
        try { record?.release() } catch (_: Exception) {}
        record = null
        try { projection?.stop() } catch (_: Exception) {}
        projection = null
        thread?.quitSafely()
        thread = null
        applyMute(false)
        try {
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIF_ID)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.zerosynk.app.AUDIO_STOP"
        const val EXTRA_RESULT = "resultCode"
        const val EXTRA_DATA = "resultData"
        private const val NOTIF_ID = 7031
        const val SAMPLE_RATE = 48_000
        private const val BUFFER_BYTES = 8192 // 4096 samples ≈ 85 ms @ 48 kHz

        /** True when this device can capture playback at all (API 29+). */
        fun supported(): Boolean = Build.VERSION.SDK_INT >= 29

        /** Starts a capture session; [resultCode]/[data] come from the consent dialog. */
        fun start(context: Context, resultCode: Int, data: Intent) {
            val i = Intent(context, AudioStreamService::class.java)
                .putExtra(EXTRA_RESULT, resultCode)
                .putExtra(EXTRA_DATA, data)
            androidx.core.content.ContextCompat.startForegroundService(context, i)
        }

        fun stop(context: Context) {
            val i = Intent(context, AudioStreamService::class.java).apply { action = ACTION_STOP }
            // Not a foreground start: stop only ever follows a running service.
            context.startService(i)
        }
    }
}
