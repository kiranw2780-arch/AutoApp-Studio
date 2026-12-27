package com.example.engine

import com.example.model.FileCategory
import com.example.model.ProjectFile
import com.example.model.ZipProject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

sealed class ZipExtractionResult {
    data class Success(val project: ZipProject) : ZipExtractionResult()
    data class Error(val message: String) : ZipExtractionResult()
}

object ZipExtractor {
    private const val MAX_ENTRIES = 600
    private const val MAX_TOTAL_UNCOMPRESSED_BYTES = 50L * 1024L * 1024L
    private const val MAX_SINGLE_FILE_BYTES = 15L * 1024L * 1024L

    fun extractFromBytes(
        zipBytes: ByteArray,
        archiveName: String,
        isSampleProject: Boolean = false
    ): ZipExtractionResult {
        if (zipBytes.isEmpty()) {
            return ZipExtractionResult.Error("The selected ZIP file is empty. Please pick a valid website archive.")
        }
        return extract(ByteArrayInputStream(zipBytes), archiveName, isSampleProject)
    }

    fun extract(
        inputStream: InputStream,
        archiveName: String,
        isSampleProject: Boolean = false
    ): ZipExtractionResult {
        return try {
            val rawEntries = linkedMapOf<String, ByteArray>()
            var totalBytes = 0L
            var entryCount = 0

            ZipInputStream(inputStream.buffered()).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (entry.isDirectory) {
                        zis.closeEntry()
                        continue
                    }

                    val cleanOriginal = sanitizeZipPath(entry.name)
                    if (cleanOriginal.isEmpty() || shouldIgnoreEntry(cleanOriginal)) {
                        zis.closeEntry()
                        continue
                    }

                    entryCount++
                    if (entryCount > MAX_ENTRIES) {
                        return ZipExtractionResult.Error(
                            "This ZIP contains more than $MAX_ENTRIES files. Please upload a compact web build folder (e.g., dist/ or build/)."
                        )
                    }

                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var fileBytes = 0L
                    while (true) {
                        val read = zis.read(chunk)
                        if (read == -1) break
                        fileBytes += read
                        totalBytes += read
                        if (fileBytes > MAX_SINGLE_FILE_BYTES) {
                            return ZipExtractionResult.Error(
                                "File \"$cleanOriginal\" exceeds the 15 MB browser preview limit. Optimize large media and try again."
                            )
                        }
                        if (totalBytes > MAX_TOTAL_UNCOMPRESSED_BYTES) {
                            return ZipExtractionResult.Error(
                                "Uncompressed archive size exceeds 50 MB. Please remove unused files or node_modules/ before zipping."
                            )
                        }
                        buffer.write(chunk, 0, read)
                    }

                    rawEntries[cleanOriginal] = buffer.toByteArray()
                    zis.closeEntry()
                }
            }

            if (rawEntries.isEmpty()) {
                return ZipExtractionResult.Error(
                    "No usable website files were found inside \"$archiveName\". Make sure it contains HTML, CSS, JS, or image files."
                )
            }

            val htmlEntryKey = detectMainHtmlEntry(rawEntries.keys)
                ?: return ZipExtractionResult.Error(
                    "Could not find an index.html file in \"$archiveName\". Add an index.html (root or inside a subfolder) and re-upload."
                )

            val rootPrefix = if (htmlEntryKey.contains('/')) {
                htmlEntryKey.substringBeforeLast('/') + "/"
            } else {
                ""
            }

            val projectFiles = linkedMapOf<String, ProjectFile>()
            for ((originalPath, bytes) in rawEntries) {
                val normalizedPath = if (rootPrefix.isNotEmpty() && originalPath.startsWith(rootPrefix)) {
                    originalPath.removePrefix(rootPrefix)
                } else {
                    originalPath
                }

                if (normalizedPath.isEmpty()) continue
                val mime = guessMimeType(normalizedPath)
                val category = guessCategory(normalizedPath)
                val isEntry = originalPath == htmlEntryKey

                projectFiles[normalizedPath] = ProjectFile(
                    path = normalizedPath,
                    originalPath = originalPath,
                    bytes = bytes,
                    mimeType = mime,
                    category = category,
                    isEntry = isEntry
                )
            }

