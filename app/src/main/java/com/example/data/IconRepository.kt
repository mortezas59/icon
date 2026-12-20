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
import com.example.ui.BitmapUtils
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
            StudioConfig("دوربین", IconShape.SQUIRCLE, IconTexture.LEATHER, "#232220", "#161513", false, "#C92D21", "#F3E9D6", false, "#E04232", true, 0.86f, 0.11f, 0.58f, BuiltInGlyph.CAMERA),
            StudioConfig("تلفن", IconShape.SQUIRCLE, IconTexture.LEATHER, "#2F7D18", "#1B520B", false, "#C92D21", "#F3E9D6", false, "#E04232", true, 0.86f, 0.11f, 0.58f, BuiltInGlyph.PHONE),
            StudioConfig("قطب‌نما", IconShape.SQUIRCLE, IconTexture.LEATHER, "#1B75E8", "#0D4BA6", false, "#C92D21", "#F3E9D6", false, "#E04232", true, 0.86f, 0.11f, 0.60f, BuiltInGlyph.COMPASS),
            StudioConfig("تنظیمات", IconShape.SQUIRCLE, IconTexture.LEATHER, "#232220", "#161513", false, "#C92D21", "#F3E9D6", false, "#E04232", true, 0.86f, 0.11f, 0.60f, BuiltInGlyph.SETTINGS),
            StudioConfig("پیام‌ها", IconShape.SQUIRCLE, IconTexture.LEATHER, "#2F7D18", "#1B520B", false, "#C92D21", "#F3E9D6", false, "#E04232", true, 0.86f, 0.11f, 0.58f, BuiltInGlyph.MESSAGE),
            StudioConfig("تقویم", IconShape.SQUIRCLE, IconTexture.LEATHER, "#F3E8D3", "#DECBA9", true, "#CC2E22", "#E2D3B8", false, "#CC2E22", true, 0.86f, 0.11f, 0.58f, BuiltInGlyph.CALENDAR),
            StudioConfig("ایمیل", IconShape.SQUIRCLE, IconTexture.LEATHER, "#163B94", "#091E54", false, "#C92D21", "#F3E9D6", false, "#E04232", true, 0.86f, 0.11f, 0.60f, BuiltInGlyph.MAIL),
            StudioConfig("عکاسی", IconShape.SQUIRCLE, IconTexture.LEATHER, "#833AB4", "#F77737", false, "#C92D21", "#F3E9D6", false, "#E04232", true, 0.86f, 0.11f, 0.60f, BuiltInGlyph.INSTAGRAM)
        )
        starters.forEachIndexed { idx, config ->
            val bmp = IconRenderer.renderStudioIcon(config)
            val file = saveBitmapToInternal(bmp, "starter_v2_$idx")
            dao.insertIcon(
                SavedIconEntity(
                    appName = config.appName,
                    symbolHint = config.glyph.labelFa,
                    filePath = file.absolutePath,
                    shapeKey = config.shape.key,
                    sourceType = "STUDIO",
                    bgColorHex = config.bgPrimaryHex,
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
        val file = saveBitmapToInternal(bitmap, "icon_${System.currentTimeMillis()}_${(100..999).random()}")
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

    suspend fun exportAllIconsToGallery(icons: List<SavedIconEntity>): Int =
        withContext(Dispatchers.IO) {
            var count = 0
            icons.forEach { entity ->
                val bmp = BitmapUtils.decodeFile(entity.filePath) ?: return@forEach
                if (exportPngToGallery(bmp, entity.appName).isSuccess) count++
            }
            count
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
                putExtra(Intent.EXTRA_TEXT, "آیکون اختصاصی «$appName» ساخته شده با آیکون پرو (صفی‌زاده)")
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
