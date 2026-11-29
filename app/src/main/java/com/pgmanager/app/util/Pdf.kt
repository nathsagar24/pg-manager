package com.pgmanager.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.Checklist
import com.pgmanager.app.data.CheckoutRecord
import com.pgmanager.app.data.Defaults
import com.pgmanager.app.data.Resident
import com.pgmanager.app.logic.Validate
import java.io.File

/** Draws simple A4 documents: the signed admission form and the checkout record. */
private class PdfWriter(private val title: String, private val header: List<String>) {
    val doc = PdfDocument()
    private val w = 595
    private val h = 842
    private val margin = 40f
    private var pageNo = 0
    private lateinit var page: PdfDocument.Page
    lateinit var c: Canvas
    var y = 0f

    private val brand = Color.rgb(15, 94, 86)
    val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; color = Color.rgb(30, 30, 30) }
    val bold = Paint(body).apply { typeface = Typeface.DEFAULT_BOLD }
    val muted = Paint(body).apply { color = Color.rgb(110, 110, 110); textSize = 9f }
    private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; typeface = Typeface.DEFAULT_BOLD; color = Color.WHITE }
    private val fill = Paint().apply { color = brand }
    private val line = Paint().apply { color = Color.rgb(210, 210, 210); strokeWidth = 0.8f }

    init { newPage() }

    fun newPage() {
        if (pageNo > 0) doc.finishPage(page)
        pageNo++
        page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
        c = page.canvas
        val name = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 16f; typeface = Typeface.DEFAULT_BOLD; color = brand }
        c.drawText(header.firstOrNull() ?: "", margin, 50f, name)
        header.drop(1).forEachIndexed { i, s -> c.drawText(s, margin, 64f + i * 11f, muted) }
        val t = Paint(bold).apply { textSize = 13f; textAlign = Paint.Align.RIGHT }
        c.drawText(title, w - margin, 50f, t)
        c.drawText("Page $pageNo", w - margin, 64f, Paint(muted).apply { textAlign = Paint.Align.RIGHT })
        c.drawLine(margin, 90f, w - margin, 90f, line)
        y = 108f
    }

    fun ensure(space: Float) { if (y + space > h - 50) newPage() }

    fun section(text: String) {
        ensure(40f)
        y += 6
        c.drawRoundRect(RectF(margin, y - 12, w - margin, y + 6), 3f, 3f, fill)
        c.drawText(text.uppercase(), margin + 8, y + 1, sectionPaint)
        y += 20
    }

    fun field(label: String, value: String, x: Float = margin, width: Float = (w - 2 * margin)) {
        ensure(16f)
        c.drawText(label, x, y, muted)
        val lines = wrap(value.ifBlank { "—" }, body, width - 130)
        lines.forEachIndexed { i, s -> c.drawText(s, x + 130, y + i * 13f, body) }
        y += 13f * lines.size + 3
    }

    fun pair(l1: String, v1: String, l2: String, v2: String) {
        ensure(16f)
        val half = (w - 2 * margin) / 2
        val start = y
        field(l1, v1, margin, half)
        val y1 = y; y = start
        field(l2, v2, margin + half, half)
        y = maxOf(y, y1)
    }

    fun para(text: String, paint: Paint = body, indent: Float = 0f, bullet: String? = null) {
        val lines = wrap(text, paint, w - 2 * margin - indent - (if (bullet != null) 12 else 0))
        ensure(13f * lines.size)
        if (bullet != null) c.drawText(bullet, margin + indent, y, paint)
        lines.forEach { s -> c.drawText(s, margin + indent + (if (bullet != null) 12 else 0), y, paint); y += 13f }
        y += 2
    }

    fun image(bmp: Bitmap?, x: Float, top: Float, maxW: Float, maxH: Float) {
        if (bmp == null) return
        val s = minOf(maxW / bmp.width, maxH / bmp.height)
        c.drawBitmap(bmp, null, RectF(x, top, x + bmp.width * s, top + bmp.height * s), null)
    }

    fun signatures(left: Pair<String, Bitmap?>, right: Pair<String, Bitmap?>, date: String) {
        ensure(90f)
        y += 8
        val half = (w - 2 * margin) / 2
        image(left.second, margin, y, 160f, 50f)
        image(right.second, margin + half, y, 160f, 50f)
        y += 56
        c.drawLine(margin, y, margin + 180, y, line)
        c.drawLine(margin + half, y, margin + half + 180, y, line)
        y += 12
        c.drawText(left.first, margin, y, muted)
        c.drawText(right.first, margin + half, y, muted)
        y += 12
        c.drawText(date, margin, y, muted)
        y += 14
    }

    fun gap(v: Float) { y += v }

    fun finish(f: File): File {
        doc.finishPage(page)
        f.parentFile?.mkdirs()
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        return f
    }

    companion object {
        fun wrap(text: String, p: Paint, maxWidth: Float): List<String> {
            val out = mutableListOf<String>()
            for (para in text.split("\n")) {
                var cur = ""
                for (word in para.split(" ")) {
                    val t = if (cur.isEmpty()) word else "$cur $word"
                    if (p.measureText(t) <= maxWidth || cur.isEmpty()) cur = t else { out += cur; cur = word }
                }
                out += cur
            }
            return out
        }
    }
}

