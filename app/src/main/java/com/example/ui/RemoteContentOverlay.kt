package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.content.ContentSyncState
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LudoEmerald
import com.example.ui.theme.LudoRuby
import com.example.ui.theme.MutedIvory
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.WalnutSurfaceElevated

/** Non-blocking banner notifying players of new optional remote content updates (assets & configs only). */
@Composable
fun ContentUpdateBanner(
    syncState: ContentSyncState,
    onDownloadNow: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = syncState is ContentSyncState.UpdateAvailable ||
        syncState is ContentSyncState.Downloading ||
        syncState is ContentSyncState.Completed ||
        syncState is ContentSyncState.Error

    AnimatedVisibility(visible = visible, modifier = modifier) {
        when (syncState) {
            is ContentSyncState.UpdateAvailable -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VelvetSurface.copy(alpha = 0.96f),
                    border = BorderStroke(1.25.dp, BurnishedGold.copy(alpha = 0.8f)),
                    modifier = Modifier.fillMaxWidth().testTag("content_update_available_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${syncState.title} (v${syncState.remoteVersion})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = syncState.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedIvory,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.height(48.dp).testTag("content_update_later_button"),
                            ) {
                                Text("Play Now", color = MutedIvory)
                            }
                            Spacer(modifier = Modifier.size(6.dp))
                            Button(
                                onClick = onDownloadNow,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BurnishedGold, contentColor = ObsidianBg),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp).testTag("content_update_download_button"),
                            ) {
                                Text("Download (${syncState.assetCount})", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            is ContentSyncState.Downloading -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VelvetSurface.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().testTag("content_update_downloading_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = "Downloading ${syncState.currentLabel} (${syncState.completedFiles}/${syncState.totalFiles})",
                                style = MaterialTheme.typography.labelMedium,
                                color = IvoryText,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${(syncState.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { syncState.progress.coerceIn(0f, 1f) },
                            color = BurnishedGold,
                            trackColor = WalnutSurfaceElevated,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        )
                        Text(
                            text = "Optional update downloading in the background — you can keep playing.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedIvory,
                        )
                    }
                }
            }

            is ContentSyncState.Completed -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LudoEmerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, LudoEmerald.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().testTag("content_update_completed_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = LudoEmerald, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (syncState.downloadedCount > 0) {
                                "Content v${syncState.version} ready! New themes & events unlocked in Shop."
                            } else {
                                "Content v${syncState.version} synced and active."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LudoEmerald,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("content_update_close_done_button")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = LudoEmerald)
                        }
                    }
                }
            }

            is ContentSyncState.Error -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LudoRuby.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, LudoRuby.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().testTag("content_update_error_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = IvoryText, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = syncState.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = IvoryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onDownloadNow, modifier = Modifier.height(48.dp)) {
                            Text("Retry", color = ChampagneGold)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = MutedIvory)
                        }
                    }
                }
            }

            else -> Unit
        }
    }
}

/** Remote-config / manifest driven live event banner card with optional HTTPS artwork. */
@Composable
fun LiveEventBannerCard(
    title: String,
    description: String,
    imageUrl: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = VelvetSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth().testTag("live_event_banner_card"),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (imageUrl.isNotBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BurnishedGold.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f)),
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = ChampagneGold,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = ChampagneGold,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (description.isNotBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedIvory,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Remote-config / manifest driven announcement strip. */
@Composable
fun AnnouncementBannerCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BurnishedGold.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier.fillMaxWidth().testTag("remote_announcement_card"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
            Text(
                text = listOf(title, message).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = ChampagneGold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
