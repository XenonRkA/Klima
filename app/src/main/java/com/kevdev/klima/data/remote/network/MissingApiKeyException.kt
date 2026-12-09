package com.kevdev.klima.data.remote.network

/**
 * Thrown when a provider requires a free API key that has not been configured yet.
 */
class MissingApiKeyException(
    val provider: String,
) : Exception("$provider API key is not configured")
