package com.nathan.gymfoodapp.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MathExpressionEvaluatorTest {

    @Test
    fun evaluatesPrecedenceAndParentheses() {
        assertEquals(14.0, MathExpressionEvaluator.evaluate("2+3*4")!!, 1e-9)
        assertEquals(20.0, MathExpressionEvaluator.evaluate("(2+3)*4")!!, 1e-9)
    }

    @Test
    fun supportsAlternativeSymbolsAndImplicitMultiplication() {
        assertEquals(6.0, MathExpressionEvaluator.evaluate("2×3")!!, 1e-9)
        assertEquals(5.0, MathExpressionEvaluator.evaluate("10÷2")!!, 1e-9)
        assertEquals(6.0, MathExpressionEvaluator.evaluate("2(3)")!!, 1e-9)
    }

    @Test
    fun stripsUnitsAndAcceptsCommaDecimals() {
        assertEquals(250.5, MathExpressionEvaluator.evaluate("250,5 kcal")!!, 1e-9)
    }

    @Test
    fun unitsAttachedToNumbersAreStrippedButWordsAreNotMangled() {
        assertEquals(250.0, MathExpressionEvaluator.evaluate("250g")!!, 1e-9)
        assertEquals(350.0, MathExpressionEvaluator.evaluate("200kcal+150kcal")!!, 1e-9)
        assertNull(MathExpressionEvaluator.evaluate("Maxi"))
    }

    @Test
    fun rejectsInvalidInput() {
        assertNull(MathExpressionEvaluator.evaluate(""))
        assertNull(MathExpressionEvaluator.evaluate("1/0"))
        assertNull(MathExpressionEvaluator.evaluate("(1+2"))
        assertNull(MathExpressionEvaluator.evaluate("abc"))
    }

    @Test
    fun previewHandlesIncompleteInput() {
        assertEquals(16.0, MathExpressionEvaluator.evaluatePreview("16 * ")!!, 1e-9)
        assertEquals(15.0, MathExpressionEvaluator.evaluatePreview("(10 + 5")!!, 1e-9)
    }

    @Test
    fun detectsEquations() {
        assertTrue(MathExpressionEvaluator.isEquation("2+2"))
        assertFalse(MathExpressionEvaluator.isEquation("-5"))
        assertFalse(MathExpressionEvaluator.isEquation("42"))
    }

    @Test
    fun roundsToNonNegativeInt() {
        assertEquals(54, MathExpressionEvaluator.roundToInteger(53.6))
        assertEquals(0, MathExpressionEvaluator.roundToInteger(-3.0))
        assertEquals(Int.MAX_VALUE, MathExpressionEvaluator.roundToInteger(1e15))
    }
}
