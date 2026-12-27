package com.example

import com.example.engine.AndroidPackageGenerator
import com.example.engine.SampleWebAppBuilder
import com.example.engine.ZipExtractionResult
import com.example.engine.ZipExtractor
import com.example.model.AppConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
class StudioEngineTest {

    @Test
    fun sampleZip_extractsNestedIndexAndBundlesPaths() {
        val sampleBytes = SampleWebAppBuilder.buildSampleZipBytes()
        val result = ZipExtractor.extractFromBytes(sampleBytes, "pulseflow-sample-web.zip", isSampleProject = true)

        assertTrue(result is ZipExtractionResult.Success)
        val project = (result as ZipExtractionResult.Success).project

        assertEquals("my-web-app/dist/", project.rootPrefix)
        assertEquals("index.html", project.entryPath)
        assertEquals(4, project.files.size)
        assertTrue(project.bundleSummary.fixedCssLinks >= 1)
        assertTrue(project.bundleSummary.fixedJsScripts >= 1)
        assertTrue(project.bundleSummary.fixedMediaPaths >= 1)
        assertTrue(project.bundleSummary.bundledHtml.contains("data:image/svg+xml;base64,"))
    }

    @Test
    fun invalidZip_returnsFriendlyErrorWithoutCrashing() {
        val result = ZipExtractor.extractFromBytes("not a zip archive".toByteArray(), "broken.zip")
        assertTrue(result is ZipExtractionResult.Error)
    }

    @Test
    fun builderZip_containsExpectedAndroidAndWorkflowStructure() {
        val sampleBytes = SampleWebAppBuilder.buildSampleZipBytes()
        val project = (ZipExtractor.extractFromBytes(sampleBytes, "sample.zip") as ZipExtractionResult.Success).project
        val config = AppConfig(
            appName = "PulseFlow",
            packageId = "com.autoapp.pulseflow",
            versionName = "2.1.0",
            versionCode = "7",
            themeColorHex = "#38BDF8"
        )
        assertTrue(config.isValid)

        val out = ByteArrayOutputStream()
        AndroidPackageGenerator.writeBuilderZip(project, config, out)

        val entries = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entries.add(entry.name)
                zis.closeEntry()
            }
        }

        assertTrue(entries.contains("src/www/index.html"))
        assertTrue(entries.contains("src/www/manifest.json"))
        assertTrue(entries.contains("src/android-config/capacitor.config.json"))
        assertTrue(entries.contains("src/android-config/package.json"))
        assertTrue(entries.contains("src/build-local.sh"))
        assertTrue(entries.contains("src/OUTPUT_FILES.md"))
        assertTrue(entries.contains(".github/workflows/build-android.yml"))
        assertTrue(entries.contains("README.md"))

        val workflow = AndroidPackageGenerator.generateGitHubWorkflow(config)
        assertTrue(workflow.contains("assembleDebug"))
        assertTrue(workflow.contains("bundleRelease"))
        assertTrue(workflow.contains("contents: write"))
        assertTrue(workflow.contains("cp android/app/build/outputs/apk/debug/app-debug.apk src/app-debug.apk"))
        assertTrue(workflow.contains("cp android/app/build/outputs/bundle/release/app-release.aab src/app-release.aab"))
        assertTrue(workflow.contains("[skip ci]"))
        assertTrue(workflow.contains("versionCode 7"))
        assertTrue(workflow.contains("versionName \"2.1.0\""))

        val localScript = AndroidPackageGenerator.generateLocalBuildScript(config)
        assertTrue(localScript.contains("src/app-debug.apk"))
        assertTrue(localScript.contains("src/app-release.aab"))

        val invalidConfig = config.copy(packageId = "INVALID")
        assertFalse(invalidConfig.isValid)
    }
}
