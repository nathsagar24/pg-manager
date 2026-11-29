package com.pgmanager.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
fun PhotoGallery(photos: List<String>, height: Dp = 220.dp, modifier: Modifier = Modifier, corner: Dp = 20.dp) {
    if (photos.isEmpty()) return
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

/** The first photo, or nothing when the owner hasn't added any. */
@Composable
fun CoverPhoto(photos: List<String>, modifier: Modifier = Modifier) {
    val first = photos.firstOrNull() ?: return
    PathImage(first, modifier)
}
