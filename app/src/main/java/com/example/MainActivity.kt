package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppTab
import com.example.ui.IconProViewModel
import com.example.ui.components.AboutAppSheet
import com.example.ui.components.CreatorHeaderChip
import com.example.ui.components.SmartLauncherGuideSheet
import com.example.ui.screens.BatchScreen
import com.example.ui.screens.CollectionScreen
import com.example.ui.screens.LauncherPreviewScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.IconProTheme

class MainActivity : ComponentActivity() {
    private val viewModel: IconProViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            IconProTheme {
                IconProApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IconProApp(viewModel: IconProViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val refBitmap by viewModel.referenceBitmap.collectAsStateWithLifecycle()
    val refIsSample by viewModel.referenceIsSample.collectAsStateWithLifecycle()
    val extractedPalette by viewModel.extractedPalette.collectAsStateWithLifecycle()
    val studioConfig by viewModel.studioConfig.collectAsStateWithLifecycle()
    val studioPreview by viewModel.studioPreviewBitmap.collectAsStateWithLifecycle()
    val studioRawLogo by viewModel.studioRawLogo.collectAsStateWithLifecycle()
    val batchItems by viewModel.batchItems.collectAsStateWithLifecycle()
    val batchProcessing by viewModel.batchProcessing.collectAsStateWithLifecycle()
    val batchProgress by viewModel.batchProgress.collectAsStateWithLifecycle()
    val batchExporting by viewModel.batchExporting.collectAsStateWithLifecycle()
    val launcherState by viewModel.launcherState.collectAsStateWithLifecycle()
    val savedIcons by viewModel.savedIcons.collectAsStateWithLifecycle()

    var showAboutSheet by remember { mutableStateOf(false) }
    var showGuideSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = currentTab != AppTab.STUDIO) {
        viewModel.selectTab(AppTab.STUDIO)
    }

    val startShareBitmap: (android.graphics.Bitmap, String) -> Unit = { bmp, name ->
        viewModel.shareBitmap(bmp, name) { shareIntent ->
            context.startActivity(Intent.createChooser(shareIntent, "اشتراک‌گذاری آیکون"))
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.icon_pro_launcher_1797750050074),
                            contentDescription = stringResource(id = R.string.app_name),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                        )
                        Column {
                            Text(
                                text = stringResource(id = R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "استودیوی آفلاین Smart Launcher",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    CreatorHeaderChip(
                        onClick = { showAboutSheet = true },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("about_creator_chip")
                    )
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 4.dp
            ) {
                val navItems = listOf(
                    Triple(AppTab.STUDIO, R.string.tab_studio, Icons.Rounded.Tune to Icons.Outlined.Tune),
                    Triple(AppTab.BATCH, R.string.tab_batch, Icons.Rounded.AutoFixHigh to Icons.Outlined.AutoFixHigh),
                    Triple(AppTab.LAUNCHER, R.string.tab_launcher, Icons.Rounded.Smartphone to Icons.Outlined.Smartphone),
                    Triple(AppTab.COLLECTION, R.string.tab_collection, Icons.Rounded.GridView to Icons.Outlined.GridView)
                )
                navItems.forEach { (tab, labelRes, iconsPair) ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { viewModel.selectTab(tab) },
                        modifier = Modifier.testTag("nav_${tab.route}"),
                        icon = {
                            Icon(
                                imageVector = if (selected) iconsPair.first else iconsPair.second,
                                contentDescription = stringResource(id = labelRes)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(id = labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = currentTab, label = "tab_crossfade") { tab ->
                when (tab) {
                    AppTab.STUDIO -> StudioScreen(
                        referenceBitmap = refBitmap,
                        referenceIsSample = refIsSample,
                        extractedPalette = extractedPalette,
                        config = studioConfig,
                        previewBitmap = studioPreview,
                        hasRawLogo = studioRawLogo != null,
                        onPickReference = viewModel::setReferenceImage,
                        onResetReference = viewModel::resetReferenceToSample,
                        onApplyExtractedColor = viewModel::applyExtractedColor,
                        onUpdateConfig = viewModel::updateStudioConfig,
                        onPickRawLogo = viewModel::setStudioRawLogo,
                        onClearRawLogo = viewModel::clearStudioRawLogo,
                        onSaveToCollectionAndGallery = viewModel::saveStudioToCollection,
                        onShare = {
                            viewModel.shareStudioIcon { shareIntent ->
                                context.startActivity(Intent.createChooser(shareIntent, "اشتراک‌گذاری آیکون"))
                            }
                        }
                    )

                    AppTab.BATCH -> BatchScreen(
                        config = studioConfig,
                        items = batchItems,
                        isProcessing = batchProcessing,
                        progress = batchProgress,
                        onAddLogos = viewModel::addBatchLogos,
                        onUpdateItemName = viewModel::updateBatchItemName,
                        onRemoveItem = viewModel::removeBatchItem,
                        onClearAll = viewModel::clearBatchQueue,
                        onUpdateConfig = viewModel::updateStudioConfig,
                        onRunBatch = viewModel::runBatchConvertAndExport
                    )

                    AppTab.LAUNCHER -> LauncherPreviewScreen(
                        icons = savedIcons,
                        state = launcherState,
                        onUpdateState = viewModel::updateLauncherState,
                        onOpenGuide = { showGuideSheet = true }
                    )

                    AppTab.COLLECTION -> CollectionScreen(
                        icons = savedIcons,
                        isExportingAll = batchExporting,
                        onExportAllToGallery = viewModel::exportAllCollectionToGallery,
                        onExportGallery = viewModel::exportBitmapToGallery,
                        onShare = startShareBitmap,
                        onOpenInStudio = viewModel::openSavedIconInStudio,
                        onTogglePreview = viewModel::togglePreviewVisibility,
                        onDelete = viewModel::deleteIcon,
                        onGoCreate = { viewModel.selectTab(AppTab.STUDIO) }
                    )
                }
            }
        }
    }

    if (showAboutSheet) {
        AboutAppSheet(onDismiss = { showAboutSheet = false })
    }
    if (showGuideSheet) {
        SmartLauncherGuideSheet(onDismiss = { showGuideSheet = false })
    }
}
