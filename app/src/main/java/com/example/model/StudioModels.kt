package com.example.model

enum class StudioStep(val number: Int, val label: String) {
    UPLOAD(1, "Upload ZIP"),
    PREVIEW(2, "Live Preview"),
    EXPORT(3, "APK & AAB")
}

enum class FileCategory(val label: String) {
    HTML("HTML"),
    CSS("CSS"),
    JS("JS"),
    IMAGE("Image"),
    FONT("Font"),
    JSON("JSON"),
    OTHER("Asset")
}

data class ProjectFile(
    val path: String,
    val originalPath: String,
    val bytes: ByteArray,
    val mimeType: String,
    val category: FileCategory,
    val isEntry: Boolean = false
) {
    val name: String get() = path.substringAfterLast('/')
    val sizeBytes: Long get() = bytes.size.toLong()
    val isTextPreviewable: Boolean
        get() = category in setOf(FileCategory.HTML, FileCategory.CSS, FileCategory.JS, FileCategory.JSON) ||
            mimeType.startsWith("text/") ||
            path.endsWith(".svg", ignoreCase = true) ||
            path.endsWith(".yml", ignoreCase = true) ||
            path.endsWith(".md", ignoreCase = true)

    fun textContent(): String = bytes.toString(Charsets.UTF_8)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ProjectFile) return false
        return path == other.path && originalPath == other.originalPath &&
            isEntry == other.isEntry && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = path.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

data class BundleSummary(
    val fixedCssLinks: Int = 0,
    val fixedJsScripts: Int = 0,
    val fixedMediaPaths: Int = 0,
    val missingReferences: List<String> = emptyList(),
    val bundledHtml: String = "",
    val warnings: List<String> = emptyList()
) {
    val totalFixedPaths: Int get() = fixedCssLinks + fixedJsScripts + fixedMediaPaths
}

data class ZipProject(
    val archiveName: String,
    val rootPrefix: String,
    val entryPath: String,
    val files: Map<String, ProjectFile>,
    val bundleSummary: BundleSummary,
    val isSampleProject: Boolean = false
) {
    val sortedFiles: List<ProjectFile>
        get() = files.values.sortedWith(compareByDescending<ProjectFile> { it.isEntry }.thenBy { it.path.lowercase() })

    val totalSizeBytes: Long get() = files.values.sumOf { it.sizeBytes }
}

data class AppConfig(
    val appName: String = "My Awesome App",
    val packageId: String = "com.company.myapp",
    val versionName: String = "1.0.0",
    val versionCode: String = "1",
    val themeColorHex: String = "#10B981",
    val iconBytes: ByteArray? = null,
    val iconFileName: String? = null
) {
    val isAppNameValid: Boolean get() = appName.trim().length in 2..30
    val isPackageIdValid: Boolean
        get() = PACKAGE_ID_REGEX.matches(packageId.trim())
    val isVersionNameValid: Boolean
        get() = versionName.trim().matches(VERSION_NAME_REGEX)
    val isVersionCodeValid: Boolean
        get() = versionCode.trim().toIntOrNull()?.let { it >= 1 } == true
    val isThemeColorValid: Boolean
        get() = HEX_COLOR_REGEX.matches(themeColorHex.trim())

    val isValid: Boolean
        get() = isAppNameValid && isPackageIdValid && isVersionNameValid && isVersionCodeValid && isThemeColorValid

    val safeFolderSlug: String
        get() = appName.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { "autoapp-project" }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AppConfig) return false
        return appName == other.appName &&
            packageId == other.packageId &&
            versionName == other.versionName &&
            versionCode == other.versionCode &&
            themeColorHex == other.themeColorHex &&
            iconFileName == other.iconFileName &&
            ((iconBytes == null && other.iconBytes == null) ||
                (iconBytes != null && other.iconBytes != null && iconBytes.contentEquals(other.iconBytes)))
    }

    override fun hashCode(): Int {
        var result = appName.hashCode()
        result = 31 * result + packageId.hashCode()
        result = 31 * result + versionName.hashCode()
        result = 31 * result + versionCode.hashCode()
        result = 31 * result + themeColorHex.hashCode()
        result = 31 * result + (iconBytes?.contentHashCode() ?: 0)
        return result
    }

    companion object {
        private val PACKAGE_ID_REGEX = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*){1,5}$")
        private val VERSION_NAME_REGEX = Regex("^\\d+(\\.\\d+){0,2}$")
        private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

        val ThemeSwatches = listOf(
            "#10B981", // Emerald
            "#38BDF8", // Sky Cyan
            "#6366F1", // Indigo
            "#8B5CF6", // Violet
            "#F43F5E", // Rose
            "#F59E0B", // Amber
            "#14B8A6", // Teal
            "#0F172A"  // Midnight
        )
    }
}

data class GeneratedArtifact(
    val path: String,
    val title: String,
    val content: String,
    val language: String
)

data class StudioUiState(
    val currentStep: StudioStep = StudioStep.UPLOAD,
    val project: ZipProject? = null,
    val appConfig: AppConfig = AppConfig(),
    val isExtracting: Boolean = false,
    val isExporting: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val lastExportName: String? = null,
    val isExplorerOpen: Boolean = false,
    val isFullscreenPreview: Boolean = false,
    val previewReloadKey: Int = 0,
    val inspectedFile: ProjectFile? = null,
    val inspectedGeneratedArtifact: GeneratedArtifact? = null,
    val selectedConfigTab: Int = 0
)

fun formatByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format("%.2f MB", mb)
}
