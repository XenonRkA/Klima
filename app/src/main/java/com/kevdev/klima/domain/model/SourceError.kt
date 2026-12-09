package com.kevdev.klima.domain.model

/**
 * User-facing category for a provider failure. The UI maps it to a localized message.
 */
enum class SourceError {
    MISSING_API_KEY,
    NETWORK,
    SERVER,
    UNKNOWN,
}
