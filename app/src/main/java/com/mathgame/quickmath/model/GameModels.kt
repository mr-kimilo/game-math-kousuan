package com.mathgame.quickmath.model

/**
 * 四则运算类型。
 */
enum class Operation(val symbol: String, val label: String) {
    ADD("+", "加法"),
    SUB("−", "减法"),
    MUL("×", "乘法"),
    DIV("÷", "除法")
}

data class GameConfig(
    val operations: Set<Operation> = setOf(Operation.ADD, Operation.SUB),
    val range: Int = 20,
    val questionCount: Int = 10,
    val secondsPerQuestion: Int = 10
) {
    val operationsLabel: String
        get() = Operation.entries.filter { it in operations }.joinToString("") { it.label }

    val label: String
        get() = "$operationsLabel · ${range}以内 · ${questionCount}题 · ${secondsPerQuestion}秒"
}

data class Question(val a: Int, val b: Int, val operation: Operation) {
    val answer: Int
        get() = when (operation) {
            Operation.ADD -> a + b
            Operation.SUB -> a - b
            Operation.MUL -> a * b
            Operation.DIV -> a / b
        }

    val text: String
        get() = "$a ${operation.symbol} $b"
}

data class QuestionResult(
    val question: Question,
    val input: String,
    val correct: Boolean,
    val timedOut: Boolean,
    val elapsedMs: Long
)

data class ScoreRecord(
    val timestamp: Long,
    val configLabel: String,
    val correct: Int,
    val total: Int,
    val totalMs: Long,
    val timeoutCount: Int,
    val wrongCount: Int,
    val bestStreak: Int
) {
    val accuracy: Int
        get() = if (total == 0) 0 else Math.round(correct * 100f / total)

    val avgMs: Long
        get() = if (total == 0) 0 else totalMs / total
}
