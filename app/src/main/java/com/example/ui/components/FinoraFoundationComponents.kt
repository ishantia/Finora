package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FinoraMotion
import com.example.ui.theme.FinoraSpacing
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.blendOpaque
import com.example.ui.theme.rememberFinoraMotionEnabled

// =========================================================================
// Finora Foundation Components — standalone, Apple-native building blocks.
// These components are not wired into existing screens yet.
// =========================================================================

@Composable
fun FinoraScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val hasNavigation = navigationIcon != null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = FinoraSpacing.rowMinHeight)
            .padding(
                start = FinoraSpacing.gutter,
                end = FinoraSpacing.gutter,
                top = if (hasNavigation) FinoraSpacing.x2 else FinoraSpacing.x3,
                bottom = FinoraSpacing.x2
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (navigationIcon != null) {
            navigationIcon()
            Spacer(modifier = Modifier.width(FinoraSpacing.x2))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = if (hasNavigation) styles.title else styles.largeTitle,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = styles.footnote,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x1),
            content = actions
        )
    }
}

@Composable
fun FinoraSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = FinoraSpacing.gutter,
                end = FinoraSpacing.gutter,
                top = FinoraSpacing.x3,
                bottom = FinoraSpacing.x2
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = styles.sectionTitle,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = styles.caption,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(FinoraSpacing.x2))
            trailing()
        }
    }
}

@Composable
fun FinoraContentCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(FinoraSpacing.x4),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    Surface(
        modifier = modifier,
        shape = shapes.card,
        color = surfaces.card,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.card)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    }
                )
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x3),
            content = content
        )
    }
}

@Composable
fun FinoraGroupedSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            FinoraSectionHeader(title = title)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shapes.grouped,
            color = surfaces.card,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp
        ) {
            Column(content = content)
        }
        if (footer != null) {
            Text(
                text = footer,
                style = FinoraTheme.textStyles.footnote,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = FinoraSpacing.x4,
                    end = FinoraSpacing.x4,
                    top = FinoraSpacing.x2
                )
            )
        }
    }
}

@Composable
fun FinoraInsetRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    showChevron: Boolean = onClick != null,
    showDivider: Boolean = false
) {
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val surfaces = FinoraTheme.surfaces
    val layoutDirection = LocalLayoutDirection.current
    val titleColor = when {
        !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.6f)
        destructive -> scheme.error
        else -> scheme.onSurface
    }
    val subtitleColor = if (enabled) scheme.onSurfaceVariant else scheme.onSurfaceVariant.copy(alpha = 0.6f)
    val chevronIcon = if (layoutDirection == LayoutDirection.Rtl) {
        Icons.Rounded.ChevronLeft
    } else {
        Icons.Rounded.ChevronRight
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            enabled = enabled,
                            role = Role.Button,
                            onClick = onClick
                        )
                    } else {
                        Modifier
                    }
                )
                .heightIn(min = FinoraSpacing.rowMinHeight)
                .padding(
                    horizontal = FinoraSpacing.gutter,
                    vertical = FinoraSpacing.x3
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CompositionLocalProvider(LocalContentColor provides titleColor) {
                        leadingIcon()
                    }
                }
                Spacer(modifier = Modifier.width(FinoraSpacing.x3))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = styles.rowTitle,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = styles.footnote,
                        color = subtitleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(FinoraSpacing.x2))
                trailing()
            }
            if (showChevron) {
                Spacer(modifier = Modifier.width(FinoraSpacing.x1))
                Icon(
                    imageVector = chevronIcon,
                    contentDescription = null,
                    tint = subtitleColor,
                    modifier = Modifier.size(FinoraSpacing.iconSize)
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(
                    start = if (leadingIcon != null) 60.dp else FinoraSpacing.gutter,
                    end = 0.dp
                ),
                thickness = FinoraSpacing.hairline,
                color = surfaces.hairline
            )
        }
    }
}

