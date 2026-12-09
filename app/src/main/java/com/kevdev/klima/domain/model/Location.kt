package com.kevdev.klima.domain.model

import java.time.ZoneId

/**
 * A place the user follows. [id] is stable and used as the cache key.
 */
data class Location(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val zoneId: ZoneId = LA_PAMPA_ZONE,
) {
    companion object {
        val LA_PAMPA_ZONE: ZoneId = ZoneId.of("America/Argentina/Salta")
    }
}

/**
 * Built-in locations for the closed beta in La Pampa, Argentina.
 */
object DefaultLocations {
    val SANTA_ROSA = Location(
        id = "santa_rosa",
        name = "Santa Rosa",
        latitude = -36.6167,
        longitude = -64.2833,
    )

    val DOBLAS = Location(
        id = "doblas",
        name = "Doblas",
        latitude = -37.1500,
        longitude = -64.0167,
    )

    val MACACHIN = Location(
        id = "macachin",
        name = "Macachín",
        latitude = -37.1333,
        longitude = -63.6667,
    )

    val ALL: List<Location> = listOf(SANTA_ROSA, DOBLAS, MACACHIN)

    fun byId(id: String?): Location = ALL.firstOrNull { it.id == id } ?: SANTA_ROSA
}
