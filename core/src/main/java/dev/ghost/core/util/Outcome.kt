package dev.ghost.core.util

/**
 * Wrapper hasil yang distinguishes antara kegagalan yang dijangka (domain)
 * dan ralat tak dijangka (teknikal).
 */
sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val error: Throwable, val cause: String? = null) : Outcome<Nothing>

    val valueOrNull: T?
        get() = (this as? Success)?.value

    fun <R> map(transform: (T) -> R): Outcome<R> = when (this) {
        is Success -> Success(transform(value))
        is Failure -> this
    }
}

/**
 * Provider dispatcher supaya boleh di-fake dalam unit test.
 */
interface AppDispatchers {
    val main: kotlinx.coroutines.CoroutineDispatcher
    val io: kotlinx.coroutines.CoroutineDispatcher
    val default: kotlinx.coroutines.CoroutineDispatcher
}

class DefaultAppDispatchers : AppDispatchers {
    override val main: kotlinx.coroutines.CoroutineDispatcher =
        kotlinx.coroutines.Dispatchers.Main
    override val io: kotlinx.coroutines.CoroutineDispatcher =
        kotlinx.coroutines.Dispatchers.IO
    override val default: kotlinx.coroutines.CoroutineDispatcher =
        kotlinx.coroutines.Dispatchers.Default
}

/**
 * Sumber masa yang boleh di-fake (untuk ujian auto-restart & rate limit).
 */
fun interface TimeProvider {
    fun nowMillis(): Long
}

object SystemTimeProvider : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}
