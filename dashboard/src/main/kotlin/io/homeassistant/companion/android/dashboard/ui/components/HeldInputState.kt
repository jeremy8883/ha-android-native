package io.homeassistant.companion.android.dashboard.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import io.homeassistant.companion.android.dashboard.action.HeldInput

/**
 * How many actions have failed on this screen; a change releases the controls' held values, so that they show the
 * server's again. Outside a dashboard screen it never changes.
 */
internal val LocalActionFailures = compositionLocalOf { 0 }

/**
 * A control's [HeldInput], following the [server]'s value as [same] compares values, and released when an action
 * fails (see [LocalActionFailures]).
 *
 * Upstream: none (native: what upstream's controls keep in their own properties while the user sets them)
 */
@Composable
internal fun <T : Any> rememberHeldInput(server: T?, same: (T, T) -> Boolean): MutableState<HeldInput<T>> {
    val hold = remember { mutableStateOf(HeldInput<T>()) }
    val compare by rememberUpdatedState(same)
    LaunchedEffect(server) { hold.value = hold.value.serverChanged(server, compare) }
    val failures = LocalActionFailures.current
    val initialFailures = remember { failures }
    LaunchedEffect(failures) {
        if (failures != initialFailures) hold.value = hold.value.failed()
    }
    return hold
}
