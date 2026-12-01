package com.nathan.gymfoodapp.util

import kotlin.math.roundToInt

object MathExpressionEvaluator {

    /**
     * Checks if the input contains math operators, brackets, or equation symbols.
     */
    fun isEquation(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return false
        // Contains multiplication, division, brackets, addition, or binary subtraction
        if (trimmed.any { it in "*xX×•/÷:()[]" }) return true
        if (trimmed.contains('+')) return true
        // If it contains minus that isn't just a leading negative sign
        val afterFirst = if (trimmed.startsWith('-')) trimmed.substring(1) else trimmed
        return afterFirst.contains('-')
    }

    /**
     * Evaluates a mathematical expression and returns the resulting [Double], or null if invalid.
     */
    fun evaluate(input: String): Double? {
        val sanitized = sanitize(input)
        if (sanitized.isEmpty()) return null

        return try {
            val parser = Parser(sanitized)
            val result = parser.parse()
            if (result.isInfinite() || result.isNaN()) null else result
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Evaluates the expression, or if it is currently incomplete (e.g. user is typing "16 * " or "(10 + 5"),
     * tries evaluating the valid portion so far for smooth live preview.
     */
    fun evaluatePreview(input: String): Double? {
        val direct = evaluate(input)
        if (direct != null) return direct

        fun tryWithClosedParens(expr: String): Double? {
            if (expr.isEmpty()) return null
            val openCount = expr.count { it == '(' }
            val closeCount = expr.count { it == ')' }
            val candidate = if (openCount > closeCount) {
                expr + ")".repeat(openCount - closeCount)
            } else {
                expr
            }
            return evaluate(candidate)
        }

        var trimmed = sanitize(input)
        tryWithClosedParens(trimmed)?.let { return it }

        // Strip trailing operators, decimal points, or open parentheses repeatedly
        while (trimmed.isNotEmpty() && (trimmed.last() in "+-*/(." || trimmed.last().isWhitespace())) {
            trimmed = trimmed.dropLast(1).trim()
            tryWithClosedParens(trimmed)?.let { return it }
        }
        return null
    }

    /** Rounds to a non-negative Int (negative results become 0, huge ones are capped). */
    fun roundToInteger(value: Double): Int {
        if (value.isNaN()) return 0
        return value.coerceIn(0.0, Int.MAX_VALUE.toDouble()).roundToInt()
    }

    private fun sanitize(input: String): String {
        var s = input
            .replace('×', '*')
            .replace(Regex("(?<![A-Za-z])[xX](?![A-Za-z])"), "*")
            .replace('•', '*')
            .replace('÷', '/')
            .replace(':', '/')
            .replace(',', '.')
            .replace('[', '(')
            .replace(']', ')')
            // Strip common unit strings like kcal, cal, g, kg, ml
            .replace(Regex("(?i)(?<![a-z])(kcal|cal|kg|g|ml)(?![a-z])"), "")
            .filterNot { it.isWhitespace() }

        // Support implicit multiplication e.g. 2(3) -> 2*(3) and (2)(3) -> (2)*(3)
        s = s.replace(Regex("(\\d)\\("), "$1*(")
        s = s.replace(Regex("\\)(\\d)"), ")*$1")
        s = s.replace(Regex("\\)\\("), ")*(")

        return s
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parse(): Double {
            val value = parseExpression()
            if (pos < src.length) {
                throw IllegalArgumentException("Unexpected character at $pos: ${src[pos]}")
            }
            return value
        }

        // expr = term ( ('+' | '-') term )*
        private fun parseExpression(): Double {
            var v = parseTerm()
            while (pos < src.length) {
                val c = src[pos]
                if (c == '+' || c == '-') {
                    pos++
                    val right = parseTerm()
                    if (c == '+') v += right else v -= right
                } else {
                    break
                }
            }
            return v
        }

        // term = factor ( ('*' | '/') factor )*
        private fun parseTerm(): Double {
            var v = parseFactor()
            while (pos < src.length) {
                val c = src[pos]
                if (c == '*' || c == '/') {
                    pos++
                    val right = parseFactor()
                    if (c == '*') {
                        v *= right
                    } else {
                        if (right == 0.0) throw ArithmeticException("Division by zero")
                        v /= right
                    }
                } else {
                    break
                }
            }
            return v
        }

        // factor = ('+' | '-') factor | '(' expr ')' | number
        private fun parseFactor(): Double {
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end")
            val c = src[pos]
            if (c == '+') {
                pos++
                return parseFactor()
            }
            if (c == '-') {
                pos++
                return -parseFactor()
            }
            if (c == '(') {
                pos++
                val v = parseExpression()
                if (pos < src.length && src[pos] == ')') {
                    pos++
                } else {
                    throw IllegalArgumentException("Unmatched '('")
                }
                return v
            }
            return parseNumber()
        }

        private fun parseNumber(): Double {
            val start = pos
            var hasDot = false
            while (pos < src.length) {
                val ch = src[pos]
                if (ch.isDigit()) {
                    pos++
                } else if (ch == '.' && !hasDot) {
                    hasDot = true
                    pos++
                } else {
                    break
                }
            }
            if (start == pos) throw IllegalArgumentException("Expected number at $pos")
            return src.substring(start, pos).toDouble()
        }
    }
}
