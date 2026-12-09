package com.kevdev.klima.core

import kotlinx.serialization.json.Json

/**
 * Shared JSON configuration: providers grow fields over time, so unknown keys are ignored
 * and defaults are used for missing ones.
 */
object DefaultJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        explicitNulls = false
    }
}
