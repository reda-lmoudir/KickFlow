package com.reda.kickflow.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.reda.kickflow.R
import com.reda.kickflow.ui.EmptyState

@Composable
fun NotificationsScreen(modifier: Modifier = Modifier) {
    EmptyState(
        icon = Icons.Filled.Notifications,
        title = stringResource(R.string.notifications_empty_title),
        message = stringResource(R.string.notifications_empty_message),
        modifier = modifier,
    )
}
