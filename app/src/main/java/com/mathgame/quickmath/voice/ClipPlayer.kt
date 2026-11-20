package com.mathgame.quickmath.voice

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper

/**
 * 播放打包在 assets/voice 下的离线语音片段，按顺序拼接播放。
 * 不依赖系统 TTS 引擎，保证任何设备都有声音。
 */
class ClipPlayer(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var token = 0

    fun isAvailable(name: String): Boolean = runCatching {
        appContext.assets.openFd("$ASSET_DIR/$name").close()
        true
    }.getOrDefault(false)

    fun play(clips: List<String>, onDone: (() -> Unit)? = null) {
        if (clips.isEmpty()) {
            onDone?.invoke()
            return
        }
        mainHandler.post { startSequence(clips, onDone) }
    }

    fun stop() {
        token++
        releasePlayer()
    }

    fun release() {
        stop()
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun startSequence(clips: List<String>, onDone: (() -> Unit)?) {
        val myToken = ++token
        releasePlayer()
        var index = 0

        fun playNext() {
            if (myToken != token) return
            if (index >= clips.size) {
                onDone?.invoke()
                return
            }
            val name = clips[index++]
            playClip(name, myToken) { playNext() }
        }

        playNext()
    }

    private fun playClip(name: String, myToken: Int, onComplete: () -> Unit) {
        val mediaPlayer = MediaPlayer()
        player = mediaPlayer
        val finish = {
            if (player === mediaPlayer) {
                player = null
                runCatching { mediaPlayer.release() }
            }
            if (myToken == token) onComplete()
        }
        mediaPlayer.setOnCompletionListener { finish() }
        mediaPlayer.setOnErrorListener { _, _, _ ->
            finish()
            true
        }
        val started = runCatching {
            appContext.assets.openFd("$ASSET_DIR/$name").use { fd ->
                mediaPlayer.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            }
            mediaPlayer.prepare()
            mediaPlayer.start()
        }.isSuccess
        if (!started) finish()
    }

    private fun releasePlayer() {
        val current = player ?: return
        player = null
        runCatching { current.stop() }
        runCatching { current.release() }
    }

    private companion object {
        const val ASSET_DIR = "voice"
    }
}
