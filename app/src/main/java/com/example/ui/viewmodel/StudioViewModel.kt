package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.AndroidPackageGenerator
import com.example.engine.SampleWebAppBuilder
import com.example.engine.ZipExtractionResult
import com.example.engine.ZipExtractor
import com.example.model.AppConfig
import com.example.model.GeneratedArtifact
import com.example.model.ProjectFile
import com.example.model.StudioStep
import com.example.model.StudioUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class StudioViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    fun selectStep(step: StudioStep) {
        val hasProject = _uiState.value.project != null
        if (!hasProject && step != StudioStep.UPLOAD) {
            _uiState.update {
                it.copy(
                    errorMessage = "Upload a website .ZIP first (or tap \"Try Sample Web App\") to open ${step.label}."
                )
            }
            return
        }
        _uiState.update { it.copy(currentStep = step, errorMessage = null) }
    }

    fun loadZipFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExtracting = true, errorMessage = null, statusMessage = null) }
            val fileName = resolveDisplayName(context, uri) ?: "website.zip"
            val result = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        ZipExtractor.extract(stream, fileName)
                    } ?: ZipExtractionResult.Error("Could not open the selected file. Please try picking it again.")
                } catch (e: Exception) {
                    ZipExtractionResult.Error("Failed to read \"$fileName\": ${e.localizedMessage ?: "unknown error"}.")
                }
            }
            handleExtractionResult(result)
        }
    }

    fun loadSampleProject() {
        viewModelScope.launch {
            _uiState.update { it.copy(isExtracting = true, errorMessage = null, statusMessage = null) }
            val result = withContext(Dispatchers.IO) {
                val sampleBytes = SampleWebAppBuilder.buildSampleZipBytes()
                ZipExtractor.extractFromBytes(sampleBytes, "pulseflow-sample-web.zip", isSampleProject = true)
            }
            handleExtractionResult(result, autoFillSampleConfig = true)
        }
    }

    private fun handleExtractionResult(
        result: ZipExtractionResult,
        autoFillSampleConfig: Boolean = false
    ) {
        when (result) {
            is ZipExtractionResult.Success -> {
                val currentConfig = _uiState.value.appConfig
                val suggestedName = if (autoFillSampleConfig) {
                    "PulseFlow"
                } else {
                    deriveAppNameFromArchive(result.project.archiveName).ifEmpty { currentConfig.appName }
                }
                val suggestedSlug = suggestedName.lowercase().replace(Regex("[^a-z0-9]+"), "").ifEmpty { "myapp" }
                val updatedConfig = if (autoFillSampleConfig || currentConfig.appName == "My Awesome App") {
                    currentConfig.copy(
                        appName = suggestedName.take(30),
                        packageId = if (autoFillSampleConfig) "com.autoapp.pulseflow" else "com.company.$suggestedSlug"
                    )
                } else {
                    currentConfig
                }
                val fixed = result.project.bundleSummary.totalFixedPaths
                _uiState.update {
                    it.copy(
                        project = result.project,
                        appConfig = updatedConfig,
                        isExtracting = false,
                        currentStep = StudioStep.PREVIEW,
                        previewReloadKey = it.previewReloadKey + 1,
                        errorMessage = null,
                        statusMessage = "Extracted ${result.project.files.size} files • $fixed path(s) auto-fixed"
                    )
                }
            }
            is ZipExtractionResult.Error -> {
                _uiState.update {
                    it.copy(
                        isExtracting = false,
                        errorMessage = result.message
                    )
                }
            }
        }
    }

    fun clearProject() {
        _uiState.update {
            it.copy(
                project = null,
                currentStep = StudioStep.UPLOAD,
                isExplorerOpen = false,
                isFullscreenPreview = false,
                inspectedFile = null,
                inspectedGeneratedArtifact = null,
                errorMessage = null,
                statusMessage = null,
                lastExportName = null
            )
        }
    }

    fun refreshPreview() {
        _uiState.update {
            it.copy(
                previewReloadKey = it.previewReloadKey + 1,
                statusMessage = "Preview refreshed"
            )
        }
    }

    fun setFullscreenPreview(open: Boolean) {
        if (open && _uiState.value.project == null) return
        _uiState.update { it.copy(isFullscreenPreview = open) }
    }

    fun setExplorerOpen(open: Boolean) {
        _uiState.update { it.copy(isExplorerOpen = open) }
    }

    fun inspectProjectFile(file: ProjectFile?) {
        _uiState.update { it.copy(inspectedFile = file, inspectedGeneratedArtifact = null) }
    }

    fun inspectGeneratedArtifact(artifact: GeneratedArtifact?) {
        _uiState.update { it.copy(inspectedGeneratedArtifact = artifact, inspectedFile = null) }
    }

    fun selectConfigTab(index: Int) {
        _uiState.update { it.copy(selectedConfigTab = index) }
    }

    fun updateAppName(value: String) {
        _uiState.update { it.copy(appConfig = it.appConfig.copy(appName = value.take(30))) }
    }

    fun updatePackageId(value: String) {
        _uiState.update { it.copy(appConfig = it.appConfig.copy(packageId = value.trim().lowercase())) }
    }

    fun updateVersionName(value: String) {
        _uiState.update { it.copy(appConfig = it.appConfig.copy(versionName = value.trim())) }
    }

    fun updateVersionCode(value: String) {
        val digitsOnly = value.filter { it.isDigit() }
        _uiState.update { it.copy(appConfig = it.appConfig.copy(versionCode = digitsOnly.take(7))) }
    }

    fun updateThemeColor(hex: String) {
        val normalized = if (hex.startsWith("#")) hex.uppercase() else "#${hex.uppercase()}"
        _uiState.update { it.copy(appConfig = it.appConfig.copy(themeColorHex = normalized.take(7))) }
    }

    fun loadAppIconFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val name = resolveDisplayName(context, uri) ?: "icon.png"
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.size <= 5_000_000) {
                        Pair(bytes, name)
                    } else {
                        null
                    }
                } catch (e: Exception) {
                    null
                }
            }
            if (result != null) {
                _uiState.update {
                    it.copy(
                        appConfig = it.appConfig.copy(
                            iconBytes = result.first,
                            iconFileName = result.second
                        ),
                        statusMessage = "App icon updated"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(errorMessage = "Please select a PNG/JPG image smaller than 5 MB for the app icon.")
                }
            }
        }
    }

    fun removeAppIcon() {
        _uiState.update {
            it.copy(appConfig = it.appConfig.copy(iconBytes = null, iconFileName = null))
        }
    }

    fun exportBuilderZipToUri(context: Context, targetUri: Uri) {
        val state = _uiState.value
        val project = state.project ?: return
        val config = state.appConfig
        val exportName = "${config.safeFolderSlug}-android-builder.zip"

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null) }
            val error = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(targetUri)?.use { out ->
                        AndroidPackageGenerator.writeBuilderZip(project, config, out)
                    } ?: return@withContext "Unable to open destination file for saving."
                    null
                } catch (e: Exception) {
                    "Export failed: ${e.localizedMessage ?: "could not write ZIP archive"}."
                }
            }
            _uiState.update {
                if (error == null) {
                    it.copy(
                        isExporting = false,
                        lastExportName = exportName,
                        statusMessage = "Saved $exportName — ready for GitHub Actions APK & AAB build!"
                    )
                } else {
                    it.copy(isExporting = false, errorMessage = error)
                }
            }
        }
    }

    fun buildShareableZipFile(context: Context, onReady: (File) -> Unit) {
        val state = _uiState.value
        val project = state.project ?: return
        val config = state.appConfig
        val exportName = "${config.safeFolderSlug}-android-builder.zip"

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null) }
            val fileResult = withContext(Dispatchers.IO) {
                try {
                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                    val file = File(dir, exportName)
                    FileOutputStream(file).use { out ->
                        AndroidPackageGenerator.writeBuilderZip(project, config, out)
                    }
                    file
                } catch (e: Exception) {
                    null
                }
            }
            if (fileResult != null) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        lastExportName = exportName,
                        statusMessage = "Prepared $exportName for sharing"
                    )
                }
                onReady(fileResult)
            } else {
                _uiState.update {
                    it.copy(isExporting = false, errorMessage = "Unable to prepare ZIP file for sharing.")
                }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun dismissStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun defaultExportFileName(): String {
        return "${_uiState.value.appConfig.safeFolderSlug}-android-builder.zip"
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun deriveAppNameFromArchive(archiveName: String): String {
        return archiveName
            .substringBeforeLast('.')
            .replace(Regex("[-_]+"), " ")
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
    }
}
