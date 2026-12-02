package com.bulent.smartnote.data

import android.content.Context
import com.bulent.smartnote.core.database.SmartnoteDatabase

/**
 * Uygulama genelinde tek veritabanı örneği. Faz 1'de bağımlılık enjeksiyonu yerine bu basit
 * sağlayıcı kullanılıyor; modül sayısı arttığında DI (Hilt) değerlendirilecek.
 */
object DatabaseProvider {

    @Volatile
    private var instance: SmartnoteDatabase? = null

    fun get(context: Context): SmartnoteDatabase =
        instance ?: synchronized(this) {
            instance ?: SmartnoteDatabase.build(context.applicationContext).also { instance = it }
        }
}
