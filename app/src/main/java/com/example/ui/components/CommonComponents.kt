package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DriverProfile
import com.example.model.GpsLocationPoint
import com.example.model.UiState
import com.example.ui.theme.DutyEmerald500
import com.example.ui.theme.DutyEmerald600
import com.example.ui.theme.FleetAmber500
import com.example.ui.theme.FleetNavy700
import com.example.ui.theme.FleetNavy800
import com.example.ui.theme.FleetNavy900
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.ImageUtils
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

fun formatInr(amount: Double): String {
    val formatter = NumberFormat.getCurrencyInstance(
        Locale.Builder().setLanguage("en").setRegion("IN").build()
    )
    formatter.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    return formatter.format(amount)
}

fun formatTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(epochMs))
}

fun formatTimeOnly(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(epochMs))
}

fun formatElapsed(startMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    if (startMs <= 0L) return "00:00:00"
    val diffSec = ((nowMs - startMs) / 1000L).coerceAtLeast(0L)
    val h = diffSec / 3600L
    val m = (diffSec % 3600L) / 60L
    val s = diffSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector,
    accentColor: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (trailing != null) {
                    trailing()
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun Base64PhotoThumbnail(
    base64Data: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(base64Data) { ImageUtils.decodeBase64ToBitmap(base64Data) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = contentDescription,
            modifier = modifier.clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No Photo",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun <T> UiStateContent(
    state: UiState<T>,
    emptyCheck: (T) -> Boolean = { false },
    emptyTitle: String = "No records yet",
    emptyTip: String = "Records will appear here once created.",
    content: @Composable (T) -> Unit
) {
    when (state) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = "Error",
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
        is UiState.Success -> {
            if (emptyCheck(state.data)) {
                EmptyStateCard(title = emptyTitle, tip = emptyTip)
            } else {
                content(state.data)
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    tip: String,
    icon: ImageVector = Icons.Filled.Inbox
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = tip,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Interactive Jetpack Compose Live GPS Telemetry Canvas plotting real Firestore GPS coordinates,
 * active driver markers, and historical trip polylines with pinch-zoom & pan.
 */
@Composable
fun LiveGpsTelemetryCanvas(
    points: List<GpsLocationPoint>,
    drivers: List<DriverProfile>,
    selectedDriverUid: String?,
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val activePoints = remember(points, selectedDriverUid) {
        val filtered = if (selectedDriverUid.isNullOrBlank()) points
        else points.filter { it.driverUid == selectedDriverUid }
        filtered.sortedBy { it.recordedAtEpochMs }
    }

    val driverPins = remember(drivers, selectedDriverUid) {
        drivers.filter {
            (selectedDriverUid.isNullOrBlank() || it.driverUid == selectedDriverUid) &&
                (it.lastLatitude != 0.0 || it.lastLongitude != 0.0)
        }
    }

    val allLats = activePoints.map { it.latitude } + driverPins.map { it.lastLatitude }
    val allLngs = activePoints.map { it.longitude } + driverPins.map { it.lastLongitude }

    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(FleetNavy900)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(0.8f, 4.0f)
                    panOffset += pan
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle radar grid
            val gridStep = 48.dp.toPx()
            var x = 0f
            while (x < w) {
                drawLine(
                    color = FleetNavy700.copy(alpha = 0.45f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1f
                )
                x += gridStep
            }
            var y = 0f
            while (y < h) {
                drawLine(
                    color = FleetNavy700.copy(alpha = 0.45f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f
                )
                y += gridStep
            }

            if (allLats.isEmpty() || allLngs.isEmpty()) {
                drawCircle(
                    color = FleetAmber500.copy(alpha = 0.16f),
                    radius = min(w, h) * 0.30f,
                    center = Offset(w / 2f, h / 2f),
                    style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
                )
                drawCircle(
                    color = FleetAmber500.copy(alpha = 0.35f),
                    radius = 8.dp.toPx(),
                    center = Offset(w / 2f, h / 2f)
                )
                return@Canvas
            }

            val minLat = allLats.min()
            val maxLat = allLats.max()
            val minLng = allLngs.min()
            val maxLng = allLngs.max()
            val latSpan = max(0.002, maxLat - minLat)
            val lngSpan = max(0.002, maxLng - minLng)
            val pad = 44.dp.toPx()

            fun project(lat: Double, lng: Double): Offset {
                val nx = ((lng - minLng) / lngSpan).toFloat()
                val ny = 1f - ((lat - minLat) / latSpan).toFloat()
                val baseX = pad + nx * (w - 2f * pad)
                val baseY = pad + ny * (h - 2f * pad)
                val cx = w / 2f
                val cy = h / 2f
                return Offset(
                    x = cx + (baseX - cx) * scale + panOffset.x,
                    y = cy + (baseY - cy) * scale + panOffset.y
                )
            }

            // Route polylines grouped by sessionId
            activePoints.groupBy { it.sessionId }.forEach { (_, sessionPts) ->
                if (sessionPts.size >= 2) {
                    val routePath = Path()
                    sessionPts.forEachIndexed { idx, pt ->
                        val p = project(pt.latitude, pt.longitude)
                        if (idx == 0) routePath.moveTo(p.x, p.y) else routePath.lineTo(p.x, p.y)
                    }
                    drawPath(
                        path = routePath,
                        color = FleetAmber500,
                        style = Stroke(width = 3.5.dp.toPx())
                    )
                }
                sessionPts.forEach { pt ->
                    val p = project(pt.latitude, pt.longitude)
                    drawCircle(
                        color = FleetAmber500.copy(alpha = 0.65f),
                        radius = 3.5.dp.toPx(),
                        center = p
                    )
                }
            }

            // Active driver pins
            driverPins.forEach { driver ->
                val pos = project(driver.lastLatitude, driver.lastLongitude)
                val pinColor = if (driver.onDuty) DutyEmerald500 else FleetAmber500
                drawCircle(
                    color = pinColor.copy(alpha = 0.25f),
                    radius = 18.dp.toPx(),
                    center = pos
                )
                drawCircle(
                    color = pinColor,
                    radius = 8.dp.toPx(),
                    center = pos
                )
                drawCircle(
                    color = Color.White,
                    radius = 3.dp.toPx(),
                    center = pos
                )
            }
        }

        // Coordinate legend badge
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            color = FleetNavy800.copy(alpha = 0.90f),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                text = if (allLats.isEmpty()) "Awaiting Live GPS Fix" else "Live GPS Telemetry • ${driverPins.size} vehicle(s) • ${activePoints.size} fixes",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            color = FleetNavy800.copy(alpha = 0.85f),
            shape = RoundedCornerShape(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(DutyEmerald600))
                    Spacer(Modifier.width(4.dp))
                    Text("On Duty", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(FleetAmber500))
                    Spacer(Modifier.width(4.dp))
                    Text("Route Trail", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
    }
}
