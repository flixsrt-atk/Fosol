package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.location.OsmHttpClientProvider
import com.example.data.model.NearbyPlace
import com.example.data.model.PlaceType
import com.example.data.repository.RemoteConfigRepository
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appCardBorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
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

private const val OSM_COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"
private const val OSM_REPORT_ISSUE_URL = "https://www.openstreetmap.org/fixthemap"
private const val FAILED_TILE_RETRY_MS = 20_000L

private val FALLBACK_TILE_URL_TEMPLATES = listOf(
    "https://a.tile.openstreetmap.fr/osmfr/{z}/{x}/{y}.png",
    "https://a.tile.openstreetmap.fr/hot/{z}/{x}/{y}.png",
    "https://basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png"
)

internal fun buildOsmTileUrl(template: String, z: Int, x: Int, y: Int): String {
    val safeTemplate = template.takeIf {
        it.startsWith("https://") &&
            it.contains("{z}") &&
            it.contains("{x}") &&
            it.contains("{y}")
    } ?: RemoteConfigRepository.DEFAULT_TILE_URL_TEMPLATE
    return safeTemplate
        .replace("{z}", z.toString())
        .replace("{x}", x.toString())
        .replace("{y}", y.toString())
}

internal fun buildTileUrlCandidates(primaryTemplate: String, z: Int, x: Int, y: Int): List<String> {
    val templates = buildList {
        add(primaryTemplate)
        add(RemoteConfigRepository.DEFAULT_TILE_URL_TEMPLATE)
        addAll(FALLBACK_TILE_URL_TEMPLATES)
    }
    return templates.map { buildOsmTileUrl(it, z, x, y) }.distinct()
}

internal fun isUsableTileResponse(
    statusCode: Int,
    xBlockedHeader: String?,
    contentType: String?,
    byteCount: Int
): Boolean {
    if (statusCode !in 200..299) return false
    if (!xBlockedHeader.isNullOrBlank()) return false
    val ct = contentType?.trim()?.lowercase().orEmpty()
    if (ct.isNotEmpty() && !ct.startsWith("image/")) return false
    return byteCount > 0
}

