package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.IconAiService
import com.example.ai.StyleDna
import com.example.ai.toPersianAiError
import com.example.data.AppDatabase
import com.example.data.IconRepository
import com.example.data.SavedIconEntity
import com.example.engine.IconRenderer
import com.example.engine.IconShape
import com.example.engine.StudioConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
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
    AI_CREATE("ai_create"),
    STUDIO("studio"),
    LAUNCHER("launcher"),
    COLLECTION("collection")
}

sealed interface StyleAnalysisState {
    data object Idle : StyleAnalysisState
    data object Loading : StyleAnalysisState
    data class Success(val dna: StyleDna) : StyleAnalysisState
    data class Error(val message: String) : StyleAnalysisState
}

sealed interface AiGenState {
    data object Idle : AiGenState
    data object Loading : AiGenState
    data class Success(
        val rawBitmap: Bitmap,
        val maskedBitmap: Bitmap,
        val appName: String,
        val symbolHint: String
    ) : AiGenState
    data class Error(val message: String) : AiGenState
}

data class LauncherPreviewState(
    val wallpaperIndex: Int = 0,
    val customWallpaperUri: Uri? = null,
    val columns: Int = 4,
    val iconScale: Float = 0.88f,
    val showLabels: Boolean = true,
    val shapeOverride: IconShape? = null
)

data class AiFormState(
    val referenceBitmap: Bitmap? = null,
    val referenceIsSample: Boolean = true,
    val appName: String = "",
    val symbolHint: String = "",
    val rawLogoBitmap: Bitmap? = null,
    val shape: IconShape = IconShape.SQUIRCLE,
    val selectedBgHex: String? = null, // null = auto harmonize with reference
    val paddingFraction: Float = 0.08f,
    val autoRemoveFlatBg: Boolean = true,
    val showRawComparison: Boolean = false
)

class IconProViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val aiService = IconAiService()
    private val repository = IconRepository(
        context = appContext,
        dao = AppDatabase.getInstance(appContext).savedIconDao()
    )

    private val _currentTab = MutableStateFlow(AppTab.AI_CREATE)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _aiForm = MutableStateFlow(AiFormState())
    val aiForm: StateFlow<AiFormState> = _aiForm.asStateFlow()

    private val _styleState = MutableStateFlow<StyleAnalysisState>(StyleAnalysisState.Idle)
    val styleState: StateFlow<StyleAnalysisState> = _styleState.asStateFlow()

    private val _aiGenState = MutableStateFlow<AiGenState>(AiGenState.Idle)
    val aiGenState: StateFlow<AiGenState> = _aiGenState.asStateFlow()

    private val _studioConfig = MutableStateFlow(StudioConfig())
    val studioConfig: StateFlow<StudioConfig> = _studioConfig.asStateFlow()

    private val _studioRawLogo = MutableStateFlow<Bitmap?>(null)
    val studioRawLogo: StateFlow<Bitmap?> = _studioRawLogo.asStateFlow()

    private val _studioAiOverlay = MutableStateFlow<Bitmap?>(null)
    val studioAiOverlay: StateFlow<Bitmap?> = _studioAiOverlay.asStateFlow()

    private val _studioPreviewBitmap = MutableStateFlow<Bitmap?>(null)
    val studioPreviewBitmap: StateFlow<Bitmap?> = _studioPreviewBitmap.asStateFlow()

    private val _launcherState = MutableStateFlow(LauncherPreviewState())
    val launcherState: StateFlow<LauncherPreviewState> = _launcherState.asStateFlow()

    val savedIcons: StateFlow<List<SavedIconEntity>> = repository.allIcons
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            runCatching { repository.seedStarterPackIfEmpty() }
                .onFailure { Log.e(TAG, "Failed to seed starter icons", it) }
        }
        viewModelScope.launch {
            runCatching {
                val sample = BitmapUtils.decodeDrawable(appContext, R.drawable.sample_leather_pack, 1024)
                _aiForm.update { it.copy(referenceBitmap = sample, referenceIsSample = true) }
            }.onFailure { Log.e(TAG, "Failed to load sample reference", it) }
        }
        refreshStudioPreview()
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    // --- AI Create actions ---
    fun setReferenceImage(uri: Uri) {
        viewModelScope.launch {
            runCatching { BitmapUtils.decodeUri(appContext, uri, 1024) }
                .onSuccess { bmp ->
                    _aiForm.update { it.copy(referenceBitmap = bmp, referenceIsSample = false) }
                    _styleState.value = StyleAnalysisState.Idle
                    emitMessage("عکس مرجع جدید بارگذاری شد.")
                }
                .onFailure { err ->
                    Log.e(TAG, "Reference decode failed", err)
                    emitMessage("خواندن عکس مرجع ناموفق بود.")
                }
        }
    }

    fun resetReferenceToSample() {
        viewModelScope.launch {
            runCatching { BitmapUtils.decodeDrawable(appContext, R.drawable.sample_leather_pack, 1024) }
                .onSuccess { sample ->
                    _aiForm.update { it.copy(referenceBitmap = sample, referenceIsSample = true) }
                    _styleState.value = StyleAnalysisState.Idle
                    emitMessage("نمونه چرم پیش‌فرض انتخاب شد.")
                }
        }
    }

    fun setAiRawLogo(uri: Uri) {
        viewModelScope.launch {
            runCatching { BitmapUtils.decodeUri(appContext, uri, 768) }
                .onSuccess { bmp ->
                    _aiForm.update { it.copy(rawLogoBitmap = bmp) }
                    emitMessage("لوگوی خام برای راهنمایی مدل اضافه شد.")
                }
                .onFailure { err ->
                    Log.e(TAG, "Raw logo decode failed", err)
                    emitMessage("خواندن لوگوی خام ناموفق بود.")
                }
        }
    }

    fun clearAiRawLogo() {
        _aiForm.update { it.copy(rawLogoBitmap = null) }
    }

    fun updateAiAppName(name: String) {
        _aiForm.update { it.copy(appName = name) }
    }

    fun updateAiSymbolHint(hint: String) {
        _aiForm.update { it.copy(symbolHint = hint) }
    }

    fun updateAiShape(shape: IconShape) {
        _aiForm.update { it.copy(shape = shape) }
        remaskCurrentAiResult()
    }

    fun updateAiBgHex(hex: String?) {
        _aiForm.update { it.copy(selectedBgHex = hex) }
    }

    fun updateAiPadding(padding: Float) {
        _aiForm.update { it.copy(paddingFraction = padding) }
        remaskCurrentAiResult()
    }

    fun updateAiAutoRemoveBg(enabled: Boolean) {
        _aiForm.update { it.copy(autoRemoveFlatBg = enabled) }
        remaskCurrentAiResult()
    }

    fun toggleRawComparison() {
        _aiForm.update { it.copy(showRawComparison = !it.showRawComparison) }
    }

    private fun remaskCurrentAiResult() {
        val current = _aiGenState.value as? AiGenState.Success ?: return
        val form = _aiForm.value
        viewModelScope.launch(Dispatchers.Default) {
            val masked = IconRenderer.maskAndExportAiIcon(
                rawAiBitmap = current.rawBitmap,
                shape = form.shape,
                paddingFraction = form.paddingFraction,
                autoRemoveFlatBg = form.autoRemoveFlatBg
            )
            _aiGenState.value = current.copy(maskedBitmap = masked)
        }
    }

    fun analyzeReferenceStyle() {
        val ref = _aiForm.value.referenceBitmap ?: run {
            emitMessage("ابتدا یک عکس مرجع انتخاب کنید.")
            return
        }
        viewModelScope.launch {
            _styleState.value = StyleAnalysisState.Loading
            try {
                val dna = aiService.analyzeReferenceStyle(ref)
                _styleState.value = StyleAnalysisState.Success(dna)
                emitMessage("سبک مرجع با موفقیت استخراج شد.")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Style analysis timed out", e)
                _styleState.value = StyleAnalysisState.Error("زمان تحلیل سبک به پایان رسید. دوباره تلاش کنید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Style analysis failed", e)
                _styleState.value = StyleAnalysisState.Error(e.toPersianAiError())
            }
        }
    }

    fun generateAiIcon() {
        val form = _aiForm.value
        val ref = form.referenceBitmap
        if (ref == null) {
            _aiGenState.value = AiGenState.Error("لطفاً ابتدا یک عکس مرجع انتخاب کنید.")
            return
        }
        if (form.appName.isBlank()) {
            _aiGenState.value = AiGenState.Error("لطفاً نام اپلیکیشن مورد نظر را بنویسید.")
            return
        }

        val dna = (_styleState.value as? StyleAnalysisState.Success)?.dna
        viewModelScope.launch {
            _aiGenState.value = AiGenState.Loading
            try {
                val rawBmp = aiService.generateCustomIcon(
                    referenceBitmap = ref,
                    appName = form.appName.trim(),
                    symbolHint = form.symbolHint.trim().ifBlank { null },
                    rawLogoBitmap = form.rawLogoBitmap,
                    shape = form.shape,
                    targetBgHex = form.selectedBgHex,
                    styleDna = dna
                )
                val masked = withContext(Dispatchers.Default) {
                    IconRenderer.maskAndExportAiIcon(
                        rawAiBitmap = rawBmp,
                        shape = form.shape,
                        paddingFraction = form.paddingFraction,
                        autoRemoveFlatBg = form.autoRemoveFlatBg
                    )
                }
                _aiGenState.value = AiGenState.Success(
                    rawBitmap = rawBmp,
                    maskedBitmap = masked,
                    appName = form.appName.trim(),
                    symbolHint = form.symbolHint.trim()
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI image gen timed out", e)
                _aiGenState.value = AiGenState.Error("زمان ساخت آیکون تمام شد (۶۰ ثانیه). لطفاً دوباره امتحان کنید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI image gen failed", e)
                _aiGenState.value = AiGenState.Error(e.toPersianAiError())
            }
        }
    }

    fun openAiResultInStudio() {
        val result = _aiGenState.value as? AiGenState.Success ?: return
        _studioAiOverlay.value = result.rawBitmap
        _studioRawLogo.value = null
        _studioConfig.update {
            it.copy(
                appName = result.appName,
                shape = _aiForm.value.shape,
                tilePaddingFraction = _aiForm.value.paddingFraction,
                autoRemoveAiBg = _aiForm.value.autoRemoveFlatBg
            )
        }
        refreshStudioPreview()
        _currentTab.value = AppTab.STUDIO
    }

    // --- Studio actions ---
    fun updateStudioConfig(transform: (StudioConfig) -> StudioConfig) {
        _studioConfig.update(transform)
        refreshStudioPreview()
    }

    fun setStudioRawLogo(uri: Uri) {
        viewModelScope.launch {
            runCatching { BitmapUtils.decodeUri(appContext, uri, 768) }
                .onSuccess { bmp ->
                    _studioRawLogo.value = bmp
                    _studioAiOverlay.value = null
                    refreshStudioPreview()
                    emitMessage("لوگوی خام روی قالب چرمی قرار گرفت.")
                }
                .onFailure {
                    emitMessage("خطا در خواندن فایل لوگو.")
                }
        }
    }

    fun clearStudioCustomLayers() {
        _studioRawLogo.value = null
        _studioAiOverlay.value = null
        refreshStudioPreview()
    }

    fun openSavedIconInStudio(icon: SavedIconEntity) {
        viewModelScope.launch {
            val bmp = BitmapUtils.decodeFile(icon.filePath) ?: run {
                emitMessage("فایل آیکون یافت نشد.")
                return@launch
            }
            _studioAiOverlay.value = bmp
            _studioRawLogo.value = null
            _studioConfig.update {
                it.copy(
                    appName = icon.appName,
                    shape = IconShape.fromKey(icon.shapeKey),
                    tilePaddingFraction = 0.04f,
                    autoRemoveAiBg = false
                )
            }
            refreshStudioPreview()
            _currentTab.value = AppTab.STUDIO
        }
    }

    private fun refreshStudioPreview() {
        val cfg = _studioConfig.value
        val logo = _studioRawLogo.value
        val ai = _studioAiOverlay.value
        viewModelScope.launch(Dispatchers.Default) {
            val rendered = IconRenderer.renderStudioIcon(
                config = cfg,
                rawLogoBitmap = logo,
                aiOverlayBitmap = ai,
                size = 512
            )
            _studioPreviewBitmap.value = rendered
        }
    }

    // --- Save / Export / Share ---
    fun saveAiResultToCollection() {
        val res = _aiGenState.value as? AiGenState.Success ?: return
        viewModelScope.launch {
            runCatching {
                repository.saveIconToCollection(
                    bitmap = res.maskedBitmap,
                    appName = res.appName,
                    symbolHint = res.symbolHint,
                    shape = _aiForm.value.shape,
                    sourceType = "AI",
                    bgColorHex = _aiForm.value.selectedBgHex ?: "#22211F"
                )
            }.onSuccess {
                emitMessage("آیکون «${res.appName}» به کلکسیون و پیش‌نمایش اضافه شد.")
            }.onFailure {
                emitMessage("ذخیره در کلکسیون ناموفق بود.")
            }
        }
    }

    fun saveStudioToCollection(alsoExportGallery: Boolean) {
        val bmp = _studioPreviewBitmap.value ?: return
        val cfg = _studioConfig.value
        val source = if (_studioAiOverlay.value != null) "AI" else "STUDIO"
        viewModelScope.launch {
            runCatching {
                repository.saveIconToCollection(
                    bitmap = bmp,
                    appName = cfg.appName,
                    symbolHint = cfg.glyph.labelFa,
                    shape = cfg.shape,
                    sourceType = source,
                    bgColorHex = cfg.bgPrimaryHex
                )
                if (alsoExportGallery) {
                    repository.exportPngToGallery(bmp, cfg.appName).getOrThrow()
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

    // --- Launcher Preview actions ---
    fun updateLauncherState(transform: (LauncherPreviewState) -> LauncherPreviewState) {
        _launcherState.update(transform)
    }

    private fun emitMessage(message: String) {
        _events.tryEmit(message)
    }
}
