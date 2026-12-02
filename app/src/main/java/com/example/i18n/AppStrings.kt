package com.example.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

enum class AppLanguage(val code: String, val label: String) {
    EN("en", "English"),
    HI("hi", "हिन्दी");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.EN }

@Composable
fun tr(en: String, hi: String): String {
    return if (LocalAppLanguage.current == AppLanguage.HI) hi else en
}

fun trStatic(lang: AppLanguage, en: String, hi: String): String {
    return if (lang == AppLanguage.HI) hi else en
}

object MonthNames {
    private val enMonths = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    private val hiMonths = listOf(
        "जनवरी", "फरवरी", "मार्च", "अप्रैल", "मई", "जून",
        "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर"
    )

    fun display(month: Int, year: Int, lang: AppLanguage): String {
        val idx = (month - 1).coerceIn(0, 11)
        val m = if (lang == AppLanguage.HI) hiMonths[idx] else enMonths[idx]
        return "$m $year"
    }

    fun shortEn(month: Int): String =
        enMonths[(month - 1).coerceIn(0, 11)].take(3)
}
