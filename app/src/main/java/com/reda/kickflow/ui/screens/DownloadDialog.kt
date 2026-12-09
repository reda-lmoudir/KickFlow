package com.reda.kickflow.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.reda.kickflow.R
import com.reda.kickflow.offline.DownloadQuality
import com.reda.kickflow.ui.formatFileSize

// "Download for offline": checks the available qualities, then lets the
// viewer pick one (with a rough size) to start the download.
@Composable
fun DownloadDialog(
    state: DownloadDialogState,
    onSelect: (DownloadQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    if (state is DownloadDialogState.Hidden) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.download_dialog_title)) },
        text = {
            when (state) {
                DownloadDialogState.Hidden -> Unit
                DownloadDialogState.Preparing -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(stringResource(R.string.download_dialog_preparing))
                }

                DownloadDialogState.Failed -> Text(stringResource(R.string.download_dialog_failed))
                is DownloadDialogState.Options -> Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.download_dialog_pick),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.includesChat) {
                        Text(
                            text = stringResource(R.string.download_dialog_includes_chat),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    state.qualities.forEach { quality ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(quality) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = quality.label,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            if (quality.estimatedBytes > 0) {
                                Text(
                                    text = stringResource(
                                        R.string.download_dialog_estimate,
                                        formatFileSize(quality.estimatedBytes),
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    stringResource(
                        if (state is DownloadDialogState.Options || state is DownloadDialogState.Preparing) {
                            R.string.library_cancel
                        } else {
                            R.string.download_dialog_close
                        },
                    ),
                )
            }
        },
    )
}
