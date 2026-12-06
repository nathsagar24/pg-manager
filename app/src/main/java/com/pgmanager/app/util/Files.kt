package com.pgmanager.app.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch

object Docs {
    fun dir(ctx: Context) = File(ctx.filesDir, "docs").apply { mkdirs() }

    fun newCameraFile(ctx: Context): File = File(ctx.cacheDir, "camera-${UUID.randomUUID()}.jpg")

    fun uriFor(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)

    /** Copies a picked/captured image into app storage, scaled down to keep the data small. Returns the stored path. */
    fun importImage(ctx: Context, uri: Uri, maxSide: Int = 1600): String? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxSide * 2 || bounds.outHeight / sample > maxSide * 2) sample *= 2
        val bmp = ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Not an image")
        val rotation = try {
            ctx.contentResolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (e: Exception) { 0f }
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp.width, bmp.height))
        val m = Matrix().apply { postScale(scale, scale); postRotate(rotation) }
        val out = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        val f = File(dir(ctx), "doc-${UUID.randomUUID()}.jpg")
        f.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        f.absolutePath
    } catch (e: Exception) {
        null
    }

    /** Copies a bundled sample image (assets/) into app storage — used by the guided demo. */
    fun copyAsset(ctx: Context, asset: String): String {
        val f = File(dir(ctx), "demo-${UUID.randomUUID()}.jpg")
        ctx.assets.open(asset).use { input -> f.outputStream().use { input.copyTo(it) } }
        return f.absolutePath
    }

    /** A handwritten-looking signature for the guided demo. */
    fun demoSignature(ctx: Context, name: String): String {
        val bmp = Bitmap.createBitmap(900, 300, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(android.graphics.Color.WHITE)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(20, 30, 60); textSize = 120f
            typeface = android.graphics.Typeface.create("cursive", android.graphics.Typeface.BOLD_ITALIC)
        }
        c.save(); c.rotate(-4f, 450f, 150f)
        c.drawText(name, 60f, 190f, p)
        val line = android.graphics.Paint(p).apply { style = android.graphics.Paint.Style.STROKE; strokeWidth = 5f; textSize = 0f }
        c.drawPath(android.graphics.Path().apply { moveTo(70f, 225f); cubicTo(300f, 250f, 600f, 205f, 830f, 230f) }, line)
        c.restore()
        return savePng(ctx, bmp, "sign")
    }

    fun savePng(ctx: Context, bmp: Bitmap, prefix: String): String {
        val f = File(dir(ctx), "$prefix-${UUID.randomUUID()}.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return f.absolutePath
    }

    fun loadBitmap(path: String?, maxSide: Int = 1200): Bitmap? {
        if (path.isNullOrBlank()) return null
        val f = com.pgmanager.app.cloud.Cloud.localFor(path) ?: return null
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, b)
        var s = 1
        while (b.outWidth / s > maxSide * 2 || b.outHeight / s > maxSide * 2) s *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })
    }

    /** Downloads cloud images ahead of time so PDFs (built on the main thread) can include them. */
    fun prefetch(paths: List<String?>) {
        val remote = paths.filter { com.pgmanager.app.cloud.Cloud.isRemote(it) }
        if (remote.isEmpty()) return
        com.pgmanager.app.cloud.Cloud.background.launch { remote.forEach { com.pgmanager.app.cloud.Cloud.localFor(it) } }
    }

    fun share(ctx: Context, f: File, mime: String, title: String) {
        val uri = uriFor(ctx, f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, title))
    }

    fun open(ctx: Context, f: File, mime: String) {
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uriFor(ctx, f), mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { ctx.startActivity(view) } catch (e: ActivityNotFoundException) { share(ctx, f, mime, f.name) }
    }
}

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        toast("No app found to open this")
    }
}

fun Context.dial(phone: String) = openUrl("tel:$phone")

fun Context.whatsapp(phone: String, text: String) =
    openUrl("https://wa.me/91${phone.filter { it.isDigit() }.takeLast(10)}?text=" + Uri.encode(text))

object Fmt {
    private val inr = NumberFormat.getNumberInstance(Locale("en", "IN"))
    fun money(v: Long): String = (if (v < 0) "-" else "") + "₹" + inr.format(kotlin.math.abs(v))
    private val day = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val dayShort = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val dt = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)
    fun date(iso: String?): String = try { if (iso.isNullOrBlank()) "—" else LocalDate.parse(iso.take(10)).format(day) } catch (e: Exception) { iso ?: "—" }
    fun dateShort(iso: String?): String = try { if (iso.isNullOrBlank()) "—" else LocalDate.parse(iso.take(10)).format(dayShort) } catch (e: Exception) { iso ?: "—" }
    fun dateTime(iso: String?): String = try { if (iso.isNullOrBlank()) "—" else LocalDateTime.parse(iso).format(dt) } catch (e: Exception) { date(iso) }
    fun initials(name: String) = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" }
}
