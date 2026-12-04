package com.lucrometro.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SimulationTest {
    @Test
    fun `matches the figures of the approved design`() {
        val years = simulate(start = 42_899.20, added = 6_000.0, growthPercent = 6.68, years = 20)
        assertEquals(51_946.0, years.first().value, 0.5)
        assertEquals(401_089.0, years.last().value, 0.5)
        assertEquals(162_899.20, years.last().putIn, 1e-6)
    }

    @Test
    fun `no growth is just what was put in`() {
        val last = simulate(start = 1_000.0, added = 600.0, growthPercent = 0.0, years = 3).last()
        assertEquals(2_800.0, last.value, 1e-6)
        assertEquals(0.0, last.growth, 1e-6)
    }
}
