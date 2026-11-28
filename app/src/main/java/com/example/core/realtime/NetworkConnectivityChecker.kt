package com.example.core.realtime

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Abstraction for checking active internet connectivity before running real-time tools (STEP 6).
 *
 * Offline Rule:
 * When offline, real-time tools MUST return:
 * `"Capkidi membutuhkan koneksi internet untuk mendapatkan informasi terbaru."`
 * with `ToolErrorType.NETWORK_ERROR` and never fabricate or serve stale data as current.
 */
interface NetworkConnectivityChecker {
    fun isOnline(): Boolean

    companion object {
        const val OFFLINE_USER_MESSAGE =
            "Capkidi membutuhkan koneksi internet untuk mendapatkan informasi terbaru."
    }
}

class AndroidNetworkConnectivityChecker(
    private val context: Context
) : NetworkConnectivityChecker {

    @Volatile
    var simulatedOnlineOverride: Boolean? = null

    override fun isOnline(): Boolean {
        simulatedOnlineOverride?.let { return it }
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
