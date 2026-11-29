package com.pgmanager.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pgmanager.app.ui.theme.Line
import com.pgmanager.app.ui.theme.Muted
import com.pgmanager.app.util.Docs
import com.pgmanager.app.util.toast

const val MAX_PHOTOS = 8

/** Owner side: a row of photo thumbnails with remove buttons and an "Add photos" tile (gallery, several at once). */
@Composable
fun PhotosEditor(photos: List<String>, onChange: (List<String>) -> Unit, label: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        val room = MAX_PHOTOS - photos.size
        if (uris.size > room) ctx.toast("Up to $MAX_PHOTOS photos")
        val added = uris.take(room.coerceAtLeast(0)).mapNotNull { Docs.importImage(ctx, it, 1600) }
        if (added.isNotEmpty()) onChange(photos + added)
    }
    Column(modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text("Optional · up to $MAX_PHOTOS · the first one is the cover", style = MaterialTheme.typography.bodySmall, color = Muted)
        LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(photos, key = { _, p -> p }) { i, p ->
                Box(Modifier.size(104.dp).clip(RoundedCornerShape(14.dp))) {
                    PathImage(p, Modifier.fillMaxSize())
                    if (i == 0) Text("Cover", color = Color.White, style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 2.dp))
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f)).clickable { onChange(photos.filterIndexed { j, _ -> j != i }) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.Close, "Remove photo", tint = Color.White, modifier = Modifier.size(15.dp)) }
                }
            }
            if (photos.size < MAX_PHOTOS) item {
                Column(
                    Modifier.size(104.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, Line, RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface).testTag("addphotos")
                        .clickable { try { pick.launch("image/*") } catch (e: Exception) { ctx.toast("No gallery app found") } },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, null, tint = MaterialTheme.colorScheme.primary)
                    Text("Add photos", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

/** Viewer side: swipeable photos with a page counter; tap to see full screen. */
@Composable
fun PhotoGallery(photos: List<String>, height: Dp = 220.dp, modifier: Modifier = Modifier, corner: Dp = 20.dp, art: Art = Art.BUILDING) {
    if (photos.isEmpty()) { PlaceholderArt(art, modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(corner))); return }
    val pager = rememberPagerState { photos.size }
    var full by remember { mutableStateOf<Int?>(null) }
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(corner)).testTag("gallery")) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { i ->
            PathImage(photos[i], Modifier.fillMaxSize().clickable { full = i })
        }
        if (photos.size > 1) Text(
            "${pager.currentPage + 1} / ${photos.size}", color = Color.White, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
    full?.let { start ->
        Dialog(onDismissRequest = { full = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            val p2 = rememberPagerState(initialPage = start) { photos.size }
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                HorizontalPager(p2, Modifier.fillMaxSize()) { i -> PathImage(photos[i], Modifier.fillMaxSize(), ContentScale.Fit) }
                IconButton(onClick = { full = null }, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                    Icon(Icons.Outlined.Close, "Close", tint = Color.White)
                }
                Text("${p2.currentPage + 1} / ${photos.size}", color = Color.White, modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp))
            }
        }
    }
}

enum class Art { BUILDING, SINGLE, SHARED }

/** The first photo, or an illustration when the owner hasn't added any. */
@Composable
fun CoverPhoto(photos: List<String>, modifier: Modifier = Modifier, art: Art = Art.BUILDING) {
    val first = photos.firstOrNull()
    if (first != null) PathImage(first, modifier) else PlaceholderArt(art, modifier)
}

/**
 * Flat illustrations in the app's palette: a PG building, or a room with one or more beds.
 * Drawn in code so they're crisp at any size and need no image files.
 */
