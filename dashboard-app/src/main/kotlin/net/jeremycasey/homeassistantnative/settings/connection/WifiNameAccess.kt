package net.jeremycasey.homeassistantnative.settings.connection

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.homeassistant.companion.android.common.util.DisabledLocationHandler

/** Whether the app can read the Wi-Fi's name, which Android ties to location. */
internal sealed interface WifiNameAccess {
    /** The name can be read. */
    data object Granted : WifiNameAccess

    /** The location permission is missing. */
    data object NeedsPermission : WifiNameAccess

    /** The permission is there, but location is off on the phone. */
    data object LocationOff : WifiNameAccess
}

/** [WifiNameAccess], with how to get it: ask for the permission, or open the location settings. */
internal data class WifiNameAccessState(val access: WifiNameAccess, val request: () -> Unit)

/**
 * Whether the Wi-Fi's name can be read, checked again whenever the app comes back (from the permission dialog or the
 * location settings), calling [onChanged] then.
 *
 * Upstream: none (native: the companion app's `SsidFragment.onRequestLocationPermission`)
 */
// UPSTREAM-DIFF: the companion app also asks for background location, as it checks the network while closed; this app
// only checks it while open, so the location permission while in use is enough.
@Composable
internal fun rememberWifiNameAccess(onChanged: () -> Unit): WifiNameAccessState {
    val context = LocalContext.current
    var access by remember { mutableStateOf(wifiNameAccess(context)) }
    val refresh = {
        access = wifiNameAccess(context)
        onChanged()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh()
    }
    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose { }
    }
    return WifiNameAccessState(access) {
        when (access) {
            WifiNameAccess.NeedsPermission -> permission.launch(LOCATION_PERMISSIONS)
            WifiNameAccess.LocationOff -> context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            WifiNameAccess.Granted -> refresh()
        }
    }
}

private fun wifiNameAccess(context: Context): WifiNameAccess = when {
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
        PackageManager.PERMISSION_GRANTED -> WifiNameAccess.NeedsPermission
    !DisabledLocationHandler.isLocationEnabled(context) -> WifiNameAccess.LocationOff
    else -> WifiNameAccess.Granted
}

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)
