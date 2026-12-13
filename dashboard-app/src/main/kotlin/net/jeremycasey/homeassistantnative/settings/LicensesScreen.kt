package net.jeremycasey.homeassistantnative.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.ui.compose.DefaultChipColors
import com.mikepenz.aboutlibraries.ui.compose.DefaultLibraryColors
import com.mikepenz.aboutlibraries.ui.compose.LibraryColors
import com.mikepenz.aboutlibraries.ui.compose.LibraryDefaults
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import com.mikepenz.aboutlibraries.ui.compose.m3.style.m3VariantColors
import com.mikepenz.aboutlibraries.ui.compose.m3.style.m3VariantTextStyles
import com.mikepenz.aboutlibraries.ui.compose.style.LicenseHueResolver
import com.mikepenz.aboutlibraries.ui.compose.style.VariantColors
import com.mikepenz.aboutlibraries.ui.compose.variant.LibraryActionMode
import com.mikepenz.aboutlibraries.ui.compose.variant.LibraryDetailMode
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.compose.composable.HATopBar
import io.homeassistant.companion.android.common.compose.composable.rememberHAModalBottomSheetState
import io.homeassistant.companion.android.common.compose.theme.HATextStyle
import io.homeassistant.companion.android.common.compose.theme.LocalHAColorScheme

/**
 * The open-source licenses: every library the app uses, and the Home Assistant projects it's built from and ports,
 * each opening its license. Adapted from the companion app's licenses screen (`LicensesFragment`), which is internal
 * to `:app`.
 *
 * Upstream: none (native: the app's settings)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LicensesScreen(onBack: () -> Unit) {
    val libraries by produceLibraries()
    var dialogLibrary by remember { mutableStateOf<Library?>(null) }
    var sheetLibrary by remember { mutableStateOf<Library?>(null) }
    val colors = rememberLibraryColors()
    val sheetState = rememberHAModalBottomSheetState(skipPartiallyExpanded = true)
    Scaffold(
        topBar = { HATopBar(title = { Text(stringResource(commonR.string.licenses)) }, onBackClick = onBack) },
        containerColor = colors.libraryBackgroundColor,
    ) { padding ->
        LibrariesContainer(
            libraries = libraries,
            sheetState = sheetState,
            variantTextStyles = libraryTextStyles(),
            variantColors = libraryVariantColors(),
            colors = colors,
            modifier = Modifier
                .padding(top = padding.calculateTopPadding())
                .fillMaxSize()
                .background(colors.libraryBackgroundColor),
            detailMode = LibraryDetailMode.Sheet,
            actionMode = LibraryActionMode.Chips,
            contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues(),
            onSheetLibraryChange = { sheetLibrary = it },
            onDialogLibraryChange = { dialogLibrary = it },
            dialogLibrary = dialogLibrary,
            sheetLibrary = sheetLibrary,
        )
    }
}

/**
 * The list's colours, from the HA theme.
 *
 * Upstream: none (native: the app's settings)
 */
@Composable
private fun rememberLibraryColors(): LibraryColors {
    val colorScheme = LocalHAColorScheme.current
    return remember(colorScheme) {
        DefaultLibraryColors(
            libraryBackgroundColor = colorScheme.colorSurfaceDefault,
            libraryContentColor = colorScheme.colorTextPrimary,
            versionChipColors = DefaultChipColors(
                containerColor = colorScheme.colorFillNeutralNormalResting,
                contentColor = colorScheme.colorOnNeutralNormal,
            ),
            licenseChipColors = DefaultChipColors(
                containerColor = colorScheme.colorFillPrimaryNormalResting,
                contentColor = colorScheme.colorOnPrimaryNormal,
            ),
            fundingChipColors = DefaultChipColors(
                containerColor = colorScheme.colorFillPrimaryNormalResting,
                contentColor = colorScheme.colorOnPrimaryNormal,
            ),
            dialogBackgroundColor = colorScheme.colorSurfaceDefault,
            dialogContentColor = colorScheme.colorTextPrimary,
            dialogConfirmButtonColor = colorScheme.colorOnPrimaryNormal,
        )
    }
}

/**
 * The rows', sheet's and chips' colours, from the HA theme.
 *
 * Upstream: none (native: the app's settings)
 */
@Composable
private fun libraryVariantColors(): VariantColors {
    val colorScheme = LocalHAColorScheme.current
    return LibraryDefaults.m3VariantColors(
        headerBackground = colorScheme.colorSurfaceLow,
        headerOnBackground = colorScheme.colorTextPrimary,
        headerSubtleContent = colorScheme.colorTextSecondary,
        headerDivider = colorScheme.colorBorderNeutralQuiet,
        rowBackground = colorScheme.colorSurfaceDefault,
        rowExpandedBackground = colorScheme.colorSurfaceLow,
        rowOnBackground = colorScheme.colorTextPrimary,
        rowSubtleContent = colorScheme.colorTextSecondary,
        rowDivider = colorScheme.colorBorderNeutralQuiet,
        actionFilledContainer = colorScheme.colorFillPrimaryLoudResting,
        actionFilledContent = colorScheme.colorOnPrimaryLoud,
        actionOutlineBorder = colorScheme.colorBorderNeutralNormal,
        actionOutlineContent = colorScheme.colorTextPrimary,
        actionLinkColor = colorScheme.colorTextLink,
        tabIdleBackground = colorScheme.colorFillNeutralNormalResting,
        tabIdleContent = colorScheme.colorTextSecondary,
        tabActiveBackground = colorScheme.colorFillPrimaryNormalResting,
        tabActiveBorder = colorScheme.colorBorderPrimaryNormal,
        tabActiveContent = colorScheme.colorOnPrimaryNormal,
        sheetScrim = colorScheme.colorOverlayModal,
        sheetSurface = colorScheme.colorSurfaceDefault,
        sheetSurfaceVariant = colorScheme.colorSurfaceLow,
        sheetDragHandle = colorScheme.colorBorderNeutralNormal,
        licenseHueResolver = LicenseHueResolver { colorScheme.colorFillPrimaryLoudResting },
    )
}

/**
 * The text styles, from the HA theme.
 *
 * Upstream: none (native: the app's settings)
 */
@Composable
private fun libraryTextStyles() = LibraryDefaults.m3VariantTextStyles(
    nameTextStyle = HATextStyle.Body.copy(textAlign = TextAlign.Start),
    authorTextStyle = HATextStyle.Body,
    versionTextStyle = HATextStyle.BodyMedium,
    licenseTextStyle = HATextStyle.BodyMedium,
    descriptionTextStyle = HATextStyle.Body,
    headerTitleTextStyle = HATextStyle.Headline,
    headerTaglineTextStyle = HATextStyle.Body,
    tabTextStyle = HATextStyle.Button,
    tabCountTextStyle = HATextStyle.Body,
    sheetTitleTextStyle = HATextStyle.Headline,
    sheetMetaTextStyle = HATextStyle.Body.copy(textAlign = TextAlign.Start),
    sheetBodyTextStyle = HATextStyle.Body,
    actionLinkTextStyle = HATextStyle.Button,
    actionChipTextStyle = HATextStyle.Button,
)
