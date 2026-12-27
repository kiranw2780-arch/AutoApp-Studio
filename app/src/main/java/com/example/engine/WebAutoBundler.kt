package com.example.engine

import android.util.Base64
import com.example.model.BundleSummary
import com.example.model.ProjectFile

object WebAutoBundler {
    const val PREVIEW_HOST = "appassets.autoapp.local"
    const val PREVIEW_BASE_URL = "https://$PREVIEW_HOST/"

    private const val MAX_INLINE_DATA_URI_BYTES = 1_500_000

    private val LINK_CSS_REGEX = Regex(
        """<link\b([^>]*?)\bhref\s*=\s*["']([^"']+)["']([^>]*)>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val SCRIPT_SRC_REGEX = Regex(
        """<script\b([^>]*?)\bsrc\s*=\s*["']([^"']+)["']([^>]*)>\s*</script>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val MEDIA_SRC_REGEX = Regex(
        """(\b(?:src|poster|href)\s*=\s*)(["'])([^"']+)\2""",
        RegexOption.IGNORE_CASE
    )
    private val CSS_URL_REGEX = Regex(
        """url\(\s*(['"]?)([^'")]+)\1\s*\)""",
        RegexOption.IGNORE_CASE
    )

    fun bundle(
        files: Map<String, ProjectFile>,
        entryPath: String
    ): BundleSummary {
        val entryFile = files[entryPath] ?: return BundleSummary(warnings = listOf("Entry HTML file not found."))
        var html = entryFile.textContent()
        var fixedCss = 0
        var fixedJs = 0
        var fixedMedia = 0
        val missingRefs = linkedSetOf<String>()
        val warnings = mutableListOf<String>()

        // 1. Inline local CSS <link rel="stylesheet" href="..."> with resolved nested url(...) paths
        html = LINK_CSS_REGEX.replace(html) { match ->
            val fullTag = match.value
            val href = match.groupValues[2].trim()
            val isStylesheet = fullTag.contains("stylesheet", ignoreCase = true) ||
                href.substringBefore('?').endsWith(".css", ignoreCase = true)

            if (!isStylesheet || isExternalOrSpecial(href)) {
                return@replace fullTag
            }

            val resolved = resolveFile(files, entryPath, href)
            if (resolved != null) {
                fixedCss++
                val cssText = inlineCssUrls(resolved.textContent(), resolved.path, files) {
                    fixedMedia++
                }
                "<style data-bundled-from=\"${resolved.path}\">\n$cssText\n</style>"
            } else {
                missingRefs.add(href)
                fullTag
            }
        }

        // 2. Inline local <script src="...">
        html = SCRIPT_SRC_REGEX.replace(html) { match ->
            val beforeAttrs = match.groupValues[1]
            val src = match.groupValues[2].trim()
            val afterAttrs = match.groupValues[3]

            if (isExternalOrSpecial(src)) {
                return@replace match.value
            }

            val resolved = resolveFile(files, entryPath, src)
            if (resolved != null) {
                fixedJs++
                val attrsClean = "$beforeAttrs $afterAttrs"
                    .replace(Regex("""\bdefer\b""", RegexOption.IGNORE_CASE), "")
                    .trim()
                val attrSuffix = if (attrsClean.isNotEmpty()) " $attrsClean" else ""
                val safeJs = resolved.textContent().replace("</script>", "<\\/script>", ignoreCase = true)
                "<script data-bundled-from=\"${resolved.path}\"$attrSuffix>\n$safeJs\n</script>"
            } else {
                missingRefs.add(src)
                match.value
            }
        }

        // 3. Inline remaining CSS url(...) in <style> blocks
        html = inlineCssUrls(html, entryPath, files) { fixedMedia++ }

        // 4. Replace local image/media src & favicon href with data URIs (or keep normalized relative path)
        html = MEDIA_SRC_REGEX.replace(html) { match ->
            val prefix = match.groupValues[1]
            val quote = match.groupValues[2]
            val rawRef = match.groupValues[3].trim()

            if (isExternalOrSpecial(rawRef)) return@replace match.value

            val cleanExt = rawRef.substringBefore('?').substringBefore('#').substringAfterLast('.', "").lowercase()
            if (cleanExt !in MEDIA_EXTENSIONS) return@replace match.value

            val resolved = resolveFile(files, entryPath, rawRef)
            if (resolved != null) {
                fixedMedia++
                if (resolved.bytes.size <= MAX_INLINE_DATA_URI_BYTES) {
                    val dataUri = toDataUri(resolved)
                    "$prefix$quote$dataUri$quote"
                } else {
                    "$prefix$quote./${resolved.path}$quote"
                }
            } else {
                missingRefs.add(rawRef)
                match.value
            }
        }

        // 5. Ensure mobile viewport meta tag exists so apps scale cleanly on phones
        if (!html.contains("name=\"viewport\"", ignoreCase = true) &&
            !html.contains("name='viewport'", ignoreCase = true)
        ) {
            val viewportMeta = """<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">"""
            html = if (html.contains("<head>", ignoreCase = true)) {
                html.replaceFirst(Regex("<head>", RegexOption.IGNORE_CASE), "<head>\n  $viewportMeta")
            } else {
                "$viewportMeta\n$html"
            }
            warnings.add("Added missing mobile viewport meta tag for crisp phone scaling.")
        }

        if (missingRefs.isNotEmpty()) {
            warnings.add("${missingRefs.size} external or missing reference(s) left unchanged.")
        }

        return BundleSummary(
            fixedCssLinks = fixedCss,
            fixedJsScripts = fixedJs,
            fixedMediaPaths = fixedMedia,
            missingReferences = missingRefs.toList().take(8),
            bundledHtml = html,
            warnings = warnings
        )
    }

    fun resolveFile(
        files: Map<String, ProjectFile>,
        basePath: String,
        rawReference: String
    ): ProjectFile? {
        val stripped = rawReference
            .substringBefore('#')
            .substringBefore('?')
            .trim()
            .replace('\\', '/')

        if (stripped.isEmpty()) return null

        // Direct exact match
        files[stripped.removePrefix("/")]?.let { return it }

        // Resolve relative to basePath directory
        val baseDir = if (basePath.contains('/')) basePath.substringBeforeLast('/') else ""
        val combined = when {
            stripped.startsWith("/") -> stripped.removePrefix("/")
            baseDir.isEmpty() -> stripped
            else -> "$baseDir/$stripped"
        }

        val normalized = normalizeRelativePath(combined)
        files[normalized]?.let { return it }

        // Case-insensitive match
        files.entries.firstOrNull { it.key.equals(normalized, ignoreCase = true) }?.value?.let { return it }

        // Smart fallback: match by filename if unique or shallowest
        val targetFileName = normalized.substringAfterLast('/')
        if (targetFileName.isNotEmpty()) {
            files.values
                .filter { it.name.equals(targetFileName, ignoreCase = true) }
                .minByOrNull { it.path.count { ch -> ch == '/' } }
                ?.let { return it }
        }

        return null
    }

    private fun inlineCssUrls(
        cssOrHtml: String,
        basePath: String,
        files: Map<String, ProjectFile>,
        onFixed: () -> Unit
    ): String {
        return CSS_URL_REGEX.replace(cssOrHtml) { match ->
            val rawUrl = match.groupValues[2].trim()
            if (isExternalOrSpecial(rawUrl)) return@replace match.value

            val resolved = resolveFile(files, basePath, rawUrl)
            if (resolved != null && resolved.bytes.size <= MAX_INLINE_DATA_URI_BYTES) {
                onFixed()
                "url('${toDataUri(resolved)}')"
            } else {
                match.value
            }
        }
    }

    private fun toDataUri(file: ProjectFile): String {
        val encoded = Base64.encodeToString(file.bytes, Base64.NO_WRAP)
        return "data:${file.mimeType};base64,$encoded"
    }

    private fun normalizeRelativePath(path: String): String {
        val stack = ArrayDeque<String>()
        for (part in path.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeLast()
                else -> stack.addLast(part)
            }
        }
        return stack.joinToString("/")
    }

    private fun isExternalOrSpecial(ref: String): Boolean {
        val lower = ref.lowercase()
        return lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("//") ||
            lower.startsWith("data:") ||
            lower.startsWith("blob:") ||
            lower.startsWith("#") ||
            lower.startsWith("mailto:") ||
            lower.startsWith("tel:") ||
            lower.startsWith("javascript:")
    }

    private val MEDIA_EXTENSIONS = setOf(
        "png", "jpg", "jpeg", "webp", "gif", "svg", "ico", "mp3", "wav", "mp4", "webm"
    )
}
