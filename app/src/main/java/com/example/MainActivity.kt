package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.StudioStep
import com.example.model.formatByteSize
import com.example.ui.components.CodeViewerDialog
import com.example.ui.components.ExportStepContent
import com.example.ui.components.FileExplorerContent
import com.example.ui.components.FullscreenPreviewScreen
import com.example.ui.components.PreviewStepContent
import com.example.ui.components.StepProgressBar
import com.example.ui.components.StudioTopBar
import com.example.ui.components.UploadStepContent
import com.example.ui.theme.AutoAppStudioTheme
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            AutoAppStudioTheme {
                AutoAppStudioApp()
            }
        }
    }
}

@Composable
private fun AutoAppStudioApp(
    viewModel: StudioViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    // Zero-permission ZIP document picker
    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadZipFromUri(context, uri)
        }
    }

    // Zero-permission Android Photo Picker for custom app icon
    val iconPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadAppIconFromUri(context, uri)
        }
    }

    // Zero-permission SAF CreateDocument for downloading the generated Android Builder ZIP
    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBuilderZipToUri(context, uri)
        }
    }

    // Display transient feedback messages cleanly
    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.dismissStatus()
    }

    LaunchedEffect(state.errorMessage) {
        val err = state.errorMessage ?: return@LaunchedEffect
        if (state.currentStep != StudioStep.UPLOAD) {
            snackbarHostState.showSnackbar(err)
            viewModel.dismissError()
        }
    }

    val openZipPicker = {
        zipPickerLauncher.launch(
            arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
        )
    }

    val openIconPicker = {
        iconPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchDownloadZip = {
        exportZipLauncher.launch(viewModel.defaultExportFileName())
    }

    val shareGeneratedZip = {
        viewModel.buildShareableZipFile(context) { file ->
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, "${state.appConfig.appName} — Android Builder ZIP")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Android Builder ZIP"))
        }
    }

    // Fullscreen standalone WebView preview mode
    val activeProject = state.project
    if (state.isFullscreenPreview && activeProject != null) {
        FullscreenPreviewScreen(
            project = activeProject,
            appName = state.appConfig.appName,
            reloadKey = state.previewReloadKey,
            onRefresh = viewModel::refreshPreview,
            onClose = { viewModel.setFullscreenPreview(false) }
        )
        return
    }

    // Back navigation across steps
    BackHandler(enabled = state.currentStep != StudioStep.UPLOAD && !state.isExplorerOpen) {
        val prev = when (state.currentStep) {
            StudioStep.EXPORT -> StudioStep.PREVIEW
            StudioStep.PREVIEW -> StudioStep.UPLOAD
            StudioStep.UPLOAD -> StudioStep.UPLOAD
        }
        viewModel.selectStep(prev)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val isExpandedScreen = maxWidth >= 840.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
            Scaffold(
                modifier = contentMod.fillMaxSize(),
                containerColor = ObsidianBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = SlateSurfaceElevated,
                            contentColor = TextPrimary,
                            actionColor = EmeraldBright,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    StudioTopBar(
                        hasProject = activeProject != null,
                        fileCount = activeProject?.files?.size ?: 0,
                        onToggleExplorer = { viewModel.setExplorerOpen(!state.isExplorerOpen) }
                    )

                    StepProgressBar(
                        currentStep = state.currentStep,
                        hasProject = activeProject != null,
                        onSelectStep = viewModel::selectStep
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 620.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)
                        ) {
                            AnimatedContent(
                                targetState = state.currentStep,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "studio_step_content"
                            ) { step ->
                                when (step) {
                                    StudioStep.UPLOAD -> UploadStepContent(
                                        project = activeProject,
                                        isExtracting = state.isExtracting,
                                        errorMessage = state.errorMessage,
                                        onPickZip = openZipPicker,
                                        onLoadSample = viewModel::loadSampleProject,
                                        onClearProject = viewModel::clearProject,
                                        onContinueToPreview = { viewModel.selectStep(StudioStep.PREVIEW) },
                                        onOpenExplorer = { viewModel.setExplorerOpen(true) },
                                        onDismissError = viewModel::dismissError
                                    )

                                    StudioStep.PREVIEW -> if (activeProject != null) {
                                        PreviewStepContent(
                                            project = activeProject,
                                            appConfig = state.appConfig,
                                            reloadKey = state.previewReloadKey,
                                            onRefresh = viewModel::refreshPreview,
                                            onLaunchFullscreen = { viewModel.setFullscreenPreview(true) },
                                            onOpenExplorer = { viewModel.setExplorerOpen(true) },
                                            onContinueToExport = { viewModel.selectStep(StudioStep.EXPORT) }
                                        )
                                    }

                                    StudioStep.EXPORT -> if (activeProject != null) {
                                        ExportStepContent(
                                            project = activeProject,
                                            appConfig = state.appConfig,
                                            selectedConfigTab = state.selectedConfigTab,
                                            isExporting = state.isExporting,
                                            lastExportName = state.lastExportName,
                                            onAppNameChange = viewModel::updateAppName,
                                            onPackageIdChange = viewModel::updatePackageId,
                                            onVersionNameChange = viewModel::updateVersionName,
                                            onVersionCodeChange = viewModel::updateVersionCode,
                                            onThemeColorChange = viewModel::updateThemeColor,
                                            onPickAppIcon = openIconPicker,
                                            onRemoveAppIcon = viewModel::removeAppIcon,
                                            onLaunchFullscreen = { viewModel.setFullscreenPreview(true) },
                                            onDownloadZip = launchDownloadZip,
                                            onShareZip = shareGeneratedZip,
                                            onSelectConfigTab = viewModel::selectConfigTab,
                                            onInspectArtifact = viewModel::inspectGeneratedArtifact,
                                            onCopiedMessage = { msg ->
                                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isExpandedScreen && activeProject != null) {
            Row(modifier = Modifier.fillMaxSize()) {
                mainContent(Modifier.weight(1f))
                AnimatedVisibility(
                    visible = state.isExplorerOpen,
                    enter = slideInHorizontally { it } + fadeIn(),
                    exit = slideOutHorizontally { it } + fadeOut()
                ) {
                    Row(modifier = Modifier.fillMaxHeight()) {
                        VerticalDivider(color = SlateBorder)
                        FileExplorerContent(
                            project = activeProject,
                            appConfig = state.appConfig,
                            onSelectFile = { file ->
                                if (file.isTextPreviewable) {
                                    viewModel.inspectProjectFile(file)
                                } else {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            "${file.name} (${formatByteSize(file.sizeBytes)}) — binary asset bundled"
                                        )
                                    }
                                }
                            },
                            onSelectGeneratedArtifact = { artifact ->
                                viewModel.inspectGeneratedArtifact(artifact)
                            },
                            onClose = { viewModel.setExplorerOpen(false) },
                            modifier = Modifier.width(320.dp)
                        )
                    }
                }
            }
        } else {
            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

            LaunchedEffect(state.isExplorerOpen, activeProject) {
                if (state.isExplorerOpen && activeProject != null) {
                    drawerState.open()
                } else {
                    drawerState.close()
                }
            }

            LaunchedEffect(drawerState.currentValue) {
                if (drawerState.currentValue == DrawerValue.Closed && state.isExplorerOpen) {
                    viewModel.setExplorerOpen(false)
                }
            }

            BackHandler(enabled = drawerState.isOpen) {
                viewModel.setExplorerOpen(false)
            }

            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = activeProject != null,
                drawerContent = {
                    if (activeProject != null) {
                        ModalDrawerSheet(
                            drawerContainerColor = SlateSurface,
                            drawerTonalElevation = 0.dp,
                            modifier = Modifier
                                .widthIn(max = 320.dp)
                                .fillMaxHeight()
                        ) {
                            Surface(
                                color = SlateSurface,
                                border = BorderStroke(0.dp, SlateBorder),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                FileExplorerContent(
                                    project = activeProject,
                                    appConfig = state.appConfig,
                                    onSelectFile = { file ->
                                        if (file.isTextPreviewable) {
                                            viewModel.inspectProjectFile(file)
                                        } else {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(
                                                    "${file.name} (${formatByteSize(file.sizeBytes)}) — binary asset bundled"
                                                )
                                            }
                                        }
                                    },
                                    onSelectGeneratedArtifact = { artifact ->
                                        viewModel.inspectGeneratedArtifact(artifact)
                                    },
                                    onClose = { viewModel.setExplorerOpen(false) }
                                )
                            }
                        }
                    }
                }
            ) {
                mainContent(Modifier.fillMaxSize())
            }
        }

        // File / Generated Artifact Code Inspector Dialog
        state.inspectedFile?.let { file ->
            CodeViewerDialog(
                title = file.name,
                subtitle = "${file.path} • ${formatByteSize(file.sizeBytes)}",
                content = file.textContent(),
                onDismiss = { viewModel.inspectProjectFile(null) },
                onCopied = { msg ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                }
            )
        }

        state.inspectedGeneratedArtifact?.let { artifact ->
            CodeViewerDialog(
                title = artifact.title,
                subtitle = "${artifact.path} • ${artifact.language}",
                content = artifact.content,
                onDismiss = { viewModel.inspectGeneratedArtifact(null) },
                onCopied = { msg ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                }
            )
        }
    }
}
