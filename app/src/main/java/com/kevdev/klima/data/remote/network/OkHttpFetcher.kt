package com.kevdev.klima.data.remote.network

import com.kevdev.klima.BuildConfig
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor

/**
 * OkHttp-backed [HttpFetcher]. A descriptive User-Agent is always sent because MET Norway
 * requires it and other providers may throttle anonymous clients.
 */
class OkHttpFetcher(
    private val client: OkHttpClient = defaultClient(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : HttpFetcher {

    override suspend fun get(url: String, headers: Map<String, String>): String =
        withContext(ioDispatcher) {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", HttpFetcher.DEFAULT_USER_AGENT)
                .apply { headers.forEach { (name, value) -> header(name, value) } }
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw HttpStatusException(response.code, body.take(MAX_ERROR_BODY_CHARS))
                }
                if (body.isBlank()) {
                    throw HttpStatusException(response.code, "Empty response body")
                }
                body
            }
        }

    companion object {
        private const val MAX_ERROR_BODY_CHARS = 500
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(
                        HttpLoggingInterceptor().apply {
                            level = HttpLoggingInterceptor.Level.BASIC
                        },
                    )
                }
            }
            .build()
    }
}
