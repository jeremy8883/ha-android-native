package net.jeremycasey.homeassistantnative.settings.connection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import io.github.timoptr.mdiicons.Mdi
import io.github.timoptr.mdiicons.generated.Close
import io.github.timoptr.mdiicons.generated.Wifi
import io.github.timoptr.mdiicons.generated.WifiCheck
import io.github.timoptr.mdiicons.rememberImageVector
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.compose.composable.HAIconButton
import io.homeassistant.companion.android.common.compose.composable.HAPlainButton
import io.homeassistant.companion.android.common.compose.composable.HATextField
import io.homeassistant.companion.android.common.compose.theme.HADimens
import io.homeassistant.companion.android.common.compose.theme.HATextStyle
import net.jeremycasey.homeassistantnative.R

/**
 * An address, saved with Update or the keyboard's Done once changed, or refused when it isn't one, as
 * `ExternalUrlInputView`.
 *
 * @param onSave saves the address typed, returning whether it was one
 *
 * Upstream: none (native: the companion app's `ExternalUrlInputView`)
 */
@Composable
internal fun UrlField(current: String?, placeholder: String, summary: String, onSave: (String) -> Boolean) {
    var input by rememberSaveable(current) { mutableStateOf(current.orEmpty()) }
    var invalid by remember(current) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val changed = input.trim() != current.orEmpty()
    val save = {
        invalid = !onSave(input)
        if (!invalid) focus.clearFocus()
    }
    Column(Modifier.padding(horizontal = HADimens.SPACE4)) {
        HATextField(
            value = input,
            onValueChange = {
                input = it
                invalid = false
            },
            placeholder = { Text(placeholder) },
            isError = invalid,
            supportingText = { Text(if (invalid) stringResource(commonR.string.url_parse_error) else summary) },
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { if (changed) save() else focus.clearFocus() }),
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
        )
        if (changed) {
            HAPlainButton(stringResource(commonR.string.update), save, Modifier.align(Alignment.End))
        }
    }
}

/**
 * The home Wi-Fi networks: the ones added, with the network the phone is on marked and offered when it isn't added
 * yet, a field to add one by name, and what's needed to read the current network's name, as `SsidView`.
 *
 * Upstream: none (native: the companion app's `SsidView`)
 */
@Composable
internal fun HomeWifiNetworks(
    networks: List<String>,
    current: CurrentNetwork,
    access: WifiNameAccessState,
    viewModel: ConnectionSettingsViewModel,
) {
    val connectedTo = current.wifiName.takeIf { current.usingWifi }
    WifiAccessPrompt(access)
    connectedTo?.takeIf { it !in networks }?.let { suggestion ->
        HAPlainButton(
            stringResource(commonR.string.add_ssid_name_suggestion, suggestion),
            { viewModel.onAddWifi(suggestion) },
            Modifier.padding(horizontal = HADimens.SPACE2),
            prefix = { Icon(Mdi.Wifi.rememberImageVector(), contentDescription = null) },
        )
    }
    networks.forEach { name -> WifiNetworkRow(name, connected = name == connectedTo, viewModel::onRemoveWifi) }
    AddWifiField(viewModel::onAddWifi)
}

/**
 * Why the current Wi-Fi's name can't be read, and the button that fixes it.
 *
 * Upstream: none (native: the companion app's `SsidView` permission warning)
 */
@Composable
internal fun WifiAccessPrompt(access: WifiNameAccessState) {
    val (text, action) = when (access.access) {
        WifiNameAccess.Granted -> return
        WifiNameAccess.NeedsPermission -> R.string.wifi_permission_needed to commonR.string.allow
        WifiNameAccess.LocationOff -> R.string.wifi_location_off to R.string.wifi_turn_on_location
    }
    Summary(stringResource(text))
    HAPlainButton(stringResource(action), access.request, Modifier.padding(horizontal = HADimens.SPACE2))
}

/**
 * A home Wi-Fi network, marked when the phone is on it, with a button removing it.
 *
 * Upstream: none (native: the companion app's `SsidView` rows)
 */
@Composable
private fun WifiNetworkRow(name: String, connected: Boolean, onRemove: (String) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HADimens.SPACE4),
        modifier = Modifier.fillMaxWidth().heightIn(min = HADimens.SPACE12).padding(start = HADimens.SPACE4),
    ) {
        Icon(
            (if (connected) Mdi.WifiCheck else Mdi.Wifi).rememberImageVector(),
            contentDescription = null,
        )
        Text(name, style = HATextStyle.Body.copy(textAlign = TextAlign.Start), modifier = Modifier.weight(1f))
        HAIconButton(
            Mdi.Close.rememberImageVector(),
            { onRemove(name) },
            contentDescription = stringResource(commonR.string.remove_ssid),
        )
    }
}

/**
 * A field adding a home Wi-Fi network by name, refused when blank or already added, as `SsidInput`.
 *
 * Upstream: none (native: the companion app's `SsidInput`)
 */
@Composable
private fun AddWifiField(onAdd: (String) -> Boolean) {
    var input by rememberSaveable { mutableStateOf("") }
    var refused by remember { mutableStateOf(false) }
    val add = {
        refused = !onAdd(input)
        if (!refused) input = ""
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = HADimens.SPACE4, vertical = HADimens.SPACE2),
    ) {
        HATextField(
            value = input,
            onValueChange = {
                input = it
                refused = false
            },
            label = { Text(stringResource(commonR.string.manage_ssids_input)) },
            isError = refused,
            supportingText = if (refused) {
                { Text(stringResource(commonR.string.manage_ssids_input_exists)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        HAPlainButton(stringResource(commonR.string.add_ssid), add, enabled = input.isNotBlank())
    }
}
