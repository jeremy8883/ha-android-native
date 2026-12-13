package net.jeremycasey.homeassistantnative.settings.connection

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A server just signed in to whose home network the app should ask about, as the companion app's onboarding does
 * (`SetHomeNetworkScreen`). The dashboard shows the question once the login hands over, then [consume]s it.
 */
@Singleton
class HomeNetworkPrompt @Inject constructor() {
    private val pending = MutableStateFlow<Int?>(null)

    /** The server to ask about, if any. */
    val serverId: StateFlow<Int?> = pending.asStateFlow()

    /** Ask about [serverId]'s home network. */
    fun request(serverId: Int) {
        pending.value = serverId
    }

    /** The question was shown. */
    fun consume() {
        pending.value = null
    }
}
