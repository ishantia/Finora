package com.example.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FinoraMotion
import com.example.ui.theme.FinoraSpacing
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.rememberFinoraMotionEnabled
import com.example.util.LocalAppStrings

private val NavBarContentHeight = 56.dp

private fun bottomNavColorSpec(motionEnabled: Boolean): AnimationSpec<Color> =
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
    val colorSpec = bottomNavColorSpec(motionEnabled)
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
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