private object OsmTileCache {
    val memory = LruCache<String, ImageBitmap>(96)
    val inFlight: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    val failedAtMs = ConcurrentHashMap<String, Long>()
    val concurrencyLimiter = Semaphore(4)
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
    modifier: Modifier = Modifier,
    refreshToken: Int = 0
) {
    val context = LocalContext.current
    val anchorLat = userLatitude ?: places.firstOrNull()?.latitude ?: 23.8103
    val anchorLon = userLongitude ?: places.firstOrNull()?.longitude ?: 90.4125

    var centerLat by remember { mutableDoubleStateOf(anchorLat) }
    var centerLon by remember { mutableDoubleStateOf(anchorLon) }
    var zoom by remember { mutableIntStateOf(defaultZoomForRadiusKm(radiusKm)) }
    var tileRevision by remember { mutableIntStateOf(0) }
    var tilesUnavailable by remember { mutableStateOf(false) }
    var manualRetryToken by remember { mutableIntStateOf(0) }
    var lastClearedRefreshKey by remember { mutableIntStateOf(-1) }

    LaunchedEffect(anchorLat, anchorLon) {
        centerLat = anchorLat
        centerLon = anchorLon
    }
    LaunchedEffect(selectedPlace?.id) {
        val target = selectedPlace ?: return@LaunchedEffect
        centerLat = target.latitude
        centerLon = target.longitude
    }
    LaunchedEffect(radiusKm) {
        zoom = defaultZoomForRadiusKm(radiusKm)
    }

    val density = LocalDensity.current
    val tilePx = with(density) { 256.dp.toPx() }
    val tapHitRadiusPx = with(density) { 32.dp.toPx() }
    val pinHeadOffsetPx = with(density) { 14.dp.toPx() }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val pinOutlineColor = MaterialTheme.colorScheme.surface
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

        val tileUrlTemplate = RemoteConfigRepository.shared().current().tileUrlTemplate
        val combinedRefreshKey = refreshToken * 1000 + manualRetryToken

        LaunchedEffect(visibleKeys, tileUrlTemplate, combinedRefreshKey) {
            if (combinedRefreshKey != lastClearedRefreshKey) {
                lastClearedRefreshKey = combinedRefreshKey
                if (combinedRefreshKey > 0) {
                    OsmTileCache.failedAtMs.clear()
                    tilesUnavailable = false
                    tileRevision++
                }
            }

            val visibleKeyStrings = visibleKeys.map { (z, x, y) -> "$z/$x/$y" }
            if (visibleKeyStrings.any { OsmTileCache.memory.get(it) != null }) {
                tilesUnavailable = false
            }

            val nowAtStart = System.currentTimeMillis()
            visibleKeys.forEach { (z, x, y) ->
                val key = "$z/$x/$y"
                val recentFailAt = OsmTileCache.failedAtMs[key]
                val recentlyFailed = recentFailAt != null && (nowAtStart - recentFailAt) < FAILED_TILE_RETRY_MS
                if (!recentlyFailed &&
                    OsmTileCache.memory.get(key) == null &&
                    OsmTileCache.inFlight.add(key)
                ) {
                    launch(Dispatchers.IO) {
                        var loadedBitmap: ImageBitmap? = null
                        try {
                            OsmTileCache.concurrencyLimiter.withPermit {
                                val candidateUrls = buildTileUrlCandidates(tileUrlTemplate, z, x, y)
                                val decodeOpts = BitmapFactory.Options().apply {
                                    inPreferredConfig = Bitmap.Config.RGB_565
                                }
                                for (tileUrl in candidateUrls) {
                                    val req = Request.Builder()
                                        .url(tileUrl)
                                        .header("User-Agent", OsmHttpClientProvider.buildUserAgent())
                                        .header("Referer", OsmHttpClientProvider.buildReferer())
                                        .header("Accept", "image/png,image/*;q=0.9")
                                        .build()
                                    val bmp = runCatching {
                                        OsmHttpClientProvider.sharedClient(context).newCall(req).execute().use { resp ->
                                            val bytes = resp.body?.bytes()
                                            val usable = isUsableTileResponse(
                                                statusCode = resp.code,
                                                xBlockedHeader = resp.header("X-Blocked"),
                                                contentType = resp.header("Content-Type"),
                                                byteCount = bytes?.size ?: 0
                                            )
                                            if (!usable || bytes == null) return@use null
                                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                                        }
                                    }.getOrNull()
                                    if (bmp != null) {
                                        loadedBitmap = bmp.asImageBitmap()
                                        break
                                    }
                                }
                            }
                            if (loadedBitmap != null) {
                                OsmTileCache.failedAtMs.remove(key)
                                OsmTileCache.memory.put(key, loadedBitmap)
                            } else {
                                OsmTileCache.failedAtMs[key] = System.currentTimeMillis()
                            }
                            val anyLoaded = visibleKeyStrings.any { OsmTileCache.memory.get(it) != null }
                            val allFailed = visibleKeyStrings.isNotEmpty() &&
                                visibleKeyStrings.all {
                                    OsmTileCache.memory.get(it) == null && OsmTileCache.failedAtMs.containsKey(it)
                                }
                            withContext(Dispatchers.Main) {
                                if (loadedBitmap != null || anyLoaded) {
                                    tilesUnavailable = false
                                } else if (allFailed) {
                                    tilesUnavailable = true
                                }
                                if (loadedBitmap != null) {
                                    tileRevision++
                                }
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            OsmTileCache.failedAtMs[key] = System.currentTimeMillis()
                            val anyLoaded = visibleKeyStrings.any { OsmTileCache.memory.get(it) != null }
                            val allFailed = visibleKeyStrings.isNotEmpty() &&
                                visibleKeyStrings.all {
                                    OsmTileCache.memory.get(it) == null && OsmTileCache.failedAtMs.containsKey(it)
                                }
                            withContext(Dispatchers.Main) {
                                if (!anyLoaded && allFailed) {
                                    tilesUnavailable = true
                                }
                            }
                        } finally {
                            OsmTileCache.inFlight.remove(key)
                        }
                    }
                }
            }
        }

        val currentPlaces by rememberUpdatedState(places)
        val currentZoom by rememberUpdatedState(zoom)
        val currentCenterLat by rememberUpdatedState(centerLat)
        val currentCenterLon by rememberUpdatedState(centerLon)
        val currentOnSelectPlace by rememberUpdatedState(onSelectPlace)
        var pinchScaleAccum by remember { mutableFloatStateOf(1f) }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { tapOffset ->
                            if (currentZoom < 17) {
                                val nextZoom = currentZoom + 1
                                val oldWorld = tilePx.toDouble() * (1 shl currentZoom)
                                val (cx, cy) = latLonToWorldNorm(currentCenterLat, currentCenterLon)
                                val tapNormX = (cx * oldWorld - size.width / 2.0 + tapOffset.x) / oldWorld
                                val tapNormY = (cy * oldWorld - size.height / 2.0 + tapOffset.y) / oldWorld
                                val (tappedLat, tappedLon) = worldNormToLatLon(tapNormX, tapNormY)
                                centerLat = (currentCenterLat + tappedLat) / 2.0
                                centerLon = (currentCenterLon + tappedLon) / 2.0
                                zoom = nextZoom
                            }
                        },
                        onTap = { tapOffset ->
                            val currentWorldSize = tilePx.toDouble() * (1 shl currentZoom)
                            val (cx, cy) = latLonToWorldNorm(currentCenterLat, currentCenterLon)
                            val originLeft = cx * currentWorldSize - size.width / 2.0
                            val originTop = cy * currentWorldSize - size.height / 2.0

                            var closest: NearbyPlace? = null
                            var bestDist = Float.MAX_VALUE
                            for (place in currentPlaces) {
                                val (pxNorm, pyNorm) = latLonToWorldNorm(place.latitude, place.longitude)
                                val sx = (pxNorm * currentWorldSize - originLeft).toFloat()
                                val sy = (pyNorm * currentWorldSize - originTop).toFloat()
                                val tipDist = hypot(tapOffset.x - sx, tapOffset.y - sy)
                                val headDist = hypot(tapOffset.x - sx, tapOffset.y - (sy - pinHeadOffsetPx))
                                val dist = minOf(tipDist, headDist)
                                if (dist <= tapHitRadiusPx && dist < bestDist) {
                                    bestDist = dist
                                    closest = place
                                }
                            }
                            currentOnSelectPlace(closest)
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        if (zoomChange != 1f) {
                            pinchScaleAccum = (pinchScaleAccum * zoomChange).coerceIn(0.4f, 2.5f)
                            if (pinchScaleAccum >= 1.42f) {
                                val nextZoom = (currentZoom + 1).coerceAtMost(17)
                                if (nextZoom != currentZoom) {
                                    zoom = nextZoom
                                    pinchScaleAccum /= 1.42f
                                } else {
                                    pinchScaleAccum = 1f
                                }
                            } else if (pinchScaleAccum <= 0.70f) {
                                val nextZoom = (currentZoom - 1).coerceAtLeast(10)
                                if (nextZoom != currentZoom) {
                                    zoom = nextZoom
                                    pinchScaleAccum /= 0.70f
                                } else {
                                    pinchScaleAccum = 1f
                                }
                            }
                        }
                        if (pan != Offset.Zero) {
                            val currentWorldSize = tilePx.toDouble() * (1 shl currentZoom)
                            val (cx, cy) = latLonToWorldNorm(currentCenterLat, currentCenterLon)
                            val newNormX = cx - (pan.x / currentWorldSize)
                            val newNormY = cy - (pan.y / currentWorldSize)
                            val (nextLat, nextLon) = worldNormToLatLon(newNormX, newNormY)
                            centerLat = nextLat
                            centerLon = nextLon
                        }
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
                    color = tertiaryColor.copy(alpha = 0.22f),
                    radius = 16.dp.toPx(),
                    center = Offset(ux, uy)
                )
                drawCircle(
                    color = pinOutlineColor,
                    radius = 8.dp.toPx(),
                    center = Offset(ux, uy)
                )
                drawCircle(
                    color = tertiaryColor,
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
                    PlaceType.PESTICIDE -> primaryColor
                    PlaceType.KRISHI_OFFICE -> tertiaryColor
                    PlaceType.SEED, PlaceType.MARKET -> secondaryColor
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
                    color = pinOutlineColor,
                    radius = r + 2.dp.toPx(),
                    center = Offset(sx, headCenterY)
                )
                drawCircle(
                    color = pinColor,
                    radius = r,
                    center = Offset(sx, headCenterY)
                )
                drawCircle(
                    color = pinOutlineColor,
                    radius = r * 0.35f,
                    center = Offset(sx, headCenterY)
                )
            }
        }

        // Top-left live map badge (+ vector grid status notice & attribution when bottom detail sheet is open)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 2.dp
            ) {
                Text(
                    text = strings.nearbyLiveMapBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            if (tilesUnavailable) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { manualRetryToken++ }
                        .testTag("nearby_tiles_unavailable_pill")
                ) {
                    Text(
                        text = strings.nearbyTilesUnavailableNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Top-right Zoom & Recenter controls (48dp minimum target sizes)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = appCardBorder(),
            tonalElevation = 3.dp,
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
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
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
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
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
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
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

        // Always-visible clickable OpenStreetMap ODbL attribution & Report a map issue link (bottom-right, never hidden)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
        ) {
            OsmAttributionChipsRow(
                strings = strings,
                onOpenCopyright = { openOsmUrl(context, OSM_COPYRIGHT_URL) },
                onReportIssue = { openOsmUrl(context, OSM_REPORT_ISSUE_URL) }
            )
        }
    }
}

private fun openOsmUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

@Composable
private fun OsmAttributionChipsRow(
    strings: UiStrings,
    onOpenCopyright: () -> Unit,
    onReportIssue: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OsmAttributionChip(
            label = strings.nearbyOsmReportIssueLabel,
            description = strings.nearbyOsmReportIssueLabel,
            onClick = onReportIssue,
            tag = "nearby_osm_report_issue"
        )
        OsmAttributionChip(
            label = strings.nearbyOsmAttributionLabel,
            description = strings.nearbyOsmAttributionContentDesc,
            onClick = onOpenCopyright,
            tag = "nearby_osm_attribution"
        )
    }
}

@Composable
private fun OsmAttributionChip(
    label: String,
    description: String,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(tag)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
