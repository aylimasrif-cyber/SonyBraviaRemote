package com.bravia.remote

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest

/**
 * Keeps this app's traffic on Wi-Fi. Many home networks have no internet check passing, in which case
 * Android may route everything over mobile data and the TV would never be reached.
 */
class BraviaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        try {
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    cm.bindProcessToNetwork(network)
                }

                override fun onLost(network: Network) {
                    cm.bindProcessToNetwork(null)
                }
            })
        } catch (e: Exception) {
            // Binding is a best-effort improvement; the app still works on the default network.
        }
    }
}
