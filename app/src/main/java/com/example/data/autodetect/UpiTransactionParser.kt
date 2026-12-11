package com.example.data.autodetect

import com.example.data.firebase.FirestoreLedgerRepository
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMode
import java.util.Locale
import java.util.UUID

enum class AlertSource(val label: String) {
    GPAY("GPay"),
    PHONEPE("PhonePe"),
    PAYTM("Paytm"),
    BHIM("BHIM UPI"),
    BANK_SMS("Bank SMS"),
    UPI_APP("UPI Alert");

    companion object {
        fun fromLabel(label: String): AlertSource =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: BANK_SMS
    }
}

data class PendingTransactionAlert(
    val id: String = UUID.randomUUID().toString(),
    val dedupKey: String,
    val source: AlertSource,
    val amount: Double,
    val currencyCode: String,
    val merchant: String,
    val paymentMode: PaymentMode,
    val suggestedCategoryId: String,
    val rawSnippet: String,
    val detectedAtMillis: Long = System.currentTimeMillis()
)

object UpiTransactionParser {

    val SUPPORTED_PACKAGES: Set<String> = setOf(
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",                        // PhonePe
        "net.one97.paytm",                        // Paytm
        "in.org.npci.upiapp",                     // BHIM
        "in.amazon.mShop.android.shopping",       // Amazon Pay
        "com.dreamplug.androidapp",               // CRED
        "com.google.android.apps.messaging",      // Google Messages (Bank SMS)
        "com.android.mms",                        // AOSP SMS
        "com.samsung.android.messaging",          // Samsung Messages
        "com.oneplus.mms",                        // OnePlus Messages
        "com.miui.sms"                            // Xiaomi Messages
    )

    private val DEBIT_KEYWORDS = listOf(
        "debited", "paid", "sent", "spent", "purchase", "payment of",
        "transferred", "withdrawn", "charged", "deducted", "upi txn", "you paid"
    )

    private val CREDIT_ONLY_KEYWORDS = listOf(
        "credited", "received", "deposited", "cashback received", "refund of", "sent you"
    )

    private val NOISE_KEYWORDS = listOf(
        "otp", "one time password", "verification code", "do not share", "login code",
        "use code", "promo", "offer", "get up to", "win up to", "apply now", "loan"
    )

