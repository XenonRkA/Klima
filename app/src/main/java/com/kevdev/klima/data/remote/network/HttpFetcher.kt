package com.kevdev.klima.data.remote.network

/**
 * Minimal HTTP abstraction so adapters stay testable without a real network stack.
 */
interface HttpFetcher {
    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): String

    companion object {
        /** Descriptive User-Agent required by MET Norway and good practice everywhere else. */
        const val DEFAULT_USER_AGENT = "KlimaAndroidApp/1.0 (com.kevdev.klima; klima-beta-app)"
    }
}

class HttpStatusException(
    val statusCode: Int,
    val responseBody: String? = null,
) : Exception("HTTP $statusCode")
