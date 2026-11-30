package com.animeshahilya.geminitts.ui.main.settings

import com.animeshahilya.geminitts.ui.main.MainScreenViewModel
import com.animeshahilya.geminitts.ui.main.UiState
import androidx.compose.runtime.Composable
import com.animeshahilya.geminitts.R

enum class SettingsPage(val titleRes: Int) {
    HUB(R.string.settings_title_hub),
    AUDIO(R.string.settings_title_audio),
    TEXT(R.string.settings_title_text),
    APPS(R.string.settings_title_apps),
    PRESETS(R.string.settings_title_presets),
    UTILITIES(R.string.settings_title_utilities),
    BACKUP_ABOUT(R.string.settings_title_backup_about)
}

@Composable
fun SettingsScreen(
    page: SettingsPage,
    state: UiState,
    viewModel: MainScreenViewModel,
    onNavigate: (SettingsPage) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    when (page) {
        SettingsPage.HUB -> SettingsHub(state, viewModel, onNavigate)
        SettingsPage.AUDIO -> AudioSettingsPage(state, viewModel)
        SettingsPage.TEXT -> TextSettingsPage(state, viewModel)
        SettingsPage.APPS -> AppProfilesSettingsPage(state, viewModel)
        SettingsPage.PRESETS -> PresetsSettingsPage(state, viewModel)
        SettingsPage.UTILITIES -> UtilitiesSettingsPage(state, viewModel)
        SettingsPage.BACKUP_ABOUT -> BackupAboutSettingsPage(onExportBackup, onImportBackup)
    }
}
