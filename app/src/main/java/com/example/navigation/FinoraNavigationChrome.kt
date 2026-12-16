package com.example.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FinoraMotion
import com.example.ui.theme.FinoraSpacing
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.rememberFinoraMotionEnabled
import com.example.util.LocalAppStrings

private val NavBarContentHeight = 56.dp
private val RailWidth = 96.dp
private val SidebarWidth = 252.dp

private fun navigationColorSpec(motionEnabled: Boolean): AnimationSpec<Color> =
    if (motionEnabled) {
        tween(durationMillis = FinoraMotion.QuickMillis, easing = FinoraMotion.easing)
    } else {
        snap()
    }

/**
 * Apple-native bottom tab bar: docked opaque chrome with a hairline edge,
 * four equal-width tabs, accent-tinted selected state and neutral unselected.
 * The bar paints behind the navigation-bar inset and pads its content instead.
 */
@Composable
fun FinoraBottomNavBar(
    selectedRoute: String?,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    tabs: List<MainTab> = MainTab.entries
) {
    val surfaces = FinoraTheme.surfaces
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(surfaces.chrome)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(FinoraSpacing.hairline)
                .background(surfaces.hairline)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                    )
                )
                .height(NavBarContentHeight)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                FinoraBottomNavItem(
                    tab = tab,
                    selected = selectedRoute == tab.route,
                    onClick = { onTabSelected(tab) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FinoraBottomNavItem(
    tab: MainTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val surfaces = FinoraTheme.surfaces
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val motionEnabled = rememberFinoraMotionEnabled()
    val colorSpec = navigationColorSpec(motionEnabled)
    val contentColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else surfaces.chromeMuted,
        animationSpec = colorSpec,
        label = "finora-tab-color"
    )
    val label = tab.localizedLabel(strings)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab
            )
            .testTag(tab.testTag)
            .padding(horizontal = FinoraSpacing.x1),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(FinoraSpacing.x6)
        )
        Spacer(modifier = Modifier.height(FinoraSpacing.x1))
        Text(
            text = label,
            style = styles.caption.copy(
                fontSize = 10.sp,
                lineHeight = 13.sp,
                letterSpacing = 0.1.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Wide-screen navigation for tablets and foldables: a compact icon rail at
 * medium widths and an expanded Settings-style sidebar at expanded widths.
 * It sits at the layout start (right in RTL) with a hairline on its inner edge.
 */
@Composable
fun FinoraWideNavigation(
    expanded: Boolean,
    selectedRoute: String?,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    tabs: List<MainTab> = MainTab.entries
) {
    val surfaces = FinoraTheme.surfaces
    val width = if (expanded) SidebarWidth else RailWidth
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(surfaces.chrome)
    ) {
        Column(
            modifier = Modifier
                .width(width)
                .fillMaxHeight()
                .selectableGroup()
                .padding(
                    horizontal = if (expanded) FinoraSpacing.x3 else FinoraSpacing.x2,
                    vertical = FinoraSpacing.x4
                ),
            verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x1)
        ) {
            tabs.forEach { tab ->
                if (expanded) {
                    FinoraSidebarItem(
                        tab = tab,
                        selected = selectedRoute == tab.route,
                        onClick = { onTabSelected(tab) }
                    )
                } else {
                    FinoraRailItem(
                        tab = tab,
                        selected = selectedRoute == tab.route,
                        onClick = { onTabSelected(tab) }
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(FinoraSpacing.hairline)
                .background(surfaces.hairline)
        )
    }
}

@Composable
private fun FinoraRailItem(
    tab: MainTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val motionEnabled = rememberFinoraMotionEnabled()
    val colorSpec = navigationColorSpec(motionEnabled)
    val containerColor by animateColorAsState(
        targetValue = if (selected) surfaces.selected else Color.Transparent,
        animationSpec = colorSpec,
        label = "finora-rail-container"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) surfaces.onSelected else surfaces.chromeMuted,
        animationSpec = colorSpec,
        label = "finora-rail-content"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shapes.control)
            .background(containerColor)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab
            )
            .testTag(tab.testTag)
            .padding(horizontal = FinoraSpacing.x1, vertical = FinoraSpacing.x2),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(FinoraSpacing.x6)
        )
        Spacer(modifier = Modifier.height(FinoraSpacing.x1))
        Text(
            text = tab.localizedLabel(strings),
            style = styles.caption.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.1.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = contentColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FinoraSidebarItem(
    tab: MainTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val motionEnabled = rememberFinoraMotionEnabled()
    val colorSpec = navigationColorSpec(motionEnabled)
    val containerColor by animateColorAsState(
        targetValue = if (selected) surfaces.selected else Color.Transparent,
        animationSpec = colorSpec,
        label = "finora-sidebar-container"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) surfaces.onSelected else surfaces.chromeContent,
        animationSpec = colorSpec,
        label = "finora-sidebar-content"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = FinoraSpacing.touchTarget)
            .clip(shapes.control)
            .background(containerColor)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab
            )
            .testTag(tab.testTag)
            .padding(horizontal = FinoraSpacing.x3, vertical = FinoraSpacing.x2),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = null,
            tint = if (selected) contentColor else surfaces.chromeMuted,
            modifier = Modifier.size(FinoraSpacing.x5)
        )
        Spacer(modifier = Modifier.width(FinoraSpacing.x3))
        Text(
            text = tab.localizedLabel(strings),
            style = styles.rowTitle.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Detail navigation action with a full 48dp target and a circular ripple.
 * [FinoraBackButton] chooses a start-pointing chevron for the active layout direction.
 */
@Composable
fun FinoraHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = modifier
            .size(FinoraSpacing.touchTarget)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(FinoraSpacing.x6)
        )
    }
}

@Composable
fun FinoraBackButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    val layoutDirection = LocalLayoutDirection.current
    val icon = if (layoutDirection == LayoutDirection.Rtl) {
        Icons.Rounded.ChevronRight
    } else {
        Icons.Rounded.ChevronLeft
    }
    FinoraHeaderIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        tint = tint
    )
}
