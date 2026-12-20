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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import com.example.ui.components.ShapeSelectorRow
import com.example.ui.components.TransparencyCheckerboard

@Composable
fun StudioScreen(
    config: StudioConfig,
    previewBitmap: Bitmap?,
    hasRawLogo: Boolean,
    hasAiOverlay: Boolean,
    onUpdateConfig: ((StudioConfig) -> StudioConfig) -> Unit,
    onPickRawLogo: (Uri) -> Unit,
    onClearCustomLayers: () -> Unit,
    onSaveToCollectionAndGallery: (Boolean) -> Unit,
    onShare: (Bitmap, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by rememberSaveable { mutableIntStateOf(0) }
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
            // Live Tactile Preview Stage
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
                                text = "استودیوی آفلاین ۵۱۲×۵۱۲",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (hasRawLogo || hasAiOverlay) {
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onClearCustomLayers),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Clear,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = if (hasAiOverlay) "بازگشت به قالب دستی" else "حذف لوگو",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(196.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            TransparencyCheckerboard(modifier = Modifier.fillMaxSize())
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap.asImageBitmap(),
                                    contentDescription = "پیش‌نمایش زنده آیکون دستی",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(6.dp),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                EmptyStageArt()
                            }
                        }

                        OutlinedTextField(
                            value = config.appName,
                            onValueChange = { name -> onUpdateConfig { it.copy(appName = name) } },
                            label = { Text("نام آیکون برای ذخیره") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("studio_app_name_input")
                        )
                    }
                }
            }

            // Segmented Controls for clean low-clutter editing
            item {
                val tabs = listOf("قاب و بافت", "رنگ زمینه", "نماد و لوگو")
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

            // Active Control Panel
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
                                Text("شکل قاب آیکون", style = MaterialTheme.typography.titleSmall)
                                ShapeSelectorRow(
                                    selectedShape = config.shape,
                                    onSelect = { s -> onUpdateConfig { it.copy(shape = s) } }
                                )

                                if (!hasAiOverlay) {
                                    Text("جنس و بافت سطح", style = MaterialTheme.typography.titleSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        IconTexture.entries.forEach { tex ->
                                            val sel = config.texture == tex
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { onUpdateConfig { it.copy(texture = tex) } },
                                                color = if (sel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = tex.labelFa,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (sel) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("دوخت حاشیه برجسته (مثل نمونه مرجع)", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = config.showStitchedSeam,
                                            onCheckedChange = { checked -> onUpdateConfig { it.copy(showStitchedSeam = checked) } }
                                        )
                                    }

                                    StudioSliderRow(
                                        label = "عمق برجستگی و سایه",
                                        value = config.bevelIntensity,
                                        valueRange = 0f..1f,
                                        percentText = "${(config.bevelIntensity * 100).toInt()}٪",
                                        onValueChange = { v -> onUpdateConfig { it.copy(bevelIntensity = v) } }
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("حذف خودکار پس‌زمینه ساده AI", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = config.autoRemoveAiBg,
                                            onCheckedChange = { checked -> onUpdateConfig { it.copy(autoRemoveAiBg = checked) } }
                                        )
                                    }
                                }

                                StudioSliderRow(
                                    label = "فاصله امن از لبه (Smart Launcher)",
                                    value = config.tilePaddingFraction,
                                    valueRange = 0.02f..0.20f,
                                    percentText = "${(config.tilePaddingFraction * 100).toInt()}٪",
                                    onValueChange = { v -> onUpdateConfig { it.copy(tilePaddingFraction = v) } }
                                )
                            }

                            1 -> {
                                Text("پالت کلاسیک چرم و گرادیان", style = MaterialTheme.typography.titleSmall)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(LeatherPalettePresets) { preset ->
                                        val selected = config.bgPrimaryHex == preset.primaryHex
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(RoundedCornerShape(16.dp))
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
                                                        shape = RoundedCornerShape(16.dp)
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

                                Text("رنگ نماد داخلی", style = MaterialTheme.typography.titleSmall)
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
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("نقطه رنگی تأکید (مثل لنز یا تقویم)", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = config.accentDotEnabled,
                                        onCheckedChange = { checked -> onUpdateConfig { it.copy(accentDotEnabled = checked) } }
                                    )
                                }
                            }

                            else -> {
                                OutlinedButton(
                                    onClick = {
                                        logoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("studio_upload_logo_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(imageVector = Icons.Rounded.UploadFile, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("آپلود لوگوی خام (برای اپ‌های خاص/ایرانی)")
                                }

                                if (hasRawLogo) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RawLogoRenderMode.entries.forEach { mode ->
                                            val sel = config.rawLogoMode == mode
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { onUpdateConfig { it.copy(rawLogoMode = mode) } },
                                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = mode.labelFa,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                StudioSliderRow(
                                    label = "اندازه نماد داخلی",
                                    value = config.symbolScale,
                                    valueRange = 0.36f..0.74f,
                                    percentText = "${(config.symbolScale * 100).toInt()}٪",
                                    onValueChange = { v -> onUpdateConfig { it.copy(symbolScale = v) } }
                                )

                                Text("انتخاب نماد آماده:", style = MaterialTheme.typography.titleSmall)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(BuiltInGlyph.entries) { glyph ->
                                        val selected = !hasRawLogo && !hasAiOverlay && config.glyph == glyph
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    onClearCustomLayers()
                                                    onUpdateConfig {
                                                        it.copy(
                                                            glyph = glyph,
                                                            appName = if (it.appName == "آیکون جدید") glyph.labelFa else it.appName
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

            // Export / Save Buttons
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
                        Icon(imageVector = Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ذخیره در گالری و پک", style = MaterialTheme.typography.labelLarge)
                    }
                    FilledTonalButton(
                        onClick = { onSaveToCollectionAndGallery(false) },
                        modifier = Modifier
                            .weight(0.9f)
                            .height(52.dp)
                            .testTag("studio_save_collection_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(imageVector = Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("کلکسیون", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            if (previewBitmap != null) onShare(previewBitmap, config.appName)
                        },
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(imageVector = Icons.Rounded.Share, contentDescription = "اشتراک‌گذاری آیکون", modifier = Modifier.size(18.dp))
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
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
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(percentText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange)
    }
}
