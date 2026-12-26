package com.example.aerokit.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.R
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.settings.SettingsListDivider
import com.example.aerokit.ui.screens.settings.SettingsNavRow
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

private data class SettingsCategoryEntry(
    @StringRes val titleRes: Int,
    val icon: ImageVector,
    val route: String,
    val testTag: String
)

private val SETTINGS_CATEGORIES = listOf(
    SettingsCategoryEntry(
        titleRes = R.string.settings_category_appearance,
        icon = AeroVectors.ThemeSun,
        route = Screen.SettingsAppearance.route,
        testTag = "settings_category_appearance"
    ),
    SettingsCategoryEntry(
        titleRes = R.string.settings_category_general,
        icon = AeroVectors.SettingsOutlined,
        route = Screen.SettingsGeneral.route,
        testTag = "settings_category_general"
    ),
    SettingsCategoryEntry(
        titleRes = R.string.settings_category_tools,
        icon = AeroVectors.Toolbox,
        route = Screen.SettingsTools.route,
        testTag = "settings_category_tools"
    ),
    SettingsCategoryEntry(
        titleRes = R.string.settings_category_storage,
        icon = AeroVectors.StorageAnalyzer,
        route = Screen.SettingsStorage.route,
        testTag = "settings_category_storage"
    ),
    SettingsCategoryEntry(
        titleRes = R.string.settings_category_about,
        icon = AeroVectors.Info,
        route = Screen.SettingsAbout.route,
        testTag = "settings_category_about"
    )
)

@Composable
fun SettingsScreen(
    onOpenCategory: (String) -> Unit
) {
    val palette = AeroThemeTokens.palette

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = AeroDotMatrixFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = palette.textPrimary
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
        }

        SettingsListDivider(fullWidth = true)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            item(key = "settings_categories_list") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SETTINGS_CATEGORIES.forEachIndexed { index, category ->
                        if (index > 0) {
                            SettingsListDivider(hasLeadingIcon = true)
                        }
                        SettingsNavRow(
                            title = stringResource(category.titleRes),
                            icon = category.icon,
                            showChevron = true,
                            testTag = category.testTag,
                            onClick = { onOpenCategory(category.route) }
                        )
                    }
                    SettingsListDivider(fullWidth = true)
                }
            }
            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}
