package dev.sathwiky.zeruel.core.common

/** Domain result type. Avoids exceptions for expected failures across the action ladder. */
sealed interface ZeruelResult<out T> {
    data class Success<out T>(val value: T) : ZeruelResult<T>
    data class Failure(val error: String, val cause: Throwable? = null) : ZeruelResult<Nothing>

    fun getOrNull(): T? = (this as? Success)?.value
}

inline fun <T, R> ZeruelResult<T>.map(transform: (T) -> R): ZeruelResult<R> = when (this) {
    is ZeruelResult.Success -> ZeruelResult.Success(transform(value))
    is ZeruelResult.Failure -> this
}

inline fun <T, R> ZeruelResult<T>.fold(
    onSuccess: (T) -> R,
    onFailure: (String) -> R,
): R = when (this) {
    is ZeruelResult.Success -> onSuccess(value)
    is ZeruelResult.Failure -> onFailure(error)
}
