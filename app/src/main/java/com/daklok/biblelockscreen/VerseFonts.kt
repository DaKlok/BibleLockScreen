package com.daklok.biblelockscreen

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat

/**
 * Fonts for the verse text.
 *
 * "serif", "monospace" and "cursive" are bundled in res/font instead of being
 * looked up by name, because some OEMs (seen on Motorola) don't ship those
 * system families, so every choice silently fell back to the default font.
 * The sans-serif variants are Roboto, which every device has.
 */
object VerseFonts {

    private fun bundledFonts(fontFamilyStr: String): Pair<Int, Int>? = when (fontFamilyStr) {
        "serif" -> R.font.verse_serif_regular to R.font.verse_serif_bold
        "monospace" -> R.font.verse_mono_regular to R.font.verse_mono_bold
        "cursive" -> R.font.verse_cursive_regular to R.font.verse_cursive_bold
        else -> null
    }

    /** Typeface for drawing on a Canvas (wallpaper / share image). */
    fun typeface(context: Context, fontFamilyStr: String, isBold: Boolean): Typeface {
        val style = if (isBold) Typeface.BOLD else Typeface.NORMAL
        val (regular, bold) = bundledFonts(fontFamilyStr)
            ?: return Typeface.create(fontFamilyStr, style)
        return ResourcesCompat.getFont(context, if (isBold) bold else regular)
            ?: Typeface.create(fontFamilyStr, style)
    }

    /** Matching FontFamily for the Compose preview. */
    fun composeFontFamily(fontFamilyStr: String): FontFamily {
        val (regular, bold) = bundledFonts(fontFamilyStr) ?: return FontFamily.SansSerif
        return FontFamily(
            Font(regular, FontWeight.Normal),
            Font(bold, FontWeight.Bold)
        )
    }
}
