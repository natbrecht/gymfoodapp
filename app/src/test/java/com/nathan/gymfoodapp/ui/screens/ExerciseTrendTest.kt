package com.nathan.gymfoodapp.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseTrendTest {

    @Test
    fun capsTrendToLastFivePointsWhenLivePointPresent() {
        val past = listOf(80.0, 82.5, 85.0, 87.5, 90.0)
        val result = buildTrendPoints(past, livePoint = 92.5)
        assertEquals(listOf(82.5, 85.0, 87.5, 90.0, 92.5), result)
    }

    @Test
    fun keepsLastFivePastPointsWhenLivePointIsZero() {
        val past = listOf(75.0, 80.0, 82.5, 85.0, 87.5, 90.0)
        val result = buildTrendPoints(past, livePoint = 0.0)
        assertEquals(listOf(80.0, 82.5, 85.0, 87.5, 90.0), result)
    }

    @Test
    fun returnsAllAvailablePointsWhenFewerThanFive() {
        val past = listOf(80.0, 85.0)
        val result = buildTrendPoints(past, livePoint = 87.5)
        assertEquals(listOf(80.0, 85.0, 87.5), result)
    }
}
