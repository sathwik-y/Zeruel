package dev.sathwik.atlas.core.common

/** Domain result type. Avoids exceptions for expected failures across the action ladder. */
sealed interface AtlasResult<out T> {
    data class Success<out T>(val value: T) : AtlasResult<T>
    data class Failure(val error: String, val cause: Throwable? = null) : AtlasResult<Nothing>

    fun getOrNull(): T? = (this as? Success)?.value
}

inline fun <T, R> AtlasResult<T>.map(transform: (T) -> R): AtlasResult<R> = when (this) {
    is AtlasResult.Success -> AtlasResult.Success(transform(value))
    is AtlasResult.Failure -> this
}

inline fun <T, R> AtlasResult<T>.fold(
    onSuccess: (T) -> R,
    onFailure: (String) -> R,
): R = when (this) {
    is AtlasResult.Success -> onSuccess(value)
    is AtlasResult.Failure -> onFailure(error)
}