enum class FinoraStatusTone {
    NEUTRAL,
    POSITIVE,
    NEGATIVE,
    WARNING,
    ACCENT
}

@Composable
fun FinoraStatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: FinoraStatusTone = FinoraStatusTone.NEUTRAL
) {
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val scheme = MaterialTheme.colorScheme
    val finance = LocalFinanceColors.current
    val toneColor = when (tone) {
        FinoraStatusTone.NEUTRAL -> scheme.onSurfaceVariant
        FinoraStatusTone.POSITIVE -> finance.income
        FinoraStatusTone.NEGATIVE -> finance.expense
        FinoraStatusTone.WARNING -> finance.warning
        FinoraStatusTone.ACCENT -> scheme.tertiary
    }
    val container = if (tone == FinoraStatusTone.NEUTRAL) {
        surfaces.grouped
    } else {
        blendOpaque(
            over = toneColor,
            under = surfaces.card,
            fraction = if (surfaces.isDark) 0.18f else 0.12f
        )
    }
    Row(
        modifier = modifier
            .clip(shapes.compact)
            .background(container)
            .padding(horizontal = FinoraSpacing.x2, vertical = FinoraSpacing.x1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(toneColor)
        )
        Text(
            text = text,
            style = FinoraTheme.textStyles.caption,
            color = scheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
fun FinoraPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val surfaces = FinoraTheme.surfaces
    val scheme = MaterialTheme.colorScheme
    FinoraActionButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = scheme.primary,
        contentColor = scheme.onPrimary,
        disabledContainerColor = surfaces.grouped,
        disabledContentColor = scheme.onSurfaceVariant.copy(alpha = 0.6f),
        leadingIcon = leadingIcon
    )
}

@Composable
fun FinoraSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val surfaces = FinoraTheme.surfaces
    val scheme = MaterialTheme.colorScheme
    FinoraActionButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = surfaces.grouped,
        contentColor = scheme.onSurface,
        disabledContainerColor = surfaces.grouped,
        disabledContentColor = scheme.onSurfaceVariant.copy(alpha = 0.6f),
        leadingIcon = leadingIcon
    )
}

@Composable
fun FinoraDestructiveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    FinoraActionButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.onError,
        disabledContainerColor = FinoraTheme.surfaces.grouped,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        leadingIcon = leadingIcon
    )
}

@Composable
private fun FinoraActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    containerColor: Color,
    contentColor: Color,
    disabledContainerColor: Color,
    disabledContentColor: Color,
    leadingIcon: (@Composable () -> Unit)?
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = FinoraSpacing.touchTarget),
        enabled = enabled,
        shape = FinoraTheme.shapes.control,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = disabledContainerColor,
            disabledContentColor = disabledContentColor
        ),
        contentPadding = PaddingValues(
            horizontal = FinoraSpacing.x5,
            vertical = FinoraSpacing.x3
        ),
        elevation = null
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                leadingIcon()
            }
            Spacer(modifier = Modifier.width(FinoraSpacing.x2))
        }
        Text(
            text = text,
            style = FinoraTheme.textStyles.button,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FinoraEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null
) {
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val surfaces = FinoraTheme.surfaces
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FinoraSpacing.x6, vertical = FinoraSpacing.x8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(surfaces.grouped),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(FinoraSpacing.x6)
                )
            }
        }
        Text(
            text = title,
            style = styles.headline,
            color = scheme.onSurface,
            textAlign = TextAlign.Center
        )
        if (message != null) {
            Text(
                text = message,
                style = styles.callout,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        if (action != null) {
            action()
        }
    }
}

