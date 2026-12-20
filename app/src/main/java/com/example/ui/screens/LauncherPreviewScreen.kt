package com.example.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SavedIconEntity
import com.example.ui.LauncherPreviewState
import java.io.File

private data class WallpaperOption(
    val labelFa: String,
    val colors: List<Color>,
    val isDark: Boolean,
    val useAsset: Boolean = false
)

private val BuiltInWallpapers = listOf(
    WallpaperOption("کتان تیره", listOf(Color(0xFF1F1D1B), Color(0xFF121110)), true, useAsset = true),
    WallpaperOption("شب سرمه‌ای", listOf(Color(0xFF0E1D34), Color(0xFF060B15)), true),
    WallpaperOption("جنگل تاریک", listOf(Color(0xFF15291C), Color(0xFF0A140D)), true),
    WallpaperOption("اسپرسو گرم", listOf(Color(0xFF352419), Color(0xFF18100B)), true),
    WallpaperOption("کاغذ کرم", listOf(Color(0xFFECE6DC), Color(0xFFD8D0C2)), false)
)

@Composable
fun LauncherPreviewScreen(
    icons: List<SavedIconEntity>,
    state: LauncherPreviewState,
    onUpdateState: ((LauncherPreviewState) -> LauncherPreviewState) -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) onUpdateState { it.copy(customWallpaperUri = uri) }
    }

    val visibleIcons = icons.filter { it.isInPreview }
    val gridIcons = visibleIcons.take(12)
    val dockIcons = visibleIcons.take(4)
    val selectedWallpaper = BuiltInWallpapers.getOrElse(state.wallpaperIndex) { BuiltInWallpapers[0] }
    val labelColor = if (state.customWallpaperUri != null || selectedWallpaper.isDark) {
        Color(0xFFF6EFE2)
    } else {
        Color(0xFF23201C)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Smart Launcher Interactive Mockup Frame
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(470.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(32.dp))
                ) {
                    // Wallpaper Background
                    when {
                        state.customWallpaperUri != null -> {
                            AsyncImage(
                                model = state.customWallpaperUri,
                                contentDescription = "والپیپر انتخابی کاربر",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        selectedWallpaper.useAsset -> {
                            Image(
                                painter = painterResource(id = R.drawable.wallpaper_smart_dark_1797750051724),
                                contentDescription = "والپیپر کتان تیره",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(selectedWallpaper.colors))
                            )
                        }
                    }

                    // Slight readability scrim
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = if (selectedWallpaper.isDark) 0.14f else 0.02f))
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Smart Launcher Minimal Clock Widget
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "۰۹:۴۱",
                                style = MaterialTheme.typography.displaySmall,
                                color = labelColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "پیش‌نمایش چیدمان Smart Launcher",
                                style = MaterialTheme.typography.labelSmall,
                                color = labelColor.copy(alpha = 0.78f)
                            )
                        }

                        // Aligned Home Icon Grid
                        val rows = gridIcons.chunked(state.columns)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (gridIcons.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "هنوز آیکونی برای نمایش در لانچر انتخاب نشده است",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = labelColor.copy(alpha = 0.8f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                rows.forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        rowItems.forEach { iconEntity ->
                                            LauncherIconTile(
                                                icon = iconEntity,
                                                scale = state.iconScale,
                                                showLabel = state.showLabels,
                                                labelColor = labelColor,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(state.columns - rowItems.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        // Translucent Smart Launcher Bottom Dock
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = Color.Black.copy(alpha = if (selectedWallpaper.isDark) 0.28f else 0.12f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                dockIcons.forEach { dockItem ->
                                    AsyncImage(
                                        model = File(dockItem.filePath),
                                        contentDescription = dockItem.appName,
                                        modifier = Modifier
                                            .size((48f * state.iconScale.coerceAtLeast(0.7f)).dp)
                                            .aspectRatio(1f),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Wallpaper & Grid Controls
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("والپیپر آزمایشی", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(BuiltInWallpapers.size) { idx ->
                                val wp = BuiltInWallpapers[idx]
                                val selected = state.customWallpaperUri == null && state.wallpaperIndex == idx
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Brush.verticalGradient(wp.colors))
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                onUpdateState {
                                                    it.copy(wallpaperIndex = idx, customWallpaperUri = null)
                                                }
                                            }
                                    )
                                    Text(
                                        text = wp.labelFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            item {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Surface(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                wallpaperPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        shape = CircleShape
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                                contentDescription = "انتخاب والپیپر از گالری",
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "گالری",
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
                            Text("ستون‌های شبکه آیکون", style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(3, 4, 5).forEach { col ->
                                    val sel = state.columns == col
                                    Surface(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onUpdateState { it.copy(columns = col) } },
                                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("$col", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("مقیاس آیکون‌ها", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${(state.iconScale * 100).toInt()}٪", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = state.iconScale,
                                onValueChange = { s -> onUpdateState { it.copy(iconScale = s) } },
                                valueRange = 0.65f..1.05f
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("نمایش نام برنامه‌ها", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = state.showLabels,
                                onCheckedChange = { checked -> onUpdateState { it.copy(showLabels = checked) } }
                            )
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = onOpenGuide,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("smart_launcher_guide_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("راهنمای اعمال در Smart Launcher", style = MaterialTheme.typography.labelLarge)
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun LauncherIconTile(
    icon: SavedIconEntity,
    scale: Float,
    showLabel: Boolean,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AsyncImage(
            model = File(icon.filePath),
            contentDescription = icon.appName,
            modifier = Modifier
                .size((58f * scale).dp)
                .aspectRatio(1f),
            contentScale = ContentScale.Fit
        )
        if (showLabel) {
            Text(
                text = icon.appName,
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
