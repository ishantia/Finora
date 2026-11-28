package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CategoryBreakdownItem
import com.example.model.CurrencyUnit
import com.example.ui.theme.VazirmatnFontFamily
import com.example.util.PersianCalendarUtils
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class PieChartDisplayMode { FULL_PIE, DONUT }

@Composable
fun InteractiveExpensePieChart(
    items: List<CategoryBreakdownItem>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    displayMode: PieChartDisplayMode,
    currency: CurrencyUnit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    var animateTrigger by remember(items) { mutableStateOf(false) }
    LaunchedEffect(items) {
        animateTrigger = true
    }
    val sweepProgress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "pie_entry_sweep"
    )

    val explodeProgress by animateFloatAsState(
        targetValue = if (selectedIndex in items.indices) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pie_slice_explode"
    )

    val totalAmount = remember(items) { items.sumOf { it.totalAmount } }
    val selectedItem = items.getOrNull(selectedIndex)
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val textMeasurer = rememberTextMeasurer()

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(268.dp)
                .testTag("interactive_pie_chart_canvas"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(268.dp)
                    .pointerInput(items, displayMode, selectedIndex) {
                        detectTapGestures { tapOffset ->
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f
                            val dx = tapOffset.x - centerX
                            val dy = tapOffset.y - centerY
                            val dist = hypot(dx, dy)
                            val outerRadius = minOf(size.width, size.height) / 2f - 10.dp.toPx()
                            val minRadius = if (displayMode == PieChartDisplayMode.DONUT) {
                                outerRadius * 0.44f
                            } else {
                                0f
                            }

                            if (dist in minRadius..outerRadius) {
                                var angle = (atan2(dy, dx) * 180.0 / PI).toFloat() + 90f
                                if (angle < 0f) angle += 360f
                                var cumulative = 0f
                                var tappedIdx = -1
                                items.forEachIndexed { idx, item ->
                                    val sliceSweep = (item.percentage / 100f) * 360f
                                    if (angle >= cumulative && angle <= cumulative + sliceSweep) {
                                        tappedIdx = idx
                                    }
                                    cumulative += sliceSweep
                                }
                                onSelectIndex(if (selectedIndex == tappedIdx) -1 else tappedIdx)
                            } else {
                                onSelectIndex(-1)
                            }
                        }
                    }
            ) {
                val maxExplodePx = 12.dp.toPx()
                val paddingPx = maxExplodePx + 6.dp.toPx()
                val diameter = minOf(size.width, size.height) - paddingPx * 2f
                val radius = diameter / 2f
                val baseTopLeft = Offset(
                    x = (size.width - diameter) / 2f,
                    y = (size.height - diameter) / 2f
                )
                val center = Offset(size.width / 2f, size.height / 2f)
                val pieSize = Size(diameter, diameter)

                var startAngle = -90f

                items.forEachIndexed { idx, item ->
                    val rawSweep = (item.percentage / 100f) * 360f * sweepProgress
                    val isSelected = idx == selectedIndex
                    val hasSelection = selectedIndex in items.indices
                    val sliceAlpha = if (!hasSelection || isSelected) 1f else 0.38f

                    val midAngleDeg = startAngle + rawSweep / 2f
                    val midAngleRad = midAngleDeg * (PI / 180.0)
                    val explodeDist = if (isSelected) maxExplodePx * explodeProgress else 0f
                    val offsetX = (cos(midAngleRad) * explodeDist).toFloat()
                    val offsetY = (sin(midAngleRad) * explodeDist).toFloat()
                    val sliceTopLeft = Offset(baseTopLeft.x + offsetX, baseTopLeft.y + offsetY)
                    val sliceCenter = Offset(center.x + offsetX, center.y + offsetY)

                    if (displayMode == PieChartDisplayMode.FULL_PIE) {
                        // Subtle shadow under exploded slice
                        if (isSelected && explodeDist > 1f) {
                            drawArc(
                                color = Color.Black.copy(alpha = 0.14f),
                                startAngle = startAngle,
                                sweepAngle = rawSweep,
                                useCenter = true,
                                topLeft = Offset(sliceTopLeft.x, sliceTopLeft.y + 4.dp.toPx()),
                                size = pieSize,
                                style = Fill
                            )
                        }

                        // Filled pie wedge
                        drawArc(
                            color = item.category.color.copy(alpha = sliceAlpha),
                            startAngle = startAngle,
                            sweepAngle = rawSweep,
                            useCenter = true,
                            topLeft = sliceTopLeft,
                            size = pieSize,
                            style = Fill
                        )

                        // Crisp white/surface divider border between wedges
                        if (items.size > 1) {
                            drawArc(
                                color = surfaceColor,
                                startAngle = startAngle,
                                sweepAngle = rawSweep,
                                useCenter = true,
                                topLeft = sliceTopLeft,
                                size = pieSize,
                                style = Stroke(width = 2.5.dp.toPx())
                            )
                        }
                    } else {
                        val strokeWidth = if (isSelected) 46.dp.toPx() else 38.dp.toPx()
                        val gap = if (items.size > 1) 2.2f else 0f
                        val drawSweep = (rawSweep - gap).coerceAtLeast(1.5f)
                        val donutInset = strokeWidth / 2f
                        val donutDiameter = (diameter - donutInset * 2f).coerceAtLeast(10f)
                        val donutTopLeft = Offset(
                            x = sliceTopLeft.x + donutInset,
                            y = sliceTopLeft.y + donutInset
                        )
                        drawArc(
                            color = item.category.color.copy(alpha = sliceAlpha),
                            startAngle = startAngle,
                            sweepAngle = drawSweep,
                            useCenter = false,
                            topLeft = donutTopLeft,
                            size = Size(donutDiameter, donutDiameter),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    }

                    // Draw crisp percentage labels inside slices that are large enough
                    if (sweepProgress > 0.85f && rawSweep >= 24f) {
                        val pctString = "${PersianCalendarUtils.toPersianDigits(item.percentage.roundToInt().toString())}٪"
                        val textResult = textMeasurer.measure(
                            text = pctString,
                            style = TextStyle(
                                fontFamily = VazirmatnFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isSelected) 13.sp else 11.5.sp,
                                color = Color.White.copy(alpha = if (!hasSelection || isSelected) 0.96f else 0.72f)
                            )
                        )
                        val labelRadius = if (displayMode == PieChartDisplayMode.FULL_PIE) {
                            radius * 0.63f
                        } else {
                            radius - 19.dp.toPx()
                        }
                        val lx = sliceCenter.x + (cos(midAngleRad) * labelRadius).toFloat() - textResult.size.width / 2f
                        val ly = sliceCenter.y + (sin(midAngleRad) * labelRadius).toFloat() - textResult.size.height / 2f
                        drawText(
                            textLayoutResult = textResult,
                            topLeft = Offset(lx, ly)
                        )
                    }

                    startAngle += rawSweep
                }
            }

            // Center label only in Donut mode
            if (displayMode == PieChartDisplayMode.DONUT) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 42.dp)
                ) {
                    Text(
                        text = selectedItem?.category?.nameFa ?: "جمع هزینه‌ها",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = PersianCalendarUtils.formatCompactAmount(
                            selectedItem?.totalAmount ?: totalAmount
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (selectedItem != null) {
                            "${PersianCalendarUtils.toPersianDigits(selectedItem.percentage.roundToInt().toString())}٪ سهم ماه"
                        } else {
                            currency.symbolFa
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = selectedItem?.category?.color ?: MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Interactive Tooltip Detail Card (shows selected slice or tap hint)
        if (selectedItem != null) {
            val pctFormatted = PersianCalendarUtils.toPersianDigits(
                String.format("%.1f", selectedItem.percentage)
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = selectedItem.category.color.copy(alpha = 0.12f),
                border = BorderStroke(1.2.dp, selectedItem.category.color.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pie_selected_tooltip_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(selectedItem.category.color.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = selectedItem.category.icon,
                            contentDescription = selectedItem.category.nameFa,
                            tint = selectedItem.category.color,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedItem.category.nameFa,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$pctFormatted٪ از کل هزینه ماه • ${PersianCalendarUtils.toPersianDigits(selectedItem.transactionCount.toString())} تراکنش",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = PersianCalendarUtils.formatAmount(selectedItem.totalAmount, currency.symbolFa),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = selectedItem.category.color
                        )
                    }
                    TextButton(onClick = { onSelectIndex(-1) }) {
                        Text("همه", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "برای مشاهده جزئیات و تراکنش‌های هر دسته‌بندی، روی برش آن در نمودار دایره‌ای بزنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}
