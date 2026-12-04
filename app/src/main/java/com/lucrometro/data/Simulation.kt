package com.lucrometro.data

import kotlin.math.pow

/** The simulated money at the end of year [year] (1 is the first). [putIn] includes the starting amount. */
data class SimYear(val year: Int, val value: Double, val putIn: Double) {
    val growth: Double get() = value - putIn
}

/**
 * The growth simulator (decisions 0060, 0061): [start] grows by [growthPercent] a year, and a twelfth of [added] goes in
 * at the end of each month, compounding at the monthly equivalent of the yearly growth.
 */
fun simulate(start: Double, added: Double, growthPercent: Double, years: Int): List<SimYear> {
    val monthly = (1 + growthPercent / 100).pow(1.0 / 12)
    var value = start
    return (1..years).map { year ->
        repeat(12) { value = value * monthly + added / 12 }
        SimYear(year, value, start + added * year)
    }
}