@Composable
fun FinoraLoadingState(
    modifier: Modifier = Modifier,
    message: String? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(FinoraSpacing.x6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 3.dp
        )
        if (message != null) {
            Text(
                text = message,
                style = FinoraTheme.textStyles.footnote,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun FinoraSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    clearContentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClear: (() -> Unit)? = null
) {
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val textStyles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        textStyle = textStyles.body.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = FinoraSpacing.touchTarget)
                    .clip(shapes.control)
                    .background(surfaces.field)
                    .padding(
                        start = FinoraSpacing.x3,
                        end = if (value.isNotEmpty()) FinoraSpacing.x1 else FinoraSpacing.x3
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(FinoraSpacing.iconSize)
                )
                Spacer(modifier = Modifier.width(FinoraSpacing.x2))
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = textStyles.body,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
                if (value.isNotEmpty()) {
                    IconButton(
                        onClick = { onClear?.invoke() ?: onValueChange("") },
                        modifier = Modifier.size(FinoraSpacing.touchTarget),
                        enabled = enabled
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = clearContentDescription,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun FinoraSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val textStyles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val motionEnabled = rememberFinoraMotionEnabled()
    Surface(
        modifier = modifier,
        shape = shapes.control,
        color = surfaces.grouped,
        contentColor = scheme.onSurface,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val thumbColor by animateColorAsState(
                    targetValue = if (selected) surfaces.elevated else Color.Transparent,
                    animationSpec = if (motionEnabled) {
                        tween(durationMillis = FinoraMotion.QuickMillis)
                    } else {
                        snap()
                    },
                    label = "finora-segment-thumb"
                )
                val contentColor by animateColorAsState(
                    targetValue = when {
                        !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.55f)
                        selected -> scheme.onSurface
                        else -> scheme.onSurfaceVariant
                    },
                    animationSpec = if (motionEnabled) {
                        tween(durationMillis = FinoraMotion.QuickMillis)
                    } else {
                        snap()
                    },
                    label = "finora-segment-content"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(shapes.compact)
                        .background(thumbColor)
                        .selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.Tab,
                            onClick = { onSelect(index) }
                        )
                        .padding(horizontal = FinoraSpacing.x2),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = textStyles.subhead,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun FinoraMonthSelector(
    monthLabel: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    previousContentDescription: String,
    nextContentDescription: String,
    modifier: Modifier = Modifier,
    onJumpToCurrentMonth: (() -> Unit)? = null,
    jumpContentDescription: String? = null,
    previousModifier: Modifier = Modifier,
    jumpModifier: Modifier = Modifier,
    nextModifier: Modifier = Modifier
) {
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val scheme = MaterialTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val previousIcon = if (layoutDirection == LayoutDirection.Rtl) {
        Icons.Rounded.ChevronRight
    } else {
        Icons.Rounded.ChevronLeft
    }
    val nextIcon = if (layoutDirection == LayoutDirection.Rtl) {
        Icons.Rounded.ChevronLeft
    } else {
        Icons.Rounded.ChevronRight
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shapes.control,
        color = surfaces.grouped,
        contentColor = scheme.onSurface,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinoraSpacing.x1, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPreviousMonth,
                modifier = Modifier
                    .size(FinoraSpacing.touchTarget)
                    .then(previousModifier)
            ) {
                Icon(
                    imageVector = previousIcon,
                    contentDescription = previousContentDescription,
                    tint = scheme.primary
                )
            }
            Text(
                text = monthLabel,
                style = FinoraTheme.textStyles.rowTitle,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onJumpToCurrentMonth != null && jumpContentDescription != null) {
                IconButton(
                    onClick = onJumpToCurrentMonth,
                    modifier = Modifier
                        .size(FinoraSpacing.touchTarget)
                        .then(jumpModifier)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Today,
                        contentDescription = jumpContentDescription,
                        tint = scheme.primary,
                        modifier = Modifier.size(FinoraSpacing.iconSize)
                    )
                }
            }
            IconButton(
                onClick = onNextMonth,
                modifier = Modifier
                    .size(FinoraSpacing.touchTarget)
                    .then(nextModifier)
            ) {
                Icon(
                    imageVector = nextIcon,
                    contentDescription = nextContentDescription,
                    tint = scheme.primary
                )
            }
        }
    }
}
