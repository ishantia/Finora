package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CategoryBreakdownItem
import com.example.model.CurrencyUnit
import com.example.model.DailySpendPoint
import com.example.model.MonthlyTrendPoint
import com.example.ui.theme.LocalFinanceColors
import com.example.util.PersianCalendarUtils
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun AnimatedCategoryDonutChart(
    items: List<CategoryBreakdownItem>,
    currency: CurrencyUnit,
    totalLabel: String,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    var selectedIndex by remember(items) { mutableIntStateOf(-1) }
    var animateTrigger by remember(items) { mutableStateOf(false) }
    LaunchedEffect(items) {
        animateTrigger = true
    }
    val sweepProgress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "donut_sweep"
    )

    val totalAmount = remember(items) { items.sumOf { it.totalAmount } }
    val selectedItem = items.getOrNull(selectedIndex)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(216.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(216.dp)
                    .pointerInput(items) {
                        detectTapGestures { tapOffset ->
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f
                            val dx = tapOffset.x - centerX
                            val dy = tapOffset.y - centerY
                            val dist = hypot(dx, dy)
                            val outerRadius = minOf(size.width, size.height) / 2f
                            val innerRadius = outerRadius * 0.45f
                            if (dist in innerRadius..outerRadius) {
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
                                selectedIndex = if (selectedIndex == tappedIdx) -1 else tappedIdx
                            } else {
                                selectedIndex = -1
                            }
                        }
                    }
            ) {
                val baseStroke = 28.dp.toPx()
                val selectedStroke = 34.dp.toPx()
                val inset = selectedStroke / 2f + 4.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val topLeft = Offset(inset, inset)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = baseStroke)
                )

                var startAngle = -90f
                val gapDegrees = if (items.size > 1) 2.2f else 0f
                items.forEachIndexed { idx, item ->
                    val rawSweep = (item.percentage / 100f) * 360f * sweepProgress
                    val sweep = (rawSweep - gapDegrees).coerceAtLeast(1.5f)
                    val isSelected = idx == selectedIndex
                    val sliceAlpha = if (selectedIndex == -1 || isSelected) 1f else 0.35f
                    drawArc(
                        color = item.category.color.copy(alpha = sliceAlpha),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = if (isSelected) selectedStroke else baseStroke,
                            cap = StrokeCap.Butt
                        )
                    )
                    startAngle += rawSweep
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 28.dp)
            ) {
                Text(
                    text = selectedItem?.category?.nameFa ?: totalLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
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
                    color = selectedItem?.category?.color ?: MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items.forEachIndexed { idx, item ->
                val isSelected = idx == selectedIndex
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        item.category.color.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            selectedIndex = if (selectedIndex == idx) -1 else idx
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(item.category.color.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.category.icon,
                                    contentDescription = item.category.nameFa,
                                    tint = item.category.color,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.category.nameFa,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${PersianCalendarUtils.toPersianDigits(item.transactionCount.toString())} تراکنش",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = PersianCalendarUtils.formatAmount(item.totalAmount, currency.symbolFa),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${PersianCalendarUtils.toPersianDigits(item.percentage.roundToInt().toString())}٪",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = item.category.color
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (item.percentage / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = item.category.color,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SixMonthIncomeExpenseBarChart(
    trends: List<MonthlyTrendPoint>,
    currency: CurrencyUnit,
    modifier: Modifier = Modifier
) {
    if (trends.isEmpty()) return

    val financeColors = LocalFinanceColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    var selectedIdx by remember(trends) { mutableIntStateOf(trends.lastIndex) }
    val selectedPoint = trends.getOrElse(selectedIdx) { trends.last() }

    val maxVal = remember(trends) {
        max(1L, trends.maxOf { max(it.income, it.expense) })
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Selected month highlight summary strip
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = PersianCalendarUtils.formatYearMonthTitle(selectedPoint.yearMonth),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "درآمد",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = PersianCalendarUtils.formatCompactAmount(selectedPoint.income),
                            style = MaterialTheme.typography.labelLarge,
                            color = financeColors.income
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "هزینه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = PersianCalendarUtils.formatCompactAmount(selectedPoint.expense),
                            style = MaterialTheme.typography.labelLarge,
                            color = financeColors.expense
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .pointerInput(trends) {
                    detectTapGestures { offset ->
                        val groupWidth = size.width / trends.size.toFloat()
                        val idx = (offset.x / groupWidth).toInt().coerceIn(0, trends.lastIndex)
                        selectedIdx = idx
                    }
                }
        ) {
            val chartBottom = size.height - 6.dp.toPx()
            val chartTop = 10.dp.toPx()
            val chartHeight = (chartBottom - chartTop).coerceAtLeast(1f)

            // 3 subtle dashed horizontal gridlines
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
            for (step in 0..2) {
                val y = chartTop + (chartHeight / 2f) * step
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
            }

            val groupWidth = size.width / trends.size.toFloat()
            val barWidth = (groupWidth * 0.27f).coerceIn(10.dp.toPx(), 20.dp.toPx())
            val barGap = 4.dp.toPx()
            val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            trends.forEachIndexed { idx, point ->
                val centerX = groupWidth * idx + groupWidth / 2f
                val isSelected = idx == selectedIdx
                val alpha = if (isSelected) 1f else 0.58f

                if (isSelected) {
                    drawRoundRect(
                        color = financeColors.income.copy(alpha = 0.08f),
                        topLeft = Offset(centerX - barWidth - barGap - 4.dp.toPx(), chartTop),
                        size = Size(barWidth * 2f + barGap * 2f + 8.dp.toPx(), chartHeight),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )
                }

                val incomeHeight = ((point.income.toFloat() / maxVal.toFloat()) * chartHeight)
                    .coerceAtLeast(if (point.income > 0) 6.dp.toPx() else 2.dp.toPx())
                val expenseHeight = ((point.expense.toFloat() / maxVal.toFloat()) * chartHeight)
                    .coerceAtLeast(if (point.expense > 0) 6.dp.toPx() else 2.dp.toPx())

                // Income bar
                drawRoundRect(
                    color = financeColors.income.copy(alpha = alpha),
                    topLeft = Offset(centerX - barWidth - barGap / 2f, chartBottom - incomeHeight),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius = corner
                )
                // Expense bar
                drawRoundRect(
                    color = financeColors.expense.copy(alpha = alpha),
                    topLeft = Offset(centerX + barGap / 2f, chartBottom - expenseHeight),
                    size = Size(barWidth, expenseHeight),
                    cornerRadius = corner
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Tappable month labels underneath bars (matches visual LTR canvas order using Row with same index order)
        Row(modifier = Modifier.fillMaxWidth()) {
            // Note: In RTL Compose, Row lays out children right-to-left while Canvas x=0 is left.
            // Reversing the label order matches Canvas x coordinates 1:1 visually!
            trends.reversed().forEachIndexed { revIdx, point ->
                val actualIdx = trends.lastIndex - revIdx
                val isSelected = actualIdx == selectedIdx
                Text(
                    text = point.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedIdx = actualIdx }
                        .padding(vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Legend row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = financeColors.income, label = "درآمد (${currency.symbolFa})")
            Spacer(modifier = Modifier.width(20.dp))
            LegendDot(color = financeColors.expense, label = "هزینه (${currency.symbolFa})")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun DailySpendingTrendChart(
    points: List<DailySpendPoint>,
    currency: CurrencyUnit,
    modifier: Modifier = Modifier
) {
    val peakPoint = remember(points) { points.maxByOrNull { it.expense } }
    val maxExpense = remember(points) { max(1L, points.maxOfOrNull { it.expense } ?: 1L) }
    val lineColor = LocalFinanceColors.current.expense
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    Column(modifier = modifier.fillMaxWidth()) {
        if (peakPoint != null && peakPoint.expense > 0L) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "بیشترین خرج روزانه: روز ${PersianCalendarUtils.toPersianDigits(peakPoint.day.toString())}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = PersianCalendarUtils.formatAmount(peakPoint.expense, currency.symbolFa),
                    style = MaterialTheme.typography.labelLarge,
                    color = lineColor
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
        ) {
            if (points.size < 2) return@Canvas
            val padTop = 12.dp.toPx()
            val padBottom = 10.dp.toPx()
            val usableHeight = (size.height - padTop - padBottom).coerceAtLeast(1f)
            val stepX = size.width / (points.size - 1).toFloat()

            // Horizontal baseline & mid line
            drawLine(
                color = gridColor,
                start = Offset(0f, size.height - padBottom),
                end = Offset(size.width, size.height - padBottom),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = gridColor,
                start = Offset(0f, padTop + usableHeight / 2f),
                end = Offset(size.width, padTop + usableHeight / 2f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )

            val coords = points.mapIndexed { idx, pt ->
                val x = idx * stepX
                val ratio = (pt.expense.toFloat() / maxExpense.toFloat()).coerceIn(0f, 1f)
                val y = (size.height - padBottom) - ratio * usableHeight
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    val prev = coords[i - 1]
                    val curr = coords[i]
                    val midX = (prev.x + curr.x) / 2f
                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, size.height - padBottom)
                lineTo(coords.first().x, size.height - padBottom)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
                    startY = padTop,
                    endY = size.height - padBottom
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Highlight peak point
            val peakIdx = points.indexOfFirst { it.expense == maxExpense && maxExpense > 0L }
            if (peakIdx in coords.indices && points[peakIdx].expense > 0L) {
                val p = coords[peakIdx]
                drawCircle(color = lineColor.copy(alpha = 0.22f), radius = 9.dp.toPx(), center = p)
                drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = p)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "روز ${PersianCalendarUtils.toPersianDigits(points.size.toString())}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "روز ${PersianCalendarUtils.toPersianDigits((points.size / 2).toString())}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "روز ۱",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
