package com.mathgame.quickmath.voice

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.mathgame.quickmath.model.Operation
import com.mathgame.quickmath.model.Question
import java.util.Locale

/**
 * 语音播报：朗读题目、倒计时读秒与嘟声、判定结果与最终小结。
 *
 * 优先使用系统 TTS；一旦发现引擎“秒回”却没有真实音频（部分机型自带引擎存在此问题），
 * 自动切换到 assets/voice 下的离线语音片段，并记住该选择。
 */
class VoiceAssistant(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val prefs = appContext.getSharedPreferences("quick_math_voice", Context.MODE_PRIVATE)
    private val audioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, TONE_VOLUME)
    }.getOrNull()
    private val clips = ClipPlayer(appContext)

    private var engine: TextToSpeech? = null
    private var ttsReady = false
    private var initializing = true
    private var released = false
    private var useClips = prefs.getBoolean(KEY_USE_CLIPS, false)
    private var savedVolume = UNSET_VOLUME
    private var utteranceCounter = 0
    private var playToken = 0
    private val utterances = HashMap<String, Utterance>()
    private val pendingActions = mutableListOf<() -> Unit>()

    private data class Utterance(
        val text: String,
        val clipNames: List<String>,
        val onDone: (() -> Unit)?,
        val startedAt: Long
    )

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) = handleFinished(utteranceId, interrupted = false)

        override fun onStop(utteranceId: String?, interrupted: Boolean) =
            handleFinished(utteranceId, interrupted)

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = handleFinished(utteranceId, interrupted = false)

        override fun onError(utteranceId: String?, errorCode: Int) {
            Log.w(TAG, "tts error $utteranceId code=$errorCode")
            handleFinished(utteranceId, interrupted = false)
        }
    }

    init {
        if (useClips) {
            initializing = false
        } else {
            engine = TextToSpeech(appContext) { status ->
                mainHandler.post { handleInitialized(status) }
            }
        }
    }

    private fun handleInitialized(status: Int) {
        if (released) return
        val tts = engine
        if (status == TextToSpeech.SUCCESS && tts != null) {
            val availability = runCatching { tts.setLanguage(Locale.CHINA) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            ttsReady = availability != TextToSpeech.LANG_MISSING_DATA &&
                availability != TextToSpeech.LANG_NOT_SUPPORTED
            Log.d(TAG, "tts init status=$status language=$availability ready=$ttsReady")
            runCatching { tts.setSpeechRate(SPEECH_RATE) }
            runCatching { tts.setPitch(SPEECH_PITCH) }
            runCatching { tts.setOnUtteranceProgressListener(progressListener) }
        } else {
            Log.w(TAG, "tts init failed status=$status, using bundled clips")
            ttsReady = false
            switchToClips()
        }
        initializing = false
        val actions = pendingActions.toList()
        pendingActions.clear()
        actions.forEach { it() }
    }

    // ---------- 对外接口 ----------

    /** 朗读题目，读完（或播报不可用）后回调。 */
    fun speakQuestion(question: Question, onDone: () -> Unit) {
        val clipNames = listOf(
            numberClip(question.a),
            operationClip(question.operation),
            numberClip(question.b)
        )
        speak(readableQuestion(question), clipNames, flush = true, onDone = onDone)
    }

    /** 最后 3 秒：先“嘟”一声再朗读秒数。 */
    fun announceCountdown(second: Int) {
        toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, BEEP_DURATION_MS)
        speak(second.toString(), listOf(numberClip(second)), flush = true)
    }

    /** 答对/答错判定，临时调高媒体音量后大声播报。 */
    fun speakVerdict(timeout: Boolean, correct: Boolean, onDone: (() -> Unit)? = null) {
        boostVolume()
        val text = when {
            correct -> "正确"
            timeout -> "时间到，错误"
            else -> "错误"
        }
        val clipNames = listOf(
            when {
                correct -> "verdict_correct.wav"
                timeout -> "verdict_timeout.wav"
                else -> "verdict_wrong.wav"
            }
        )
        speak(text, clipNames, flush = true) {
            restoreVolume()
            onDone?.invoke()
        }
        mainHandler.postDelayed({ restoreVolume() }, VOLUME_RESTORE_DELAY_MS)
    }

    /** 结算页：先报对错数量，再说“再接再厉”。 */
    fun speakSummary(correct: Int, wrong: Int, timeout: Int) {
        val textParts = mutableListOf("答对 $correct 题")
        val clipNames = mutableListOf("word_correct_count.wav", numberClip(correct), "word_unit.wav")
        if (wrong > 0) {
            textParts += "答错 $wrong 题"
            clipNames += listOf("word_wrong_count.wav", numberClip(wrong), "word_unit.wav")
        }
        if (timeout > 0) {
            textParts += "超时 $timeout 题"
            clipNames += listOf("word_timeout_count.wav", numberClip(timeout), "word_unit.wav")
        }
        speak(textParts.joinToString("，"), clipNames, flush = true)
        speak("再接再厉", listOf("summary_end.wav"), flush = false)
    }

    /** 试听：让用户快速确认手机真的能出声。 */
    fun preview() {
        speak("口算小达人，准备开始", listOf("preview.wav"), flush = true)
    }

    fun stop() {
        playToken++
        runCatching { engine?.stop() }
        clips.stop()
    }

    fun release() {
        released = true
        restoreVolume()
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { toneGenerator?.release() }
        runCatching {
            engine?.stop()
            engine?.shutdown()
        }
        engine = null
        clips.release()
        utterances.clear()
        pendingActions.clear()
    }

    // ---------- 内部实现 ----------

    private fun readableQuestion(question: Question): String = when (question.operation) {
        Operation.ADD -> "${question.a} 加 ${question.b}"
        Operation.SUB -> "${question.a} 减 ${question.b}"
        Operation.MUL -> "${question.a} 乘 ${question.b}"
        Operation.DIV -> "${question.a} 除以 ${question.b}"
    }

    private fun numberClip(value: Int): String = "num_$value.wav"

    private fun operationClip(operation: Operation): String = when (operation) {
        Operation.ADD -> "op_add.wav"
        Operation.SUB -> "op_sub.wav"
        Operation.MUL -> "op_mul.wav"
        Operation.DIV -> "op_div.wav"
    }

    private fun speak(
        text: String,
        clipNames: List<String>,
        flush: Boolean,
        onDone: (() -> Unit)? = null
    ) {
        if (released) {
            onDone?.invoke()
            return
        }
        if (initializing) {
            pendingActions += { speak(text, clipNames, flush, onDone) }
            return
        }
        val usableClips = clipNames.filter { clips.isAvailable(it) }
        if (flush) playToken++

        val tts = engine
        if (useClips || !ttsReady || tts == null) {
            playClips(usableClips, onDone)
            return
        }

        val utteranceId = "u${utteranceCounter++}"
        utterances[utteranceId] = Utterance(text, usableClips, onDone, SystemClock.elapsedRealtime())
        val queueMode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val result = runCatching { tts.speak(text, queueMode, null, utteranceId) }
            .getOrDefault(TextToSpeech.ERROR)
        if (result != TextToSpeech.SUCCESS) {
            Log.w(TAG, "tts speak failed result=$result text=$text")
            utterances.remove(utteranceId)
            switchToClips()
            playClips(usableClips, onDone)
        }
    }

    private fun handleFinished(utteranceId: String?, interrupted: Boolean) {
        val utterance = if (utteranceId == null) null else utterances.remove(utteranceId) ?: return
        if (interrupted) return
        val elapsed = SystemClock.elapsedRealtime() - utterance.startedAt
        if (elapsed < MIN_TTS_DURATION_MS) {
            Log.w(TAG, "tts produced no audio (${elapsed}ms) for '${utterance.text}', switching to clips")
            switchToClips()
            playClips(utterance.clipNames, utterance.onDone)
            return
        }
        utterance.onDone?.invoke()
    }

    private fun playClips(clipNames: List<String>, onDone: (() -> Unit)?) {
        if (clipNames.isEmpty()) {
            onDone?.invoke()
            return
        }
        val myToken = playToken
        clips.play(clipNames) {
            if (myToken == playToken) onDone?.invoke()
        }
    }

    private fun switchToClips() {
        if (useClips) return
        useClips = true
        ttsReady = false
        prefs.edit().putBoolean(KEY_USE_CLIPS, true).apply()
        runCatching { engine?.stop() }
    }

    private fun boostVolume() {
        val manager = audioManager ?: return
        if (savedVolume != UNSET_VOLUME) return
        val current = runCatching { manager.getStreamVolume(AudioManager.STREAM_MUSIC) }
            .getOrDefault(0)
        val max = runCatching { manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
            .getOrDefault(0)
        if (max <= 0 || current >= max) return
        savedVolume = current
        runCatching { manager.setStreamVolume(AudioManager.STREAM_MUSIC, max, 0) }
    }

    private fun restoreVolume() {
        val manager = audioManager ?: return
        val target = savedVolume
        if (target == UNSET_VOLUME) return
        savedVolume = UNSET_VOLUME
        runCatching { manager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
    }

    private companion object {
        const val TAG = "QuickMathVoice"
        const val KEY_USE_CLIPS = "use_clips"
        const val TONE_VOLUME = 90
        const val BEEP_DURATION_MS = 140
        const val SPEECH_RATE = 1.0f
        const val SPEECH_PITCH = 1.05f
        const val VOLUME_RESTORE_DELAY_MS = 3000L
        const val MIN_TTS_DURATION_MS = 150L
        const val UNSET_VOLUME = -1
    }
}
