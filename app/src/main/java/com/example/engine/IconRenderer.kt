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
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object IconRenderer {
    const val DEFAULT_SIZE = 512

    private var cachedLeatherShader: BitmapShader? = null

    /**
     * Generates a seamless procedural pebble-leather grain texture (Voronoi-style rounded cells
     * with soft top-left specular micro-highlights and recessed dark creases).
     */
    private fun getPebbleLeatherShader(): BitmapShader {
        cachedLeatherShader?.let { return it }
        val s = 128
        val numCells = 96
        val rng = Random(2026)
        val cellX = FloatArray(numCells) { rng.nextFloat() * s }
        val cellY = FloatArray(numCells) { rng.nextFloat() * s }

        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(s * s)

        for (y in 0 until s) {
            for (x in 0 until s) {
                var d1 = Float.MAX_VALUE
                var d2 = Float.MAX_VALUE
                var bestDx = 0f
                var bestDy = 0f
                for (i in 0 until numCells) {
                    var dx = abs(x - cellX[i])
                    var dy = abs(y - cellY[i])
                    if (dx > s / 2f) dx = s - dx
                    if (dy > s / 2f) dy = s - dy
                    val d = sqrt(dx * dx + dy * dy)
                    if (d < d1) {
                        d2 = d1
                        d1 = d
                        bestDx = x - cellX[i]
                        bestDy = y - cellY[i]
                    } else if (d < d2) {
                        d2 = d
                    }
                }
                val edge = (d2 - d1).coerceIn(0f, 6f) / 6f // 0 at crease, 1 inside pebble
                val fine = rng.nextFloat() * 0.18f
                val lightBias = if (bestDx + bestDy < 0) 1.0f else -0.6f
                val delta = ((edge - 0.42f) * 32f + fine * 14f * lightBias).toInt()
                val alpha = abs(delta).coerceIn(0, 38)
                val shade = if (delta >= 0) 255 else 0
                pixels[y * s + x] = Color.argb(alpha, shade, shade, shade)
            }
        }
        bmp.setPixels(pixels, 0, s, 0, 0, s, s)
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also {
            cachedLeatherShader = it
        }
    }

    fun buildShapePath(rect: RectF, shape: IconShape): Path {
        val path = Path()
        val w = rect.width()
        val h = rect.height()
        val cx = rect.centerX()
        val cy = rect.centerY()
        when (shape) {
            IconShape.CIRCLE -> {
                path.addOval(rect, Path.Direction.CW)
            }
            IconShape.ROUNDED -> {
                val r = min(w, h) * 0.25f
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
            IconShape.SQUIRCLE -> {
                val rx = w / 2f
                val ry = h / 2f
                val n = 4.25 // Smooth luxury squircle matching reference pack
                val steps = 100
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
            IconShape.TEARDROP -> {
                val rx = w / 2f
                val radii = floatArrayOf(
                    rx, rx,       // top-left
                    rx, rx,       // top-right
                    rx * 0.28f, rx * 0.28f, // bottom-right point
                    rx, rx        // bottom-left
                )
                path.addRoundRect(rect, radii, Path.Direction.CW)
            }
            IconShape.HEXAGON -> {
                val r = min(w, h) * 0.49f
                val points = (0 until 6).map { i ->
                    val ang = Math.toRadians(60.0 * i - 30.0)
                    (cx + cos(ang).toFloat() * r) to (cy + sin(ang).toFloat() * r)
                }
                val cornerPull = 0.16f
                for (i in 0 until 6) {
                    val prev = points[(i + 5) % 6]
                    val curr = points[i]
                    val next = points[(i + 1) % 6]
                    val p1x = curr.first + (prev.first - curr.first) * cornerPull
                    val p1y = curr.second + (prev.second - curr.second) * cornerPull
                    val p2x = curr.first + (next.first - curr.first) * cornerPull
                    val p2y = curr.second + (next.second - curr.second) * cornerPull
                    if (i == 0) path.moveTo(p1x, p1y) else path.lineTo(p1x, p1y)
                    path.quadTo(curr.first, curr.second, p2x, p2y)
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
        size: Int = DEFAULT_SIZE,
        includeSafeZoneOverlay: Boolean = false
    ): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val pad = size * config.tilePaddingFraction.coerceIn(0.03f, 0.22f)
        val tileRect = RectF(pad, pad, size - pad, size - pad)
        val activeShape = if (config.shape == IconShape.NONE) IconShape.SQUIRCLE else config.shape
        val tilePath = buildShapePath(tileRect, activeShape)

        val primaryColor = safeParseColor(config.bgPrimaryHex, Color.rgb(35, 34, 32))
        val secondaryColor = config.bgSecondaryHex?.let { safeParseColor(it, darken(primaryColor, 0.72f)) }
            ?: darken(primaryColor, 0.72f)

        // 1. Soft natural contact shadow underneath tile (calibrated to stay inside 512x512 canvas)
        if (config.shape != IconShape.NONE) {
            val shadowRect = RectF(tileRect).apply { offset(0f, size * 0.018f) }
            val shadowPath = buildShapePath(shadowRect, activeShape)
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((120 * config.bevelIntensity.coerceIn(0.2f, 1f)).toInt(), 0, 0, 0)
                maskFilter = BlurMaskFilter(size * 0.026f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(shadowPath, shadowPaint)
        }

        // 2. Clipped Tile Interior (gradient + optional two-tone top band + tactile grain + pillowed bevel + stitch)
        canvas.save()
        canvas.clipPath(tilePath)

        if (config.shape != IconShape.NONE) {
            // Base rich linear gradient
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

            // Optional Two-Tone Top Band (just like the red Calendar tile in the user's sample!)
            if (config.topBandEnabled) {
                val bandColor = safeParseColor(config.topBandColorHex, Color.rgb(201, 45, 33))
                val bandBottom = tileRect.top + tileRect.height() * 0.27f
                val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        tileRect.left,
                        tileRect.top,
                        tileRect.left,
                        bandBottom,
                        lighten(bandColor, 1.08f),
                        darken(bandColor, 0.85f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(tileRect.left, tileRect.top, tileRect.right, bandBottom, bandPaint)
                // Crisp embossed separation crease under top band
                val creasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(95, 0, 0, 0)
                    strokeWidth = size * 0.009f
                }
                canvas.drawLine(tileRect.left, bandBottom, tileRect.right, bandBottom, creasePaint)
            }

            // Surface Texture Pass
            when (config.texture) {
                IconTexture.LEATHER -> {
                    val grain = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = getPebbleLeatherShader()
                        alpha = 245
                    }
                    canvas.drawRect(tileRect, grain)
                }
                IconTexture.CLAY -> {
                    val clay = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            tileRect.left + tileRect.width() * 0.30f,
                            tileRect.top + tileRect.height() * 0.22f,
                            tileRect.width() * 0.92f,
                            Color.argb(56, 255, 250, 238),
                            Color.TRANSPARENT,
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(tileRect, clay)
                }
                IconTexture.SATIN -> {
                    val satin = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            tileRect.left,
                            tileRect.top,
                            tileRect.right,
                            tileRect.bottom,
                            intArrayOf(
                                Color.argb(46, 255, 255, 255),
                                Color.argb(0, 255, 255, 255),
                                Color.argb(58, 0, 0, 0)
                            ),
                            floatArrayOf(0f, 0.48f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(tileRect, satin)
                }
                IconTexture.FROSTED -> {
                    val frosted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            tileRect.left,
                            tileRect.top,
                            tileRect.right,
                            tileRect.bottom,
                            Color.argb(72, 255, 255, 255),
                            Color.argb(18, 255, 255, 255),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(tileRect, frosted)
                    val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = size * 0.012f
                        color = Color.argb(95, 255, 255, 255)
                    }
                    canvas.drawPath(tilePath, innerBorder)
                }
            }

            // Pillowed Cushion Bevel Lighting (Dual-Pass Highlight + Deep Rim Shadow)
            val bevel = config.bevelIntensity.coerceIn(0f, 1f)
            if (bevel > 0.01f) {
                val topGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = size * 0.064f
                    color = Color.argb((95 * bevel).toInt(), 255, 249, 236)
                    maskFilter = BlurMaskFilter(size * 0.032f, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.save()
                canvas.translate(size * 0.008f, size * 0.014f)
                canvas.drawPath(tilePath, topGlow)
                canvas.restore()

                val rimDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = size * 0.068f
                    color = Color.argb((138 * bevel).toInt(), 0, 0, 0)
                    maskFilter = BlurMaskFilter(size * 0.035f, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.save()
                canvas.translate(-size * 0.006f, -size * 0.014f)
                canvas.drawPath(tilePath, rimDark)
                canvas.restore()
            }

            // Embossed Double-Stitched Seam matching reference leather icon pack
            if (config.showStitchedSeam) {
                val inset = tileRect.width() * 0.056f
                val seamRect = RectF(
                    tileRect.left + inset,
                    tileRect.top + inset,
                    tileRect.right - inset,
                    tileRect.bottom - inset
                )
                val seamPath = buildShapePath(seamRect, activeShape)

                // Recessed leather groove
                val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = size * 0.012f
                    color = Color.argb(92, 0, 0, 0)
                    maskFilter = BlurMaskFilter(size * 0.005f, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawPath(seamPath, groovePaint)

                // Crisp light highlight rim beside groove
                val rimHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = size * 0.005f
                    color = Color.argb(58, 255, 248, 232)
                }
                val outerHighlightRect = RectF(seamRect).apply { inset(-size * 0.006f, -size * 0.006f) }
                canvas.drawPath(buildShapePath(outerHighlightRect, activeShape), rimHighlight)

                // Delicate double-stitched thread dashes
                val stitchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = size * 0.0055f
                    strokeCap = Paint.Cap.ROUND
                    color = Color.argb(105, 250, 242, 224)
                    pathEffect = DashPathEffect(floatArrayOf(size * 0.022f, size * 0.017f), 0f)
                }
                canvas.drawPath(seamPath, stitchPaint)
            }
        }

        canvas.restore()

        // 3. Foreground Symbol (Smart cutout raw logo OR embossed built-in glyph)
        val glyphColor = safeParseColor(config.symbolColorHex, Color.rgb(243, 233, 214))
        val symBoxSize = tileRect.width() * config.symbolScale.coerceIn(0.32f, 0.80f)
        val centerYOffset = if (config.topBandEnabled) tileRect.height() * 0.06f else 0f
        val symRect = RectF(
            tileRect.centerX() - symBoxSize / 2f,
            tileRect.centerY() + centerYOffset - symBoxSize / 2f,
            tileRect.centerX() + symBoxSize / 2f,
            tileRect.centerY() + centerYOffset + symBoxSize / 2f
        )

        if (rawLogoBitmap != null) {
            val cleaned = cutoutAndCropLogo(
                src = rawLogoBitmap,
                removeBg = config.autoRemoveLogoBg,
                tolerance = config.bgRemovalTolerance
            )
            drawTactileRawLogo(
                canvas = canvas,
                logo = cleaned,
                dest = symRect,
                tintColor = glyphColor,
                mode = config.rawLogoMode,
                totalSize = size
            )
        } else {
            drawEmbossedGlyph(
                canvas = canvas,
                glyph = config.glyph,
                bounds = symRect,
                color = glyphColor,
                totalSize = size,
                accentEnabled = config.accentDotEnabled,
                accentColor = safeParseColor(config.accentColorHex, Color.rgb(224, 66, 50))
            )
        }

        // Optional Smart Launcher 72% Safe Zone preview guide (never saved in exported PNG!)
        if (includeSafeZoneOverlay) {
            val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = Color.argb(195, 243, 233, 214)
                pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
            }
            val safeMargin = size * 0.14f
            canvas.drawRect(safeMargin, safeMargin, size - safeMargin, size - safeMargin, guidePaint)
            canvas.drawCircle(size / 2f, size / 2f, (size - safeMargin * 2) / 2f, guidePaint)
        }

        return out
    }

    /**
     * Automatically removes uniform outer background around any raw logo / app icon screenshot
     * using edge BFS flood-fill with adjustable tolerance, then tightly crops to optical bounds.
     */
    fun cutoutAndCropLogo(src: Bitmap, removeBg: Boolean, tolerance: Int = 46): Bitmap {
        val working = if (removeBg) {
            removeUniformBackground(src, tolerance.coerceIn(10, 120))
        } else {
            src
        }
        val bounds = findContentBounds(working)
        return if (bounds != null && bounds.width() > 24 && bounds.height() > 24) {
            Bitmap.createBitmap(working, bounds.left, bounds.top, bounds.width(), bounds.height())
        } else {
            working
        }
    }

    private fun drawTactileRawLogo(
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

        // Raised cast shadow underneath embossed logo
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(Color.argb(135, 0, 0, 0), PorterDuff.Mode.SRC_IN)
            maskFilter = BlurMaskFilter(totalSize * 0.018f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.save()
        canvas.translate(0f, totalSize * 0.016f)
        canvas.drawBitmap(logo, null, drawRect, shadowPaint)
        canvas.restore()

        // Slight top-left highlight bevel behind embossed modes for real clay relief feel
        if (mode != RawLogoRenderMode.ORIGINAL_RELIEF) {
            val hiPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(Color.argb(72, 255, 252, 244), PorterDuff.Mode.SRC_IN)
                maskFilter = BlurMaskFilter(totalSize * 0.008f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.save()
            canvas.translate(-totalSize * 0.005f, -totalSize * 0.006f)
            canvas.drawBitmap(logo, null, drawRect, hiPaint)
            canvas.restore()
        }

        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        when (mode) {
            RawLogoRenderMode.EMBOSSED_IVORY -> {
                mainPaint.colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
                canvas.drawBitmap(logo, null, drawRect, mainPaint)
            }
            RawLogoRenderMode.BRUSHED_METAL -> {
                val layerId = canvas.saveLayer(drawRect, null)
                canvas.drawBitmap(logo, null, drawRect, mainPaint)
                val metalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                    shader = LinearGradient(
                        drawRect.left,
                        drawRect.top,
                        drawRect.right,
                        drawRect.bottom,
                        intArrayOf(
                            Color.rgb(235, 238, 242),
                            Color.rgb(154, 159, 166),
                            Color.rgb(212, 216, 222),
                            Color.rgb(112, 117, 125)
                        ),
                        floatArrayOf(0f, 0.38f, 0.65f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(drawRect, metalPaint)
                canvas.restoreToCount(layerId)
            }
            RawLogoRenderMode.ORIGINAL_RELIEF -> {
                canvas.drawBitmap(logo, null, drawRect, mainPaint)
            }
        }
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
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb(135, 0, 0, 0)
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
        canvas.translate(0f, totalSize * 0.015f)
        drawGlyphGeometry(canvas, glyph, bounds, shadowPaint, isShadow = true, accentColor)
        canvas.restore()

        drawGlyphGeometry(canvas, glyph, bounds, mainPaint, isShadow = false, accentColor)

        if (accentEnabled) {
            val dotR = bounds.width() * 0.088f
            val dotX = bounds.right - dotR * 0.3f
            val dotY = bounds.top + dotR * 0.7f
            val dotShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(110, 0, 0, 0)
                maskFilter = BlurMaskFilter(totalSize * 0.01f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawCircle(dotX, dotY + totalSize * 0.006f, dotR, dotShadow)
            canvas.drawCircle(dotX, dotY, dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = accentColor })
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
                    if (!isShadow) color = Color.rgb(126, 129, 134)
                }
                canvas.drawCircle(cx, cy, w * 0.18f, inner)
                canvas.drawCircle(b.right - w * 0.13f, b.top + w * 0.14f, w * 0.062f, accentPaint)
            }
            BuiltInGlyph.INSTAGRAM -> {
                val frame = RectF(b.left + w * 0.1f, b.top + w * 0.1f, b.right - w * 0.1f, b.bottom - w * 0.1f)
                val frameStroke = Paint(stroke).apply { strokeWidth = w * 0.085f }
                canvas.drawRoundRect(frame, w * 0.24f, w * 0.24f, frameStroke)
                canvas.drawCircle(cx, cy, w * 0.2f, frameStroke)
                canvas.drawCircle(b.right - w * 0.26f, b.top + w * 0.26f, w * 0.055f, basePaint)
            }
            BuiltInGlyph.TELEGRAM -> {
                val p = Path().apply {
                    moveTo(b.right - w * 0.08f, b.top + w * 0.14f)
                    lineTo(b.left + w * 0.08f, cy + w * 0.04f)
                    lineTo(cx - w * 0.04f, cy + w * 0.16f)
                    lineTo(b.right - w * 0.18f, b.bottom - w * 0.12f)
                    close()
                }
                canvas.drawPath(p, basePaint)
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
                    if (!isShadow) color = Color.rgb(122, 125, 130)
                }
                canvas.drawCircle(cx, cy, w * 0.16f, hole)
            }
            BuiltInGlyph.MAIL -> {
                val r = RectF(b.left + w * 0.06f, b.top + w * 0.2f, b.right - w * 0.06f, b.bottom - w * 0.2f)
                canvas.drawRoundRect(r, w * 0.09f, w * 0.09f, basePaint)
                val flap = Paint(stroke).apply {
                    strokeWidth = w * 0.055f
                    if (!isShadow) color = Color.argb(125, 28, 32, 42)
                }
                val p = Path().apply {
                    moveTo(r.left + w * 0.06f, r.top + w * 0.06f)
                    lineTo(cx, cy + w * 0.05f)
                    lineTo(r.right - w * 0.06f, r.top + w * 0.06f)
                }
                canvas.drawPath(p, flap)
            }
            BuiltInGlyph.CALENDAR -> {
                val cellS = w * 0.19f
                val gap = w * 0.08f
                for (row in 0..1) {
                    for (col in -1..1) {
                        val rx = cx + col * (cellS + gap)
                        val ry = cy - w * 0.10f + row * (cellS + gap)
                        canvas.drawRoundRect(
                            RectF(rx - cellS / 2f, ry - cellS / 2f, rx + cellS / 2f, ry + cellS / 2f),
                            w * 0.04f,
                            w * 0.04f,
                            basePaint
                        )
                    }
                }
                canvas.drawCircle(cx, b.bottom - w * 0.14f, w * 0.065f, accentPaint)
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
                val colors = intArrayOf(
                    0xFFE53935.toInt(),
                    0xFFFFB300.toInt(),
                    0xFF43A047.toInt(),
                    0xFF00ACC1.toInt(),
                    0xFF1E88E5.toInt(),
                    0xFF8E24AA.toInt()
                )
                for (i in 0 until 6) {
                    canvas.save()
                    canvas.rotate(i * 60f, cx, cy)
                    val petalPaint = Paint(basePaint).apply {
                        if (!isShadow) {
                            color = colors[i]
                            alpha = 215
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

    private fun removeUniformBackground(src: Bitmap, tolerance: Int): Bitmap {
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
        // Skip flood-fill if corners are already mostly transparent
        if (corners.all { Color.alpha(it) < 25 }) return src

        val avgR = corners.map { Color.red(it) }.average().toInt()
        val avgG = corners.map { Color.green(it) }.average().toInt()
        val avgB = corners.map { Color.blue(it) }.average().toInt()
        if (corners.maxOf { colorDist(it, avgR, avgG, avgB) } > 68) return src

        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>()

        fun enqueueIfMatch(x: Int, y: Int) {
            if (x < 0 || x >= w || y < 0 || y >= h) return
            val idx = y * w + x
            if (visited[idx]) return
            val px = pixels[idx]
            if (Color.alpha(px) < 20 || colorDist(px, avgR, avgG, avgB) <= tolerance) {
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

    private fun findContentBounds(bmp: Bitmap): Rect? {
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
        return Rect(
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

    private fun darken(color: Int, factor: Float): Int = Color.argb(
        Color.alpha(color),
        (Color.red(color) * factor).toInt().coerceIn(0, 255),
        (Color.green(color) * factor).toInt().coerceIn(0, 255),
        (Color.blue(color) * factor).toInt().coerceIn(0, 255)
    )

    private fun lighten(color: Int, factor: Float): Int = Color.argb(
        Color.alpha(color),
        (Color.red(color) * factor).toInt().coerceIn(0, 255),
        (Color.green(color) * factor).toInt().coerceIn(0, 255),
        (Color.blue(color) * factor).toInt().coerceIn(0, 255)
    )
}
