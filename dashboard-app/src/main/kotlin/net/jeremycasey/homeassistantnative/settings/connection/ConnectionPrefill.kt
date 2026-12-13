package net.jeremycasey.homeassistantnative.settings.connection

import io.homeassistant.companion.android.database.server.ServerConnectionInfo
import net.jeremycasey.homeassistantnative.login.baseUrl
import okhttp3.HttpUrl

/**
 * The addresses Home Assistant knows for itself: its local and outside addresses from Settings > System > Network
 * (`get_config`'s `internal_url` and `external_url`), and its Home Assistant Cloud address when remote access is on
 * (`cloud/status`). Each is `null` when the server has none.
 */
internal data class ServerAddresses(val internalUrl: HttpUrl?, val externalUrl: HttpUrl?, val cloudUrl: HttpUrl?)

/**
 * A new server's connection with its addresses filled in, and whether to ask which network is home.
 *
 * @property asksHomeNetwork the local address differs from the one used elsewhere, so the app has to know when it's
 *  home to use it
 */
internal data class PrefilledConnection(val connection: ServerConnectionInfo, val asksHomeNetwork: Boolean)

/**
 * Fills in a new server's addresses from the one signed in at and those the server knows for itself, so most people
 * never have to set them. A local address signed in at becomes the home address, and the server's outside address
 * the main one; an outside address signed in at stays the main one, and the server's local address becomes the home
 * one. Home Assistant Cloud is used when the server has it, as the companion app does when it registers
 * (`IntegrationRepositoryImpl.registerDevice`: `useCloud = remoteUiUrl != null`).
 */
// UPSTREAM-DIFF: the companion app keeps the address signed in at as the main one and leaves the internal address
// empty until the user enters it; this app fills both in from the server's own network settings.
internal fun prefillConnection(
    connection: ServerConnectionInfo,
    signedInAt: HttpUrl,
    addresses: ServerAddresses,
): PrefilledConnection {
    val typed = signedInAt.baseUrl()
    val cloud = addresses.cloudUrl?.baseUrl()
    val signedInLocally = signedInAt.isLocalAddress()
    val main = if (signedInLocally) {
        addresses.externalUrl?.takeUnless { it.isLocalAddress() }?.baseUrl() ?: typed
    } else {
        typed
    }
    // A local address is only needed apart when something else is used away from home
    val home = if (signedInLocally) {
        typed.takeIf { main != typed || cloud != null }
    } else {
        addresses.internalUrl?.baseUrl()?.takeIf { it != typed }
    }
    val prefilled = connection.copy(
        externalUrl = main,
        internalUrl = home,
        cloudUrl = cloud,
        useCloud = cloud != null,
    )
    return PrefilledConnection(prefilled, asksHomeNetwork = home != null)
}

/**
 * Whether this address only works on a local network: `localhost`, a `.local` or single-label name, or a private,
 * loopback or link-local IP address.
 */
internal fun HttpUrl.isLocalAddress(): Boolean {
    val host = host.lowercase()
    return host == LOCALHOST ||
        host.endsWith(MDNS_SUFFIX) ||
        isPrivateIpv4(host) ||
        isLocalIpv6(host) ||
        (!host.contains('.') && !host.contains(':'))
}

private fun isPrivateIpv4(host: String): Boolean {
    val parts = host.split('.').map { it.toIntOrNull() }
    if (parts.size != IPV4_PARTS || parts.any { it == null }) return false
    val (first, second) = parts.filterNotNull()
    return first == IPV4_PRIVATE_A ||
        first == IPV4_LOOPBACK ||
        (first == IPV4_PRIVATE_B && second in IPV4_PRIVATE_B_SECOND) ||
        (first == IPV4_PRIVATE_C_FIRST && second == IPV4_PRIVATE_C_SECOND) ||
        (first == IPV4_LINK_LOCAL_FIRST && second == IPV4_LINK_LOCAL_SECOND)
}

/** Loopback, unique local (`fc00::/7`) and link-local (`fe80::/10`) IPv6 addresses. */
private fun isLocalIpv6(host: String): Boolean = host.contains(':') &&
    (
        host == IPV6_LOOPBACK ||
            host.startsWith("fc") ||
            host.startsWith("fd") ||
            host.startsWith("fe8") ||
            host.startsWith("fe9") ||
            host.startsWith("fea") ||
            host.startsWith("feb")
        )

private const val LOCALHOST = "localhost"
private const val MDNS_SUFFIX = ".local"
private const val IPV4_PARTS = 4
private const val IPV4_PRIVATE_A = 10
private const val IPV4_LOOPBACK = 127
private const val IPV4_PRIVATE_B = 172
private val IPV4_PRIVATE_B_SECOND = 16..31
private const val IPV4_PRIVATE_C_FIRST = 192
private const val IPV4_PRIVATE_C_SECOND = 168
private const val IPV4_LINK_LOCAL_FIRST = 169
private const val IPV4_LINK_LOCAL_SECOND = 254
private const val IPV6_LOOPBACK = "::1"
