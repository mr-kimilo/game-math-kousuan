package com.mathgame.quickmath

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mathgame.quickmath.data.RecordStore
import com.mathgame.quickmath.logic.QuestionGenerator
import com.mathgame.quickmath.model.GameConfig
import com.mathgame.quickmath.model.Operation
import com.mathgame.quickmath.model.Question
import com.mathgame.quickmath.model.QuestionResult
import com.mathgame.quickmath.model.ScoreRecord
import com.mathgame.quickmath.voice.VoiceAssistant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class Phase { SETUP, PLAYING, FINISHED }

enum class Feedback { CORRECT, WRONG, TIMEOUT }

data class GameUiState(
    val phase: Phase = Phase.SETUP,
    val config: GameConfig = GameConfig(),
    val questions: List<Question> = emptyList(),
    val index: Int = 0,
    val input: String = "",
    val remainingMs: Long = 0L,
    val results: List<QuestionResult> = emptyList(),
    val feedback: Feedback? = null,
    val records: List<ScoreRecord> = emptyList(),
    val showRecords: Boolean = false,
    val confirmExit: Boolean = false,
    val isNewBest: Boolean = false,
    val voiceEnabled: Boolean = true,
    val readingQuestion: Boolean = false
) {
    val currentQuestion: Question?
        get() = questions.getOrNull(index)

    val budgetMs: Long
        get() = config.secondsPerQuestion * 1000L

    val correctCount: Int
        get() = results.count { it.correct }
}

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val store = RecordStore(application)
    private val generator = QuestionGenerator()
    private val voice = VoiceAssistant(application)

    var uiState by mutableStateOf(GameUiState())
        private set

    private var timerJob: Job? = null
    private var feedbackJob: Job? = null
    private var questionStartAt = 0L
    private var questionBudgetMs = 0L
    private var paused = false
    private var lastAnnouncedSecond = 0

    init {
        val savedConfig = store.loadConfig() ?: GameConfig()
        uiState = uiState.copy(
            config = savedConfig,
            records = store.records(),
            voiceEnabled = store.loadVoiceEnabled()
        )
    }

    // ---------- 设置页 ----------

    fun toggleVoice() {
        val enabled = !uiState.voiceEnabled
        store.saveVoiceEnabled(enabled)
        if (!enabled) voice.stop()
        uiState = uiState.copy(voiceEnabled = enabled)
    }

    fun previewVoice() {
        voice.preview()
    }

    fun toggleOperation(operation: Operation) {
        val current = uiState.config.operations
        val updated = if (operation in current) current - operation else current + operation
        uiState = uiState.copy(config = uiState.config.copy(operations = updated))
    }

    fun setRange(range: Int) {
        uiState = uiState.copy(config = uiState.config.copy(range = range))
    }

    fun setQuestionCount(count: Int) {
        uiState = uiState.copy(config = uiState.config.copy(questionCount = count))
    }

    fun setSeconds(seconds: Int) {
        uiState = uiState.copy(config = uiState.config.copy(secondsPerQuestion = seconds))
    }

    fun showRecords(show: Boolean) {
        uiState = uiState.copy(showRecords = show)
    }

    fun clearRecords() {
        store.clear()
        uiState = uiState.copy(records = emptyList())
    }

    // ---------- 游戏流程 ----------

    fun startGame() {
        if (uiState.config.operations.isEmpty()) return
        store.saveConfig(uiState.config)
        val questions = generator.generate(uiState.config, uiState.config.questionCount)
        paused = false
        uiState = uiState.copy(
            phase = Phase.PLAYING,
            questions = questions,
            index = 0,
            input = "",
            results = emptyList(),
            feedback = null,
            confirmExit = false,
            isNewBest = false,
            showRecords = false
        )
        beginQuestion()
    }

    fun pressDigit(digit: Int) {
        if (uiState.phase != Phase.PLAYING || uiState.feedback != null) return
        val raw = uiState.input + digit
        val normalized = if (raw.length > 1) raw.trimStart('0') else raw
        uiState = uiState.copy(input = normalized.take(MAX_ANSWER_LENGTH))
    }

    fun pressDelete() {
        if (uiState.phase != Phase.PLAYING || uiState.feedback != null) return
        uiState = uiState.copy(input = uiState.input.dropLast(1))
    }

    fun submitAnswer() {
        if (uiState.phase != Phase.PLAYING) return
        if (uiState.input.isEmpty() && uiState.feedback == null) return
        submit(timedOut = false)
    }

    fun requestExit() {
        if (uiState.confirmExit) return
        pause()
        uiState = uiState.copy(confirmExit = true)
    }

    fun dismissExit() {
        uiState = uiState.copy(confirmExit = false)
        resume()
    }

    fun exitToSetup() {
        stopJobs()
        voice.stop()
        paused = false
        uiState = uiState.copy(
            phase = Phase.SETUP,
            questions = emptyList(),
            index = 0,
            input = "",
            results = emptyList(),
            feedback = null,
            confirmExit = false,
            isNewBest = false,
            readingQuestion = false
        )
    }

    fun playAgain() {
        startGame()
    }

    fun backToSetup() {
        exitToSetup()
    }

    fun openRecords(show: Boolean) {
        uiState = uiState.copy(showRecords = show, records = store.records())
    }

    // ---------- 计时 ----------

    private fun beginQuestion() {
        questionBudgetMs = uiState.budgetMs
        lastAnnouncedSecond = 0
        uiState = uiState.copy(
            remainingMs = questionBudgetMs,
            input = "",
            feedback = null,
            readingQuestion = false
        )
        if (paused) return
        readQuestionThenStart()
    }

    /** 先朗读题目，读完后再开始计时；语音不可用时立即开始。 */
    private fun readQuestionThenStart() {
        val question = uiState.currentQuestion
        if (question == null || !uiState.voiceEnabled) {
            uiState = uiState.copy(readingQuestion = false)
            startQuestionTimer()
            return
        }
        uiState = uiState.copy(readingQuestion = true)
        voice.speakQuestion(question) {
            if (paused || uiState.phase != Phase.PLAYING || uiState.feedback != null) return@speakQuestion
            if (!uiState.readingQuestion) return@speakQuestion
            uiState = uiState.copy(readingQuestion = false)
            startQuestionTimer()
        }
    }

    private fun startQuestionTimer() {
        if (uiState.phase != Phase.PLAYING || uiState.feedback != null || paused) return
        startCountdown(uiState.remainingMs)
    }

    private fun startCountdown(remainingMs: Long) {
        timerJob?.cancel()
        questionStartAt = SystemClock.elapsedRealtime()
        val limit = remainingMs
        uiState = uiState.copy(remainingMs = limit)
        timerJob = viewModelScope.launch {
            while (true) {
                delay(TICK_MS)
                val elapsed = SystemClock.elapsedRealtime() - questionStartAt
                val left = (limit - elapsed).coerceAtLeast(0L)
                uiState = uiState.copy(remainingMs = left)
                announceCountdown(left)
                if (left <= 0L) {
                    timerJob = null
                    submit(timedOut = true)
                    return@launch
                }
            }
        }
    }

    /** 最后 3 秒：嘟声 + 朗读 3、2、1。 */
    private fun announceCountdown(remainingMs: Long) {
        if (!uiState.voiceEnabled || remainingMs <= 0L) return
        val second = ((remainingMs + 999L) / 1000L).toInt()
        if (second !in 1..3 || second == lastAnnouncedSecond) return
        lastAnnouncedSecond = second
        voice.announceCountdown(second)
    }

    fun pause() {
        if (uiState.phase != Phase.PLAYING || paused) return
        paused = true
        timerJob?.cancel()
        timerJob = null
        voice.stop()
    }

    fun resume() {
        if (uiState.phase != Phase.PLAYING || !paused) return
        paused = false
        if (uiState.feedback != null) return
        if (uiState.readingQuestion) {
            readQuestionThenStart()
        } else if (uiState.remainingMs > 0L) {
            startCountdown(uiState.remainingMs)
        }
    }

    // ---------- 内部逻辑 ----------

    private fun submit(timedOut: Boolean) {
        if (uiState.feedback != null) return
        val question = uiState.currentQuestion ?: return
        timerJob?.cancel()
        timerJob = null

        val input = uiState.input
        val isCorrect = !timedOut && input.isNotEmpty() && input.toIntOrNull() == question.answer
        val elapsed = (questionBudgetMs - uiState.remainingMs).coerceIn(0L, questionBudgetMs)
        val result = QuestionResult(question, input, isCorrect, timedOut, elapsed)
        val results = uiState.results + result

        uiState = uiState.copy(
            results = results,
            readingQuestion = false,
            feedback = when {
                isCorrect -> Feedback.CORRECT
                timedOut -> Feedback.TIMEOUT
                else -> Feedback.WRONG
            }
        )

        val verdictSpoken = CompletableDeferred<Unit>()
        if (uiState.voiceEnabled) {
            voice.speakVerdict(timedOut = timedOut, correct = isCorrect) { verdictSpoken.complete(Unit) }
        } else {
            verdictSpoken.complete(Unit)
        }

        feedbackJob?.cancel()
        feedbackJob = viewModelScope.launch {
            withTimeoutOrNull(VERDICT_MAX_WAIT_MS) { verdictSpoken.await() }
            delay(if (isCorrect) CORRECT_PAUSE_MS else WRONG_PAUSE_MS)
            if (uiState.phase != Phase.PLAYING) return@launch
            if (uiState.index >= uiState.questions.lastIndex) {
                finishGame()
            } else {
                uiState = uiState.copy(index = uiState.index + 1)
                beginQuestion()
            }
        }
    }

    private fun finishGame() {
        stopJobs()
        val results = uiState.results
        val total = results.size
        val correct = results.count { it.correct }
        val timeoutCount = results.count { it.timedOut }
        val wrongCount = total - correct - timeoutCount
        val totalMs = results.sumOf { it.elapsedMs }
        val configLabel = uiState.config.label

        val previousBest = store.bestFor(configLabel)
        val isNewBest = previousBest == null ||
            correct > previousBest.correct ||
            (correct == previousBest.correct && totalMs < previousBest.totalMs)

        val record = ScoreRecord(
            timestamp = System.currentTimeMillis(),
            configLabel = configLabel,
            correct = correct,
            total = total,
            totalMs = totalMs,
            timeoutCount = timeoutCount,
            wrongCount = wrongCount,
            bestStreak = longestStreak(results)
        )
        val records = store.add(record)
        store.saveConfig(uiState.config)

        uiState = uiState.copy(
            phase = Phase.FINISHED,
            remainingMs = 0L,
            feedback = null,
            records = records,
            isNewBest = isNewBest
        )

        if (uiState.voiceEnabled) {
            voice.speakSummary(correct, wrongCount, timeoutCount)
        }
    }

    private fun longestStreak(results: List<QuestionResult>): Int {
        var best = 0
        var current = 0
        results.forEach { result ->
            if (result.correct) {
                current++
                if (current > best) best = current
            } else {
                current = 0
            }
        }
        return best
    }

    private fun stopJobs() {
        timerJob?.cancel()
        timerJob = null
        feedbackJob?.cancel()
        feedbackJob = null
    }

    override fun onCleared() {
        stopJobs()
        voice.release()
        super.onCleared()
    }

    private companion object {
        const val TICK_MS = 50L
        const val MAX_ANSWER_LENGTH = 3
        const val CORRECT_PAUSE_MS = 300L
        const val WRONG_PAUSE_MS = 900L
        const val VERDICT_MAX_WAIT_MS = 2500L
    }
}
