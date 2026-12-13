package net.jeremycasey.homeassistantnative.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import io.homeassistant.companion.android.common.compose.composable.HAPlainButton
import io.homeassistant.companion.android.common.compose.theme.HADimens
import io.homeassistant.companion.android.common.compose.theme.HATextStyle
import net.jeremycasey.homeassistantnative.BuildConfig
import net.jeremycasey.homeassistantnative.R

/** The app's source code, its README first. */
private const val SOURCE_CODE_URL =
    "https://github.com/jeremy8883/ha-android-native/tree/native-dashboard/dashboard-app"

/**
 * About the app: its version, that it's unofficial and what it's built from, its source code and the open-source
 * licenses.
 *
 * @param onOpenLicenses opens the licenses screen
 *
 * Upstream: none (native: the app's settings)
 */
@Composable
internal fun AboutSection(onOpenLicenses: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Column {
        Text(
            stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
            style = HATextStyle.Body.copy(textAlign = TextAlign.Start),
            modifier = Modifier.padding(horizontal = HADimens.SPACE4),
        )
        Text(
            stringResource(R.string.about_unofficial),
            style = HATextStyle.BodyMedium.copy(textAlign = TextAlign.Start),
            modifier = Modifier.padding(horizontal = HADimens.SPACE4, vertical = HADimens.SPACE2),
        )
        HAPlainButton(
            stringResource(R.string.about_source_code),
            { uriHandler.openUri(SOURCE_CODE_URL) },
            Modifier.padding(horizontal = HADimens.SPACE2),
        )
        HAPlainButton(
            stringResource(R.string.about_licenses),
            onOpenLicenses,
            Modifier.padding(horizontal = HADimens.SPACE2),
        )
    }
}
