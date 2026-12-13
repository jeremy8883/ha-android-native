package net.jeremycasey.homeassistantnative.settings.connection

import io.homeassistant.companion.android.common.data.servers.ServerManager
import io.homeassistant.companion.android.dashboard.data.Fetched
import io.homeassistant.companion.android.dashboard.data.LoadError
import io.homeassistant.companion.android.dashboard.data.map
import javax.inject.Inject
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber

/**
 * Reads the addresses a server knows for itself ([ServerAddresses]) over its WebSocket. The companion app gets the
 * cloud address from its mobile app registration (`remote_ui_url`), which this app doesn't make, so it asks the
 * server's `cloud/status` instead, which any user may.
 */
class ServerAddressesSource @Inject constructor(private val serverManager: ServerManager) {

    /** The server's local, outside and cloud addresses, or why they couldn't be read. */
    internal suspend fun read(serverId: Int): Fetched<ServerAddresses> {
        val config = command(serverId, GET_CONFIG) ?: return Fetched.Failure(LoadError.NoResponse)
        return cloudUrl(serverId).map { cloud ->
            ServerAddresses(
                internalUrl = config.url(INTERNAL_URL),
                externalUrl = config.url(EXTERNAL_URL),
                cloudUrl = cloud,
            )
        }
    }

    /**
     * The server's Home Assistant Cloud address: `null` when it isn't signed in to the cloud, has remote access off,
     * or has no cloud integration; a failure when the server didn't answer.
     */
    internal suspend fun cloudUrl(serverId: Int): Fetched<HttpUrl?> {
        val response = serverManager.webSocketRepository(serverId).sendRawMessage(mapOf("type" to CLOUD_STATUS))
            ?: return Fetched.Failure(LoadError.NoResponse).also { Timber.w("No answer to $CLOUD_STATUS") }
        val status = response.result as? JsonObject
        return when {
            !response.success -> {
                // Without the cloud integration the command doesn't exist: the server has no cloud address
                Timber.d("$CLOUD_STATUS refused: ${response.error}")
                Fetched.Success(null)
            }
            status == null -> Fetched.Failure(LoadError.UnexpectedResponse(CLOUD_STATUS))
            else -> Fetched.Success(cloudUrlOf(status))
        }
    }

    /** The cloud address in a `cloud/status` answer, when signed in to the cloud with remote access on. */
    private fun cloudUrlOf(status: JsonObject): HttpUrl? {
        val loggedIn = status.boolean(LOGGED_IN) == true
        val remoteEnabled = (status[PREFS] as? JsonObject)?.boolean(REMOTE_ENABLED) == true
        val domain = status.string(REMOTE_DOMAIN)
        return if (loggedIn && remoteEnabled && domain != null) "https://$domain".toHttpUrlOrNull() else null
    }

    private suspend fun command(serverId: Int, type: String): JsonObject? {
        val response = serverManager.webSocketRepository(serverId).sendRawMessage(mapOf("type" to type))
        return (response?.result as? JsonObject).takeIf { response?.success == true }
            .also { if (it == null) Timber.w("Failed to read $type: ${response?.error}") }
    }

    private fun JsonObject.url(key: String): HttpUrl? = string(key)?.toHttpUrlOrNull()

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.boolean(key: String): Boolean? = (get(key) as? JsonPrimitive)?.booleanOrNull

    private companion object {
        const val GET_CONFIG = "get_config"
        const val CLOUD_STATUS = "cloud/status"
        const val INTERNAL_URL = "internal_url"
        const val EXTERNAL_URL = "external_url"
        const val LOGGED_IN = "logged_in"
        const val PREFS = "prefs"
        const val REMOTE_ENABLED = "remote_enabled"
        const val REMOTE_DOMAIN = "remote_domain"
    }
}
