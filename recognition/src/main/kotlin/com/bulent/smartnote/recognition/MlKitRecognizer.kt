package com.bulent.smartnote.recognition

import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import com.google.mlkit.vision.digitalink.recognition.WritingArea
import kotlinx.coroutines.CancellationException

/**
 * ML Kit Digital Ink Recognition sarmalayıcısı. Tanıma cihazda yapılır; model indirilmemişse
 * ağa çıkılmaz, [RecognitionOutcome.ModelMissing] döner ve arayüz kullanıcıyı Ayarlar'a yönlendirir.
 */
class MlKitRecognizer(
    private val models: RecognitionModelStore,
) : InkRecognizer {

    override val version: String get() = VERSION

    override suspend fun recognize(request: RecognitionRequest): RecognitionOutcome {
        if (request.ink.isEmpty) return RecognitionOutcome.NoInk
        if (!models.isDownloaded(request.language)) {
            return RecognitionOutcome.ModelMissing(request.language)
        }

        val recognizer = DigitalInkRecognition.getClient(
            DigitalInkRecognizerOptions.builder(modelFor(request.language)).build(),
        )
        return try {
            val context = RecognitionContext.builder()
                // ML Kit, ön bağlam alanını zorunlu tutuyor; sayfa bağlamı henüz yok.
                .setPreContext("")
                .setWritingArea(
                    WritingArea(
                        request.ink.width.coerceAtLeast(1f),
                        request.ink.height.coerceAtLeast(1f),
                    ),
                )
                .build()
            val result = recognizer.recognize(request.ink.toMlKitInk(), context).awaitResult()
            val candidates = result.candidates.map { candidate ->
                RecognitionCandidate(text = candidate.text, score = candidate.score)
            }
            if (candidates.isEmpty()) {
                RecognitionOutcome.Failed("ML Kit boş sonuç döndürdü")
            } else {
                RecognitionOutcome.Recognized(candidates)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            RecognitionOutcome.Failed(error.message ?: error::class.java.simpleName)
        } finally {
            recognizer.close()
        }
    }

    private fun modelFor(language: HandwritingLanguage): DigitalInkRecognitionModel {
        val identifier = requireNotNull(
            DigitalInkRecognitionModelIdentifier.fromLanguageTag(language.bcp47),
        ) { "ML Kit model kimliği bulunamadı: ${language.bcp47}" }
        return DigitalInkRecognitionModel.builder(identifier).build()
    }

    companion object {
        const val VERSION: String = "mlkit-digital-ink-19.0.0"
    }
}

private fun RecognitionInk.toMlKitInk(): Ink {
    val builder = Ink.builder()
    strokes.forEach { stroke ->
        val strokeBuilder = Ink.Stroke.builder()
        stroke.points.forEach { point ->
            strokeBuilder.addPoint(Ink.Point.create(point.x, point.y, point.timeMs))
        }
        builder.addStroke(strokeBuilder.build())
    }
    return builder.build()
}
