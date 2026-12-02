package com.bulent.smartnote.data

import android.content.Context
import com.bulent.smartnote.recognition.InkRecognizer
import com.bulent.smartnote.recognition.MlKitModelStore
import com.bulent.smartnote.recognition.MlKitRecognizer
import com.bulent.smartnote.recognition.RecognitionModelStore

/**
 * Tanıma nesnelerini tek yerden üretir. [recognizerOverride] yalnızca enstrümantasyon
 * testlerinde sahte tanıyıcı bağlamak için kullanılır; üretimde `null` kalır.
 */
object RecognitionProvider {

    @Volatile
    var recognizerOverride: InkRecognizer? = null

    fun recognizer(context: Context): InkRecognizer =
        recognizerOverride ?: MlKitRecognizer(modelStore(context))

    fun modelStore(context: Context): RecognitionModelStore =
        MlKitModelStore(context.applicationContext)
}
