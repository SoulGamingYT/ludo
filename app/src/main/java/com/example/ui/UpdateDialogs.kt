package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedIvory
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SuccessJade
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.WalnutSurfaceElevated
import com.example.ui.theme.WalnutSurfaceHigh
import com.example.update.ApkDownloadState
import com.example.update.UpdateEvaluator
import com.example.update.UpdateGateState

/** Full-screen maintenance wall blocking all gameplay until maintenance_mode is turned off remotely. */
@Composable
fun MaintenanceScreen(
    message: String,
    isChecking: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Prevent back button from dismissing maintenance mode.
    BackHandler(enabled = true) { /* Blocked during maintenance */ }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to ObsidianBg,
                    0.5f to VelvetSurface,
                    1f to ObsidianBg,
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = WalnutSurfaceElevated,
            border = BorderStroke(1.5.dp, BurnishedGold.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = CircleShape,
                    color = BurnishedGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, BurnishedGold),
                    modifier = Modifier.size(76.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = stringResource(R.string.content_desc_maintenance_icon),
                            tint = ChampagneGold,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.maintenance_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ChampagneGold,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = IvoryText,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.maintenance_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedIvory,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onRetry,
                    enabled = !isChecking,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BurnishedGold,
                        contentColor = ObsidianBg,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("maintenance_retry_button"),
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            color = ObsidianBg,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.maintenance_check_again),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Luxury dark-walnut & burnished-gold update prompt dialog.
 * Supports optional dismissal ("Later") and locked mandatory updates (no dismiss or back bypass).
 */
@Composable
fun UpdatePromptDialog(
    state: UpdateGateState.UpdateAvailable,
    downloadState: ApkDownloadState,
    onUpdateNow: () -> Unit,
    onInstallApk: (String) -> Unit,
    onOpenUnknownSourcesSettings: () -> Unit,
    onLater: () -> Unit,
) {
    val isMandatory = state.isMandatory
    if (isMandatory) {
        BackHandler(enabled = true) { /* Blocked for mandatory updates */ }
    }

    Dialog(
        onDismissRequest = {
            if (!isMandatory) onLater()
        },
        properties = DialogProperties(
            dismissOnBackPress = !isMandatory,
            dismissOnClickOutside = !isMandatory,
            usePlatformDefaultWidth = false,
        ),
    ) {
        val accent = if (isMandatory) ErrorCrimson else ChampagneGold
        val badgeText = stringResource(
            if (isMandatory) R.string.update_required_badge else R.string.update_optional_badge,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg.copy(alpha = if (isMandatory) 0.90f else 0.72f))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = VelvetSurface,
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (isMandatory) ErrorCrimson.copy(alpha = 0.7f) else BurnishedGold.copy(alpha = 0.7f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Top Icon Emblem
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.5.dp, accent),
                        modifier = Modifier.size(68.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (downloadState) {
                                    is ApkDownloadState.ReadyToInstall -> Icons.Rounded.InstallMobile
                                    is ApkDownloadState.Error -> Icons.Rounded.ErrorOutline
                                    else -> Icons.Rounded.SystemUpdate
                                },
                                contentDescription = stringResource(R.string.content_desc_update_icon),
                                tint = accent,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Badge
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = badgeText.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = state.config.updateTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = ChampagneGold,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Version comparison chip
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WalnutSurfaceHigh,
                        border = BorderStroke(1.dp, GlassBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "v${state.installedVersionName} (${state.installedVersionCode})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedIvory,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = BurnishedGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = state.availableVersionLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = state.config.updateMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = IvoryText,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Dynamic download / permission / installer status section
                    when (downloadState) {
                        is ApkDownloadState.Idle -> {
                            Button(
                                onClick = onUpdateNow,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BurnishedGold,
                                    contentColor = ObsidianBg,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("update_now_button"),
                            ) {
                                Icon(imageVector = Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.update_now),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }

                        is ApkDownloadState.Downloading -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val pctText = downloadState.progress?.let { "${(it * 100).toInt()}%" } ?: "…"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(R.string.update_downloading),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ChampagneGold,
                                    )
                                    Text(
                                        text = pctText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = IvoryText,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                val barModifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                if (downloadState.progress != null) {
                                    LinearProgressIndicator(
                                        progress = { downloadState.progress },
                                        color = BurnishedGold,
                                        trackColor = WalnutSurfaceHigh,
                                        modifier = barModifier,
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        color = BurnishedGold,
                                        trackColor = WalnutSurfaceHigh,
                                        modifier = barModifier,
                                    )
                                }
                                if (downloadState.totalBytes > 0L) {
                                    Text(
                                        text = "${UpdateEvaluator.formatBytes(downloadState.downloadedBytes)} / ${UpdateEvaluator.formatBytes(downloadState.totalBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedIvory,
                                        modifier = Modifier.align(Alignment.End),
                                    )
                                }
                            }
                        }

                        is ApkDownloadState.ReadyToInstall -> {
                            if (downloadState.needsUnknownSourcesPermission) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = BurnishedGold.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Security,
                                            contentDescription = null,
                                            tint = ChampagneGold,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.update_unknown_sources_notice),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IvoryText,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = onOpenUnknownSourcesSettings,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BurnishedGold,
                                        contentColor = ObsidianBg,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("update_allow_install_button"),
                                ) {
                                    Icon(imageVector = Icons.Rounded.Security, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.update_open_settings))
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.update_ready_to_install),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SuccessJade,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { onInstallApk(downloadState.apkPath) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BurnishedGold,
                                        contentColor = ObsidianBg,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("update_install_now_button"),
                                ) {
                                    Icon(imageVector = Icons.Rounded.InstallMobile, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.update_install_now))
                                }
                            }
                        }

                        is ApkDownloadState.Cancelled -> {
                            Text(
                                text = stringResource(R.string.update_install_cancelled),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedIvory,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onInstallApk(downloadState.apkPath) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BurnishedGold,
                                    contentColor = ObsidianBg,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("update_reinstall_button"),
                            ) {
                                Icon(imageVector = Icons.Rounded.InstallMobile, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.update_install_now))
                            }
                        }

                        is ApkDownloadState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ErrorCrimson.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = downloadState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorCrimson,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onUpdateNow,
                                border = BorderStroke(1.dp, BurnishedGold),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("update_retry_button"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = ChampagneGold)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.update_retry), color = ChampagneGold)
                            }
                        }
                    }

                    // Optional Later button (hidden completely for mandatory updates)
                    if (!isMandatory) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = onLater,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_later_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.update_later),
                                style = MaterialTheme.typography.labelLarge,
                                color = MutedIvory,
                            )
                        }
                    }
                }
            }
        }
    }
}