            val entryNormalizedPath = if (rootPrefix.isNotEmpty()) {
                htmlEntryKey.removePrefix(rootPrefix)
            } else {
                htmlEntryKey
            }

            val bundleSummary = WebAutoBundler.bundle(projectFiles, entryNormalizedPath)

            ZipExtractionResult.Success(
                ZipProject(
                    archiveName = archiveName,
                    rootPrefix = rootPrefix,
                    entryPath = entryNormalizedPath,
                    files = projectFiles,
                    bundleSummary = bundleSummary,
                    isSampleProject = isSampleProject
                )
            )
        } catch (e: ZipException) {
            ZipExtractionResult.Error("This file doesn't look like a valid ZIP archive. Please export your website folder as .zip and retry.")
        } catch (e: SecurityException) {
            ZipExtractionResult.Error("Permission denied while reading the selected file. Please choose it again.")
        } catch (e: Exception) {
            ZipExtractionResult.Error(
                "Unable to extract \"$archiveName\": ${e.localizedMessage ?: "unexpected archive error"}."
            )
        }
    }

    private fun detectMainHtmlEntry(paths: Set<String>): String? {
        val exactIndex = paths.filter { path ->
            path.equals("index.html", ignoreCase = true) ||
                path.substringAfterLast('/').equals("index.html", ignoreCase = true)
        }.minWithOrNull(compareBy<String> { it.count { ch -> ch == '/' } }.thenBy { it.length })

        if (exactIndex != null) return exactIndex

        // Fallback: any shallowest .html / .htm file
        return paths.filter { path ->
            val lower = path.lowercase()
            lower.endsWith(".html") || lower.endsWith(".htm")
        }.minWithOrNull(compareBy<String> { it.count { ch -> ch == '/' } }.thenBy { it.length })
    }

    internal fun sanitizeZipPath(rawName: String): String {
        val forwardSlashes = rawName.replace('\\', '/').trim()
        val segments = forwardSlashes.split('/').filter { segment ->
            segment.isNotEmpty() && segment != "." && segment != ".."
        }
        return segments.joinToString("/")
    }

    private fun shouldIgnoreEntry(path: String): Boolean {
        val lower = path.lowercase()
        val fileName = lower.substringAfterLast('/')
        return lower.startsWith("__macosx/") ||
            lower.contains("/__macosx/") ||
            lower.startsWith("node_modules/") ||
            lower.contains("/node_modules/") ||
            lower.startsWith(".git/") ||
            fileName == ".ds_store" ||
            fileName == "thumbs.db"
    }

    fun guessMimeType(path: String): String {
        val ext = path.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "js", "mjs" -> "application/javascript"
            "json", "map" -> "application/json"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "ico" -> "image/x-icon"
            "woff" -> "font/woff"
            "woff2" -> "font/woff2"
            "ttf" -> "font/ttf"
            "otf" -> "font/otf"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "xml" -> "application/xml"
            "txt", "md" -> "text/plain"
            "yml", "yaml" -> "text/yaml"
            else -> "application/octet-stream"
        }
    }

    fun guessCategory(path: String): FileCategory {
        val ext = path.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "html", "htm" -> FileCategory.HTML
            "css" -> FileCategory.CSS
            "js", "mjs", "ts" -> FileCategory.JS
            "png", "jpg", "jpeg", "webp", "gif", "svg", "ico" -> FileCategory.IMAGE
            "woff", "woff2", "ttf", "otf" -> FileCategory.FONT
            "json" -> FileCategory.JSON
            else -> FileCategory.OTHER
        }
    }
}
