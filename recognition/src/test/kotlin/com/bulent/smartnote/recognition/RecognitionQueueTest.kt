package com.bulent.smartnote.recognition

import com.bulent.smartnote.core.model.PageId
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecognitionQueueTest {

    private fun task(id: String) = RecognitionQueue.Task(
        id = id,
        request = RecognitionRequest(
            pageId = PageId.of("page-1"),
            language = HandwritingLanguage.TURKISH,
            ink = RecognitionInk(
                strokes = listOf(
                    RecognitionStroke(listOf(RecognitionPoint(0f, 0f, 0))),
                ),
                width = 10f,
                height = 10f,
            ),
        ),
    )

    @Test
    fun isleriSiraylaCalistirirVeSonucYayinlar() = runTest {
        val active = AtomicInteger(0)
        val peak = AtomicInteger(0)
        val recognizer = object : InkRecognizer {
            override suspend fun recognize(request: RecognitionRequest): RecognitionOutcome {
                val now = active.incrementAndGet()
                peak.updateAndGet { maxOf(it, now) }
                delay(50)
                active.decrementAndGet()
                return RecognitionOutcome.Recognized(
                    listOf(RecognitionCandidate(request.language.bcp47)),
                )
            }
        }
        val queue = RecognitionQueue(recognizer = recognizer, scope = backgroundScope)
        val results = async { queue.results.take(2).toList() }
        runCurrent()

        queue.submit(task("1"))
        queue.submit(task("2"))
        advanceUntilIdle()

        val collected = results.await()
        assertEquals(2, collected.size)
        assertEquals(listOf("1", "2"), collected.map { it.task.id })
        assertEquals(1, peak.get())
        assertEquals(0, queue.inFlight.value)
    }

    @Test
    fun eszamanlilikSiniriAsilmaz() = runTest {
        val active = AtomicInteger(0)
        val peak = AtomicInteger(0)
        val recognizer = object : InkRecognizer {
            override suspend fun recognize(request: RecognitionRequest): RecognitionOutcome {
                val now = active.incrementAndGet()
                peak.updateAndGet { maxOf(it, now) }
                delay(100)
                active.decrementAndGet()
                return RecognitionOutcome.Recognized(listOf(RecognitionCandidate("x")))
            }
        }
        val queue = RecognitionQueue(
            recognizer = recognizer,
            scope = backgroundScope,
            concurrency = 2,
        )
        val results = async { queue.results.take(4).toList() }
        runCurrent()

        repeat(4) { queue.submit(task("$it")) }
        advanceUntilIdle()

        assertEquals(4, results.await().size)
        assertEquals(2, peak.get())
        assertEquals(0, queue.inFlight.value)
    }

    @Test
    fun tanimaHatasiBasarisizSonucOlarakYayinlanir() = runTest {
        val queue = RecognitionQueue(
            recognizer = object : InkRecognizer {
                override suspend fun recognize(request: RecognitionRequest): RecognitionOutcome =
                    throw IllegalStateException("model bozuk")
            },
            scope = backgroundScope,
        )
        val result = async { queue.results.first() }
        runCurrent()

        queue.submit(task("hata"))
        advanceUntilIdle()

        val outcome = result.await().outcome
        assertTrue(outcome is RecognitionOutcome.Failed)
        assertEquals("model bozuk", (outcome as RecognitionOutcome.Failed).message)
    }

    @Test
    fun kapaliKuyrukYeniIsKabulEtmez() = runTest {
        val queue = RecognitionQueue(
            recognizer = FakeRecognizer(),
            scope = backgroundScope,
        )

        queue.close()

        assertTrue(!queue.submit(task("kapali")))
    }
}