    // Matches: ₹245.50, Rs. 1,250, Rs 80, INR 450.00, $14.99, USD 12, €9.50, £15
    private val AMOUNT_REGEX = Regex(
        pattern = """(?i)(₹|rs\.?|inr|\$|usd|€|eur|£|gbp)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    // Fallback when amount precedes INR/USD
    private val REVERSE_AMOUNT_REGEX = Regex(
        pattern = """(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(inr|rs\.?|usd|eur|gbp)"""
    )

    private val MERCHANT_PATTERNS = listOf(
        Regex("""(?i)(?:paid|sent|transferred)\s+to\s+([A-Za-z0-9 &.'@\-_/]{2,45}?)(?=\s+(?:via|using|on|from|for|ref|upi|a/c|acct|account|with|\.|,|!|$))"""),
        Regex("""(?i)(?:spent|charged|purchase)\s+(?:at|on)\s+([A-Za-z0-9 &.'\-_/]{2,45}?)(?=\s+(?:on|using|via|from|ref|for|with|\.|,|!|$))"""),
        Regex("""(?i)(?:to|at)\s+VPA\s+([A-Za-z0-9._\-]+@[A-Za-z0-9._\-]+)"""),
        Regex("""(?i)info[:\s]+(?:UPI/)?([A-Za-z0-9 &.'\-_]{2,40}?)(?=/|\s+ref|\.|,|$)"""),
        Regex("""(?i)trf\s+to\s+([A-Za-z0-9 &.'\-_]{2,40}?)(?=\s+ref|\s+on|\.|,|$)""")
    )

    fun isCandidatePackage(packageName: String): Boolean {
        if (SUPPORTED_PACKAGES.contains(packageName)) return true
        val lower = packageName.lowercase(Locale.US)
        return lower.contains("bank") || lower.contains("upi") || lower.contains("pay") || lower.contains("sms")
    }

    fun parseAlert(
        rawText: String,
        title: String = "",
        packageName: String? = null,
        fallbackCurrency: CurrencyOption = CurrencyOption.INR,
        timestampMillis: Long = System.currentTimeMillis()
    ): PendingTransactionAlert? {
        val combined = listOf(title.trim(), rawText.trim())
            .filter { it.isNotBlank() }
            .joinToString(" — ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (combined.length < 8) return null

        val lower = combined.lowercase(Locale.US)

        // Ignore OTPs, promotions, and pure incoming credits
        if (NOISE_KEYWORDS.any { lower.contains(it) }) return null
        val hasDebit = DEBIT_KEYWORDS.any { lower.contains(it) }
        val hasCredit = CREDIT_ONLY_KEYWORDS.any { lower.contains(it) }
        if (hasCredit && !hasDebit) return null
        if (!hasDebit) return null

        val (currencyCode, amount) = extractAmountAndCurrency(combined, fallbackCurrency) ?: return null
        if (amount <= 0.0 || amount > 10_000_000.0) return null

        val source = detectSource(packageName, lower)
        val paymentMode = detectPaymentMode(source, lower)
        val merchant = extractMerchant(combined, title, source)
        val suggestedCategoryId = guessCategoryId("$merchant $lower")

        val minuteBucket = timestampMillis / 120_000L // 2-minute dedup window
        val roundedAmount = String.format(Locale.US, "%.2f", amount)
        val dedupKey = "${source.name}_${roundedAmount}_${merchant.lowercase(Locale.US).take(16)}_$minuteBucket"

        return PendingTransactionAlert(
            dedupKey = dedupKey,
            source = source,
            amount = amount,
            currencyCode = currencyCode,
            merchant = merchant,
            paymentMode = paymentMode,
            suggestedCategoryId = suggestedCategoryId,
            rawSnippet = combined.take(220),
            detectedAtMillis = timestampMillis
        )
    }

    private fun extractAmountAndCurrency(
        text: String,
        fallbackCurrency: CurrencyOption
    ): Pair<String, Double>? {
        val match = AMOUNT_REGEX.find(text)
        if (match != null) {
            val token = match.groupValues[1].lowercase(Locale.US)
            val amountStr = match.groupValues[2].replace(",", "")
            val parsed = amountStr.toDoubleOrNull() ?: return null
            return mapCurrencyToken(token, fallbackCurrency) to parsed
        }
        val revMatch = REVERSE_AMOUNT_REGEX.find(text)
        if (revMatch != null) {
            val amountStr = revMatch.groupValues[1].replace(",", "")
            val token = revMatch.groupValues[2].lowercase(Locale.US)
            val parsed = amountStr.toDoubleOrNull() ?: return null
            return mapCurrencyToken(token, fallbackCurrency) to parsed
        }
        return null
    }

    private fun mapCurrencyToken(token: String, fallback: CurrencyOption): String =
        CurrencyOption.INR.code

    private fun detectSource(packageName: String?, lowerText: String): AlertSource = when {
        packageName == "com.google.android.apps.nbu.paisa.user" ||
            lowerText.contains("google pay") || lowerText.contains("gpay") -> AlertSource.GPAY
        packageName == "com.phonepe.app" || lowerText.contains("phonepe") -> AlertSource.PHONEPE
        packageName == "net.one97.paytm" || lowerText.contains("paytm") -> AlertSource.PAYTM
        packageName == "in.org.npci.upiapp" || lowerText.contains("bhim") -> AlertSource.BHIM
        lowerText.contains("upi") && !lowerText.contains("a/c") && !lowerText.contains("acct") -> AlertSource.UPI_APP
        else -> AlertSource.BANK_SMS
    }

    private fun detectPaymentMode(source: AlertSource, lowerText: String): PaymentMode = when {
        source == AlertSource.GPAY || source == AlertSource.PHONEPE ||
            source == AlertSource.PAYTM || source == AlertSource.BHIM ||
            lowerText.contains("upi") || lowerText.contains("vpa") -> PaymentMode.UPI
        lowerText.contains("credit card") || lowerText.contains("cc ending") -> PaymentMode.CREDIT_CARD
        lowerText.contains("debit card") || lowerText.contains("pos") || lowerText.contains("atm") -> PaymentMode.DEBIT_CARD
        lowerText.contains("wallet") || lowerText.contains("amazon pay") -> PaymentMode.DIGITAL_WALLET
        else -> PaymentMode.UPI
    }

    private fun extractMerchant(combined: String, title: String, source: AlertSource): String {
        for (regex in MERCHANT_PATTERNS) {
            val found = regex.find(combined)?.groupValues?.getOrNull(1)?.trim()
            if (!found.isNullOrBlank()) {
                val cleaned = cleanMerchantName(found)
                if (cleaned.length >= 2) return cleaned
            }
        }
        val cleanTitle = title.trim()
        if (cleanTitle.length in 2..36 &&
            !cleanTitle.contains("payment", ignoreCase = true) &&
            !cleanTitle.contains("debited", ignoreCase = true) &&
            !cleanTitle.contains("google pay", ignoreCase = true) &&
            !cleanTitle.contains("phonepe", ignoreCase = true) &&
            !cleanTitle.contains("paytm", ignoreCase = true)
        ) {
            return cleanMerchantName(cleanTitle)
        }
        return "${source.label} Payment"
    }

    private fun cleanMerchantName(raw: String): String {
        val beforeAt = if (raw.contains("@")) raw.substringBefore("@") else raw
        return beforeAt
            .replace(Regex("""[._]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trimEnd('-', '.', ',', ':')
            .take(50)
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                if (word.length <= 3 && word.all { it.isUpperCase() }) word
                else word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
            }
    }

    fun guessCategoryId(text: String): String {
        val lower = text.lowercase(Locale.US)
        return when {
            listOf(
                "zomato", "swiggy", "canteen", "cafe", "coffee", "starbucks", "chai", "tea",
                "mess", "food", "bakery", "pizza", "domino", "mcdonald", "kfc", "burger",
                "biryani", "blinkit", "zepto", "instamart", "restaurant", "dining", "lunch", "dinner"
            ).any { lower.contains(it) } -> "cat_food"

            listOf(
                "uber", "ola", "rapido", "metro", "irctc", "bus", "auto", "cab", "petrol",
                "fuel", "shell", "hpcl", "bpcl", "lyft", "transit", "train", "flight", "indigo"
            ).any { lower.contains(it) } -> "cat_transport"

            listOf(
                "rent", "hostel", "pg ", "electricity", "water bill", "broadband", "wifi",
                "airtel", "jio", "vi ", "landlord", "dorm"
            ).any { lower.contains(it) } -> "cat_rent"

            listOf(
                "book", "tuition", "college", "university", "coursera", "udemy", "stationery",
                "xerox", "print", "exam", "library", "chegg", "notion"
            ).any { lower.contains(it) } -> "cat_books"

            listOf(
                "netflix", "spotify", "prime", "youtube", "hotstar", "apple", "icloud",
                "google one", "gym", "cult", "subscription", "chatgpt", "disney"
            ).any { lower.contains(it) } -> "cat_subs"

            listOf(
                "bookmyshow", "pvr", "inox", "movie", "cinema", "concert", "ticket",
                "bowling", "club", "pub", "party", "hangout", "arcade"
            ).any { lower.contains(it) } -> "cat_social"

            listOf(
                "pharmacy", "medplus", "apollo", "1mg", "pharmeasy", "nykaa", "salon",
                "barber", "clinic", "hospital", "personal", "skincare"
            ).any { lower.contains(it) } -> "cat_care"

            else -> FirestoreLedgerRepository.FALLBACK_CATEGORY_ID
        }
    }
}
