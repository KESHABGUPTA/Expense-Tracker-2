package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CategoryIconCatalog
import com.example.data.model.CurrencyFormatter
import com.example.data.model.CurrencyOption
import com.example.domain.CategoryBreakdownItem
import com.example.domain.PaymentModeStat
import com.example.domain.TrendPoint
import com.example.ui.theme.JetBrainsMonoFont
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max

enum class TrendChartStyle(val label: String) {
    BAR("Bars"),
    LINE("Line")
}

@Composable
fun CategoryDonutChart(
    items: List<CategoryBreakdownItem>,
    totalSpent: Double,
    currency: CurrencyOption,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var selectedIndex by remember(items) { mutableIntStateOf(-1) }
    val sweepProgress = remember { Animatable(0f) }

    LaunchedEffect(items) {
        sweepProgress.snapTo(0f)
        sweepProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
        )
    }

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val surfaceColor = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(222.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(200.dp)
                    .testTag("category_donut_canvas")
                    .pointerInput(items) {
                        detectTapGestures { offset ->
                            if (items.isEmpty()) return@detectTapGestures
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val dist = hypot(dx, dy)
                            val outerR = size.width / 2f
                            val innerR = outerR - 46.dp.toPx()

                            if (dist < innerR) {
                                // Tapping center clears slice selection
                                if (selectedIndex != -1) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIndex = -1
                                }
                                return@detectTapGestures
                            }
                            if (dist > outerR) return@detectTapGestures

                            var deg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
                            deg = (deg + 90f + 360f) % 360f

                            var acc = 0f
                            items.forEachIndexed { idx, slice ->
                                val sweep = (slice.percentageOfTotal.toFloat() / 100f) * 360f
                                if (deg >= acc && deg <= acc + sweep) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIndex = if (selectedIndex == idx) -1 else idx
                                    return@detectTapGestures
                                }
                                acc += sweep
                            }
                        }
                    }
            ) {
                val baseStroke = 26.dp.toPx()
                val activeExtra = 7.dp.toPx()
                val inset = (baseStroke + activeExtra) / 2f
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
                val progress = sweepProgress.value
                items.forEachIndexed { idx, slice ->
                    val sweep = (slice.percentageOfTotal.toFloat() / 100f) * 360f * progress
                    val gap = if (items.size > 1) 2.5f else 0f
                    val isSelected = selectedIndex == idx
                    val isDimmed = selectedIndex != -1 && !isSelected
                    val strokeW = if (isSelected) baseStroke + activeExtra else baseStroke
                    val sliceColor = Color(slice.category.colorHex).copy(alpha = if (isDimmed) 0.35f else 1f)

                    if (sweep > 0.5f) {
                        drawArc(
                            color = sliceColor,
                            startAngle = startAngle + gap / 2f,
                            sweepAngle = (sweep - gap).coerceAtLeast(1f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                    }
                    startAngle += sweep
                }

                // Subtle inner center ring for visual precision
                drawCircle(
                    color = surfaceColor,
                    radius = (size.width / 2f) - baseStroke - 10.dp.toPx()
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(122.dp)
            ) {
                val selected = items.getOrNull(selectedIndex)
                Text(
                    text = selected?.category?.name ?: "Total Spent",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = CurrencyFormatter.formatCompact(selected?.spent ?: totalSpent, currency),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFont),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                if (selected != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color(selected.category.colorHex).copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${String.format(Locale.US, "%.1f%%", selected.percentageOfTotal)} • ${selected.transactionCount} tx",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(selected.category.colorHex),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Text(
                        text = "${items.size} categories",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEachIndexed { idx, item ->
                val isSelected = selectedIndex == idx
                val catColor = Color(item.category.colorHex)
                val rowBg by animateColorAsState(
                    targetValue = if (isSelected) catColor.copy(alpha = 0.12f) else Color.Transparent,
                    animationSpec = tween(180),
                    label = "donutRowBg"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(rowBg)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedIndex = if (selectedIndex == idx) -1 else idx
                        }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(catColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CategoryIconCatalog.iconForKey(item.category.iconKey),
                            contentDescription = item.category.name,
                            tint = catColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.category.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (item.hasRecurring) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "Recurring / Fixed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = CurrencyFormatter.format(item.spent, currency),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JetBrainsMonoFont,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((item.percentageOfTotal.toFloat() / 100f).coerceIn(0.03f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(catColor)
                                )
                            }
                            Text(
                                text = String.format(Locale.US, "%.1f%%", item.percentageOfTotal),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpendingTrendChart(
    points: List<TrendPoint>,
    currency: CurrencyOption,
    chartStyle: TrendChartStyle = TrendChartStyle.BAR,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val maxVal = remember(points) { max(1.0, points.maxOfOrNull { it.amount } ?: 1.0) }
    val avgVal = remember(points) {
        if (points.isEmpty()) 0.0 else points.sumOf { it.amount } / points.size.toDouble()
    }
    var selectedIdx by remember(points) {
        mutableIntStateOf(points.indexOfLast { it.isCurrentBucket }.takeIf { it >= 0 } ?: -1)
    }
    val animProgress = remember { Animatable(0f) }

    LaunchedEffect(points, chartStyle) {
        animProgress.snapTo(0f)
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 580, easing = FastOutSlowInEasing)
        )
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryBarColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    val selectedBarColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val lineColor = MaterialTheme.colorScheme.primary
    val avgLineColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    val selectedPoint = points.getOrNull(selectedIdx)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Selected Bucket Inspection Strip + Period Average Reference
        AnimatedVisibility(
            visible = selectedPoint != null,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140))
        ) {
            selectedPoint?.let { pt ->
                val vsAvg = if (avgVal > 0.0) ((pt.amount - avgVal) / avgVal) * 100.0 else 0.0
                val vsAvgText = when {
                    avgVal <= 0.0 -> "No baseline"
                    vsAvg > 2.0 -> "+${String.format(Locale.US, "%.0f%%", vsAvg)} vs avg"
                    vsAvg < -2.0 -> "${String.format(Locale.US, "%.0f%%", vsAvg)} vs avg"
                    else -> "Right at avg"
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (pt.isCurrentBucket) primaryColor else selectedBarColor)
                            )
                            Text(
                                text = if (pt.isCurrentBucket) "${pt.label} (Current)" else pt.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = CurrencyFormatter.format(pt.amount, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFont),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = vsAvgText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Y-axis top scale & average legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Peak: ${CurrencyFormatter.formatCompact(maxVal, currency)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (avgVal > 0.0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(12.dp)
                            .height(2.dp)
                            .background(avgLineColor)
                    )
                    Text(
                        text = "Avg ${CurrencyFormatter.formatCompact(avgVal, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        // Interactive Canvas Chart
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .padding(top = 6.dp, bottom = 4.dp)
                .testTag("spending_trend_canvas")
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isEmpty()) return@detectTapGestures
                        val slotW = size.width.toFloat() / points.size
                        val tapped = (offset.x / slotW).toInt().coerceIn(0, points.lastIndex)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedIdx = tapped
                    }
                }
        ) {
            val chartHeight = size.height
            val chartWidth = size.width
            val count = points.size.coerceAtLeast(1)
            val slotWidth = chartWidth / count
            val barWidth = (slotWidth * 0.48f).coerceAtMost(34.dp.toPx())
            val progress = animProgress.value

            // Dashed horizontal grid lines
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                val y = chartHeight * (1f - frac)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(chartWidth, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
            }

            // Compute data point positions
            val linePoints = points.mapIndexed { idx, pt ->
                val ratio = ((pt.amount / maxVal).toFloat() * progress).coerceIn(0f, 1f)
                val barH = (chartHeight * 0.90f) * ratio
                val cx = slotWidth * idx + slotWidth / 2f
                val top = chartHeight - barH
                Triple(cx, top, barH)
            }

            when (chartStyle) {
                TrendChartStyle.BAR -> {
                    points.forEachIndexed { idx, pt ->
                        val (cx, top, barH) = linePoints[idx]
                        val left = cx - barWidth / 2f
                        val isSelected = idx == selectedIdx
                        val barHeightSafe = barH.coerceAtLeast(4.dp.toPx())
                        val barTopSafe = (chartHeight - barHeightSafe).coerceAtLeast(0f)

                        val barBrush = when {
                            isSelected -> Brush.verticalGradient(
                                colors = listOf(selectedBarColor, selectedBarColor.copy(alpha = 0.72f)),
                                startY = barTopSafe,
                                endY = chartHeight
                            )
                            pt.isCurrentBucket -> Brush.verticalGradient(
                                colors = listOf(primaryColor, primaryColor.copy(alpha = 0.70f)),
                                startY = barTopSafe,
                                endY = chartHeight
                            )
                            else -> Brush.verticalGradient(
                                colors = listOf(secondaryBarColor, secondaryBarColor.copy(alpha = 0.55f)),
                                startY = barTopSafe,
                                endY = chartHeight
                            )
                        }

                        drawRoundRect(
                            brush = barBrush,
                            topLeft = Offset(left, barTopSafe),
                            size = Size(barWidth, barHeightSafe),
                            cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                        )
                    }
                }

                TrendChartStyle.LINE -> {
                    if (linePoints.size >= 2) {
                        val curvePath = Path().apply {
                            moveTo(linePoints.first().first, linePoints.first().second)
                            for (i in 1 until linePoints.size) {
                                val prev = linePoints[i - 1]
                                val curr = linePoints[i]
                                val midX = (prev.first + curr.first) / 2f
                                cubicTo(midX, prev.second, midX, curr.second, curr.first, curr.second)
                            }
                        }
                        val fillPath = Path().apply {
                            addPath(curvePath)
                            lineTo(linePoints.last().first, chartHeight)
                            lineTo(linePoints.first().first, chartHeight)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    lineColor.copy(alpha = 0.26f),
                                    lineColor.copy(alpha = 0.02f)
                                ),
                                startY = 0f,
                                endY = chartHeight
                            )
                        )
                        drawPath(
                            path = curvePath,
                            color = lineColor,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    linePoints.forEachIndexed { idx, (cx, top, _) ->
                        val isSelected = idx == selectedIdx
                        if (isSelected) {
                            drawLine(
                                color = selectedBarColor.copy(alpha = 0.45f),
                                start = Offset(cx, top),
                                end = Offset(cx, chartHeight),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        }
                        val ptColor = if (isSelected) selectedBarColor else lineColor
                        drawCircle(
                            color = surfaceColor,
                            radius = if (isSelected) 7.dp.toPx() else 5.dp.toPx(),
                            center = Offset(cx, top)
                        )
                        drawCircle(
                            color = ptColor,
                            radius = if (isSelected) 5.dp.toPx() else 3.5.dp.toPx(),
                            center = Offset(cx, top)
                        )
                    }
                }
            }

            // Average dashed reference line
            if (avgVal > 0.0) {
                val avgY = chartHeight - ((avgVal / maxVal).toFloat().coerceIn(0f, 1f) * chartHeight * 0.90f)
                drawLine(
                    color = avgLineColor,
                    start = Offset(0f, avgY),
                    end = Offset(chartWidth, avgY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                )
            }
        }

        // Interactive Bucket Labels Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == selectedIdx
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else Color.Transparent
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedIdx = idx
                        }
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            pt.isCurrentBucket -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (isSelected || pt.isCurrentBucket) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                    Text(
                        text = if (pt.amount > 0) CurrencyFormatter.formatCompact(pt.amount, currency) else "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun PaymentModeDistribution(
    stats: List<PaymentModeStat>,
    currency: CurrencyOption,
    modifier: Modifier = Modifier
) {
    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        Color(0xFF2563EB),
        Color(0xFF7C3AED),
        Color(0xFFEA580C)
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            stats.forEachIndexed { idx, stat ->
                val weight = stat.percentage.toFloat().coerceAtLeast(2f)
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .fillMaxHeight()
                        .background(palette[idx % palette.size])
                )
            }
        }

        stats.forEachIndexed { idx, stat ->
            val tint = palette[idx % palette.size]
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = CategoryIconCatalog.iconForPaymentMode(stat.mode),
                    contentDescription = stat.mode.label,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stat.mode.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${stat.count} tx • ${String.format(Locale.US, "%.0f%%", stat.percentage)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = CurrencyFormatter.format(stat.total, currency),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
