package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

object IconRenderer {
    const val DEFAULT_SIZE = 512

    private var cachedNoiseShader: BitmapShader? = null

    private fun getLeatherNoiseShader(): BitmapShader {
        cachedNoiseShader?.let { return it }
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val rng = Random(4242)
        val pixels = IntArray(s * s)
        for (y in 0 until s) {
            for (x in 0 until s) {
                val cellWave = (sin(x * 0.42) * cos(y * 0.46) * 0.5 + 0.5)
                val fine = rng.nextFloat() * 0.65f + cellWave.toFloat() * 0.35f
                val alpha = (fine * 28f).toInt().coerceIn(0, 32)
                val bright = if (fine > 0.56f) 255 else 0
                pixels[y * s + x] = Color.argb(alpha, bright, bright, bright)
            }
        }
        bmp.setPixels(pixels, 0, s, 0, 0, s, s)
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also {
            cachedNoiseShader = it
        }
    }

    fun buildShapePath(rect: RectF, shape: IconShape): Path {
        val path = Path()
        val w = rect.width()
        val h = rect.height()
        when (shape) {
            IconShape.CIRCLE -> {
                path.addOval(rect, Path.Direction.CW)
            }
            IconShape.ROUNDED -> {
                val r = min(w, h) * 0.24f
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
            IconShape.SQUIRCLE -> {
                val cx = rect.centerX()
                val cy = rect.centerY()
                val rx = w / 2f
                val ry = h / 2f
                val n = 4.2 // Smooth iOS/Smart Launcher superellipse
                val steps = 96
                for (i in 0..steps) {
                    val theta = 2.0 * Math.PI * i / steps
                    val cosT = cos(theta)
                    val sinT = sin(theta)
                    val x = cx + (if (cosT >= 0) 1 else -1) * abs(cosT).pow(2.0 / n).toFloat() * rx
                    val y = cy + (if (sinT >= 0) 1 else -1) * abs(sinT).pow(2.0 / n).toFloat() * ry
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
            IconShape.NONE -> {
                path.addRect(rect, Path.Direction.CW)
            }
        }
        return path
    }

    fun renderStudioIcon(
        config: StudioConfig,
        rawLogoBitmap: Bitmap? = null,
        aiOverlayBitmap: Bitmap? = null,
        size: Int = DEFAULT_SIZE
    ): Bitmap {
        // If AI image is placed inside the studio frame, mask & apply Smart Launcher padding cleanly
        if (aiOverlayBitmap != null) {
            return maskAndExportAiIcon(
                rawAiBitmap = aiOverlayBitmap,
                shape = config.shape,
                paddingFraction = config.tilePaddingFraction,
                autoRemoveFlatBg = config.autoRemoveAiBg,
                outputSize = size
            )
        }

        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val pad = size * config.tilePaddingFraction.coerceIn(0.02f, 0.22f)
        val tileRect = RectF(pad, pad, size - pad, size - pad)
        val tilePath = buildShapePath(tileRect, if (config.shape == IconShape.NONE) IconShape.SQUIRCLE else config.shape)

        val primaryColor = safeParseColor(config.bgPrimaryHex, Color.rgb(34, 33, 31))
        val secondaryColor = config.bgSecondaryHex?.let { safeParseColor(it, darken(primaryColor, 0.8f)) }
            ?: darken(primaryColor, 0.78f)

        // 1. Soft natural contact shadow underneath tile
        if (config.shape != IconShape.NONE) {
            val shadowRect = RectF(tileRect).apply { offset(0f, size * 0.018f) }
            val shadowPath = buildShapePath(shadowRect, config.shape)
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((110 * config.bevelIntensity.coerceIn(0.2f, 1f)).toInt(), 0, 0, 0)
                maskFilter = BlurMaskFilter(size * 0.028f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(shadowPath, shadowPaint)
        }

        // 2. Tile base gradient + tactile texture clipped strictly inside shape
        canvas.save()
        canvas.clipPath(tilePath)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                tileRect.left,
                tileRect.top,
                tileRect.right,
                tileRect.bottom,
                primaryColor,
                secondaryColor,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(tileRect, bgPaint)

        // Texture overlay
        when (config.texture) {
            IconTexture.LEATHER -> {
                val noisePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = getLeatherNoiseShader()
                    alpha = 235
                }
                canvas.drawRect(tileRect, noisePaint)
            }
            IconTexture.CLAY -> {
                val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        tileRect.left + tileRect.width() * 0.32f,
                        tileRect.top + tileRect.height() * 0.24f,
                        tileRect.width() * 0.9f,
                        Color.argb(48, 255, 250, 240),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(tileRect, sheen)
            }
            IconTexture.SATIN -> {
                val satin = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        tileRect.left,
                        tileRect.top,
                        tileRect.left,
                        tileRect.bottom,
                        intArrayOf(
                            Color.argb(45, 255, 255, 255),
                            Color.argb(0, 255, 255, 255),
                            Color.argb(48, 0, 0, 0)
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(tileRect, satin)
            }
        }

        // Pillowed bevel cushion lighting
        val bevel = config.bevelIntensity.coerceIn(0f, 1f)
        if (bevel > 0.01f) {
            val topGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = size * 0.055f
                color = Color.argb((85 * bevel).toInt(), 255, 250, 240)
                maskFilter = BlurMaskFilter(size * 0.032f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.save()
            canvas.translate(0f, size * 0.01f)
            canvas.drawPath(tilePath, topGlow)
            canvas.restore()

            val rimDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = size * 0.06f
                color = Color.argb((125 * bevel).toInt(), 0, 0, 0)
                maskFilter = BlurMaskFilter(size * 0.036f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.save()
            canvas.translate(0f, -size * 0.012f)
            canvas.drawPath(tilePath, rimDark)
            canvas.restore()
        }

        // Delicate embossed double-stitched border seam matching reference style
        if (config.showStitchedSeam) {
            val inset = tileRect.width() * 0.058f
            val seamRect = RectF(
                tileRect.left + inset,
                tileRect.top + inset,
                tileRect.right - inset,
                tileRect.bottom - inset
            )
            val seamPath = buildShapePath(seamRect, if (config.shape == IconShape.NONE) IconShape.SQUIRCLE else config.shape)
            val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = size * 0.009f
                color = Color.argb(90, 0, 0, 0)
            }
            canvas.drawPath(seamPath, groovePaint)

            val stitchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = size * 0.005f
                color = Color.argb(72, 255, 248, 232)
                pathEffect = DashPathEffect(floatArrayOf(size * 0.022f, size * 0.016f), 0f)
            }
            canvas.drawPath(seamPath, stitchPaint)
        }

        canvas.restore()

        // 3. Foreground symbol (raw logo OR crisp embossed built-in glyph)
        val glyphColor = safeParseColor(config.symbolColorHex, Color.rgb(243, 233, 214))
        val symBoxSize = tileRect.width() * config.symbolScale.coerceIn(0.32f, 0.78f)
        val symRect = RectF(
            tileRect.centerX() - symBoxSize / 2f,
            tileRect.centerY() - symBoxSize / 2f,
            tileRect.centerX() + symBoxSize / 2f,
            tileRect.centerY() + symBoxSize / 2f
        )

        if (rawLogoBitmap != null) {
            drawRawLogoOnTile(canvas, rawLogoBitmap, symRect, glyphColor, config.rawLogoMode, size)
        } else {
            drawEmbossedGlyph(canvas, config.glyph, symRect, glyphColor, size, config.accentDotEnabled, safeParseColor(config.accentColorHex, Color.rgb(224, 66, 50)))
        }

        return out
    }

    private fun drawRawLogoOnTile(
        canvas: Canvas,
        logo: Bitmap,
        dest: RectF,
        tintColor: Int,
        mode: RawLogoRenderMode,
        totalSize: Int
    ) {
        val ratio = logo.width.toFloat() / logo.height.toFloat().coerceAtLeast(1f)
        val drawRect = RectF(dest)
        if (ratio > 1f) {
            val h = dest.width() / ratio
            drawRect.top = dest.centerY() - h / 2f
            drawRect.bottom = dest.centerY() + h / 2f
        } else {
            val w = dest.height() * ratio
            drawRect.left = dest.centerX() - w / 2f
            drawRect.right = dest.centerX() + w / 2f
        }

        // Raised shadow behind logo
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(Color.argb(120, 0, 0, 0), PorterDuff.Mode.SRC_IN)
            maskFilter = BlurMaskFilter(totalSize * 0.016f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.save()
        canvas.translate(0f, totalSize * 0.014f)
        canvas.drawBitmap(logo, null, drawRect, shadowPaint)
        canvas.restore()

        val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (mode == RawLogoRenderMode.EMBOSSED_TINT) {
            logoPaint.colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(logo, null, drawRect, logoPaint)
    }

    private fun drawEmbossedGlyph(
        canvas: Canvas,
        glyph: BuiltInGlyph,
        bounds: RectF,
        color: Int,
        totalSize: Int,
        accentEnabled: Boolean,
        accentColor: Int
    ) {
        // Subtle tactile shadow pass
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb(125, 0, 0, 0)
            style = Paint.Style.FILL
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            maskFilter = BlurMaskFilter(totalSize * 0.018f, BlurMaskFilter.Blur.NORMAL)
        }
        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        canvas.save()
        canvas.translate(0f, totalSize * 0.014f)
        drawGlyphGeometry(canvas, glyph, bounds, shadowPaint, isShadow = true, accentColor)
        canvas.restore()

        drawGlyphGeometry(canvas, glyph, bounds, mainPaint, isShadow = false, accentColor)

        if (accentEnabled) {
            val dotR = bounds.width() * 0.085f
            val dotX = bounds.right - dotR * 0.4f
            val dotY = bounds.top + dotR * 0.7f
            val dotShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(100, 0, 0, 0)
                maskFilter = BlurMaskFilter(totalSize * 0.01f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawCircle(dotX, dotY + totalSize * 0.006f, dotR, dotShadow)
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = accentColor }
            canvas.drawCircle(dotX, dotY, dotR, dotPaint)
        }
    }

    private fun drawGlyphGeometry(
        canvas: Canvas,
        glyph: BuiltInGlyph,
        b: RectF,
        basePaint: Paint,
        isShadow: Boolean,
        accentColor: Int
    ) {
        val cx = b.centerX()
        val cy = b.centerY()
        val w = b.width()
        val stroke = Paint(basePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = w * 0.115f
        }
        val accentPaint = Paint(basePaint).apply {
            if (!isShadow) color = accentColor
        }

        when (glyph) {
            BuiltInGlyph.CAMERA -> {
                canvas.drawCircle(cx, cy, w * 0.34f, stroke)
                val inner = Paint(basePaint).apply {
                    if (!isShadow) color = Color.rgb(122, 125, 130)
                }
                canvas.drawCircle(cx, cy, w * 0.18f, inner)
                canvas.drawCircle(b.right - w * 0.13f, b.top + w * 0.14f, w * 0.06f, accentPaint)
            }
            BuiltInGlyph.PHONE -> {
                val p = Path().apply {
                    moveTo(b.left + w * 0.24f, b.top + w * 0.16f)
                    cubicTo(b.left + w * 0.1f, b.top + w * 0.28f, b.left + w * 0.18f, b.top + w * 0.6f, b.left + w * 0.44f, b.top + w * 0.78f)
                    cubicTo(b.left + w * 0.64f, b.top + w * 0.9f, b.right - w * 0.16f, b.bottom - w * 0.14f, b.right - w * 0.14f, b.bottom - w * 0.24f)
                    lineTo(b.right - w * 0.28f, b.bottom - w * 0.36f)
                    lineTo(b.right - w * 0.4f, b.bottom - w * 0.28f)
                    quadTo(b.left + w * 0.42f, b.top + w * 0.56f, b.left + w * 0.36f, b.top + w * 0.42f)
                    lineTo(b.left + w * 0.42f, b.top + w * 0.3f)
                    close()
                }
                canvas.drawPath(p, basePaint)
            }
            BuiltInGlyph.MESSAGE -> {
                val oval = RectF(b.left + w * 0.06f, b.top + w * 0.14f, b.right - w * 0.06f, b.bottom - w * 0.22f)
                canvas.drawOval(oval, basePaint)
                val tail = Path().apply {
                    moveTo(b.left + w * 0.24f, b.bottom - w * 0.28f)
                    lineTo(b.left + w * 0.16f, b.bottom - w * 0.08f)
                    lineTo(b.left + w * 0.42f, b.bottom - w * 0.24f)
                    close()
                }
                canvas.drawPath(tail, basePaint)
            }
            BuiltInGlyph.COMPASS -> {
                val thinStroke = Paint(stroke).apply { strokeWidth = w * 0.075f }
                canvas.drawCircle(cx, cy, w * 0.42f, thinStroke)
                val north = Path().apply {
                    moveTo(cx + w * 0.23f, cy - w * 0.23f)
                    lineTo(cx - w * 0.05f, cy - w * 0.05f)
                    lineTo(cx + w * 0.05f, cy + w * 0.05f)
                    close()
                }
                val south = Path().apply {
                    moveTo(cx - w * 0.23f, cy + w * 0.23f)
                    lineTo(cx - w * 0.05f, cy - w * 0.05f)
                    lineTo(cx + w * 0.05f, cy + w * 0.05f)
                    close()
                }
                canvas.drawPath(north, accentPaint)
                canvas.drawPath(south, basePaint)
            }
            BuiltInGlyph.SETTINGS -> {
                val teeth = 8
                val outerR = w * 0.44f
                val innerR = w * 0.31f
                val p = Path()
                for (i in 0 until teeth * 2) {
                    val r = if (i % 2 == 0) outerR else innerR
                    val ang = Math.toRadians(i * (360.0 / (teeth * 2)))
                    val x = cx + (cos(ang) * r).toFloat()
                    val y = cy + (sin(ang) * r).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                canvas.drawPath(p, basePaint)
                val hole = Paint(basePaint).apply {
                    if (!isShadow) color = Color.rgb(120, 122, 126)
                }
                canvas.drawCircle(cx, cy, w * 0.16f, hole)
            }
            BuiltInGlyph.MAIL -> {
                val r = RectF(b.left + w * 0.06f, b.top + w * 0.2f, b.right - w * 0.06f, b.bottom - w * 0.2f)
                canvas.drawRoundRect(r, w * 0.09f, w * 0.09f, basePaint)
                val flap = Paint(stroke).apply {
                    strokeWidth = w * 0.055f
                    if (!isShadow) color = Color.argb(120, 28, 32, 42)
                }
                val p = Path().apply {
                    moveTo(r.left + w * 0.06f, r.top + w * 0.06f)
                    lineTo(cx, cy + w * 0.05f)
                    lineTo(r.right - w * 0.06f, r.top + w * 0.06f)
                }
                canvas.drawPath(p, flap)
            }
            BuiltInGlyph.CALENDAR -> {
                val card = RectF(b.left + w * 0.1f, b.top + w * 0.18f, b.right - w * 0.1f, b.bottom - w * 0.1f)
                canvas.drawRoundRect(card, w * 0.12f, w * 0.12f, basePaint)
                val bar = Paint(stroke).apply { strokeWidth = w * 0.08f }
                canvas.drawLine(b.left + w * 0.3f, b.top + w * 0.09f, b.left + w * 0.3f, b.top + w * 0.26f, bar)
                canvas.drawLine(b.right - w * 0.3f, b.top + w * 0.09f, b.right - w * 0.3f, b.top + w * 0.26f, bar)
                canvas.drawCircle(cx, b.bottom - w * 0.26f, w * 0.075f, accentPaint)
            }
            BuiltInGlyph.MUSIC -> {
                val s = Paint(stroke).apply { strokeWidth = w * 0.095f }
                canvas.drawLine(b.left + w * 0.34f, b.bottom - w * 0.28f, b.left + w * 0.34f, b.top + w * 0.2f, s)
                canvas.drawLine(b.right - w * 0.24f, b.bottom - w * 0.34f, b.right - w * 0.24f, b.top + w * 0.12f, s)
                canvas.drawLine(b.left + w * 0.34f, b.top + w * 0.2f, b.right - w * 0.24f, b.top + w * 0.12f, s)
                canvas.drawOval(RectF(b.left + w * 0.14f, b.bottom - w * 0.38f, b.left + w * 0.4f, b.bottom - w * 0.14f), basePaint)
                canvas.drawOval(RectF(b.right - w * 0.44f, b.bottom - w * 0.44f, b.right - w * 0.18f, b.bottom - w * 0.2f), basePaint)
            }
            BuiltInGlyph.WALLET, BuiltInGlyph.BANK -> {
                val r = RectF(b.left + w * 0.08f, b.top + w * 0.24f, b.right - w * 0.08f, b.bottom - w * 0.18f)
                canvas.drawRoundRect(r, w * 0.12f, w * 0.12f, basePaint)
                val clasp = Paint(basePaint).apply {
                    if (!isShadow) color = accentColor
                }
                canvas.drawCircle(r.right - w * 0.18f, r.centerY(), w * 0.08f, clasp)
            }
            BuiltInGlyph.MAP -> {
                val pin = Path().apply {
                    moveTo(cx, b.bottom - w * 0.08f)
                    cubicTo(b.left + w * 0.12f, cy + w * 0.06f, b.left + w * 0.18f, b.top + w * 0.08f, cx, b.top + w * 0.08f)
                    cubicTo(b.right - w * 0.18f, b.top + w * 0.08f, b.right - w * 0.12f, cy + w * 0.06f, cx, b.bottom - w * 0.08f)
                    close()
                }
                canvas.drawPath(pin, basePaint)
                val hole = Paint(basePaint).apply {
                    if (!isShadow) color = Color.argb(135, 35, 40, 48)
                }
                canvas.drawCircle(cx, b.top + w * 0.36f, w * 0.13f, hole)
            }
            BuiltInGlyph.CLOCK -> {
                val s = Paint(stroke).apply { strokeWidth = w * 0.08f }
                canvas.drawCircle(cx, cy, w * 0.42f, s)
                canvas.drawLine(cx, cy, cx, cy - w * 0.24f, s)
                canvas.drawLine(cx, cy, cx + w * 0.18f, cy + w * 0.08f, s)
            }
            BuiltInGlyph.HEART -> {
                val p = Path().apply {
                    moveTo(cx, b.bottom - w * 0.12f)
                    cubicTo(b.left - w * 0.02f, cy + w * 0.02f, b.left + w * 0.12f, b.top + w * 0.08f, cx, b.top + w * 0.3f)
                    cubicTo(b.right - w * 0.12f, b.top + w * 0.08f, b.right + w * 0.02f, cy + w * 0.02f, cx, b.bottom - w * 0.12f)
                    close()
                }
                canvas.drawPath(p, basePaint)
            }
            BuiltInGlyph.STAR, BuiltInGlyph.SPARKLES -> {
                val p = Path().apply {
                    val outer = w * 0.44f
                    val inner = if (glyph == BuiltInGlyph.SPARKLES) w * 0.14f else w * 0.2f
                    val points = if (glyph == BuiltInGlyph.SPARKLES) 4 else 5
                    for (i in 0 until points * 2) {
                        val r = if (i % 2 == 0) outer else inner
                        val ang = Math.toRadians(-90.0 + i * (360.0 / (points * 2)))
                        val x = cx + (cos(ang) * r).toFloat()
                        val y = cy + (sin(ang) * r).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                canvas.drawPath(p, basePaint)
            }
            BuiltInGlyph.CLOUD, BuiltInGlyph.WEATHER -> {
                canvas.drawCircle(cx - w * 0.18f, cy + w * 0.08f, w * 0.2f, basePaint)
                canvas.drawCircle(cx + w * 0.04f, cy - w * 0.08f, w * 0.24f, basePaint)
                canvas.drawCircle(cx + w * 0.24f, cy + w * 0.1f, w * 0.16f, basePaint)
                canvas.drawRoundRect(RectF(cx - w * 0.26f, cy + w * 0.06f, cx + w * 0.28f, cy + w * 0.28f), w * 0.1f, w * 0.1f, basePaint)
                if (glyph == BuiltInGlyph.WEATHER) {
                    canvas.drawCircle(cx + w * 0.22f, cy - w * 0.22f, w * 0.13f, accentPaint)
                }
            }
            BuiltInGlyph.BOLT -> {
                val p = Path().apply {
                    moveTo(cx + w * 0.08f, b.top + w * 0.08f)
                    lineTo(cx - w * 0.22f, cy + w * 0.04f)
                    lineTo(cx + w * 0.02f, cy + w * 0.04f)
                    lineTo(cx - w * 0.1f, b.bottom - w * 0.08f)
                    lineTo(cx + w * 0.24f, cy - w * 0.06f)
                    lineTo(cx, cy - w * 0.06f)
                    close()
                }
                canvas.drawPath(p, basePaint)
            }
            BuiltInGlyph.SHIELD -> {
                val p = Path().apply {
                    moveTo(cx, b.top + w * 0.08f)
                    lineTo(b.right - w * 0.14f, b.top + w * 0.24f)
                    cubicTo(b.right - w * 0.14f, cy + w * 0.22f, cx + w * 0.22f, b.bottom - w * 0.16f, cx, b.bottom - w * 0.08f)
                    cubicTo(cx - w * 0.22f, b.bottom - w * 0.16f, b.left + w * 0.14f, cy + w * 0.22f, b.left + w * 0.14f, b.top + w * 0.24f)
                    close()
                }
                canvas.drawPath(p, basePaint)
            }
            BuiltInGlyph.SEARCH -> {
                val s = Paint(stroke).apply { strokeWidth = w * 0.1f }
                canvas.drawCircle(cx - w * 0.08f, cy - w * 0.08f, w * 0.27f, s)
                canvas.drawLine(cx + w * 0.12f, cy + w * 0.12f, b.right - w * 0.1f, b.bottom - w * 0.1f, s)
            }
            BuiltInGlyph.VIDEO -> {
                val p = Path().apply {
                    moveTo(cx - w * 0.2f, cy - w * 0.26f)
                    lineTo(cx + w * 0.28f, cy)
                    lineTo(cx - w * 0.2f, cy + w * 0.26f)
                    close()
                }
                canvas.drawPath(p, basePaint)
            }
            BuiltInGlyph.GALLERY -> {
                val colors = intArrayOf(0xFFE53935.toInt(), 0xFFFFB300.toInt(), 0xFF43A047.toInt(), 0xFF00ACC1.toInt(), 0xFF1E88E5.toInt(), 0xFF8E24AA.toInt())
                for (i in 0 until 6) {
                    canvas.save()
                    canvas.rotate(i * 60f, cx, cy)
                    val petalPaint = Paint(basePaint).apply {
                        if (!isShadow) {
                            color = colors[i]
                            alpha = 220
                        }
                    }
                    canvas.drawOval(RectF(cx - w * 0.12f, cy - w * 0.4f, cx + w * 0.12f, cy - w * 0.04f), petalPaint)
                    canvas.restore()
                }
            }
            BuiltInGlyph.CALCULATOR -> {
                val s = w * 0.22f
                val gap = w * 0.08f
                canvas.drawRoundRect(RectF(cx - s - gap / 2, cy - s - gap / 2, cx - gap / 2, cy - gap / 2), w * 0.05f, w * 0.05f, basePaint)
                canvas.drawRoundRect(RectF(cx + gap / 2, cy - s - gap / 2, cx + s + gap / 2, cy - gap / 2), w * 0.05f, w * 0.05f, basePaint)
                canvas.drawRoundRect(RectF(cx - s - gap / 2, cy + gap / 2, cx - gap / 2, cy + s + gap / 2), w * 0.05f, w * 0.05f, basePaint)
                canvas.drawRoundRect(RectF(cx + gap / 2, cy + gap / 2, cx + s + gap / 2, cy + s + gap / 2), w * 0.05f, w * 0.05f, accentPaint)
            }
            BuiltInGlyph.NOTES, BuiltInGlyph.BOOK -> {
                val r = RectF(b.left + w * 0.18f, b.top + w * 0.1f, b.right - w * 0.18f, b.bottom - w * 0.1f)
                canvas.drawRoundRect(r, w * 0.08f, w * 0.08f, basePaint)
                val line = Paint(stroke).apply {
                    strokeWidth = w * 0.055f
                    if (!isShadow) color = Color.argb(120, 40, 35, 30)
                }
                canvas.drawLine(r.left + w * 0.1f, r.top + w * 0.22f, r.right - w * 0.1f, r.top + w * 0.22f, line)
                canvas.drawLine(r.left + w * 0.1f, r.top + w * 0.38f, r.right - w * 0.1f, r.top + w * 0.38f, line)
                canvas.drawLine(r.left + w * 0.1f, r.top + w * 0.54f, r.right - w * 0.22f, r.top + w * 0.54f, line)
            }
            BuiltInGlyph.SHOPPING -> {
                val bag = RectF(b.left + w * 0.16f, b.top + w * 0.34f, b.right - w * 0.16f, b.bottom - w * 0.12f)
                canvas.drawRoundRect(bag, w * 0.09f, w * 0.09f, basePaint)
                val handle = Paint(stroke).apply { strokeWidth = w * 0.08f }
                canvas.drawArc(RectF(cx - w * 0.18f, b.top + w * 0.14f, cx + w * 0.18f, b.top + w * 0.54f), 180f, 180f, false, handle)
            }
        }
    }

    /**
     * Masks an AI-generated icon into an exact Smart Launcher-compatible shape with uniform padding
     * and optional automatic flood-fill removal of flat neutral outer backgrounds.
     */
    fun maskAndExportAiIcon(
        rawAiBitmap: Bitmap,
        shape: IconShape,
        paddingFraction: Float = 0.08f,
        autoRemoveFlatBg: Boolean = true,
        outputSize: Int = DEFAULT_SIZE
    ): Bitmap {
        val working = if (autoRemoveFlatBg) {
            removeFlatOuterBackground(rawAiBitmap)
        } else {
            rawAiBitmap
        }

        // Compute tight bounding box of opaque content so icons scale identically across the grid
        val contentBounds = findContentBounds(working)
        val cropped = if (contentBounds != null && contentBounds.width() > 32 && contentBounds.height() > 32) {
            Bitmap.createBitmap(
                working,
                contentBounds.left,
                contentBounds.top,
                contentBounds.width(),
                contentBounds.height()
            )
        } else {
            working
        }

        val out = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val pad = outputSize * paddingFraction.coerceIn(0.02f, 0.22f)
        val destRect = RectF(pad, pad, outputSize - pad, outputSize - pad)

        if (shape != IconShape.NONE) {
            val path = buildShapePath(destRect, shape)
            val maskBitmap = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
            val maskCanvas = Canvas(maskBitmap)
            maskCanvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

            val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(cropped, null, destRect, drawPaint)

            val xferPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            }
            canvas.drawBitmap(maskBitmap, 0f, 0f, xferPaint)
            maskBitmap.recycle()
        } else {
            canvas.drawBitmap(cropped, null, destRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }

        return out
    }

    private fun removeFlatOuterBackground(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val mutable = src.copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(w * h)
        mutable.getPixels(pixels, 0, w, 0, 0, w, h)

        val corners = intArrayOf(
            pixels[0],
            pixels[w - 1],
            pixels[(h - 1) * w],
            pixels[(h - 1) * w + (w - 1)]
        )
        val avgR = corners.map { Color.red(it) }.average().toInt()
        val avgG = corners.map { Color.green(it) }.average().toInt()
        val avgB = corners.map { Color.blue(it) }.average().toInt()

        // Only remove if corners are fairly uniform (i.e., flat neutral studio backdrop)
        val cornerSpread = corners.maxOf { colorDist(it, avgR, avgG, avgB) }
        if (cornerSpread > 55) return src

        val tolerance = 48
        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>()

        fun enqueueIfMatch(x: Int, y: Int) {
            if (x < 0 || x >= w || y < 0 || y >= h) return
            val idx = y * w + x
            if (visited[idx]) return
            if (colorDist(pixels[idx], avgR, avgG, avgB) <= tolerance) {
                visited[idx] = true
                queue.add(idx)
            }
        }

        for (x in 0 until w) {
            enqueueIfMatch(x, 0)
            enqueueIfMatch(x, h - 1)
        }
        for (y in 0 until h) {
            enqueueIfMatch(0, y)
            enqueueIfMatch(w - 1, y)
        }

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            pixels[idx] = Color.TRANSPARENT
            val x = idx % w
            val y = idx / w
            enqueueIfMatch(x - 1, y)
            enqueueIfMatch(x + 1, y)
            enqueueIfMatch(x, y - 1)
            enqueueIfMatch(x, y + 1)
        }

        mutable.setPixels(pixels, 0, w, 0, 0, w, h)
        return mutable
    }

    private fun findContentBounds(bmp: Bitmap): android.graphics.Rect? {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = 0
        var maxY = 0
        var found = false
        for (y in 0 until h step 2) {
            val rowOffset = y * w
            for (x in 0 until w step 2) {
                if (Color.alpha(pixels[rowOffset + x]) > 35) {
                    found = true
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
        }
        if (!found) return null
        // Pad slightly to avoid shaving anti-aliased edge
        return android.graphics.Rect(
            (minX - 2).coerceAtLeast(0),
            (minY - 2).coerceAtLeast(0),
            (maxX + 2).coerceAtMost(w),
            (maxY + 2).coerceAtMost(h)
        )
    }

    private fun colorDist(c: Int, r: Int, g: Int, b: Int): Int {
        val dr = abs(Color.red(c) - r)
        val dg = abs(Color.green(c) - g)
        val db = abs(Color.blue(c) - b)
        return (dr + dg + db) / 3
    }

    private fun safeParseColor(hex: String, fallback: Int): Int =
        try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            fallback
        }

    private fun darken(color: Int, factor: Float): Int {
        return Color.argb(
            Color.alpha(color),
            (Color.red(color) * factor).toInt().coerceIn(0, 255),
            (Color.green(color) * factor).toInt().coerceIn(0, 255),
            (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        )
    }
}
