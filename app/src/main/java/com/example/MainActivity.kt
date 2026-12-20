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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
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
import com.example.ai.configureAppCheck
import com.example.ui.AppTab
import com.example.ui.IconProViewModel
import com.example.ui.components.AboutAppSheet
import com.example.ui.components.CreatorHeaderChip
import com.example.ui.components.SmartLauncherGuideSheet
import com.example.ui.screens.AiCreateScreen
import com.example.ui.screens.CollectionScreen
import com.example.ui.screens.LauncherPreviewScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.IconProTheme

class MainActivity : ComponentActivity() {
    private val viewModel: IconProViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent BEFORE setContent or any Firebase calls.
        configureAppCheck(this, intent)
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
    val aiForm by viewModel.aiForm.collectAsStateWithLifecycle()
    val styleState by viewModel.styleState.collectAsStateWithLifecycle()
    val aiGenState by viewModel.aiGenState.collectAsStateWithLifecycle()
    val studioConfig by viewModel.studioConfig.collectAsStateWithLifecycle()
    val studioPreview by viewModel.studioPreviewBitmap.collectAsStateWithLifecycle()
    val studioRawLogo by viewModel.studioRawLogo.collectAsStateWithLifecycle()
    val studioAiOverlay by viewModel.studioAiOverlay.collectAsStateWithLifecycle()
    val launcherState by viewModel.launcherState.collectAsStateWithLifecycle()
    val savedIcons by viewModel.savedIcons.collectAsStateWithLifecycle()

    var showAboutSheet by remember { mutableStateOf(false) }
    var showGuideSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Custom state-switching BackHandler returns secondary tabs to AI_CREATE
    BackHandler(enabled = currentTab != AppTab.AI_CREATE) {
        viewModel.selectTab(AppTab.AI_CREATE)
    }

    val startShare: (android.graphics.Bitmap, String) -> Unit = { bmp, name ->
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
                                text = "استودیوی آیکون Smart Launcher",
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
                    Triple(AppTab.AI_CREATE, R.string.tab_ai, Icons.Rounded.AutoAwesome to Icons.Outlined.AutoAwesome),
                    Triple(AppTab.STUDIO, R.string.tab_studio, Icons.Rounded.Tune to Icons.Outlined.Tune),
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
                    AppTab.AI_CREATE -> AiCreateScreen(
                        form = aiForm,
                        styleState = styleState,
                        genState = aiGenState,
                        onPickReference = viewModel::setReferenceImage,
                        onResetReference = viewModel::resetReferenceToSample,
                        onAnalyzeStyle = viewModel::analyzeReferenceStyle,
                        onAppNameChange = viewModel::updateAiAppName,
                        onSymbolHintChange = viewModel::updateAiSymbolHint,
                        onPickRawLogo = viewModel::setAiRawLogo,
                        onClearRawLogo = viewModel::clearAiRawLogo,
                        onSelectShape = viewModel::updateAiShape,
                        onSelectBgHex = viewModel::updateAiBgHex,
                        onPaddingChange = viewModel::updateAiPadding,
                        onAutoRemoveBgChange = viewModel::updateAiAutoRemoveBg,
                        onToggleRawCompare = viewModel::toggleRawComparison,
                        onGenerateClick = viewModel::generateAiIcon,
                        onSaveGallery = viewModel::exportBitmapToGallery,
                        onSaveCollection = viewModel::saveAiResultToCollection,
                        onShare = startShare,
                        onOpenInStudio = viewModel::openAiResultInStudio
                    )

                    AppTab.STUDIO -> StudioScreen(
                        config = studioConfig,
                        previewBitmap = studioPreview,
                        hasRawLogo = studioRawLogo != null,
                        hasAiOverlay = studioAiOverlay != null,
                        onUpdateConfig = viewModel::updateStudioConfig,
                        onPickRawLogo = viewModel::setStudioRawLogo,
                        onClearCustomLayers = viewModel::clearStudioCustomLayers,
                        onSaveToCollectionAndGallery = viewModel::saveStudioToCollection,
                        onShare = startShare
                    )

                    AppTab.LAUNCHER -> LauncherPreviewScreen(
                        icons = savedIcons,
                        state = launcherState,
                        onUpdateState = viewModel::updateLauncherState,
                        onOpenGuide = { showGuideSheet = true }
                    )

                    AppTab.COLLECTION -> CollectionScreen(
                        icons = savedIcons,
                        onExportGallery = viewModel::exportBitmapToGallery,
                        onShare = startShare,
                        onOpenInStudio = viewModel::openSavedIconInStudio,
                        onTogglePreview = viewModel::togglePreviewVisibility,
                        onDelete = viewModel::deleteIcon,
                        onGoCreate = { viewModel.selectTab(AppTab.AI_CREATE) }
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
