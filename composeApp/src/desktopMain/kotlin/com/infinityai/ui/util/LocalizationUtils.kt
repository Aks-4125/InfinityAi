package com.infinityai.ui.util

import java.util.Locale

actual fun changeLanguage(lang: String) {
    val locale =
        when (lang.lowercase()) {
            "fr" -> Locale.FRENCH
            else -> Locale.ENGLISH
        }
    Locale.setDefault(locale)
}
