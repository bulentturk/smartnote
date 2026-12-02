package com.bulent.smartnote.recognition

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier

/**
 * ML Kit dil modellerini cihazda yönetir. Modeller uygulamayla birlikte gelmez; kullanıcı
 * isterse indirilir (~20 MB/dil) ve tanıma tamamen cihazda çalışır. Wi-Fi koşulu hem
 * [DownloadConditions] ile hem de indirme öncesi bağlantı denetimiyle uygulanır.
 */
class MlKitModelStore(
    context: Context,
    private val network: NetworkStatus = AndroidNetworkStatus(context),
) : RecognitionModelStore {

    private val manager: RemoteModelManager = RemoteModelManager.getInstance()

    override suspend fun isDownloaded(language: HandwritingLanguage): Boolean =
        manager.isModelDownloaded(modelFor(language)).awaitResult()

    override suspend fun download(
        language: HandwritingLanguage,
        wifiOnly: Boolean,
    ): ModelDownloadResult {
        if (wifiOnly && !network.isOnWifi()) return ModelDownloadResult.WifiRequired
        val conditions = DownloadConditions.Builder().apply {
            if (wifiOnly) requireWifi()
        }.build()
        return try {
            manager.download(modelFor(language), conditions).awaitResult()
            ModelDownloadResult.Downloaded
        } catch (error: Exception) {
            ModelDownloadResult.Failed(error.message ?: error::class.java.simpleName)
        }
    }

    override suspend fun delete(language: HandwritingLanguage): ModelDownloadResult = try {
        manager.deleteDownloadedModel(modelFor(language)).awaitResult()
        ModelDownloadResult.Deleted
    } catch (error: Exception) {
        ModelDownloadResult.Failed(error.message ?: error::class.java.simpleName)
    }

    private fun modelFor(language: HandwritingLanguage): DigitalInkRecognitionModel {
        val identifier = requireNotNull(
            DigitalInkRecognitionModelIdentifier.fromLanguageTag(language.bcp47),
        ) { "ML Kit model kimliği bulunamadı: ${language.bcp47}" }
        return DigitalInkRecognitionModel.builder(identifier).build()
    }
}
