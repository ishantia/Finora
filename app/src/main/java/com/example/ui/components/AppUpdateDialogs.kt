package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalFinanceColors
import com.example.update.AppUpdateInfo
import com.example.update.ReleaseChangeItem
import com.example.update.ReleaseChangeType
import com.example.update.ReleaseChangelog
import com.example.update.ReleaseNotesCatalog
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.formatLocalizedDigits

@Composable
fun AppUpdateAvailableDialog(
    updateInfo: AppUpdateInfo,
    onDownloadInBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val changelog = remember(updateInfo) {
        updateInfo.parsedChangelog ?: ReleaseNotesCatalog.buildFallbackChangelog(updateInfo.latestVersion)
    }
    val summary = changelog.localizedSummary(language)
    val versionLatestLabel = formatLocalizedDigits(updateInfo.latestVersion, language)
    val versionCurrentLabel = formatLocalizedDigits(updateInfo.currentVersion, language)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .testTag("app_update_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Hero Gradient Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isEn) {
                                    "Finora v$versionLatestLabel Available"
                                } else {
                                    "نسخه جدید فینورا ($versionLatestLabel) آماده است"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = if (isEn) {
                                            "v$versionCurrentLabel → v$versionLatestLabel"
                                        } else {
                                            "نسخه $versionCurrentLabel ← $versionLatestLabel"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (updateInfo.fileSizeMb.isNotBlank()) {
                                    Text(
                                        text = updateInfo.fileSizeMb,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Scrollable Body with Localized Feature Descriptions
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 390.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (summary.isNotBlank()) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = if (isEn) {
                            "What's added & how it helps you"
                        } else {
                            "امکانات جدید این نسخه و کاربرد آن‌ها"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    changelog.changes.forEach { item ->
                        ReleaseChangeItemCard(
                            item = item,
                            language = language
                        )
                    }

                    // Compact CPU Match Pill
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isEn) {
                                    "Optimized APK for your phone (${updateInfo.matchedAbiLabel}) will download directly in your browser."
                                } else {
                                    "نسخه بهینه پردازنده گوشی شما (${updateInfo.matchedAbiLabel}) مستقیم در مرورگر دانلود می‌شود."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Action Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(0.42f)
                            .heightIn(min = 48.dp)
                            .testTag("dismiss_update_dialog_button")
                    ) {
                        Text(
                            text = if (isEn) "Later" else "بعداً",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onDownloadInBrowser,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(0.58f)
                            .heightIn(min = 48.dp)
                            .testTag("download_update_in_browser_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isEn) "Download Update" else "دانلود مستقیم",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WhatsNewChangelogDialog(
    initialChangelog: ReleaseChangelog,
    allReleases: List<ReleaseChangelog>,
    isPostUpdate: Boolean,
    onDismiss: () -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN

    val selectableReleases = remember(initialChangelog, allReleases) {
        val merged = buildList {
            add(initialChangelog)
            allReleases.forEach { rel ->
                if (none { ReleaseNotesCatalog.normalizeVersion(it.version) == ReleaseNotesCatalog.normalizeVersion(rel.version) }) {
                    add(rel)
                }
            }
        }
        merged
    }
    var selectedVersion by remember(initialChangelog.version) {
        mutableStateOf(ReleaseNotesCatalog.normalizeVersion(initialChangelog.version))
    }
    val displayed = selectableReleases.firstOrNull {
        ReleaseNotesCatalog.normalizeVersion(it.version) == selectedVersion
    } ?: initialChangelog

    val versionLabel = formatLocalizedDigits(displayed.version, language)
    val dateLabel = displayed.localizedDate(language)
    val summary = displayed.localizedSummary(language)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .testTag("whats_new_changelog_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Celebratory Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPostUpdate) Icons.Rounded.AutoAwesome else Icons.Rounded.NewReleases,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isPostUpdate) {
                                    if (isEn) {
                                        "Updated to Finora v$versionLabel!"
                                    } else {
                                        "فینورا به نسخه $versionLabel بروزرسانی شد!"
                                    }
                                } else {
                                    if (isEn) {
                                        "What's New in v$versionLabel"
                                    } else {
                                        "لیست تغییرات نسخه $versionLabel"
                                    }
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = buildString {
                                    append(
                                        if (isPostUpdate) {
                                            if (isEn) "Here is everything new in this update"
                                            else "امکانات جدید و بهبودهای این نسخه:"
                                        } else {
                                            if (isEn) "Release changelog & feature highlights"
                                            else "توضیحات امکانات و تغییرات هر نسخه"
                                        }
                                    )
                                    if (dateLabel.isNotBlank()) {
                                        append(" • ")
                                        append(dateLabel)
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Version History Selector when opened manually or when multiple versions exist
                if (!isPostUpdate && selectableReleases.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(selectableReleases, key = { it.version }) { release ->
                            val normalized = ReleaseNotesCatalog.normalizeVersion(release.version)
                            val isSelected = normalized == selectedVersion
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedVersion = normalized },
                                label = {
                                    Text(
                                        text = if (isEn) "v$normalized" else "نسخه ${formatLocalizedDigits(normalized, language)}",
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("changelog_version_chip_$normalized")
                            )
                        }
                    }
                }

                // Scrollable Feature List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (summary.isNotBlank()) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    displayed.changes.forEach { item ->
                        ReleaseChangeItemCard(
                            item = item,
                            language = language
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("whats_new_confirm_button")
                    ) {
                        Text(
                            text = if (isPostUpdate) {
                                if (isEn) "Awesome, let's go!" else "عالیه، شروع کنیم!"
                            } else {
                                if (isEn) "Close" else "بستن"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    InlineDeveloperCreditFooter()
                }
            }
        }
    }
}

@Composable
private fun ReleaseChangeItemCard(
    item: ReleaseChangeItem,
    language: AppLanguage
) {
    val financeColors = LocalFinanceColors.current
    val badgeStyle = changeTypeVisual(
        type = item.type,
        primary = MaterialTheme.colorScheme.primary,
        secondary = MaterialTheme.colorScheme.tertiary,
        income = financeColors.income
    )
    val title = item.localizedTitle(language)
    val description = item.localizedDescription(language)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeStyle.accent.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = badgeStyle.icon,
                            contentDescription = null,
                            tint = badgeStyle.accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = item.type.label(language),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeStyle.accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (description.isNotBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private data class ChangeBadgeStyle(
    val icon: ImageVector,
    val accent: Color
)

private fun changeTypeVisual(
    type: ReleaseChangeType,
    primary: Color,
    secondary: Color,
    income: Color
): ChangeBadgeStyle = when (type) {
    ReleaseChangeType.FEATURE -> ChangeBadgeStyle(Icons.Rounded.AutoAwesome, primary)
    ReleaseChangeType.IMPROVEMENT -> ChangeBadgeStyle(Icons.Rounded.Tune, secondary)
    ReleaseChangeType.FIX -> ChangeBadgeStyle(Icons.Rounded.CheckCircle, income)
}
