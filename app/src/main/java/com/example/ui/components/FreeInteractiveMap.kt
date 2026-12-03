package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appCardBorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Collections
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh

private object OsmTileCache {
    val memory = LruCache<String, ImageBitmap>(64)
    val inFlight: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }
}

internal fun defaultZoomForRadiusKm(radiusKm: Int): Int = when {
    radiusKm <= 3 -> 14
    radiusKm <= 5 -> 13
    radiusKm <= 10 -> 12
    else -> 11
}

internal fun latLonToWorldNorm(lat: Double, lon: Double): Pair<Double, Double> {
    val clampedLat = lat.coerceIn(-85.0511, 85.0511)
    val normX = ((lon + 180.0) / 360.0).coerceIn(0.0, 1.0)
    val sinLat = sin(Math.toRadians(clampedLat))
    val normY = (0.5 - ln((1.0 + sinLat) / (1.0 - sinLat)) / (4.0 * PI)).coerceIn(0.0, 1.0)
    return normX to normY
}

internal fun worldNormToLatLon(normX: Double, normY: Double): Pair<Double, Double> {
    val wrappedX = ((normX % 1.0) + 1.0) % 1.0
    val clampedY = normY.coerceIn(0.001, 0.999)
    val lon = wrappedX * 360.0 - 180.0
    val n = PI - 2.0 * PI * clampedY
    val lat = Math.toDegrees(atan(sinh(n)))
    return lat to lon
}

