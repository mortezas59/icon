package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.engine.BuiltInGlyph
import com.example.engine.IconRenderer
import com.example.engine.IconShape
import com.example.engine.IconTexture
import com.example.engine.StudioConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class IconRepository(
    private val context: Context,
    private val dao: SavedIconDao
) {
    val allIcons: Flow<List<SavedIconEntity>> = dao.getAllIcons()

    private val iconsDir: File
        get() = File(context.filesDir, "icons").apply { mkdirs() }

    suspend fun seedStarterPackIfEmpty() = withContext(Dispatchers.IO) {
        if (dao.countIcons() > 0) return@withContext
        val starters = listOf(
            Triple("دوربین", BuiltInGlyph.CAMERA, "#22211F" to "#171614"),
            Triple("تلفن", BuiltInGlyph.PHONE, "#2D7A17" to "#1D560D"),
            Triple("قطب‌نما", BuiltInGlyph.COMPASS, "#1B75E8" to "#0E4FB0"),
            Triple("تنظیمات", BuiltInGlyph.SETTINGS, "#22211F" to "#171614"),
            Triple("پیام‌ها", BuiltInGlyph.MESSAGE, "#2D7A17" to "#1D560D"),
            Triple("تقویم", BuiltInGlyph.CALENDAR, "#C92D21" to "#8C1911"),
            Triple("ایمیل", BuiltInGlyph.MAIL, "#14388F" to "#0A2059"),
            Triple("گالری", BuiltInGlyph.GALLERY, "#F2E6D0" to "#DECDB0")
        )
        starters.forEachIndexed { idx, (name, glyph, colors) ->
            val config = StudioConfig(
                appName = name,
                shape = IconShape.SQUIRCLE,
                texture = IconTexture.LEATHER,
                bgPrimaryHex = colors.first,
                bgSecondaryHex = colors.second,
                symbolColorHex = if (glyph == BuiltInGlyph.GALLERY) "#26231F" else "#F3E9D6",
                glyph = glyph,
                showStitchedSeam = true,
                bevelIntensity = 0.78f,
                tilePaddingFraction = 0.08f
            )
            val bmp = IconRenderer.renderStudioIcon(config)
            val file = saveBitmapToInternal(bmp, "starter_$idx")
            dao.insertIcon(
                SavedIconEntity(
                    appName = name,
                    symbolHint = glyph.labelFa,
                    filePath = file.absolutePath,
                    shapeKey = config.shape.key,
                    sourceType = "STUDIO",
                    bgColorHex = colors.first,
                    createdAt = System.currentTimeMillis() - (starters.size - idx) * 1000L,
                    isInPreview = true
                )
            )
        }
    }

    suspend fun saveIconToCollection(
        bitmap: Bitmap,
        appName: String,
        symbolHint: String,
        shape: IconShape,
        sourceType: String,
        bgColorHex: String
    ): SavedIconEntity = withContext(Dispatchers.IO) {
        val safeName = appName.trim().ifBlank { "آیکون اختصاصی" }
        val file = saveBitmapToInternal(bitmap, "icon_${System.currentTimeMillis()}")
        val entity = SavedIconEntity(
            appName = safeName,
            symbolHint = symbolHint.trim(),
            filePath = file.absolutePath,
            shapeKey = shape.key,
            sourceType = sourceType,
            bgColorHex = bgColorHex,
            createdAt = System.currentTimeMillis(),
            isInPreview = true
        )
        val id = dao.insertIcon(entity)
        entity.copy(id = id)
    }

    suspend fun deleteIcon(icon: SavedIconEntity) = withContext(Dispatchers.IO) {
        dao.deleteIconById(icon.id)
        runCatching { File(icon.filePath).delete() }
    }

    suspend fun togglePreviewVisibility(icon: SavedIconEntity) = withContext(Dispatchers.IO) {
        dao.updatePreviewFlag(icon.id, !icon.isInPreview)
    }

    suspend fun exportPngToGallery(bitmap: Bitmap, displayName: String): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanName = displayName.trim()
                    .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
                    .ifBlank { "icon_pro" }
                val fileName = "${cleanName}_${System.currentTimeMillis() % 100000}.png"

                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/IconPro"
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }

                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("خطا در ایجاد فایل خروجی در گالری.")

                resolver.openOutputStream(uri)?.use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                } ?: throw IllegalStateException("دسترسی به جریان نوشتن گالری برقرار نشد.")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                uri
            }
        }

    suspend fun createShareIntent(bitmap: Bitmap, appName: String): Intent =
        withContext(Dispatchers.IO) {
            val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
            val file = File(shareDir, "icon_pro_share_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "آیکون اختصاصی «$appName» ساخته شده با آیکون پرو")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

    private fun saveBitmapToInternal(bitmap: Bitmap, prefix: String): File {
        val file = File(iconsDir, "${prefix}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }
}
