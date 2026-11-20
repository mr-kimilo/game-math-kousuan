package com.mathgame.quickmath.data

import android.content.Context
import android.content.SharedPreferences
import com.mathgame.quickmath.model.GameConfig
import com.mathgame.quickmath.model.Operation
import com.mathgame.quickmath.model.ScoreRecord
import org.json.JSONArray
import org.json.JSONObject

/**
 * 使用 SharedPreferences 持久化历史成绩与上次使用的设置。
 */
class RecordStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("quick_math", Context.MODE_PRIVATE)

    fun records(): List<ScoreRecord> {
        val raw = prefs.getString(KEY_RECORDS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                ScoreRecord(
                    timestamp = item.optLong("timestamp"),
                    configLabel = item.optString("config"),
                    correct = item.optInt("correct"),
                    total = item.optInt("total"),
                    totalMs = item.optLong("totalMs"),
                    timeoutCount = item.optInt("timeouts"),
                    wrongCount = item.optInt("wrong"),
                    bestStreak = item.optInt("streak")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun add(record: ScoreRecord): List<ScoreRecord> {
        val updated = (listOf(record) + records()).take(MAX_RECORDS)
        prefs.edit().putString(KEY_RECORDS, toJson(updated)).apply()
        return updated
    }

    fun clear() {
        prefs.edit().remove(KEY_RECORDS).apply()
    }

    fun bestFor(configLabel: String): ScoreRecord? =
        records()
            .filter { it.configLabel == configLabel }
            .sortedWith(compareByDescending<ScoreRecord> { it.correct }.thenBy { it.totalMs })
            .firstOrNull()

    fun saveConfig(config: GameConfig) {
        prefs.edit()
            .putString(KEY_OPERATIONS, config.operations.joinToString(",") { it.name })
            .putInt(KEY_RANGE, config.range)
            .putInt(KEY_COUNT, config.questionCount)
            .putInt(KEY_SECONDS, config.secondsPerQuestion)
            .apply()
    }

    fun loadVoiceEnabled(): Boolean = prefs.getBoolean(KEY_VOICE, true)

    fun saveVoiceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOICE, enabled).apply()
    }

    fun loadConfig(): GameConfig? {
        val operations = prefs.getString(KEY_OPERATIONS, null) ?: return null
        val ops = operations.split(",")
            .mapNotNull { name -> Operation.entries.firstOrNull { it.name == name } }
            .toSet()
        if (ops.isEmpty()) return null
        return GameConfig(
            operations = ops,
            range = prefs.getInt(KEY_RANGE, 20),
            questionCount = prefs.getInt(KEY_COUNT, 10),
            secondsPerQuestion = prefs.getInt(KEY_SECONDS, 10)
        )
    }

    private fun toJson(records: List<ScoreRecord>): String {
        val array = JSONArray()
        records.forEach { record ->
            array.put(
                JSONObject()
                    .put("timestamp", record.timestamp)
                    .put("config", record.configLabel)
                    .put("correct", record.correct)
                    .put("total", record.total)
                    .put("totalMs", record.totalMs)
                    .put("timeouts", record.timeoutCount)
                    .put("wrong", record.wrongCount)
                    .put("streak", record.bestStreak)
            )
        }
        return array.toString()
    }

    private companion object {
        const val KEY_RECORDS = "records"
        const val KEY_OPERATIONS = "config_operations"
        const val KEY_RANGE = "config_range"
        const val KEY_COUNT = "config_count"
        const val KEY_SECONDS = "config_seconds"
        const val KEY_VOICE = "config_voice"
        const val MAX_RECORDS = 50
    }
}
