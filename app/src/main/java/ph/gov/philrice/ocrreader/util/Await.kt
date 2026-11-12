package ph.gov.philrice.ocrreader.util

import com.google.android.gms.tasks.Task
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

internal suspend fun <T> ListenableFuture<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addListener(
        {
            if (!continuation.isActive) return@addListener
            try {
                continuation.resume(get())
            } catch (error: ExecutionException) {
                continuation.resumeWithException(error.cause ?: error)
            } catch (error: java.util.concurrent.CancellationException) {
                continuation.cancel()
            } catch (error: Throwable) {
                continuation.resumeWithException(error)
            }
        },
        Executor { command -> command.run() },
    )
    continuation.invokeOnCancellation { cancel(true) }
}

internal suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (!continuation.isActive) return@addOnCompleteListener
        val exception = task.exception
        val result = task.result
        when {
            exception != null -> continuation.resumeWithException(exception)
            task.isCanceled -> continuation.cancel()
            result != null -> continuation.resume(result)
            else -> continuation.resumeWithException(IllegalStateException("Missing task result"))
        }
    }
}
