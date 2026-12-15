package com.daklok.biblelockscreen

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.RequiresApi
import kotlin.math.max

object WallpaperUtils {

    @RequiresApi(Build.VERSION_CODES.P)
    fun createBitmapWithText(
        context: Context,
        imageUri: Uri,
        verse: String,
        ref: String,
        textSizeMultiplier: Float = 1.0f,
        textWidthMultiplier: Float = 1.0f,
        verticalOffset: Float = 0.0f,
        textColorInt: Int = Color.WHITE,
        textAlpha: Float = 1.0f,
        isBold: Boolean = true,
        useShadow: Boolean = true,
        fontFamilyStr: String = "sans-serif",
        bgBlurRadius: Float = 0f,
        bgDarkness: Float = 0.23f,
        horizontalOffset: Float = 0.0f
    ): Bitmap? {
        try {
            val metrics = context.resources.displayMetrics
            val frame = wallpaperFrame(context)
            val screenW = frame.canvasW
            val screenH = frame.canvasH

            val source = ImageDecoder.createSource(context.contentResolver, imageUri)
            val original = ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }

            var workingBitmap = Bitmap.createBitmap(screenW, screenH, Bitmap.Config.ARGB_8888)
            val bgCanvas = Canvas(workingBitmap)

            // Center-Crop obrázku
            val scale = max(screenW.toFloat() / original.width, screenH.toFloat() / original.height)
            val scaledW = original.width * scale
            val scaledH = original.height * scale
            val dx = (screenW - scaledW) / 2f
            val dy = (screenH - scaledH) / 2f

            val matrix = Matrix().apply {
                postScale(scale, scale)
                postTranslate(dx, dy)
            }
            bgCanvas.drawBitmap(original, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
            original.recycle()

            // Aplikácia Blur efektu na pozadie
            if (bgBlurRadius > 0f) {
                val density = metrics.density
                val blurred = blurBitmap(context, workingBitmap, bgBlurRadius * density)
                workingBitmap.recycle()
                workingBitmap = blurred
            }

            return renderVerseOnBitmap(
                context, workingBitmap, frame, verse, ref,
                textSizeMultiplier, textWidthMultiplier, verticalOffset,
                textColorInt, textAlpha, isBold, useShadow, fontFamilyStr,
                bgDarkness, horizontalOffset
            )
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    /**
     * Creates a verse bitmap with a gradient background (fallback when the
     * user has not selected a background photo). Uses a calm diagonal
     * gradient from deep indigo to near-black — works well with white text.
     */
    @RequiresApi(Build.VERSION_CODES.P)
    fun createBitmapWithGradient(
        context: Context,
        verse: String,
        ref: String,
        textSizeMultiplier: Float = 1.0f,
        textWidthMultiplier: Float = 1.0f,
        verticalOffset: Float = 0.0f,
        textColorInt: Int = Color.WHITE,
        textAlpha: Float = 1.0f,
        isBold: Boolean = true,
        useShadow: Boolean = true,
        fontFamilyStr: String = "sans-serif",
        bgDarkness: Float = 0.0f,
        horizontalOffset: Float = 0.0f
    ): Bitmap? {
        try {
            val frame = wallpaperFrame(context)
            val screenW = frame.canvasW
            val screenH = frame.canvasH

            val workingBitmap = Bitmap.createBitmap(screenW, screenH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(workingBitmap)

            // Diagonal gradient: deep indigo (top-left) → near-black (bottom-right)
            val gradient = LinearGradient(
                0f, 0f, screenW.toFloat(), screenH.toFloat(),
                intArrayOf(0xFF1A237E.toInt(), 0xFF000000.toInt()),
                floatArrayOf(0f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
            val gradientPaint = Paint().apply { shader = gradient }
            canvas.drawRect(0f, 0f, screenW.toFloat(), screenH.toFloat(), gradientPaint)

            return renderVerseOnBitmap(
                context, workingBitmap, frame, verse, ref,
                textSizeMultiplier, textWidthMultiplier, verticalOffset,
                textColorInt, textAlpha, isBold, useShadow, fontFamilyStr,
                bgDarkness, horizontalOffset
            )
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    /**
     * Renders the verse text + reference onto an already-prepared background
     * bitmap. Shared between [createBitmapWithText] (photo background) and
     * [createBitmapWithGradient] (gradient fallback).
     *
     * The [workingBitmap] must be mutable and sized to (screenW × screenH).
     * Returns the same bitmap (now with text drawn on it).
     */
    private fun renderVerseOnBitmap(
        context: Context,
        workingBitmap: Bitmap,
        frame: WallpaperFrame,
        verse: String,
        ref: String,
        textSizeMultiplier: Float,
        textWidthMultiplier: Float,
        verticalOffset: Float,
        textColorInt: Int,
        textAlpha: Float,
        isBold: Boolean,
        useShadow: Boolean,
        fontFamilyStr: String,
        bgDarkness: Float,
        horizontalOffset: Float = 0f
    ): Bitmap {
        val canvas = Canvas(workingBitmap)

        // Vignette / darkness scrim
        if (bgDarkness > 0f) {
            val paintScrim = Paint().apply {
                color = Color.BLACK
                alpha = (bgDarkness * 255).toInt().coerceIn(0, 255)
            }
            canvas.drawRect(0f, 0f, frame.canvasW.toFloat(), frame.canvasH.toFloat(), paintScrim)
        }

        // The verse is laid out inside the text frame, centered on the canvas.
        // On phones both are the same size; see wallpaperFrame().
        val screenW = frame.textW
        val screenH = frame.textH
        canvas.translate((frame.canvasW - screenW) / 2f, (frame.canvasH - screenH) / 2f)

        // Text Settings
        val finalTextColor = applyAlpha(textColorInt, textAlpha)
        val textPaint = TextPaint().apply {
            color = finalTextColor
            isAntiAlias = true
            typeface = VerseFonts.typeface(context, fontFamilyStr, isBold)
            if (useShadow) {
                setShadowLayer(12f, 0f, 0f, Color.BLACK)
            }
        }

        val boxWidth = screenW * 0.80f * textWidthMultiplier
        val paddingPx = screenW * 0.025f
        val textLayoutWidth = max(1f, boxWidth - (2 * paddingPx)).toInt()

        var baseSize = screenW * 0.055f
        if (verse.length > 150) baseSize = screenW * 0.045f
        textPaint.textSize = baseSize * textSizeMultiplier

        var staticLayout = createLayout(verse, textPaint, textLayoutWidth)

        while (staticLayout.height > screenH * 0.6 && textPaint.textSize > 20f) {
            textPaint.textSize -= 2f
            staticLayout = createLayout(verse, textPaint, textLayoutWidth)
        }

        // Ref Settings
        val cleanRef = ref.replace(" Katolícky preklad", "")
            .replace(" SSV", "")
            .trim()

        val refPaint = TextPaint().apply {
            color = applyAlpha(textColorInt, textAlpha * 0.8f)
            textSize = textPaint.textSize * 0.75f
            isAntiAlias = true
            typeface = VerseFonts.typeface(context, fontFamilyStr, false)
            textAlign = Paint.Align.CENTER
            if (useShadow) {
                setShadowLayer(8f, 0f, 0f, Color.BLACK)
            }
        }

        val gap = textPaint.textSize * 0.5f
        val fontMetrics = refPaint.fontMetrics
        val refHeight = fontMetrics.descent - fontMetrics.ascent
        val totalBlockHeight = staticLayout.height + gap + refHeight

        // Horizontal offset: -1 = box touches the left edge, 0 = centered,
        // 1 = touches the right edge. Mirrors horizontalOffsetFraction() in
        // the Compose preview so what you see is what gets rendered.
        val maxShiftX = ((screenW - boxWidth) / 2f).coerceAtLeast(0f)
        val shiftX = maxShiftX * horizontalOffset.coerceIn(-1f, 1f)

        val centerX = screenW / 2f + shiftX
        val centerY = (screenH / 2f) - (totalBlockHeight / 2f)

        val defaultOffset = screenH * 0.05f
        val userOffsetPixels = (screenH * 0.35f) * verticalOffset
        val blockTopY = centerY + userOffsetPixels + defaultOffset

        canvas.save()
        val xPos = (screenW - textLayoutWidth) / 2f + shiftX
        canvas.translate(xPos, blockTopY)
        staticLayout.draw(canvas)
        canvas.restore()

        val refBaselineY = blockTopY + staticLayout.height + gap - fontMetrics.ascent
        canvas.drawText(cleanRef, centerX, refBaselineY, refPaint)

        return workingBitmap
    }

    /** Size of the wallpaper bitmap and of the area the verse is laid out in. */
    private data class WallpaperFrame(val canvasW: Int, val canvasH: Int, val textW: Int, val textH: Int)

    /**
     * Phones get a portrait bitmap, even when currently in landscape, so the
     * system never stretches or crops it.
     *
     * Tablets (sw >= 600dp) show the lock screen in both orientations, and the
     * system center-crops the wallpaper to whichever one is current. A portrait
     * bitmap then loses most of its height in landscape and the verse ends up
     * off-screen. So tablets get a square bitmap, and the verse stays inside
     * the central square that's visible in both orientations.
     */
    private fun wallpaperFrame(context: Context): WallpaperFrame {
        val metrics = context.resources.displayMetrics
        val shortSide = minOf(metrics.widthPixels, metrics.heightPixels)
        val longSide = maxOf(metrics.widthPixels, metrics.heightPixels)
        return if (context.resources.configuration.smallestScreenWidthDp >= 600) {
            WallpaperFrame(longSide, longSide, shortSide, shortSide)
        } else {
            WallpaperFrame(shortSide, longSide, shortSide, longSide)
        }
    }

    /**
     * Applies [bitmap] as the system wallpaper for the user's chosen target
     * (0 = lock, 1 = home, 2 = both). Shared by the worker and the
     * screen-off receiver so both paths behave identically.
     *
     * The bitmap is flattened onto an opaque black canvas first. Our render
     * is ARGB_8888 and reports hasAlpha = true even though it's visually
     * opaque; some OEM lock screens (seen on HyperOS with Bedtime grayscale)
     * then treat it as translucent and blend the previous/home wallpaper
     * through it, producing a "ghost" image. An opaque bitmap rules that out.
     */
    fun applyWallpaper(context: Context, bitmap: Bitmap, target: Int) {
        val opaque = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        Canvas(opaque).apply {
            drawColor(Color.BLACK)
            drawBitmap(bitmap, 0f, 0f, null)
        }
        opaque.setHasAlpha(false)
        try {
            val wm = android.app.WallpaperManager.getInstance(context)
            val flag = when (target) {
                1 -> android.app.WallpaperManager.FLAG_SYSTEM
                2 -> android.app.WallpaperManager.FLAG_LOCK or android.app.WallpaperManager.FLAG_SYSTEM
                else -> android.app.WallpaperManager.FLAG_LOCK
            }
            wm.setBitmap(opaque, null, true, flag)
        } finally {
            opaque.recycle()
        }
    }

    @Suppress("DEPRECATION")
    private fun blurBitmap(context: Context, bitmap: Bitmap, radius: Float): Bitmap {
        if (radius <= 0.1f) return bitmap

        // 1. Calculate downscale factor.
        // We use a fixed factor if radius is high to keep performance consistent
        // across preview and final render.
        val downscale = if (radius > 25f) radius / 25f else 1f
        val internalRadius = (radius / downscale).coerceIn(1f, 25f)

        val width = max(1, (bitmap.width / downscale).toInt())
        val height = max(1, (bitmap.height / downscale).toInt())

        // Create the smaller bitmap for blurring
        val workingBitmap = Bitmap.createScaledBitmap(bitmap, width, height, true)
        val outputBitmap = Bitmap.createBitmap(workingBitmap.width, workingBitmap.height, Bitmap.Config.ARGB_8888)

        var rs: android.renderscript.RenderScript? = null
        try {
            rs = android.renderscript.RenderScript.create(context)
            val input = android.renderscript.Allocation.createFromBitmap(rs, workingBitmap)
            val output = android.renderscript.Allocation.createTyped(rs, input.type)
            val script = android.renderscript.ScriptIntrinsicBlur.create(rs, android.renderscript.Element.U8_4(rs))

            script.setRadius(internalRadius)
            script.setInput(input)
            script.forEach(output)
            output.copyTo(outputBitmap)
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback: If RS fails, the scaled-down workingBitmap already provides a "cheap" blur
            return Bitmap.createScaledBitmap(workingBitmap, bitmap.width, bitmap.height, true)
        } finally {
            if (workingBitmap != bitmap) workingBitmap.recycle()
            rs?.destroy()
        }

        // Scale back to original size with bilinear filtering (true)
        val finalBitmap = Bitmap.createScaledBitmap(outputBitmap, bitmap.width, bitmap.height, true)
        outputBitmap.recycle()
        return finalBitmap
    }

    private fun createLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.25f)
            .build()
    }

    private fun applyAlpha(color: Int, alphaFactor: Float): Int {
        val originalAlpha = Color.alpha(color)
        val newAlpha = (originalAlpha * alphaFactor).toInt().coerceIn(0, 255)
        return Color.argb(newAlpha, Color.red(color), Color.green(color), Color.blue(color))
    }
}