package com.reda.kickflow.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reda.kickflow.BuildConfig
import com.reda.kickflow.R
import com.reda.kickflow.data.settings.ThemePreference

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val themePreference by viewModel.themePreference.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_appearance),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Column(modifier = Modifier.selectableGroup()) {
            for (option in ThemePreference.entries) {
                ListItem(
                    headlineContent = { Text(stringResource(themeLabel(option))) },
                    trailingContent = {
                        RadioButton(
                            selected = themePreference == option,
                            onClick = null,
                        )
                    },
                    modifier = Modifier.selectable(
                        selected = themePreference == option,
                        onClick = { viewModel.setThemePreference(option) },
                        role = Role.RadioButton,
                    ),
                )
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        Text(
            text = stringResource(R.string.settings_about),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        ListItem(headlineContent = { Text(stringResource(R.string.app_name)) })
        ListItem(
            headlineContent = { Text(stringResource(R.string.settings_version)) },
            supportingContent = { Text(BuildConfig.VERSION_NAME) },
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.settings_license)) },
            supportingContent = { Text(stringResource(R.string.settings_license_text)) },
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        Text(
            text = stringResource(R.string.settings_diagnostics),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        val crashLog by viewModel.crashLog.collectAsStateWithLifecycle()
        val lastCrash = crashLog
        if (lastCrash == null) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.diagnostics_no_crash)) },
            )
        } else {
            ListItem(
                headlineContent = { Text(stringResource(R.string.diagnostics_last_crash)) },
                supportingContent = {
                    Text(
                        text = lastCrash,
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                trailingContent = {
                    TextButton(onClick = { viewModel.clearDiagnostics() }) {
                        Text(stringResource(R.string.diagnostics_clear))
                    }
                },
            )
        }
    }
}

private fun themeLabel(preference: ThemePreference): Int = when (preference) {
    ThemePreference.SYSTEM -> R.string.theme_system
    ThemePreference.DARK -> R.string.theme_dark
    ThemePreference.LIGHT -> R.string.theme_light
}