object Pdfs {
    private fun header(d: AppData) = d.property!!.let { p ->
        listOf(p.name, listOf(p.address, p.city).filter { it.isNotBlank() }.joinToString(", "), listOf(p.phone, p.email).filter { it.isNotBlank() }.joinToString("  •  "))
    }

    fun admission(ctx: Context, d: AppData, r: Resident): File {
        val p = d.property!!
        val room = d.room(r.roomId)
        val w = PdfWriter("ADMISSION FORM", header(d))
        w.image(Docs.loadBitmap(r.photo, 400), 455f, 100f, 100f, 110f)
        w.field("Registration No.", r.regNo, width = 380f)
        w.field("Registration Date", Fmt.date(r.regDate), width = 380f)
        w.section("Resident information")
        w.pair("Full name", r.fullName, "Phone", r.phone)
        w.pair("Father / Guardian", r.guardianName, "Date of birth", Fmt.date(r.dob))
        w.field("Permanent address", r.address)
        w.pair("City", r.city, "State / PIN", "${r.state} ${r.zip}".trim())
        w.section("Occupation & verification")
        w.pair("Occupation", r.occupation, "Institute / Company", r.institution)
        w.pair("Course / Designation", r.course, "ID proof", "${r.idType}: ${Validate.maskId(r.idNumber)}")
        w.section("Emergency contact")
        w.pair("Name", r.emergencyName, "Relationship", r.emergencyRelation)
        w.field("Phone", r.emergencyPhone)
        w.section("Accommodation details")
        w.pair("Room type", room?.type?.label ?: "—", "Room / Bed", "${room?.number ?: "—"} / Bed ${r.bedNo}")
        w.pair("Date of admission", Fmt.date(r.admissionDate), "Payment mode", r.paymentMode)
        w.pair("Monthly rent", Fmt.money(r.monthlyRent), "Security deposit", Fmt.money(r.deposit))
        w.section("Rules & regulations")
        r.agreedRules.ifEmpty { p.rules }.forEach { w.para(it, bullet = "›") }
        w.section("Consent & agreement")
        w.para(p.consent.ifBlank { Defaults.consent })
        w.signatures(
            "Resident: ${r.fullName}" to Docs.loadBitmap(r.residentSignature, 600),
            "Owner / Manager" to Docs.loadBitmap(r.ownerSignature, 600),
            "Signed on ${Fmt.dateTime(r.agreedAt)}",
        )
        if (r.idFront != null || r.idBack != null) {
            w.newPage()
            w.section("ID proof (${r.idType})")
            w.image(Docs.loadBitmap(r.idFront, 1000), 40f, w.y, 515f, 330f)
            w.gap(340f)
            w.image(Docs.loadBitmap(r.idBack, 1000), 40f, w.y, 515f, 330f)
        }
        return w.finish(File(ctx.cacheDir, "pdf/Admission-${r.regNo.ifBlank { r.id.take(6) }}.pdf"))
    }

    fun checkout(ctx: Context, d: AppData, r: Resident, rec: CheckoutRecord): File {
        val room = d.room(r.roomId)
        val w = PdfWriter("RESIDENT CHECKOUT", header(d))
        w.pair("Resident name", r.fullName, "Room / Bed", "${room?.number ?: "—"} / Bed ${r.bedNo}")
        w.pair("Phone", r.phone, "Move-in date", Fmt.date(r.admissionDate))
        w.pair("Checkout date", Fmt.date(rec.checkoutDate), "Checkout time", rec.checkoutTime)
        Checklist.sections.forEachIndexed { i, s ->
            w.section("${i + 1}. ${s.title}")
            s.items.forEach { item ->
                val st = rec.items.firstOrNull { it.key == item.key }
                val mark = if (st?.done == true) "[✓]" else "[  ]"
                w.para(item.text + (st?.remark?.takeIf { it.isNotBlank() }?.let { "  — $it" } ?: ""), bullet = mark)
            }
        }
        w.section("5. Final settlement summary")
        w.pair("Deposit held", Fmt.money(rec.depositHeld), "Dues at checkout", Fmt.money(rec.duesAtCheckout))
        w.pair("Dues from deposit", Fmt.money(rec.adjustedFromDeposit), "Deductions", Fmt.money(rec.deductions.sumOf { it.amount }))
        if (rec.forfeited > 0) w.field("Forfeited", Fmt.money(rec.forfeited))
        w.pair("Deposit refunded", Fmt.money(rec.refund), "Resident still owes", Fmt.money(rec.residentOwes))
        w.pair("Refund method / ref", "${rec.refundMethod} ${rec.refundReference}".trim(), "Refund date", Fmt.date(rec.refundDate))
        if (rec.deductions.isNotEmpty()) rec.deductions.forEach { w.para("${it.label}: ${Fmt.money(it.amount)}", bullet = "•") }
        if (rec.notes.isNotBlank()) w.field("Notes", rec.notes)
        w.section("6. Acknowledgement")
        w.para(Defaults.checkoutAck)
        w.signatures(
            "Resident: ${r.fullName}" to Docs.loadBitmap(rec.residentSignature, 600),
            "${d.property?.name ?: "Owner"} representative" to Docs.loadBitmap(rec.ownerSignature, 600),
            "Signed on ${Fmt.dateTime(rec.completedAt)}",
        )
        return w.finish(File(ctx.cacheDir, "pdf/Checkout-${r.regNo.ifBlank { r.id.take(6) }}.pdf"))
    }
}
