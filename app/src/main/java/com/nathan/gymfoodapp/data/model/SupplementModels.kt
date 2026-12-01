package com.nathan.gymfoodapp.data.model

import kotlinx.serialization.Serializable

/**
 * A user-defined supplement to track (pill, creatine scoop, powder, ...). Nothing about it is
 * pill-specific: [dose] is a free-form label such as "1 pill", "5 g" or "1 scoop".
 */
@Serializable
data class Supplement(
    val id: String,
    val name: String,
    val dosesPerDay: Int = 1,
    val dose: String = ""
)

/** How many doses of each supplement (by [Supplement.id]) were taken on one day. */
@Serializable
data class SupplementDayLog(
    val dateIso: String,
    val counts: Map<String, Int> = emptyMap()
)
