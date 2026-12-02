package com.bulent.smartnote.recognition

import com.bulent.smartnote.core.model.PageId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeRecognizerTest {

    private fun request(ink: RecognitionInk = ink()) = RecognitionRequest(
        pageId = PageId.of("page-1"),
        language = HandwritingLanguage.TURKISH,
        ink = ink,
    )

    private fun ink() = RecognitionInk(
        strokes = listOf(
            RecognitionStroke(
                listOf(
                    RecognitionPoint(0f, 0f, 0),
                    RecognitionPoint(20f, 10f, 40),
                ),
            ),
        ),
        width = 20f,
        height = 10f,
    )

    @Test
    fun adaylarVeIstekKaydedilir() = runTest {
        val fake = FakeRecognizer(text = "merhaba")

        val outcome = fake.recognize(request())

        assertTrue(outcome is RecognitionOutcome.Recognized)
        val recognized = outcome as RecognitionOutcome.Recognized
        assertEquals("merhaba", recognized.text)
        assertEquals(2, recognized.candidates.size)
        assertEquals(0.9f, recognized.candidates.first().score)
        assertEquals(1, fake.requests.size)
        assertEquals(HandwritingLanguage.TURKISH, fake.requests.single().language)
    }

    @Test
    fun bosMurekkepTaninmaz() = runTest {
        val fake = FakeRecognizer()

        val outcome = fake.recognize(
            request(
                ink = RecognitionInk(
                    strokes = listOf(RecognitionStroke(emptyList())),
                    width = 0f,
                    height = 0f,
                ),
            ),
        )

        assertEquals(RecognitionOutcome.NoInk, outcome)
        assertEquals(1, fake.requests.size)
    }

    @Test
    fun surumEtiketiSaklanabilir() {
        assertEquals(FakeRecognizer.VERSION, FakeRecognizer().version)
    }
}
