package com.kevdev.klima.core

import kotlinx.coroutines.CancellationException

/**
 * Like [runCatching] but never swallows coroutine cancellation.
 */
suspend inline fun <T> safeResult(crossinline block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (throwable: Throwable) {
    Result.failure(throwable)
}
