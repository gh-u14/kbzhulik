package app.kbzhulik.ui.common

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Как `runCatching`, но не глотает отмену корутины. */
inline fun <T> attempt(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (error: CancellationException) {
    throw error
} catch (error: Exception) {
    Result.failure(error)
}

/** Защита сохранения от двойного нажатия: пока работа идёт, повторный запуск игнорируется. */
class SubmitLock(
    private val scope: CoroutineScope,
    private val onBusyChanged: (Boolean) -> Unit,
) {
    private val busy = AtomicBoolean(false)

    fun run(block: suspend () -> Unit) {
        if (!busy.compareAndSet(false, true)) return
        onBusyChanged(true)
        scope.launch {
            try {
                block()
            } finally {
                busy.set(false)
                onBusyChanged(false)
            }
        }
    }
}
