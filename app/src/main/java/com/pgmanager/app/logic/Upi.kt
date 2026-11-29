package com.pgmanager.app.logic

import java.net.URLEncoder

object Upi {
    enum class Status { SUCCESS, SUBMITTED, FAILURE, UNKNOWN }
    data class Result(val status: Status, val txnId: String, val approvalRef: String, val raw: String) {
        /** Best reference to show on the receipt. */
        val reference get() = approvalRef.ifBlank { txnId }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    /**
     * Standard UPI deep link (NPCI linking spec). Personal UPI IDs often reject links carrying a merchant
     * transaction reference ("tr"), so it's only added when [merchant] is true.
     */
    fun uri(payeeVpa: String, payeeName: String, amount: Long, note: String, txnRef: String, merchant: Boolean = false, mc: String = ""): String =
        "upi://pay?pa=${enc(payeeVpa.trim())}&pn=${enc(payeeName)}&am=$amount.00&cu=INR&tn=${enc(note.take(50))}" +
            (if (merchant) "&tr=${enc(txnRef)}" else "") + (if (merchant && mc.isNotBlank()) "&mc=${enc(mc.trim())}" else "")

    /** Well-known UPI apps, in the order we suggest them. Google Pay last: it often refuses payments to people started from other apps. */
    val knownApps = listOf(
        "com.phonepe.app" to "PhonePe",
        "net.one97.paytm" to "Paytm",
        "in.org.npci.upiapp" to "BHIM",
        "in.amazon.mShop.android.shopping" to "Amazon Pay",
        "com.dreamplug.androidapp" to "CRED",
        "com.naviapp" to "Navi",
        "money.super.payments" to "super.money",
        "com.mobikwik_new" to "MobiKwik",
        "com.whatsapp" to "WhatsApp",
        "com.sbi.upi" to "BHIM SBI Pay",
        "com.csam.icici.bank.imobile" to "iMobile (ICICI)",
        "com.snapwork.hdfc" to "HDFC Bank",
        "com.axis.mobile" to "Axis Mobile",
        "com.myairtelapp" to "Airtel Thanks",
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
    )
    const val GPAY = "com.google.android.apps.nbu.paisa.user"

    /** Parses the "response" string UPI apps return, e.g. "txnId=..&responseCode=00&Status=SUCCESS&txnRef=..". */
    fun parse(response: String?): Result {
        if (response.isNullOrBlank()) return Result(Status.UNKNOWN, "", "", "")
        val map = response.split('&').mapNotNull {
            val i = it.indexOf('=')
            if (i <= 0) null else it.substring(0, i).trim().lowercase() to java.net.URLDecoder.decode(it.substring(i + 1), "UTF-8").trim()
        }.toMap()
        val status = when (map["status"]?.uppercase()) {
            "SUCCESS" -> Status.SUCCESS
            "SUBMITTED", "PENDING" -> Status.SUBMITTED
            "FAILURE", "FAILED" -> Status.FAILURE
            else -> Status.UNKNOWN
        }
        return Result(status, map["txnid"] ?: "", map["approvalrefno"] ?: "", response)
    }
}

object Validate {
    fun phone(s: String) = s.filter { it.isDigit() }.takeLast(10).let { it.length == 10 && it.first() in '6'..'9' } &&
        s.filter { it.isDigit() }.length in 10..12

    fun normalizePhone(s: String) = s.filter { it.isDigit() }.takeLast(10)
    fun upi(s: String) = Regex("^[A-Za-z0-9.\\-_]{2,256}@[A-Za-z]{2,64}$").matches(s.trim())
    fun pin(s: String) = Regex("^[1-9][0-9]{5}$").matches(s.trim())
    fun email(s: String) = s.isBlank() || Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(s.trim())

    /** Returns an error message for the ID number, or null if it looks valid for the ID type. */
    fun idNumber(type: String, number: String): String? {
        val n = number.replace(" ", "").uppercase()
        if (n.isBlank()) return "Enter the ID number"
        return when (type) {
            "Aadhaar" -> if (Regex("^[2-9][0-9]{11}$").matches(n)) null else "Aadhaar must be 12 digits"
            "PAN" -> if (Regex("^[A-Z]{5}[0-9]{4}[A-Z]$").matches(n)) null else "PAN looks like ABCDE1234F"
            "Passport" -> if (Regex("^[A-Z][0-9]{7}$").matches(n)) null else "Passport looks like A1234567"
            "Voter ID" -> if (Regex("^[A-Z]{3}[0-9]{7}$").matches(n)) null else "Voter ID looks like ABC1234567"
            else -> if (n.length >= 4) null else "ID number looks too short"
        }
    }

    fun maskId(number: String): String {
        val n = number.replace(" ", "")
        return if (n.length <= 4) n else "•".repeat(n.length - 4) + n.takeLast(4)
    }
}
