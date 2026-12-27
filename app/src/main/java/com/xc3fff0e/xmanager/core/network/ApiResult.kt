package com.xc3fff0e.xmanager.core.network

/** One result type for the whole data layer; no exception reaches the UI. */
sealed interface ApiResult<out T> {
    data class Success<T>(
        val data: T,
        /** Non-fatal notes, e.g. "showing the cached catalogue". */
        val warnings: List<String> = emptyList(),
    ) : ApiResult<T>

    data class Error(
        val message: String,
        val cause: Throwable? = null,
    ) : ApiResult<Nothing>
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data), warnings)
    is ApiResult.Error -> this
}
