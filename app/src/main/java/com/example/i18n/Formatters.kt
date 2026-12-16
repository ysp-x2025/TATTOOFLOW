package com.example.i18n

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object StudioFormatters {

    fun formatMoney(amount: Double, currencyCode: String): String {
        val bd = BigDecimal.valueOf(amount).setScale(
            if (currencyCode == "MMK") 0 else 2,
            RoundingMode.HALF_UP
        )
        val pattern = if (currencyCode == "MMK") "#,##0" else "#,##0.00"
        val formatted = DecimalFormat(pattern).format(bd)
        val clean = if (formatted.endsWith(".00")) formatted.dropLast(3) else formatted
        return when (currencyCode.uppercase(Locale.US)) {
            "THB" -> "฿$clean"
            "MMK" -> "$clean Ks"
            "USD" -> "$$clean"
            "SGD" -> "S$$clean"
            "EUR" -> "€$clean"
            "GBP" -> "£$clean"
            else -> "$currencyCode $clean"
        }
    }

    fun formatDateTime(epochMillis: Long, timezoneId: String, language: AppLanguage): String {
        val locale = localeFor(language)
        val sdf = SimpleDateFormat("dd MMM yyyy • HH:mm", locale)
        sdf.timeZone = safeTimeZone(timezoneId)
        return sdf.format(Date(epochMillis))
    }

    fun formatDate(epochMillis: Long, timezoneId: String, language: AppLanguage): String {
        val locale = localeFor(language)
        val sdf = SimpleDateFormat("EEE, dd MMM yyyy", locale)
        sdf.timeZone = safeTimeZone(timezoneId)
        return sdf.format(Date(epochMillis))
    }

    fun formatShortDate(epochMillis: Long, timezoneId: String, language: AppLanguage): String {
        val locale = localeFor(language)
        val sdf = SimpleDateFormat("dd MMM", locale)
        sdf.timeZone = safeTimeZone(timezoneId)
        return sdf.format(Date(epochMillis))
    }

    fun formatTime(epochMillis: Long, timezoneId: String): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        sdf.timeZone = safeTimeZone(timezoneId)
        return sdf.format(Date(epochMillis))
    }

    private fun safeTimeZone(timezoneId: String): TimeZone =
        if (timezoneId.isBlank()) TimeZone.getDefault() else TimeZone.getTimeZone(timezoneId)

    private fun localeFor(language: AppLanguage): Locale = when (language) {
        AppLanguage.EN -> Locale.ENGLISH
        AppLanguage.MY -> Locale.forLanguageTag("my-MM")
        AppLanguage.TH -> Locale.forLanguageTag("th-TH")
    }
}
