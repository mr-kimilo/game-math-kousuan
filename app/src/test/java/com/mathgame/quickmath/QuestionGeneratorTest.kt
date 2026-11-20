package com.mathgame.quickmath

import com.mathgame.quickmath.logic.QuestionGenerator
import com.mathgame.quickmath.model.GameConfig
import com.mathgame.quickmath.model.Operation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuestionGeneratorTest {

    private val generator = QuestionGenerator(Random(42))

    @Test
    fun `generates requested number of questions`() {
        val config = GameConfig(
            operations = Operation.entries.toSet(),
            range = 100,
            questionCount = 25,
            secondsPerQuestion = 10
        )
        val questions = generator.generate(config, config.questionCount)
        assertEquals(25, questions.size)
    }

    @Test
    fun `addition operands and result stay inside range`() {
        val config = GameConfig(setOf(Operation.ADD), range = 100)
        repeat(500) {
            val question = generator.generate(config, 1).single()
            assertTrue(question.a in 1..100)
            assertTrue(question.b in 1..100)
            assertTrue(question.answer in 2..100)
            assertEquals(Operation.ADD, question.operation)
        }
    }

    @Test
    fun `subtraction never produces negative result`() {
        val config = GameConfig(setOf(Operation.SUB), range = 50)
        repeat(500) {
            val question = generator.generate(config, 1).single()
            assertTrue(question.a in 2..50)
            assertTrue(question.b in 1 until question.a)
            assertTrue(question.answer >= 1)
        }
    }

    @Test
    fun `multiplication uses table factors`() {
        val config = GameConfig(setOf(Operation.MUL), range = 100)
        repeat(500) {
            val question = generator.generate(config, 1).single()
            assertTrue(question.a in 2..9)
            assertTrue(question.b in 2..9)
            assertEquals(question.a * question.b, question.answer)
        }
    }

    @Test
    fun `division is always exact`() {
        val config = GameConfig(setOf(Operation.DIV), range = 100)
        repeat(500) {
            val question = generator.generate(config, 1).single()
            assertTrue(question.b in 2..9)
            assertTrue(question.answer in 1..9)
            assertEquals(0, question.a % question.b)
            assertEquals(question.a, question.b * question.answer)
        }
    }

    @Test
    fun `small range still yields valid addition questions`() {
        val config = GameConfig(setOf(Operation.ADD), range = 3)
        repeat(100) {
            val question = generator.generate(config, 1).single()
            assertTrue(question.answer <= 3)
            assertTrue(question.a >= 1 && question.b >= 1)
        }
    }

    @Test
    fun `only selected operations are generated`() {
        val config = GameConfig(setOf(Operation.MUL, Operation.DIV), range = 20)
        val questions = generator.generate(config, 40)
        assertTrue(questions.all { it.operation == Operation.MUL || it.operation == Operation.DIV })
        assertTrue(questions.any { it.operation == Operation.MUL })
        assertTrue(questions.any { it.operation == Operation.DIV })
    }

    @Test
    fun `empty selection falls back to addition`() {
        val config = GameConfig(operations = emptySet(), range = 10)
        val questions = generator.generate(config, 10)
        assertTrue(questions.all { it.operation == Operation.ADD })
    }

    @Test
    fun `consecutive questions are not duplicated`() {
        val config = GameConfig(Operation.entries.toSet(), range = 100)
        val questions = generator.generate(config, 60)
        assertEquals(60, questions.size)
        questions.zipWithNext().forEach { (first, second) ->
            assertNotEquals(first.text, second.text)
        }
    }
}
