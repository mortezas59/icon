package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AppDatabase
import com.example.data.IconRepository
import com.example.data.SavedIconEntity
import com.example.engine.IconRenderer
import com.example.engine.IconShape
import com.example.engine.PaletteExtractor
import com.example.engine.StudioConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "IconProViewModel"

enum class AppTab(val route: String) {
    STUDIO("studio"),
    BATCH("batch"),
    LAUNCHER("launcher"),
    COLLECTION("collection")
}

data class BatchIconItem(
    val id: Long,
    val appName: String,
    val rawBitmap: Bitmap,
    val previewBitmap: Bitmap? = null
)

data class LauncherPreviewState(
    val wallpaperIndex: Int = 0,
    val customWallpaperUri: Uri? = null,
    val columns: Int = 4,
    val iconScale: Float = 0.88f,
    val showLabels: Boolean = true
)

class IconProViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = IconRepository(
        context = appContext,
        dao = AppDatabase.getInstance(appContext).savedIconDao()
    )

    private val _currentTab = MutableStateFlow(AppTab.STUDIO)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    // Reference image & offline extracted palette
    private val _referenceBitmap = MutableStateFlow<Bitmap?>(null)
    val referenceBitmap: StateFlow<Bitmap?> = _referenceBitmap.asStateFlow()

    private val _referenceIsSample = MutableStateFlow(true)
    val referenceIsSample: StateFlow<Boolean> = _referenceIsSample.asStateFlow()

    private val _extractedPalette = MutableStateFlow<List<String>>(emptyList())
    val extractedPalette: StateFlow<List<String>> = _extractedPalette.asStateFlow()

    // Single Studio state
    private val _studioConfig = MutableStateFlow(StudioConfig())
    val studioConfig: StateFlow<StudioConfig> = _studioConfig.asStateFlow()

    private val _studioRawLogo = MutableStateFlow<Bitmap?>(null)
    val studioRawLogo: StateFlow<Bitmap?> = _studioRawLogo.asStateFlow()

    private val _studioPreviewBitmap = MutableStateFlow<Bitmap?>(null)
    val studioPreviewBitmap: StateFlow<Bitmap?> = _studioPreviewBitmap.asStateFlow()

    // Batch converter state
    private val _batchItems = MutableStateFlow<List<BatchIconItem>>(emptyList())
    val batchItems: StateFlow<List<BatchIconItem>> = _batchItems.asStateFlow()

    private val _batchProcessing = MutableStateFlow(false)
    val batchProcessing: StateFlow<Boolean> = _batchProcessing.asStateFlow()

    private val _batchProgress = MutableStateFlow(0f)
    val batchProgress: StateFlow<Float> = _batchProgress.asStateFlow()

    private val _batchExporting = MutableStateFlow(false)
    val batchExporting: StateFlow<Boolean> = _batchExporting.asStateFlow()

    // Launcher preview & collection
    private val _launcherState = MutableStateFlow(LauncherPreviewState())
    val launcherState: StateFlow<LauncherPreviewState> = _launcherState.asStateFlow()

    val savedIcons: StateFlow<List<SavedIconEntity>> = repository.allIcons
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private var batchIdSeq = 1L

    init {
        viewModelScope.launch {
            runCatching { repository.seedStarterPackIfEmpty() }
                .onFailure { Log.e(TAG, "Failed to seed starter icons", it) }
        }
        loadSampleReference()
        refreshStudioPreview()
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    // --- Reference image & offline palette extraction ---
    private fun loadSampleReference() {
        viewModelScope.launch {
            runCatching {
                val sample = BitmapUtils.decodeDrawable(appContext, R.drawable.sample_leather_pack, 768)
                _referenceBitmap.value = sample
                _referenceIsSample.value = true
                _extractedPalette.value = PaletteExtractor.extractPaletteHexes(sample, 8)
            }.onFailure { Log.e(TAG, "Failed to load sample reference", it) }
        }
    }

    fun setReferenceImage(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val bmp = BitmapUtils.decodeUri(appContext, uri, 768)
                val palette = PaletteExtractor.extractPaletteHexes(bmp, 8)
                bmp to palette
            }.onSuccess { (bmp, palette) ->
                _referenceBitmap.value = bmp
                _referenceIsSample.value = false
                _extractedPalette.value = palette
                palette.firstOrNull()?.let { firstHex ->
                    updateStudioConfig {
                        it.copy(
                            bgPrimaryHex = firstHex,
                            bgSecondaryHex = PaletteExtractor.darkenHex(firstHex, 0.72f)
                        )
                    }
                }
                emitMessage("پالت رنگی عکس مرجع به‌صورت آفلاین استخراج شد.")
            }.onFailure { err ->
                Log.e(TAG, "Reference decode failed", err)
                emitMessage("خواندن عکس مرجع ناموفق بود.")
            }
        }
    }

    fun resetReferenceToSample() {
        loadSampleReference()
        emitMessage("نمونه چرم دوخت‌دار پیش‌فرض بازگردانی شد.")
    }

    // --- Studio actions ---
    fun updateStudioConfig(transform: (StudioConfig) -> StudioConfig) {
        _studioConfig.update(transform)
        refreshStudioPreview()
        rerenderBatchPreviews()
    }

    fun applyExtractedColor(hex: String) {
        updateStudioConfig {
            it.copy(
                bgPrimaryHex = hex,
                bgSecondaryHex = PaletteExtractor.darkenHex(hex, 0.72f)
            )
        }
    }

    fun setStudioRawLogo(uri: Uri) {
        viewModelScope.launch {
            runCatching { BitmapUtils.decodeUri(appContext, uri, 768) }
                .onSuccess { bmp ->
                    _studioRawLogo.value = bmp
                    refreshStudioPreview()
                    emitMessage("لوگو با دوربری خودکار روی قالب چرمی قرار گرفت.")
                }
                .onFailure {
                    emitMessage("خطا در خواندن فایل لوگو.")
                }
        }
    }

    fun clearStudioRawLogo() {
        _studioRawLogo.value = null
        refreshStudioPreview()
    }

    fun openSavedIconInStudio(icon: SavedIconEntity) {
        viewModelScope.launch {
            val bmp = BitmapUtils.decodeFile(icon.filePath) ?: run {
                emitMessage("فایل آیکون یافت نشد.")
                return@launch
            }
            _studioRawLogo.value = bmp
            _studioConfig.update {
                it.copy(
                    appName = icon.appName,
                    shape = IconShape.fromKey(icon.shapeKey),
                    autoRemoveLogoBg = false
                )
            }
            refreshStudioPreview()
            _currentTab.value = AppTab.STUDIO
        }
    }

    private fun refreshStudioPreview() {
        val cfg = _studioConfig.value
        val logo = _studioRawLogo.value
        viewModelScope.launch(Dispatchers.Default) {
            val rendered = IconRenderer.renderStudioIcon(
                config = cfg,
                rawLogoBitmap = logo,
                size = 512,
                includeSafeZoneOverlay = cfg.showSafeZoneGuide
            )
            _studioPreviewBitmap.value = rendered
        }
    }

    // Export clean 512x512 PNG without safe-zone overlay
    private suspend fun renderCleanExportBitmap(): Bitmap = withContext(Dispatchers.Default) {
        IconRenderer.renderStudioIcon(
            config = _studioConfig.value,
            rawLogoBitmap = _studioRawLogo.value,
            size = 512,
            includeSafeZoneOverlay = false
        )
    }

    // --- Batch converter actions ---
    fun addBatchLogos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val cfg = _studioConfig.value
            val currentCount = _batchItems.value.size
            val newItems = mutableListOf<BatchIconItem>()
            withContext(Dispatchers.IO) {
                uris.take(12).forEachIndexed { idx, uri ->
                    runCatching {
                        val bmp = BitmapUtils.decodeUri(appContext, uri, 640)
                        val preview = IconRenderer.renderStudioIcon(
                            config = cfg,
                            rawLogoBitmap = bmp,
                            size = 256,
                            includeSafeZoneOverlay = false
                        )
                        newItems.add(
                            BatchIconItem(
                                id = batchIdSeq++,
                                appName = "اپ ${currentCount + idx + 1}",
                                rawBitmap = bmp,
                                previewBitmap = preview
                            )
                        )
                    }.onFailure { Log.e(TAG, "Batch decode failed for $uri", it) }
                }
            }
            if (newItems.isNotEmpty()) {
                _batchItems.update { it + newItems }
                emitMessage("${newItems.size} لوگو با سبک قفل‌شده آماده تبدیل شد.")
            } else {
                emitMessage("خواندن تصاویر انتخابی ناموفق بود.")
            }
        }
    }

    fun updateBatchItemName(id: Long, newName: String) {
        _batchItems.update { list ->
            list.map { if (it.id == id) it.copy(appName = newName) else it }
        }
    }

    fun removeBatchItem(id: Long) {
        _batchItems.update { list -> list.filterNot { it.id == id } }
    }

    fun clearBatchQueue() {
        _batchItems.value = emptyList()
        _batchProgress.value = 0f
    }

    private fun rerenderBatchPreviews() {
        val current = _batchItems.value
        if (current.isEmpty()) return
        val cfg = _studioConfig.value
        viewModelScope.launch(Dispatchers.Default) {
            val updated = current.map { item ->
                item.copy(
                    previewBitmap = IconRenderer.renderStudioIcon(
                        config = cfg,
                        rawLogoBitmap = item.rawBitmap,
                        size = 256,
                        includeSafeZoneOverlay = false
                    )
                )
            }
            _batchItems.value = updated
        }
    }

    fun runBatchConvertAndExport(alsoExportGallery: Boolean) {
        val items = _batchItems.value
        if (items.isEmpty() || _batchProcessing.value) return
        val cfg = _studioConfig.value
        viewModelScope.launch {
            _batchProcessing.value = true
            _batchProgress.value = 0f
            var savedCount = 0
            try {
                items.forEachIndexed { idx, item ->
                    val finalBmp = withContext(Dispatchers.Default) {
                        IconRenderer.renderStudioIcon(
                            config = cfg,
                            rawLogoBitmap = item.rawBitmap,
                            size = 512,
                            includeSafeZoneOverlay = false
                        )
                    }
                    repository.saveIconToCollection(
                        bitmap = finalBmp,
                        appName = item.appName,
                        symbolHint = "تبدیل دسته‌ای لوگو",
                        shape = cfg.shape,
                        sourceType = "LOGO",
                        bgColorHex = cfg.bgPrimaryHex
                    )
                    if (alsoExportGallery) {
                        repository.exportPngToGallery(finalBmp, item.appName)
                    }
                    savedCount++
                    _batchProgress.value = (idx + 1).toFloat() / items.size.toFloat()
                }
                _batchItems.value = emptyList()
                emitMessage(
                    if (alsoExportGallery) "$savedCount آیکون در کلکسیون و گالری (Pictures/IconPro) ذخیره شد."
                    else "$savedCount آیکون به کلکسیون اضافه شد."
                )
            } catch (e: Exception) {
                Log.e(TAG, "Batch conversion failed", e)
                emitMessage("خطا در تبدیل دسته‌ای: ${e.localizedMessage ?: "نامشخص"}")
            } finally {
                _batchProcessing.value = false
                _batchProgress.value = 0f
            }
        }
    }

    // --- Save / Export / Share ---
    fun saveStudioToCollection(alsoExportGallery: Boolean) {
        val cfg = _studioConfig.value
        val source = if (_studioRawLogo.value != null) "LOGO" else "STUDIO"
        viewModelScope.launch {
            runCatching {
                val cleanBmp = renderCleanExportBitmap()
                repository.saveIconToCollection(
                    bitmap = cleanBmp,
                    appName = cfg.appName,
                    symbolHint = if (source == "LOGO") "لوگوی تبدیل‌شده" else cfg.glyph.labelFa,
                    shape = cfg.shape,
                    sourceType = source,
                    bgColorHex = cfg.bgPrimaryHex
                )
                if (alsoExportGallery) {
                    repository.exportPngToGallery(cleanBmp, cfg.appName).getOrThrow()
                }
            }.onSuccess {
                emitMessage(
                    if (alsoExportGallery) "ذخیره شد در کلکسیون و گالری (Pictures/IconPro)"
                    else "آیکون «${cfg.appName}» به کلکسیون اضافه شد."
                )
            }.onFailure {
                emitMessage("ذخیره آیکون ناموفق بود.")
            }
        }
    }

    fun exportAllCollectionToGallery() {
        val all = savedIcons.value
        if (all.isEmpty() || _batchExporting.value) return
        viewModelScope.launch {
            _batchExporting.value = true
            runCatching { repository.exportAllIconsToGallery(all) }
                .onSuccess { count ->
                    emitMessage("$count آیکون در پوشه Pictures/IconPro گالری ذخیره شد.")
                }
                .onFailure {
                    emitMessage("خطا در ذخیره دسته‌ای گالری.")
                }
            _batchExporting.value = false
        }
    }

    fun exportBitmapToGallery(bitmap: Bitmap, name: String) {
        viewModelScope.launch {
            repository.exportPngToGallery(bitmap, name)
                .onSuccess { emitMessage("فایل PNG شفاف در گالری ذخیره شد (Pictures/IconPro)") }
                .onFailure { err ->
                    Log.e(TAG, "Gallery export failed", err)
                    emitMessage("خطا در ذخیره گالری: ${err.localizedMessage ?: "نامشخص"}")
                }
        }
    }

    fun shareStudioIcon(onIntentReady: (Intent) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val cleanBmp = renderCleanExportBitmap()
                repository.createShareIntent(cleanBmp, _studioConfig.value.appName)
            }.onSuccess(onIntentReady)
                .onFailure { emitMessage("آماده‌سازی فایل اشتراک‌گذاری ناموفق بود.") }
        }
    }

    fun shareBitmap(bitmap: Bitmap, name: String, onIntentReady: (Intent) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.createShareIntent(bitmap, name) }
                .onSuccess(onIntentReady)
                .onFailure { emitMessage("آماده‌سازی فایل اشتراک‌گذاری ناموفق بود.") }
        }
    }

    fun deleteIcon(icon: SavedIconEntity) {
        viewModelScope.launch {
            repository.deleteIcon(icon)
            emitMessage("آیکون «${icon.appName}» حذف شد.")
        }
    }

    fun togglePreviewVisibility(icon: SavedIconEntity) {
        viewModelScope.launch {
            repository.togglePreviewVisibility(icon)
        }
    }

    fun updateLauncherState(transform: (LauncherPreviewState) -> LauncherPreviewState) {
        _launcherState.update(transform)
    }

    private fun emitMessage(message: String) {
        _events.tryEmit(message)
    }
}
