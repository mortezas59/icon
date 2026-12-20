package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.BuiltInGlyph
import com.example.engine.IconTexture
import com.example.engine.LeatherPalettePresets
import com.example.engine.RawLogoRenderMode
import com.example.engine.StudioConfig
import com.example.engine.SymbolColorSwatches
import com.example.ui.components.EmptyStageArt
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShapeSelectorRow
import com.example.ui.components.TransparencyCheckerboard

@Composable
fun StudioScreen(
    referenceBitmap: Bitmap?,
    referenceIsSample: Boolean,
    extractedPalette: List<String>,
    config: StudioConfig,
    previewBitmap: Bitmap?,
    hasRawLogo: Boolean,
    onPickReference: (Uri) -> Unit,
    onResetReference: () -> Unit,
    onApplyExtractedColor: (String) -> Unit,
    onUpdateConfig: ((StudioConfig) -> StudioConfig) -> Unit,
    onPickRawLogo: (Uri) -> Unit,
    onClearRawLogo: () -> Unit,
    onSaveToCollectionAndGallery: (Boolean) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by rememberSaveable { mutableIntStateOf(0) }

    val refPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickReference(uri) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickRawLogo(uri) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Live 512x512 Tactile Preview Stage with Safe Zone Guide Toggle
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "آفلاین • PNG شفاف ۵۱۲×۵۱۲",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onUpdateConfig { it.copy(showSafeZoneGuide = !it.showSafeZoneGuide) }
                                    }
                                    .testTag("toggle_safe_zone_button"),
                                color = if (config.showSafeZoneGuide) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (config.showSafeZoneGuide) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.CropFree, null, modifier = Modifier.size(16.dp))
                                    Text("ناحیه امن", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(204.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            TransparencyCheckerboard(modifier = Modifier.fillMaxSize())
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap.asImageBitmap(),
                                    contentDescription = "پیش‌نمایش زنده آیکون",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                EmptyStageArt()
                            }
                        }

                        if (hasRawLogo) {
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onClearRawLogo),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Clear, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                    Text(
                                        "حذف لوگوی آپلودشده و بازگشت به نماد آماده",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = config.appName,
                            onValueChange = { name -> onUpdateConfig { it.copy(appName = name) } },
                            label = { Text("نام اپلیکیشن") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("studio_app_name_input")
                        )
                    }
                }
            }

            // 2. Reference Photo & Offline Extracted Color Palette Strip
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                    .clickable {
                                        refPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("pick_reference_image"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (referenceBitmap != null) {
                                    Image(
                                        bitmap = referenceBitmap.asImageBitmap(),
                                        contentDescription = "عکس مرجع برای استخراج پالت رنگی",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(Icons.Rounded.AddPhotoAlternate, "انتخاب عکس مرجع")
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (referenceIsSample) "پالت استخراج‌شده از نمونه چرم شما" else "پالت استخراج‌شده از عکس مرجع",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "برای انتخاب عکس جدید، روی تصویر بزنید",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!referenceIsSample) {
                                IconButton(onClick = onResetReference) {
                                    Icon(Icons.Rounded.Refresh, "بازگشت به نمونه پیش‌فرض")
                                }
                            }
                        }

                        if (extractedPalette.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(extractedPalette) { hex ->
                                    val colorVal = runCatching { Color(android.graphics.Color.parseColor(hex)) }
                                        .getOrElse { MaterialTheme.colorScheme.primary }
                                    val selected = config.bgPrimaryHex.equals(hex, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(colorVal)
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                shape = CircleShape
                                            )
                                            .clickable { onApplyExtractedColor(hex) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Compact Tabbed Controls
            item {
                val tabs = listOf("قاب و بافت", "رنگ و نور", "لوگو و نماد")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val selected = activeSection == idx
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeSection = idx },
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // 4. Active Control Panel
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (activeSection) {
                            0 -> {
                                SectionHeader("شکل قاب (هماهنگ با Smart Launcher)")
                                ShapeSelectorRow(
                                    selectedShape = config.shape,
                                    onSelect = { s -> onUpdateConfig { it.copy(shape = s) } }
                                )

                                SectionHeader("جنس و بافت سطح")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(IconTexture.entries) { tex ->
                                        val sel = config.texture == tex
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onUpdateConfig { it.copy(texture = tex) } },
                                            color = if (sel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 14.dp)
                                            ) {
                                                Text(
                                                    text = tex.labelFa,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (sel) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }

                                ToggleRow(
                                    label = "دوخت نخ‌دوزی برجسته حاشیه",
                                    checked = config.showStitchedSeam,
                                    onCheckedChange = { c -> onUpdateConfig { it.copy(showStitchedSeam = c) } }
                                )

                                ToggleRow(
                                    label = "نوار رنگی بالای قاب (مثل تقویم قرمز)",
                                    checked = config.topBandEnabled,
                                    onCheckedChange = { c -> onUpdateConfig { it.copy(topBandEnabled = c) } }
                                )

                                StudioSliderRow(
                                    label = "عمق برجستگی بالشتکی و سایه",
                                    value = config.bevelIntensity,
                                    valueRange = 0f..1f,
                                    percentText = "${(config.bevelIntensity * 100).toInt()}٪",
                                    onValueChange = { v -> onUpdateConfig { it.copy(bevelIntensity = v) } }
                                )

                                StudioSliderRow(
                                    label = "حاشیه امن Smart Launcher (پیشنهادی: ۱۱٪ تا ۱۴٪)",
                                    value = config.tilePaddingFraction,
                                    valueRange = 0.04f..0.20f,
                                    percentText = "${(config.tilePaddingFraction * 100).toInt()}٪",
                                    onValueChange = { v -> onUpdateConfig { it.copy(tilePaddingFraction = v) } }
                                )
                            }

                            1 -> {
                                SectionHeader("پالت کلاسیک چرم دوخت‌دار")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(LeatherPalettePresets) { preset ->
                                        val selected = config.bgPrimaryHex == preset.primaryHex
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(50.dp)
                                                    .clip(RoundedCornerShape(15.dp))
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(
                                                                preset.primaryColor,
                                                                preset.secondaryColor ?: preset.primaryColor
                                                            )
                                                        )
                                                    )
                                                    .border(
                                                        width = if (selected) 3.dp else 1.dp,
                                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                        shape = RoundedCornerShape(15.dp)
                                                    )
                                                    .clickable {
                                                        onUpdateConfig {
                                                            it.copy(
                                                                bgPrimaryHex = preset.primaryHex,
                                                                bgSecondaryHex = preset.secondaryHex,
                                                                accentColorHex = preset.defaultAccentHex ?: it.accentColorHex
                                                            )
                                                        }
                                                    }
                                            )
                                            Text(
                                                text = preset.labelFa,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                if (config.topBandEnabled) {
                                    SectionHeader("رنگ نوار بالای قاب")
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(LeatherPalettePresets.take(6)) { preset ->
                                            val sel = config.topBandColorHex == preset.primaryHex
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(preset.primaryColor)
                                                    .border(
                                                        width = if (sel) 3.dp else 1.dp,
                                                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                        shape = CircleShape
                                                    )
                                                    .clickable { onUpdateConfig { it.copy(topBandColorHex = preset.primaryHex) } }
                                            )
                                        }
                                    }
                                }

                                SectionHeader("رنگ نماد و لوگو")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(SymbolColorSwatches) { (hex, label) ->
                                        val sel = config.symbolColorHex == hex
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(android.graphics.Color.parseColor(hex)))
                                                    .border(
                                                        width = if (sel) 3.dp else 1.dp,
                                                        color = if (sel) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                                                        shape = CircleShape
                                                    )
                                                    .clickable { onUpdateConfig { it.copy(symbolColorHex = hex) } }
                                            )
                                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }

                                ToggleRow(
                                    label = "نقطه رنگی تأکید (مثل لنز دوربین)",
                                    checked = config.accentDotEnabled,
                                    onCheckedChange = { c -> onUpdateConfig { it.copy(accentDotEnabled = c) } }
                                )
                            }

                            else -> {
                                Button(
                                    onClick = {
                                        logoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("studio_upload_logo_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("آپلود لوگوی خام یا عکس آیکون فعلی اپ")
                                }

                                if (hasRawLogo) {
                                    SectionHeader("جنس برجستگی لوگو")
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(RawLogoRenderMode.entries) { mode ->
                                            val sel = config.rawLogoMode == mode
                                            Surface(
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { onUpdateConfig { it.copy(rawLogoMode = mode) } },
                                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 14.dp)
                                                ) {
                                                    Text(
                                                        mode.labelFa,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    ToggleRow(
                                        label = "دوربری خودکار پس‌زمینه لوگو",
                                        checked = config.autoRemoveLogoBg,
                                        onCheckedChange = { c -> onUpdateConfig { it.copy(autoRemoveLogoBg = c) } }
                                    )

                                    if (config.autoRemoveLogoBg) {
                                        StudioSliderRow(
                                            label = "حساسیت دوربری پس‌زمینه",
                                            value = config.bgRemovalTolerance.toFloat(),
                                            valueRange = 12f..110f,
                                            percentText = "${config.bgRemovalTolerance}",
                                            onValueChange = { v -> onUpdateConfig { it.copy(bgRemovalTolerance = v.toInt()) } }
                                        )
                                    }
                                }

                                StudioSliderRow(
                                    label = "اندازه نماد یا لوگو داخل قاب",
                                    value = config.symbolScale,
                                    valueRange = 0.36f..0.78f,
                                    percentText = "${(config.symbolScale * 100).toInt()}٪",
                                    onValueChange = { v -> onUpdateConfig { it.copy(symbolScale = v) } }
                                )

                                SectionHeader("یا انتخاب از ۲۸ نماد برجسته آماده:")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(BuiltInGlyph.entries) { glyph ->
                                        val selected = !hasRawLogo && config.glyph == glyph
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    onClearRawLogo()
                                                    onUpdateConfig {
                                                        it.copy(
                                                            glyph = glyph,
                                                            appName = glyph.labelFa
                                                        )
                                                    }
                                                },
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                            ) {
                                                Text(glyph.labelFa, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Export / Save Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSaveToCollectionAndGallery(true) },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(52.dp)
                            .testTag("studio_save_export_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ذخیره گالری و پک", style = MaterialTheme.typography.labelLarge)
                    }
                    FilledTonalButton(
                        onClick = { onSaveToCollectionAndGallery(false) },
                        modifier = Modifier
                            .weight(0.9f)
                            .height(52.dp)
                            .testTag("studio_save_collection_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("کلکسیون", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.Share, "اشتراک‌گذاری آیکون", modifier = Modifier.size(18.dp))
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    percentText: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(percentText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange)
    }
}
