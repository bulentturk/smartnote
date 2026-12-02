package com.bulent.smartnote.recognition

/**
 * Ağ, model indirmesi ve ML Kit gerektirmeyen belirlenimci tanıyıcı. Birim testlerinde ve
 * uygulamanın uçtan uca testinde kullanılır; gerçek tanıma [MlKitRecognizer] ile yapılır.
 */
class FakeRecognizer(
    private val text: String = DEFAULT_TEXT,
) : InkRecognizer {

    private val recorded = mutableListOf<RecognitionRequest>()

    /** Tanıyıcıya gelen istekler (test doğrulaması için). */
    val requests: List<RecognitionRequest> get() = recorded.toList()

    override val version: String get() = VERSION

    override suspend fun recognize(request: RecognitionRequest): RecognitionOutcome {
        recorded += request
        if (request.ink.isEmpty) return RecognitionOutcome.NoInk
        return RecognitionOutcome.Recognized(
            candidates = listOf(
                RecognitionCandidate(text = text, score = 0.9f),
                RecognitionCandidate(text = text.uppercase(), score = 0.1f),
            ),
        )
    }

    companion object {
        const val DEFAULT_TEXT: String = "merhaba"
        const val VERSION: String = "fake-recognizer-1"
    }
}
