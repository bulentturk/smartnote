package com.bulent.smartnote.recognition

import com.bulent.smartnote.core.model.PageId

/**
 * El yazısı tanıma dili. [bcp47] ML Kit model kimliğidir; resmî dil listesinde Türkçe `tr-TR`,
 * İngilizce `en-US` olarak geçer
 * (https://developers.google.com/ml-kit/vision/digital-ink-recognition/base-models).
 */
enum class HandwritingLanguage(val bcp47: String) {
    TURKISH("tr-TR"),
    ENGLISH("en-US"),
    ;

    companion object {
        fun fromBcp47(tag: String): HandwritingLanguage? = entries.firstOrNull { it.bcp47 == tag }
    }
}

/** ML Kit'e verilecek tek nokta; [timeMs] çizim içindeki göreli zamandır. */
data class RecognitionPoint(val x: Float, val y: Float, val timeMs: Long)

/** ML Kit'e verilecek tek çizim. Noktalar yazma sırasındadır. */
data class RecognitionStroke(val points: List<RecognitionPoint>)

/**
 * Bir sayfanın tanımaya hazır mürekkebi. [width]/[height] tüm noktaların sınır kutusudur ve
 * ML Kit'in "yazma alanı" ipucu olarak kullanılır.
 */
data class RecognitionInk(
    val strokes: List<RecognitionStroke>,
    val width: Float,
    val height: Float,
) {
    val isEmpty: Boolean get() = strokes.all { it.points.isEmpty() }
}

data class RecognitionRequest(
    val pageId: PageId,
    val language: HandwritingLanguage,
    val ink: RecognitionInk,
)

/** ML Kit'in aday listesindeki tek metin. [score] yalnızca şekil sınıflandırıcılarında doludur. */
data class RecognitionCandidate(val text: String, val score: Float? = null)

sealed interface RecognitionOutcome {

    data class Recognized(val candidates: List<RecognitionCandidate>) : RecognitionOutcome {
        val text: String get() = candidates.firstOrNull()?.text.orEmpty()
    }

    /** Sayfada tanınacak nokta yok. */
    data object NoInk : RecognitionOutcome

    /** Dil modeli cihazda indirilmemiş; kullanıcı Ayarlar'dan indirmeli. */
    data class ModelMissing(val language: HandwritingLanguage) : RecognitionOutcome

    data class Failed(val message: String) : RecognitionOutcome
}

/**
 * El yazısı tanıyıcı. Uygulama [com.bulent.smartnote.recognition.MlKitRecognizer] kullanır;
 * testler [FakeRecognizer] ile ağ ve model gerektirmeden uçtan uca akışı doğrular.
 */
fun interface InkRecognizer {

    suspend fun recognize(request: RecognitionRequest): RecognitionOutcome

    /** Tanıma sonucuyla birlikte saklanan sürüm etiketi. */
    val version: String get() = "unknown"
}
