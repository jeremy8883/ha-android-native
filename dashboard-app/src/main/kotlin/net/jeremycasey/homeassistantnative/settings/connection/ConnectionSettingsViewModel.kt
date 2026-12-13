package net.jeremycasey.homeassistantnative.settings.connection

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.homeassistant.companion.android.common.data.network.NetworkHelper
import io.homeassistant.companion.android.common.data.network.WifiHelper
import io.homeassistant.companion.android.common.data.servers.ServerManager
import io.homeassistant.companion.android.dashboard.data.Fetched
import io.homeassistant.companion.android.database.server.ServerConnectionInfo
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import net.jeremycasey.homeassistantnative.login.baseUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber

/** A server's connection settings. */
@Serializable
internal data class ConnectionRoute(val serverId: Int)

/** The question about a server's home network, once signed in to it. */
@Serializable
internal data class HomeNetworkRoute(val serverId: Int)

/**
 * The network the phone is on now, for the home network settings: the Wi-Fi's name when it can be read (it needs the
 * location permission), and whether ethernet or a VPN is used.
 */
internal data class CurrentNetwork(
    val usingWifi: Boolean = false,
    val wifiName: String? = null,
    val usingEthernet: Boolean = false,
    val usingVpn: Boolean = false,
)

/**
 * A server's addresses and home network, as the companion app's server settings edit them: the Home Assistant URL
 * and Home Assistant Cloud (`ExternalUrlViewModel`), the internal connection URL (`ServerSettingsPresenterImpl`), and
 * the home network (`SsidViewModel`).
 */
@HiltViewModel
internal class ConnectionSettingsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val serverManager: ServerManager,
    private val addresses: ServerAddressesSource,
    private val wifiHelper: WifiHelper,
    private val networkHelper: NetworkHelper,
) : ViewModel() {

    // Both routes name it serverId
    private val serverId: Int = checkNotNull(savedStateHandle[SERVER_ID]) { "No server for its connection" }

    /** The server's connection, `null` until read or when the server is gone. */
    val connection: StateFlow<ServerConnectionInfo?> = serverManager.serversFlow
        .map { servers -> servers.firstOrNull { it.id == serverId }?.connection }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    private val _network = MutableStateFlow(CurrentNetwork())
    val network: StateFlow<CurrentNetwork> = _network.asStateFlow()

    init {
        refreshNetwork()
        // The server's Home Assistant Cloud address may have changed since sign-in (remote access turned on or off);
        // the companion app updates it with each registration update. Unchanged when the server doesn't answer.
        viewModelScope.launch {
            (addresses.cloudUrl(serverId) as? Fetched.Success)?.let { cloud ->
                val cloudUrl = cloud.value?.baseUrl()
                update { it.copy(cloudUrl = cloudUrl, useCloud = it.useCloud && cloudUrl != null) }
            }
        }
    }

    /** Read the network the phone is on again, as after the location permission is granted. */
    fun refreshNetwork() {
        _network.value = try {
            CurrentNetwork(
                usingWifi = wifiHelper.isUsingWifi(),
                wifiName = wifiHelper.getWifiSsid()?.takeUnless { it.isBlank() || it == UNKNOWN_SSID },
                usingEthernet = networkHelper.isUsingEthernet(),
                usingVpn = networkHelper.isUsingVpn(),
            )
        } catch (e: SecurityException) {
            Timber.w(e, "Unable to read the network")
            CurrentNetwork()
        }
    }

    /** Use Home Assistant Cloud away from home instead of the Home Assistant URL. */
    fun onUseCloudChange(use: Boolean) = update { it.copy(useCloud = use && it.canUseCloud) }

    /** @return whether [url] is an address, which then becomes the Home Assistant URL */
    fun onMainUrlChange(url: String): Boolean {
        val parsed = url.trim().toHttpUrlOrNull() ?: return false
        update { it.copy(externalUrl = parsed.baseUrl()) }
        return true
    }

    /** @return whether [url] is an address or blank (none), which then becomes the internal connection URL */
    fun onInternalUrlChange(url: String): Boolean {
        val trimmed = url.trim()
        val parsed = trimmed.toHttpUrlOrNull()
        if (trimmed.isNotEmpty() && parsed == null) return false
        update { it.copy(internalUrl = parsed?.baseUrl()) }
        return true
    }

    /** @return whether [name] was added to the home Wi-Fi networks (not blank and not there already) */
    fun onAddWifi(name: String): Boolean {
        val ssid = name.trim()
        val current = connection.value?.internalSsids
        val adds = current != null && ssid.isNotEmpty() && ssid !in current
        if (adds) update { it.copy(internalSsids = (it.internalSsids + ssid).distinct().sorted()) }
        return adds
    }

    fun onRemoveWifi(name: String) = update { it.copy(internalSsids = it.internalSsids - name) }

    fun onEthernetChange(home: Boolean) = update { it.copy(internalEthernet = home) }

    fun onVpnChange(home: Boolean) = update { it.copy(internalVpn = home) }

    /**
     * The home network as answered after signing in, as the companion app's `SetHomeNetworkViewModel.onNextClick`:
     * the Wi-Fi network named, if any, and whether ethernet and the VPN count as home.
     */
    fun onSetHomeNetwork(wifiName: String, ethernet: Boolean, vpn: Boolean) = update { connection ->
        val ssid = wifiName.trim()
        connection.copy(
            internalSsids = if (ssid.isEmpty() || ssid in connection.internalSsids) {
                connection.internalSsids
            } else {
                (connection.internalSsids + ssid).sorted()
            },
            internalEthernet = ethernet,
            internalVpn = vpn,
        )
    }

    /** Whether to use the internal connection URL when it isn't known whether the phone is home. */
    fun onPrioritizeInternalChange(prioritize: Boolean) = update { it.copy(prioritizeInternal = prioritize) }

    private fun update(change: (ServerConnectionInfo) -> ServerConnectionInfo) {
        viewModelScope.launch {
            serverManager.getServer(serverId)?.let { server ->
                serverManager.updateServer(server.copy(connection = change(server.connection)))
            } ?: Timber.w("Server $serverId is gone, its connection isn't changed")
        }
    }

    private companion object {
        const val STOP_TIMEOUT = 5_000L
        const val SERVER_ID = "serverId"

        /** What Android reports as the Wi-Fi's name when the app may not read it (before Android 11). */
        const val UNKNOWN_SSID = "<unknown ssid>"
    }
}
