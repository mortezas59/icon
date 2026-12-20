package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.engine.IconShape
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "IconAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class StyleDna(
    val materialSummaryFa: String,
    val materialPromptEn: String,
    val frameStyleEn: String,
    val lightingEn: String,
    val symbolStyleEn: String,
    val dominantBgHex: String,
    val symbolColorHex: String
)

class IconAiService {

    private val styleSchema = Schema.obj(
        properties = mapOf(
            "materialSummaryFa" to Schema.string(description = "Short Persian summary of texture/material, max 6 words"),
            "materialPromptEn" to Schema.string(description = "Detailed English surface material description for icon generation"),
            "frameStyleEn" to Schema.string(description = "Detailed English frame/bevel/stitching/corner geometry description"),
            "lightingEn" to Schema.string(description = "Concise English lighting and shadow direction description"),
            "symbolStyleEn" to Schema.string(description = "Detailed English foreground glyph/symbol style description"),
            "dominantBgHex" to Schema.string(description = "One representative background hex color like #1F4E23"),
            "symbolColorHex" to Schema.string(description = "Primary glyph color hex like #F3E9D6")
        )
    )

    private fun styleConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = styleSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStyleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = styleConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackStyleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = styleConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val imageGenModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient error; failing over to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeReferenceStyle(referenceBitmap: Bitmap): StyleDna {
        val scaledRef = scaleDownForInlinePayload(referenceBitmap, 1024)
        val prompt = content {
            image(scaledRef)
            text(
                """
                Analyze the exact visual design language of the app icon(s) in this reference image.
                Describe the tactile material, grain/texture, border/stitching/bevel, lighting,
                and foreground symbol styling so we can faithfully generate matching new single app icons.
                Provide materialSummaryFa in natural concise Persian (max 6 words).
                Return valid hex codes for dominantBgHex and symbolColorHex.
                """.trimIndent()
            )
        }

        val jsonString = runWithFallback(primaryStyleModel, fallbackStyleModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("پاسخ تحلیل سبک خالی بود.")
        }

        val json = JSONObject(jsonString)
        return StyleDna(
            materialSummaryFa = json.optString("materialSummaryFa", "بافت لمسی برجسته"),
            materialPromptEn = json.optString(
                "materialPromptEn",
                "tactile fine-grain leather and soft matte clay hybrid surface"
            ),
            frameStyleEn = json.optString(
                "frameStyleEn",
                "pillowed rounded squircle tile with delicate embossed double-stitched border seam"
            ),
            lightingEn = json.optString(
                "lightingEn",
                "soft diffused top-left overhead studio lighting with subtle inner rim shadows"
            ),
            symbolStyleEn = json.optString(
                "symbolStyleEn",
                "bold centered raised warm ivory cream matte cutout glyph with soft embossed shadow"
            ),
            dominantBgHex = sanitizeHex(json.optString("dominantBgHex"), "#1E1D1B"),
            symbolColorHex = sanitizeHex(json.optString("symbolColorHex"), "#F3E9D6")
        )
    }

