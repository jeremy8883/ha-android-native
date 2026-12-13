package net.jeremycasey.homeassistantnative.settings.connection

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.timoptr.mdiicons.Mdi
import io.github.timoptr.mdiicons.generated.Ethernet
import io.github.timoptr.mdiicons.generated.Key
import io.github.timoptr.mdiicons.rememberImageVector
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.compose.composable.HAHint
import io.homeassistant.companion.android.common.compose.composable.HALoading
import io.homeassistant.companion.android.common.compose.composable.HARadioGroup
import io.homeassistant.companion.android.common.compose.composable.HASwitch
import io.homeassistant.companion.android.common.compose.composable.HATopBar
import io.homeassistant.companion.android.common.compose.composable.RadioOption
import io.homeassistant.companion.android.common.compose.theme.HADimens
import io.homeassistant.companion.android.common.compose.theme.HATextStyle
import io.homeassistant.companion.android.common.compose.theme.LocalHAColorScheme
import io.homeassistant.companion.android.database.server.ServerConnectionInfo
import net.jeremycasey.homeassistantnative.R
import net.jeremycasey.homeassistantnative.settings.SectionTitle

/**
 * A server's connection settings, as the companion app's "Connection information" (`preferences_server.xml`): the
 * Home Assistant URL with Home Assistant Cloud, the internal connection URL, and the home network that decides when
 * the internal one is used. Every change is saved at once.
 *
 * Upstream: none (native: the companion app's `ServerSettingsFragment`, `ExternalUrlView` and `SsidView`)
 */
@Composable
internal fun ConnectionSettingsScreen(onBack: () -> Unit) {
    val viewModel: ConnectionSettingsViewModel = hiltViewModel()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val network by viewModel.network.collectAsStateWithLifecycle()
    val wifiAccess = rememberWifiNameAccess(onChanged = viewModel::refreshNetwork)
    Scaffold(
        topBar = {
            HATopBar(title = { Text(stringResource(commonR.string.pref_connection_title)) }, onBackClick = onBack)
        },
        containerColor = LocalHAColorScheme.current.colorSurfaceDefault,
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            when (val current = connection) {
                null -> HALoading(Modifier.align(Alignment.CenterHorizontally).padding(HADimens.SPACE4))
                else -> {
                    MainUrlSection(current, viewModel)
                    SectionTitle(stringResource(commonR.string.pref_connection_internal))
                    UrlField(
                        current = current.internalUrl,
                        placeholder = stringResource(R.string.connection_internal_placeholder),
                        summary = stringResource(R.string.connection_internal_summary),
                        onSave = viewModel::onInternalUrlChange,
                    )
                    HomeNetworkSection(current, network, wifiAccess, viewModel)
                }
            }
        }
    }
}

/**
 * The Home Assistant URL, and Home Assistant Cloud in its place when the server has it, as `ExternalUrlView`.
 *
 * Upstream: none (native: the companion app's `ExternalUrlView`)
 */
@Composable
private fun MainUrlSection(connection: ServerConnectionInfo, viewModel: ConnectionSettingsViewModel) {
    SectionTitle(stringResource(commonR.string.pref_connection_url))
    if (connection.canUseCloud) {
        SwitchRow(
            text = stringResource(commonR.string.input_cloud),
            icon = null,
            checked = connection.useCloud,
            onCheckedChange = viewModel::onUseCloudChange,
        )
    }
    if (connection.canUseCloud && connection.useCloud) {
        Summary(stringResource(R.string.connection_cloud_summary))
    } else {
        UrlField(
            current = connection.externalUrl,
            placeholder = stringResource(commonR.string.input_url),
            summary = stringResource(R.string.connection_main_summary),
            onSave = viewModel::onMainUrlChange,
        )
    }
}

/**
 * The home network: the Wi-Fi networks, VPN and ethernet that count as home, and which address to use when that
 * isn't known, as `SsidView`. Without an internal connection URL it has nothing to decide, and says so.
 *
 * Upstream: none (native: the companion app's `SsidView`)
 */
@Composable
private fun HomeNetworkSection(
    connection: ServerConnectionInfo,
    network: CurrentNetwork,
    wifiAccess: WifiNameAccessState,
    viewModel: ConnectionSettingsViewModel,
) {
    SectionTitle(stringResource(commonR.string.pref_connection_homenetwork))
    // UPSTREAM-DIFF: the companion app's introduction also names the app lock, which this app doesn't have.
    Summary(stringResource(R.string.connection_home_network_intro))
    if (connection.internalUrl == null) {
        Summary(stringResource(R.string.connection_home_network_needs_internal))
    }
    HomeWifiNetworks(connection.internalSsids, network, wifiAccess, viewModel)
    SwitchRow(
        text = stringResource(commonR.string.manage_ssids_vpn),
        icon = Mdi.Key.rememberImageVector(),
        checked = connection.internalVpn == true,
        onCheckedChange = viewModel::onVpnChange,
    )
    SwitchRow(
        text = stringResource(commonR.string.manage_ssids_ethernet),
        icon = Mdi.Ethernet.rememberImageVector(),
        checked = connection.internalEthernet == true,
        onCheckedChange = viewModel::onEthernetChange,
    )
    if (connection.hasHomeNetworkSetup) {
        HAHint(
            text = stringResource(commonR.string.manage_ssids_warning),
            modifier = Modifier.padding(horizontal = HADimens.SPACE4, vertical = HADimens.SPACE2),
        )
    }
    PrioritizeInternal(connection.prioritizeInternal, viewModel::onPrioritizeInternalChange)
}

/**
 * Which address to use when it isn't known whether the phone is home (location off), as
 * `SsidPrioritizeInternal`, as a choice of two instead of a menu.
 *
 * Upstream: none (native: the companion app's `SsidPrioritizeInternal`)
 */
@Composable
private fun PrioritizeInternal(prioritize: Boolean, onChange: (Boolean) -> Unit) {
    SectionTitle(stringResource(commonR.string.prioritize_internal_title))
    HARadioGroup(
        options = listOf(
            RadioOption(false, stringResource(commonR.string.prioritize_internal_off)),
            RadioOption(true, stringResource(commonR.string.prioritize_internal_on_expanded)),
        ),
        onSelect = { onChange(it.selectionKey) },
        selectionKey = prioritize,
        spaceBy = HADimens.SPACE2,
        modifier = Modifier.padding(horizontal = HADimens.SPACE4).padding(bottom = HADimens.SPACE6),
    )
}

/**
 * A setting turned on and off, with an optional icon, as `SsidSubheader` and `ExternalUrlCloudView`.
 *
 * Upstream: none (native: the companion app's `SsidSubheader`)
 */
@Composable
internal fun SwitchRow(text: String, icon: ImageVector?, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HADimens.SPACE4),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .heightIn(min = HADimens.SPACE14)
            .padding(horizontal = HADimens.SPACE4),
    ) {
        icon?.let { Icon(it, contentDescription = null) }
        Text(text, style = HATextStyle.Body.copy(textAlign = TextAlign.Start), modifier = Modifier.weight(1f))
        HASwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * A line explaining a setting.
 *
 * Upstream: none (native: the app's connection settings)
 */
@Composable
internal fun Summary(text: String) {
    Text(
        text,
        style = HATextStyle.BodyMedium.copy(textAlign = TextAlign.Start),
        modifier = Modifier.padding(horizontal = HADimens.SPACE4, vertical = HADimens.SPACE1),
    )
}
