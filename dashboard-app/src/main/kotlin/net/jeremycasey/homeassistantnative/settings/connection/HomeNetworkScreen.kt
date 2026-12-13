package net.jeremycasey.homeassistantnative.settings.connection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.timoptr.mdiicons.Mdi
import io.github.timoptr.mdiicons.generated.Ethernet
import io.github.timoptr.mdiicons.generated.Key
import io.github.timoptr.mdiicons.rememberImageVector
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.compose.composable.HAAccentButton
import io.homeassistant.companion.android.common.compose.composable.HAHint
import io.homeassistant.companion.android.common.compose.composable.HAPlainButton
import io.homeassistant.companion.android.common.compose.composable.HATextField
import io.homeassistant.companion.android.common.compose.theme.HADimens
import io.homeassistant.companion.android.common.compose.theme.HATextStyle
import io.homeassistant.companion.android.common.compose.theme.LocalHAColorScheme
import io.homeassistant.companion.android.database.server.ServerConnectionInfo
import net.jeremycasey.homeassistantnative.R

/**
 * Asked once signed in to a server whose local address differs from the one used elsewhere: which network is home,
 * as the companion app's onboarding asks (`SetHomeNetworkScreen`). The Wi-Fi the phone is on is filled in once its
 * name can be read; ethernet and the VPN are offered when in use. [onDone] follows Next and Skip alike.
 *
 * Upstream: none (native: the companion app's `SetHomeNetworkScreen`)
 */
@Composable
internal fun HomeNetworkScreen(onDone: () -> Unit) {
    val viewModel: ConnectionSettingsViewModel = hiltViewModel()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val network by viewModel.network.collectAsStateWithLifecycle()
    val access = rememberWifiNameAccess(onChanged = viewModel::refreshNetwork)
    var wifiName by rememberSaveable { mutableStateOf("") }
    var ethernet by rememberSaveable(network.usingEthernet) { mutableStateOf(network.usingEthernet) }
    var vpn by rememberSaveable(network.usingVpn) { mutableStateOf(network.usingVpn) }
    LaunchedEffect(network.wifiName) {
        network.wifiName?.takeIf { wifiName.isEmpty() && network.usingWifi }?.let { wifiName = it }
    }
    Scaffold(containerColor = LocalHAColorScheme.current.colorSurfaceDefault) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(HADimens.SPACE4),
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(vertical = HADimens.SPACE6),
        ) {
            HomeNetworkHeader(connection)
            WifiAccessPrompt(access)
            HATextField(
                value = wifiName,
                onValueChange = { wifiName = it },
                label = { Text(stringResource(commonR.string.set_home_network_wifi_name)) },
                supportingText = if (!network.usingWifi) {
                    { Text(stringResource(R.string.home_network_wifi_unknown)) }
                } else {
                    null
                },
                maxLines = 1,
                modifier = Modifier.fillMaxWidth().padding(horizontal = HADimens.SPACE4),
            )
            if (network.usingVpn) {
                SwitchRow(stringResource(commonR.string.manage_ssids_vpn), Mdi.Key.rememberImageVector(), vpn) {
                    vpn = it
                }
            }
            if (network.usingEthernet) {
                SwitchRow(
                    stringResource(commonR.string.manage_ssids_ethernet),
                    Mdi.Ethernet.rememberImageVector(),
                    ethernet,
                ) { ethernet = it }
            }
            HAHint(
                stringResource(commonR.string.manage_ssids_warning),
                Modifier.padding(horizontal = HADimens.SPACE4),
            )
            Spacer(Modifier.weight(1f))
            HomeNetworkActions(
                onNext = {
                    viewModel.onSetHomeNetwork(wifiName, ethernet = ethernet, vpn = vpn)
                    onDone()
                },
                onSkip = onDone,
            )
        }
    }
}

/**
 * Next, saving the answer, and Skip.
 *
 * Upstream: none (native: the companion app's `SetHomeNetworkScreen` buttons)
 */
@Composable
private fun HomeNetworkActions(onNext: () -> Unit, onSkip: () -> Unit) {
    // Buttons stop at a maximum width: centred, as upstream's screen centres its content
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(horizontal = HADimens.SPACE4),
    ) {
        HAAccentButton(
            text = stringResource(commonR.string.set_home_network_next),
            onClick = onNext,
            modifier = Modifier.fillMaxWidth(),
        )
        HAPlainButton(stringResource(commonR.string.skip), onSkip, Modifier.fillMaxWidth())
    }
}

/**
 * The question, and which address is used where, so the answer's point is clear.
 *
 * Upstream: none (native: the companion app's `SetHomeNetworkScreen` header)
 */
@Composable
private fun HomeNetworkHeader(connection: ServerConnectionInfo?) {
    Column(
        verticalArrangement = Arrangement.spacedBy(HADimens.SPACE2),
        modifier = Modifier.padding(horizontal = HADimens.SPACE4),
    ) {
        Text(
            stringResource(commonR.string.set_home_network_title),
            style = HATextStyle.Headline.copy(textAlign = TextAlign.Start),
        )
        Text(
            stringResource(commonR.string.set_home_network_content),
            style = HATextStyle.Body.copy(textAlign = TextAlign.Start),
        )
        val home = connection?.internalUrl
        val away = connection?.let { if (it.useCloud && it.cloudUrl != null) it.cloudUrl else it.externalUrl }
        if (home != null && away != null) {
            Text(
                stringResource(R.string.home_network_addresses, home, away),
                style = HATextStyle.BodyMedium.copy(textAlign = TextAlign.Start),
            )
        }
    }
}