    suspend fun generateCustomIcon(
        referenceBitmap: Bitmap,
        appName: String,
        symbolHint: String?,
        rawLogoBitmap: Bitmap?,
        shape: IconShape,
        targetBgHex: String?,
        styleDna: StyleDna?
    ): Bitmap {
        val scaledRef = scaleDownForInlinePayload(referenceBitmap, 1024)
        val scaledLogo = rawLogoBitmap?.let { scaleDownForInlinePayload(it, 768) }

        val shapeClause = when (shape) {
            IconShape.SQUIRCLE -> "thick softly puffed squircle (smooth rounded-square superellipse)"
            IconShape.ROUNDED -> "rounded square with smooth generous corner radius"
            IconShape.CIRCLE -> "perfect circular badge tile"
            IconShape.NONE -> "clean isolated rounded emblem matching the reference silhouette"
        }

        val colorClause = if (!targetBgHex.isNullOrBlank()) {
            "Use rich $targetBgHex as the icon tile's main base color while keeping the exact material texture of the reference."
        } else {
            "Choose a tasteful, rich base tile color harmonized with the reference pack palette and fitting the app's identity."
        }

        val hintClause = if (!symbolHint.isNullOrBlank()) {
            "Foreground symbol direction specified by user: \"$symbolHint\". Follow this symbol accurately."
        } else {
            "Design the cleanest, most recognizable minimalist symbol representing the app named \"$appName\"."
        }

        val dnaClause = if (styleDna != null) {
            """
            Extracted Style DNA to preserve faithfully:
            - Material & texture: ${styleDna.materialPromptEn}
            - Border & frame: ${styleDna.frameStyleEn}
            - Lighting: ${styleDna.lightingEn}
            - Foreground glyph: ${styleDna.symbolStyleEn}
            """.trimIndent()
        } else {
            "Replicate the exact surface grain, pillowed bevel, stitching/border detailing, lighting angle, matte finish, and raised foreground glyph craftsmanship visible in the reference image."
        }

        val logoClause = if (scaledLogo != null) {
            "Image 2 is the user's raw app logo. Faithfully adapt this exact logo silhouette into a raised tactile embossed emblem inside the center of the new icon tile, matching the material, lighting, and relief style of Image 1."
        } else {
            "There is only one style reference image (Image 1). Do not copy a grid—create ONE single new standalone icon."
        }

        val instruction = """
            Create ONE single professional Android app icon for "$appName", strictly matching the exact craftsmanship, texture, depth, and visual language of the icon pack shown in Image 1.
            $dnaClause
            $logoClause
            $hintClause
            - Tile shape: $shapeClause, perfectly centered, filling approximately 78% of the canvas so margins are clean and balanced for Smart Launcher.
            - $colorClause
            - Composition: STRICTLY straight front-facing top-down orthographic view, ONE single centered icon ONLY (never a 3x3 grid, never multiple icons).
            - Background outside the icon tile: completely flat, plain solid pure light neutral gray (#F2F2F2) with zero props, zero clutter, and minimal soft contact shadow.
            - Do NOT render any text labels, watermarks, mockups, or phone frames.
        """.trimIndent()

        val requestContent = content {
            image(scaledRef)
            if (scaledLogo != null) {
                image(scaledLogo)
            }
            text(instruction)
        }

        val response = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            imageGenModel.generateContent(requestContent)
        }

        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: throw IllegalStateException("مدل هوش مصنوعی تصویری برنگرداند. لطفاً دوباره تلاش کنید.")
    }

    private fun scaleDownForInlinePayload(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun sanitizeHex(raw: String, fallback: String): String {
        val trimmed = raw.trim()
        return if (Regex("^#[0-9A-Fa-f]{6}$").matches(trimmed)) trimmed else fallback
    }
}

fun Exception.toPersianAiError(): String {
    val msg = this.message.orEmpty()
    val lower = msg.lowercase()
    return when {
        this is TimeoutCancellationException || this is RequestTimeoutException ->
            "زمان پاسخ‌دهی هوش مصنوعی به پایان رسید. لطفاً دوباره امتحان کنید."
        "default firebaseapp is not initialized" in lower || "firebaseapp.initializeapp" in lower ->
            "تنظیمات Firebase داخل این فایل نصبی وجود ندارد. مطمئن شوید فایل app/google-services.json در گیتهاب قرار دارد و دوباره خروجی APK بگیرید."
        "app check" in lower || "403" in lower ->
            "خطای احراز هویت App Check (403). لطفاً وضعیت اتصال Firebase را بررسی کنید."
        this is QuotaExceededException || "429" in lower || "quota" in lower ->
            "سهمیه درخواست هوش مصنوعی موقتاً تکمیل شده است. کمی بعد دوباره تلاش کنید."
        "billing" in lower || "blaze" in lower ->
            "برای تولید تصویر با هوش مصنوعی، نیاز به فعال بودن پلن Blaze در پروژه Firebase است."
        "unable to resolve host" in lower || "network" in lower || "timeout" in lower ->
            "اتصال اینترنت برقرار نیست یا ناپایدار است. اتصال خود را بررسی کنید."
        else -> msg.ifBlank { "خطا در ارتباط با سرویس هوش مصنوعی رخ داد." }
    }
}
