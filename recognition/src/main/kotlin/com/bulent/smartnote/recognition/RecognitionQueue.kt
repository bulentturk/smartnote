package com.bulent.smartnote.recognition

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Tek kuyruk, sınırlı eşzamanlılık. ML Kit tanıyıcıları pahalıdır ve model başına tek istemci
 * tutulur; bu yüzden varsayılan eşzamanlılık 1'dir. Sonuçlar [results] akışından yayınlanır,
 * böylece çağıran katman (düzenleyici) kendi yaşam döngüsünde toplar.
 */
class RecognitionQueue(
    private val recognizer: InkRecognizer,
    scope: CoroutineScope,
    concurrency: Int = 1,
) {

    data class Task(val id: String, val request: RecognitionRequest)

    data class Result(val task: Task, val outcome: RecognitionOutcome)

    private val queue = Channel<Task>(Channel.UNLIMITED)

    private val _results = MutableSharedFlow<Result>(extraBufferCapacity = 32)
    val results: SharedFlow<Result> = _results.asSharedFlow()

    private val _inFlight = MutableStateFlow(0)
    val inFlight: StateFlow<Int> = _inFlight.asStateFlow()

    private val workers: List<Job> = List(concurrency.coerceAtLeast(1)) {
        scope.launch {
            for (task in queue) {
                runTask(task)
            }
        }
    }

    /** Kuyruğa iş ekler. Kuyruk kapalıysa `false` döner. */
    fun submit(task: Task): Boolean = queue.trySend(task).isSuccess

    fun close() {
        queue.close()
        workers.forEach { it.cancel() }
    }

    private suspend fun runTask(task: Task) {
        _inFlight.update { it + 1 }
        val outcome = try {
            recognizer.recognize(task.request)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            RecognitionOutcome.Failed(error.message ?: error::class.java.simpleName)
        }
        _results.emit(Result(task = task, outcome = outcome))
        _inFlight.update { it - 1 }
    }
}
