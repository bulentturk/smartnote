package com.bulent.smartnote.recognition

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Model indirme öncesi bağlantı denetimi; testlerde sahte uygulama verilebilir. */
fun interface NetworkStatus {
    fun isOnWifi(): Boolean
}

class AndroidNetworkStatus(context: Context) : NetworkStatus {

    private val connectivity: ConnectivityManager? =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)

    override fun isOnWifi(): Boolean {
        val manager = connectivity ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }
}
