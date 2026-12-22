package com.example.data.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

open class NetworkMonitor(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val lock = Any()
    private var activeNetworkHandle: Network? = null
    private var activeNetworkOnline: Boolean = false
    private var activeNetworkBlocked: Boolean = false

    private val _isOnline = MutableStateFlow(false)
    open val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val caps = runCatching { connectivityManager.getNetworkCapabilities(network) }.getOrNull()
            synchronized(lock) {
                activeNetworkHandle = network
                activeNetworkBlocked = false
                activeNetworkOnline = caps?.let(::isCapabilityOnline) ?: false
                publishLocked()
            }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            synchronized(lock) {
                if (activeNetworkHandle == null || activeNetworkHandle == network) {
                    activeNetworkHandle = network
                    activeNetworkOnline = isCapabilityOnline(networkCapabilities)
                    publishLocked()
                }
            }
        }

        override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
            synchronized(lock) {
                if (activeNetworkHandle == null || activeNetworkHandle == network) {
                    activeNetworkHandle = network
                    activeNetworkBlocked = blocked
                    publishLocked()
                }
            }
        }

        override fun onLost(network: Network) {
            synchronized(lock) {
                // Only transition offline when the currently tracked default network is lost.
                // Do not query connectivityManager.activeNetwork inside onLost(), as Android can
                // briefly still return the dying network during callback delivery.
                if (activeNetworkHandle == null || activeNetworkHandle == network) {
                    activeNetworkHandle = null
                    activeNetworkOnline = false
                    activeNetworkBlocked = false
                    _isOnline.value = false
                }
            }
        }

        override fun onUnavailable() {
            synchronized(lock) {
                activeNetworkHandle = null
                activeNetworkOnline = false
                activeNetworkBlocked = false
                _isOnline.value = false
            }
        }
    }

    init {
        refresh()
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        }
    }

    open fun refresh(): Boolean {
        return runCatching {
            val active = connectivityManager.activeNetwork
            if (active == null) {
                synchronized(lock) {
                    activeNetworkHandle = null
                    activeNetworkOnline = false
                    activeNetworkBlocked = false
                    _isOnline.value = false
                }
                return false
            }
            val caps = connectivityManager.getNetworkCapabilities(active)
            val capsOnline = caps?.let(::isCapabilityOnline) ?: false
            synchronized(lock) {
                if (activeNetworkHandle != active) {
                    activeNetworkBlocked = false
                }
                activeNetworkHandle = active
                activeNetworkOnline = capsOnline
                publishLocked()
                _isOnline.value
            }
        }.getOrDefault(false)
    }

    fun checkCurrentlyOnline(): Boolean = refresh()

    private fun publishLocked() {
        _isOnline.value = activeNetworkHandle != null && activeNetworkOnline && !activeNetworkBlocked
    }

    private fun isCapabilityOnline(caps: NetworkCapabilities): Boolean {
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val notSuspended = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)
        } else {
            true
        }
        return hasInternet && isValidated && notSuspended
    }

    fun unregister() {
        runCatching {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        }
    }
}
