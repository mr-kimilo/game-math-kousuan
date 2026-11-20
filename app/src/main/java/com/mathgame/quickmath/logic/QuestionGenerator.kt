package com.mathgame.quickmath.logic

import com.mathgame.quickmath.model.GameConfig
import com.mathgame.quickmath.model.Operation
import com.mathgame.quickmath.model.Question
import kotlin.random.Random

/**
 * 根据配置生成题目。
 *
 * 规则：
 * - 加法和减法：参与运算的数字与结果都不超过所选范围（减法结果不为负）。
 * - 乘法和除法：因数控制在 2..9（乘法口诀范围），范围较小时自动收窄。
 */
class QuestionGenerator(private val random: Random = Random.Default) {

    fun generate(config: GameConfig, count: Int): List<Question> {
        val operations = config.operations.ifEmpty { setOf(Operation.ADD) }.toList()
        val questions = ArrayList<Question>(count)
        var previous: Question? = null
        repeat(count) {
            var question = nextQuestion(config, operations)
            var guard = 0
            while (previous != null && question.text == previous.text && guard < 12) {
                question = nextQuestion(config, operations)
                guard++
            }
            questions += question
            previous = question
        }
        return questions
    }

    private fun nextQuestion(config: GameConfig, operations: List<Operation>): Question {
        val operation = operations[random.nextInt(operations.size)]
        val range = config.range.coerceAtLeast(2)
        return when (operation) {
            Operation.ADD -> {
                val a = random.nextInt(1, range)
                val b = random.nextInt(1, range - a + 1)
                Question(a, b, operation)
            }

            Operation.SUB -> {
                val a = random.nextInt(2, range + 1)
                val b = random.nextInt(1, a)
                Question(a, b, operation)
            }

            Operation.MUL -> {
                val max = minOf(9, range).coerceAtLeast(2)
                Question(random.nextInt(2, max + 1), random.nextInt(2, max + 1), operation)
            }

            Operation.DIV -> {
                val max = minOf(9, range).coerceAtLeast(2)
                val divisor = random.nextInt(2, max + 1)
                val quotient = random.nextInt(1, max + 1)
                Question(divisor * quotient, divisor, operation)
            }
        }
    }
}