@Composable
fun PlaceholderArt(art: Art, modifier: Modifier = Modifier, caption: String? = "Photos coming soon") {
    val sage = Color(0xFF3D6B5A); val sageSoft = Color(0xFFDDE8E1); val sand = Color(0xFFF3EFE4)
    val wood = Color(0xFFC9A27A); val woodDark = Color(0xFFA7825C); val window = Color(0xFFF7E7B8); val sky = Color(0xFFCFE3EE)
    Box(modifier.background(if (art == Art.BUILDING) sageSoft else sand).semantics { contentDescription = if (art == Art.BUILDING) "PG illustration" else "Room illustration" }) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            if (art == Art.BUILDING) {
                // ground, tree, building with windows and a door
                drawRect(Color(0xFFC9DACF), Offset(0f, h * 0.82f), Size(w, h * 0.18f))
                val bw = minOf(w * 0.42f, h * 0.9f); val bx = w / 2 - bw / 2; val by = h * 0.22f; val bh = h * 0.6f
                drawRect(sage, Offset(bx, by), Size(bw, bh))
                drawRect(Color(0xFF2C5244), Offset(bx - bw * 0.04f, by - h * 0.05f), Size(bw * 1.08f, h * 0.06f))
                val cols = 3; val rows = 3; val gx = bw * 0.12f; val cw = (bw - gx * (cols + 1)) / cols; val ch = bh * 0.14f
                for (r in 0 until rows) for (c in 0 until cols) {
                    drawRect(window, Offset(bx + gx + c * (cw + gx), by + bh * 0.1f + r * (ch + bh * 0.08f)), Size(cw, ch))
                }
                drawRect(sand, Offset(w / 2 - bw * 0.1f, by + bh * 0.72f), Size(bw * 0.2f, bh * 0.28f))
                val tx = bx - bw * 0.28f
                drawRect(woodDark, Offset(tx - w * 0.006f, h * 0.6f), Size(w * 0.012f, h * 0.22f))
                drawCircle(Color(0xFF6E9C84), radius = h * 0.12f, center = Offset(tx, h * 0.55f))
                val tx2 = bx + bw * 1.28f
                drawRect(woodDark, Offset(tx2 - w * 0.006f, h * 0.65f), Size(w * 0.012f, h * 0.17f))
                drawCircle(Color(0xFF8DB59F), radius = h * 0.09f, center = Offset(tx2, h * 0.62f))
            } else {
                // wall window, floor, bed(s) with pillow and blanket
                drawRect(Color(0xFFE7DFCC), Offset(0f, h * 0.78f), Size(w, h * 0.22f))
                val ww = w * 0.2f
                drawRect(Color.White, Offset(w * 0.4f - 4, h * 0.12f - 4), Size(ww + 8, h * 0.3f + 8))
                drawRect(sky, Offset(w * 0.4f, h * 0.12f), Size(ww, h * 0.3f))
                drawLine(Color.White, Offset(w * 0.4f + ww / 2, h * 0.12f), Offset(w * 0.4f + ww / 2, h * 0.42f), 4f)
                val beds = if (art == Art.SHARED) 2 else 1
                val bedW = if (beds == 1) w * 0.46f else w * 0.36f
                val gap = w * 0.06f
                val start = w / 2 - (beds * bedW + (beds - 1) * gap) / 2
                for (i in 0 until beds) {
                    val x = start + i * (bedW + gap); val top = h * 0.5f
                    drawRect(woodDark, Offset(x, top - h * 0.1f), Size(bedW * 0.08f, h * 0.38f))          // headboard post
                    drawRect(wood, Offset(x, top + h * 0.1f), Size(bedW, h * 0.1f))                         // frame
                    drawRect(Color.White, Offset(x + bedW * 0.04f, top), Size(bedW * 0.94f, h * 0.11f))    // mattress
                    drawRoundRect(Color.White, Offset(x + bedW * 0.1f, top - h * 0.06f), Size(bedW * 0.24f, h * 0.08f), CornerRadius(12f, 12f))
                    drawRect(sage, Offset(x + bedW * 0.4f, top - h * 0.01f), Size(bedW * 0.58f, h * 0.12f)) // blanket
                    drawRect(woodDark, Offset(x + bedW * 0.02f, top + h * 0.2f), Size(bedW * 0.05f, h * 0.08f))
                    drawRect(woodDark, Offset(x + bedW * 0.93f, top + h * 0.2f), Size(bedW * 0.05f, h * 0.08f))
                }
            }
        }
        if (caption != null) Text(
            caption, color = Color(0xFF66726B), style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.75f)).padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