@Composable
fun FreeInteractiveMap(
    places: List<NearbyPlace>,
    selectedPlace: NearbyPlace?,
    userLatitude: Double?,
    userLongitude: Double?,
    radiusKm: Int,
    strings: UiStrings,
    onSelectPlace: (NearbyPlace?) -> Unit,
    modifier: Modifier = Modifier
) {
    val anchorLat = userLatitude ?: places.firstOrNull()?.latitude ?: 23.8103
    val anchorLon = userLongitude ?: places.firstOrNull()?.longitude ?: 90.4125

    var centerLat by remember { mutableDoubleStateOf(anchorLat) }
    var centerLon by remember { mutableDoubleStateOf(anchorLon) }
    var zoom by remember { mutableIntStateOf(defaultZoomForRadiusKm(radiusKm)) }
    var tileRevision by remember { mutableIntStateOf(0) }

    LaunchedEffect(anchorLat, anchorLon) {
        centerLat = anchorLat
        centerLon = anchorLon
    }
    LaunchedEffect(radiusKm) {
        zoom = defaultZoomForRadiusKm(radiusKm)
    }

    val density = LocalDensity.current
    val tilePx = with(density) { 256.dp.toPx() }
    val tapHitRadiusPx = with(density) { 28.dp.toPx() }

    val primaryColor = MaterialTheme.colorScheme.primary
    val gridBgColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .testTag("nearby_free_map")
    ) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val numTiles = 1 shl zoom
        val worldSize = tilePx.toDouble() * numTiles
        val (centerNormX, centerNormY) = latLonToWorldNorm(centerLat, centerLon)
        val centerWorldX = centerNormX * worldSize
        val centerWorldY = centerNormY * worldSize
        val leftWorldX = centerWorldX - widthPx / 2.0
        val topWorldY = centerWorldY - heightPx / 2.0

        val minTx = floor(leftWorldX / tilePx).toInt()
        val maxTx = floor((leftWorldX + widthPx) / tilePx).toInt()
        val minTy = floor(topWorldY / tilePx).toInt().coerceIn(0, numTiles - 1)
        val maxTy = floor((topWorldY + heightPx) / tilePx).toInt().coerceIn(0, numTiles - 1)

        val visibleKeys = remember(zoom, minTx, maxTx, minTy, maxTy) {
            buildList {
                for (ty in minTy..maxTy) {
                    for (tx in minTx..maxTx) {
                        val wrappedTx = ((tx % numTiles) + numTiles) % numTiles
                        add(Triple(zoom, wrappedTx, ty))
                    }
                }
            }
        }

        LaunchedEffect(visibleKeys) {
            visibleKeys.forEach { (z, x, y) ->
                val key = "$z/$x/$y"
                if (OsmTileCache.memory.get(key) == null && OsmTileCache.inFlight.add(key)) {
                    launch(Dispatchers.IO) {
                        try {
                            val req = Request.Builder()
                                .url("https://tile.openstreetmap.org/$z/$x/$y.png")
                                .header("User-Agent", "HealthyCropping-Android/1.0")
                                .build()
                            OsmTileCache.client.newCall(req).execute().use { resp ->
                                if (resp.isSuccessful) {
                                    val bytes = resp.body?.bytes()
                                    val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                                    if (bmp != null) {
                                        OsmTileCache.memory.put(key, bmp.asImageBitmap())
                                        withContext(Dispatchers.Main) {
                                            tileRevision++
                                        }
                                    }
                                }
                            }
                        } catch (_: Exception) {
                            // Offline / network failure leaves vector grid fallback active cleanly
                        } finally {
                            OsmTileCache.inFlight.remove(key)
                        }
                    }
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(zoom, widthPx, heightPx) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val currentWorldSize = tilePx.toDouble() * (1 shl zoom)
                        val (cx, cy) = latLonToWorldNorm(centerLat, centerLon)
                        val newNormX = cx - (dragAmount.x / currentWorldSize)
                        val newNormY = cy - (dragAmount.y / currentWorldSize)
                        val (nextLat, nextLon) = worldNormToLatLon(newNormX, newNormY)
                        centerLat = nextLat
                        centerLon = nextLon
                    }
                }
                .pointerInput(places, zoom, centerLat, centerLon, widthPx, heightPx) {
                    detectTapGestures { tapOffset ->
                        val currentWorldSize = tilePx.toDouble() * (1 shl zoom)
                        val (cx, cy) = latLonToWorldNorm(centerLat, centerLon)
                        val originLeft = cx * currentWorldSize - size.width / 2.0
                        val originTop = cy * currentWorldSize - size.height / 2.0

                        var closest: NearbyPlace? = null
                        var bestDist = Float.MAX_VALUE
                        for (place in places) {
                            val (pxNorm, pyNorm) = latLonToWorldNorm(place.latitude, place.longitude)
                            val sx = (pxNorm * currentWorldSize - originLeft).toFloat()
                            val sy = (pyNorm * currentWorldSize - originTop).toFloat()
                            val dist = hypot(tapOffset.x - sx, tapOffset.y - sy)
                            if (dist <= tapHitRadiusPx && dist < bestDist) {
                                bestDist = dist
                                closest = place
                            }
                        }
                        onSelectPlace(closest)
                    }
                }
        ) {
            // Read tileRevision inside DrawScope so tile loads invalidate Canvas
            @Suppress("UNUSED_VARIABLE")
            val rev = tileRevision

            drawRect(color = gridBgColor)

            val tilePxInt = tilePx.roundToInt() + 1
            var allTilesPresent = true
            for (ty in minTy..maxTy) {
                for (tx in minTx..maxTx) {
                    val wrappedTx = ((tx % numTiles) + numTiles) % numTiles
                    val key = "$zoom/$wrappedTx/$ty"
                    val img = OsmTileCache.memory.get(key)
                    val screenX = (tx * tilePx.toDouble() - leftWorldX).roundToInt()
                    val screenY = (ty * tilePx.toDouble() - topWorldY).roundToInt()
                    if (img != null) {
                        drawImage(
                            image = img,
                            dstOffset = IntOffset(screenX, screenY),
                            dstSize = IntSize(tilePxInt, tilePxInt)
                        )
                    } else {
                        allTilesPresent = false
                    }
                }
            }

            if (!allTilesPresent) {
                val step = 48.dp.toPx()
                var gx = 0f
                while (gx <= size.width) {
                    drawLine(gridLineColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                    gx += step
                }
                var gy = 0f
                while (gy <= size.height) {
                    drawLine(gridLineColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                    gy += step
                }
            }

            // Search radius circle around anchor location
            if (userLatitude != null && userLongitude != null) {
                val (uxNorm, uyNorm) = latLonToWorldNorm(userLatitude, userLongitude)
                val ux = (uxNorm * worldSize - leftWorldX).toFloat()
                val uy = (uyNorm * worldSize - topWorldY).toFloat()
                val earthCircumferenceM = 40_075_016.686
                val metersPerWorldPx =
                    (earthCircumferenceM * cos(Math.toRadians(userLatitude))) / worldSize
                val radiusPx = ((radiusKm * 1000.0) / metersPerWorldPx).toFloat()
                if (radiusPx > 4f && radiusPx < size.maxDimension * 4f) {
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.08f),
                        radius = radiusPx,
                        center = Offset(ux, uy)
                    )
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.45f),
                        radius = radiusPx,
                        center = Offset(ux, uy),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                // User dot
                drawCircle(
                    color = Color(0xFF1A73E8).copy(alpha = 0.22f),
                    radius = 16.dp.toPx(),
                    center = Offset(ux, uy)
                )
                drawCircle(
                    color = Color.White,
                    radius = 8.dp.toPx(),
                    center = Offset(ux, uy)
                )
                drawCircle(
                    color = Color(0xFF1A73E8),
                    radius = 5.5.dp.toPx(),
                    center = Offset(ux, uy)
                )
            }

            // Draw markers (selected drawn last so it sits on top)
            val orderedPlaces = places.sortedBy { it.id == selectedPlace?.id }
            for (place in orderedPlaces) {
                val (pxNorm, pyNorm) = latLonToWorldNorm(place.latitude, place.longitude)
                val sx = (pxNorm * worldSize - leftWorldX).toFloat()
                val sy = (pyNorm * worldSize - topWorldY).toFloat()
                if (sx < -40f || sx > size.width + 40f || sy < -40f || sy > size.height + 40f) continue

                val isSelected = selectedPlace?.id == place.id
                val pinColor = when (place.type) {
                    PlaceType.PESTICIDE -> Color(0xFF2E7D32)
                    PlaceType.KRISHI_OFFICE -> Color(0xFF1565C0)
                    PlaceType.SEED, PlaceType.MARKET -> Color(0xFFEF6C00)
                }
                val r = if (isSelected) 13.dp.toPx() else 9.5.dp.toPx()
                val pinTipY = sy
                val headCenterY = sy - r * 1.45f

                if (isSelected) {
                    drawCircle(
                        color = pinColor.copy(alpha = 0.28f),
                        radius = r * 1.85f,
                        center = Offset(sx, headCenterY)
                    )
                }

                // Teardrop pointer tail
                val tail = Path().apply {
                    moveTo(sx - r * 0.72f, headCenterY + r * 0.35f)
                    lineTo(sx, pinTipY)
                    lineTo(sx + r * 0.72f, headCenterY + r * 0.35f)
                    close()
                }
                drawPath(tail, color = pinColor)
                drawCircle(
                    color = Color.White,
                    radius = r + 2.dp.toPx(),
                    center = Offset(sx, headCenterY)
                )
                drawCircle(
                    color = pinColor,
                    radius = r,
                    center = Offset(sx, headCenterY)
                )
                drawCircle(
                    color = Color.White,
                    radius = r * 0.35f,
                    center = Offset(sx, headCenterY)
                )
            }
        }

        // Top-left live map badge
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = appCardBorder(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Text(
                text = strings.nearbyLiveMapBadge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        // Top-right Zoom & Recenter controls
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = appCardBorder(),
            shadowElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { zoom = (zoom + 1).coerceAtMost(17) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nearby_zoom_in_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Plus,
                        contentDescription = strings.nearbyZoomInDesc,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { zoom = (zoom - 1).coerceAtLeast(10) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nearby_zoom_out_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Minus,
                        contentDescription = strings.nearbyZoomOutDesc,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        centerLat = anchorLat
                        centerLon = anchorLon
                        zoom = defaultZoomForRadiusKm(radiusKm)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nearby_recenter_button")
                ) {
                    Icon(
                        imageVector = AppIcons.MapPin,
                        contentDescription = strings.nearbyRecenterDesc,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // OpenStreetMap attribution pill (bottom-left, shifted up if detail sheet is open)
        if (selectedPlace == null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "© OpenStreetMap",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}
