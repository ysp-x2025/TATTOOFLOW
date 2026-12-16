package com.example.i18n

enum class AppLanguage(val code: String, val nativeName: String) {
    EN("en", "English"),
    MY("my", "မြန်မာ"),
    TH("th", "ไทย");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}
