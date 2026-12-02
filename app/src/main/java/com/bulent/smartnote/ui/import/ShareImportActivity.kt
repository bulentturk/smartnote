package com.bulent.smartnote.ui.import

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.bulent.smartnote.R
import com.bulent.smartnote.data.DatabaseProvider
import com.bulent.smartnote.data.DocumentContainer

/**
 * Android paylaşım menüsünden gelen PDF/görseli içe aktarır. Görünür bir düzenleme ekranı
 * açmaz; içe aktarma bitince kısa bir bildirim gösterip kapanır. Belge kütüphanede yeni bir
 * defter olarak belirir.
 */
class ShareImportActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        val uri: Uri? = intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM)
        if (uri == null) {
            finish()
            return
        }

        val appContext = applicationContext
        val documents = DocumentContainer(DatabaseProvider.get(appContext))
        val importer = DocumentImporter(appContext, documents.notebooks, documents.pages)
        Thread {
            val success = runCatching { importer.import(uri) }.isSuccess
            runOnUiThread {
                Toast.makeText(
                    appContext,
                    if (success) R.string.import_done else R.string.import_failed,
                    Toast.LENGTH_SHORT,
                ).show()
                finish()
            }
        }.start()
    }
}
