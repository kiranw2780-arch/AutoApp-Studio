package com.example.engine

import com.example.model.AppConfig
import com.example.model.GeneratedArtifact
import com.example.model.ZipProject
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates the complete zero-error Android + Capacitor + GitHub Actions CI/CD builder ZIP:
 * - src/www/                       (cleaned, bundled web app + manifest.json)
 * - src/android-config/            (capacitor.config.json + package.json)
 * - .github/workflows/build-android.yml (automated Gradle APK & AAB cloud builder)
 * - assets/icon.png                (optional user-selected launcher icon)
 * - README.md                      (clear 3-step guide)
 */
object AndroidPackageGenerator {

    fun generateCapacitorConfig(config: AppConfig): String {
        val json = JSONObject().apply {
            put("appId", config.packageId.trim())
            put("appName", config.appName.trim())
            put("webDir", "src/www")
            put("bundledWebRuntime", false)
            put("backgroundColor", config.themeColorHex.trim())
            put("server", JSONObject().apply {
                put("androidScheme", "https")
                put("cleartext", false)
            })
            put("android", JSONObject().apply {
                put("allowMixedContent", false)
                put("captureInput", true)
                put("backgroundColor", config.themeColorHex.trim())
            })
        }
        return json.toString(2)
    }

    fun generatePackageJson(config: AppConfig): String {
        val json = JSONObject().apply {
            put("name", config.safeFolderSlug)
            put("version", config.versionName.trim())
            put("private", true)
            put("description", "AutoApp Studio Android wrapper for ${config.appName.trim()}")
            put("scripts", JSONObject().apply {
                put("sync", "npx cap sync android")
                put("open", "npx cap open android")
            })
            put("dependencies", JSONObject().apply {
                put("@capacitor/core", "^6.2.0")
                put("@capacitor/android", "^6.2.0")
            })
            put("devDependencies", JSONObject().apply {
                put("@capacitor/cli", "^6.2.0")
            })
        }
        return json.toString(2)
    }

    fun generateWebManifest(config: AppConfig): String {
        val icons = JSONArray()
        if (config.iconBytes != null) {
            icons.put(JSONObject().apply {
                put("src", "./icon.png")
                put("sizes", "512x512")
                put("type", "image/png")
                put("purpose", "any maskable")
            })
        }
        val json = JSONObject().apply {
            put("name", config.appName.trim())
            put("short_name", config.appName.trim().take(12))
            put("start_url", "./index.html")
            put("display", "standalone")
            put("background_color", config.themeColorHex.trim())
            put("theme_color", config.themeColorHex.trim())
            put("icons", icons)
        }
        return json.toString(2)
    }

    fun generateGitHubWorkflow(config: AppConfig): String {
        val safeName = config.appName.trim().replace("\"", "'")
        val versionName = config.versionName.trim()
        val versionCode = config.versionCode.trim().toIntOrNull()?.coerceAtLeast(1) ?: 1
        val themeHex = config.themeColorHex.trim()

        return """
name: Build Android APK & AAB ($safeName)

on:
  push:
    branches: [ main, master ]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build-android:
    name: Compile APK & Play Store AAB
    runs-on: ubuntu-latest
    timeout-minutes: 25

    steps:
      - name: Checkout repository
        uses: actions/checkout@v4
        with:
          fetch-depth: 0

      - name: Set up Node.js 20
        uses: actions/setup-node@v4
        with:
          node-version: '20'

      - name: Set up Java 17 (Temurin)
        uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'

      - name: Prepare Capacitor workspace
        run: |
          cp src/android-config/package.json ./package.json
          cp src/android-config/capacitor.config.json ./capacitor.config.json
          npm install --no-audit --no-fund

      - name: Add & configure Android platform
        run: |
          if [ ! -d "android" ]; then
            npx cap add android
          fi
          npx cap sync android

      - name: Apply version & theme metadata
        run: |
          GRADLE_FILE="android/app/build.gradle"
          sed -i 's/versionCode [0-9]\+/versionCode $versionCode/' "${'$'}GRADLE_FILE"
          sed -i 's/versionName "[^"]*"/versionName "$versionName"/' "${'$'}GRADLE_FILE"
          STYLES_FILE="android/app/src/main/res/values/styles.xml"
          if [ -f "${'$'}STYLES_FILE" ]; then
            sed -i 's|<item name="colorPrimary">[^<]*</item>|<item name="colorPrimary">$themeHex</item>|g' "${'$'}STYLES_FILE"
            sed -i 's|<item name="colorPrimaryDark">[^<]*</item>|<item name="colorPrimaryDark">$themeHex</item>|g' "${'$'}STYLES_FILE"
          fi

      - name: Apply custom app icon (if provided)
        run: |
          if [ -f "assets/icon.png" ]; then
            sudo apt-get update -qq && sudo apt-get install -y -qq imagemagick || true
            for pair in "mdpi:48" "hdpi:72" "xhdpi:96" "xxhdpi:144" "xxxhdpi:192"; do
              DENSITY="${'$'}{pair%%:*}"
              SIZE="${'$'}{pair##*:}"
              OUT_DIR="android/app/src/main/res/mipmap-${'$'}DENSITY"
              mkdir -p "${'$'}OUT_DIR"
              convert assets/icon.png -resize "${'$'}{SIZE}x${'$'}{SIZE}!" "${'$'}OUT_DIR/ic_launcher.png"
              convert assets/icon.png -resize "${'$'}{SIZE}x${'$'}{SIZE}!" "${'$'}OUT_DIR/ic_launcher_round.png"
              convert assets/icon.png -resize "${'$'}{SIZE}x${'$'}{SIZE}!" "${'$'}OUT_DIR/ic_launcher_foreground.png"
            done
          fi

      - name: Build Debug APK (mobile testing)
        working-directory: android
        run: |
          chmod +x gradlew
          ./gradlew assembleDebug --no-daemon

      - name: Build Release AAB (Google Play Console)
        working-directory: android
        run: |
          ./gradlew bundleRelease --no-daemon

      - name: Sign Release AAB (if Play keystore secrets are configured)
        env:
          KEYSTORE_BASE64: ${'$'}{{ secrets.ANDROID_KEYSTORE_BASE64 }}
          KEYSTORE_PASSWORD: ${'$'}{{ secrets.ANDROID_KEYSTORE_PASSWORD }}
          KEY_ALIAS: ${'$'}{{ secrets.ANDROID_KEY_ALIAS }}
          KEY_PASSWORD: ${'$'}{{ secrets.ANDROID_KEY_PASSWORD }}
        run: |
          AAB_PATH="android/app/build/outputs/bundle/release/app-release.aab"
          if [ -n "${'$'}KEYSTORE_BASE64" ] && [ -n "${'$'}KEY_ALIAS" ]; then
            echo "${'$'}KEYSTORE_BASE64" | base64 -d > upload-keystore.jks
            jarsigner -verbose -sigalg SHA256withRSA -digestalg SHA-256 \
              -keystore upload-keystore.jks \
              -storepass "${'$'}KEYSTORE_PASSWORD" \
              -keypass "${'$'}KEY_PASSWORD" \
              "${'$'}AAB_PATH" "${'$'}KEY_ALIAS"
            rm -f upload-keystore.jks
            echo "Signed AAB ready for Google Play Console."
          else
            echo "Built unsigned AAB. Add ANDROID_KEYSTORE_BASE64 secrets to auto-sign for Play Console."
          fi

      - name: Place compiled APK & AAB directly inside src/ folder
        run: |
          mkdir -p src
          cp android/app/build/outputs/apk/debug/app-debug.apk src/app-debug.apk
          cp android/app/build/outputs/bundle/release/app-release.aab src/app-release.aab
          ls -lh src/app-debug.apk src/app-release.aab

      - name: Commit compiled APK & AAB back to src/ folder
        run: |
          git config user.name "AutoApp Studio Bot"
          git config user.email "actions@users.noreply.github.com"
          git add -f src/app-debug.apk src/app-release.aab
          if ! git diff --cached --quiet; then
            git commit -m "chore: update src/app-debug.apk and src/app-release.aab [skip ci]"
            git push
          fi

      - name: Upload app-debug.apk artifact
        uses: actions/upload-artifact@v4
        with:
          name: app-debug-apk
          path: src/app-debug.apk
          if-no-files-found: error

      - name: Upload app-release.aab artifact
        uses: actions/upload-artifact@v4
        with:
          name: app-release-aab
          path: src/app-release.aab
          if-no-files-found: error
""".trimStart()
    }

    fun generateLocalBuildScript(config: AppConfig): String {
        val versionName = config.versionName.trim()
        val versionCode = config.versionCode.trim().toIntOrNull()?.coerceAtLeast(1) ?: 1
        return """
#!/usr/bin/env bash
set -euo pipefail

# AutoApp Studio — Local Android APK & AAB Builder
# Builds real Gradle binaries and copies them directly into src/:
#   - src/app-debug.apk    (direct mobile install & testing)
#   - src/app-release.aab  (Google Play Console upload)

ROOT_DIR="${'$'}(cd "${'$'}(dirname "${'$'}0")/.." && pwd)"
cd "${'$'}ROOT_DIR"

echo "1/4 Preparing Capacitor workspace..."
cp src/android-config/package.json ./package.json
cp src/android-config/capacitor.config.json ./capacitor.config.json
npm install --no-audit --no-fund

echo "2/4 Syncing Android project..."
if [ ! -d "android" ]; then
  npx cap add android
fi
npx cap sync android

GRADLE_FILE="android/app/build.gradle"
sed -i.bak 's/versionCode [0-9]\+/versionCode $versionCode/' "${'$'}GRADLE_FILE" && rm -f "${'$'}GRADLE_FILE.bak"
sed -i.bak 's/versionName "[^"]*"/versionName "$versionName"/' "${'$'}GRADLE_FILE" && rm -f "${'$'}GRADLE_FILE.bak"

echo "3/4 Compiling APK & AAB with Gradle..."
cd android
chmod +x gradlew
./gradlew assembleDebug bundleRelease --no-daemon
cd "${'$'}ROOT_DIR"

echo "4/4 Copying outputs into src/..."
cp android/app/build/outputs/apk/debug/app-debug.apk src/app-debug.apk
cp android/app/build/outputs/bundle/release/app-release.aab src/app-release.aab

echo "Done! Real binaries are ready inside src/:"
ls -lh src/app-debug.apk src/app-release.aab
""".trimStart()
    }

    fun generateOutputNotice(config: AppConfig): String {
        return """
# Where to find `src/app-debug.apk` and `src/app-release.aab`

AutoApp Studio never inserts fake or corrupted `.apk` / `.aab` placeholders into the ZIP because Android refuses to install invalid APKs and Google Play Console strictly rejects invalid or unsigned AABs.

Instead, **real Gradle-compiled binaries are written directly to this `src/` folder**:
- `src/app-debug.apk` — Install directly on Android for testing
- `src/app-release.aab` — Mandatory format for Google Play Console upload

## Option 1: Free Cloud Build (No Android Studio needed)
1. Upload this ZIP's contents (including `.github/workflows/build-android.yml`) to a GitHub repository.
2. GitHub Actions automatically compiles both binaries, saves them to:
   - `src/app-debug.apk`
   - `src/app-release.aab`
   commits them straight back into your repository's `src/` folder, and attaches downloadable Artifacts in the **Actions** tab.
3. Optional Google Play auto-signing: add repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`.

## Option 2: Build Locally on Computer
Run:
```bash
chmod +x src/build-local.sh
./src/build-local.sh
```
This builds **${config.appName.trim()}** (`${config.packageId.trim()}`) and places real `app-debug.apk` and `app-release.aab` directly inside `src/`.
""".trimIndent()
    }

    fun generateReadme(config: AppConfig, project: ZipProject): String {
        return """
# ${config.appName.trim()} — AutoApp Studio Android Package

Generated with **AutoApp Studio** (Zero-Code ZIP-to-App & Play Store Builder).

## App Configuration
- **App Name:** ${config.appName.trim()}
- **Package ID:** `${config.packageId.trim()}`
- **Version:** `${config.versionName.trim()}` (Build `${config.versionCode.trim()}`)
- **Theme Color:** `${config.themeColorHex.trim()}`
- **Source Files Bundled:** ${project.files.size} files (${project.bundleSummary.totalFixedPaths} paths auto-fixed)

## Get Your Real APK & AAB in `src/` (2 Minutes, Free)

1. **Create a free GitHub repository** (e.g. `${config.safeFolderSlug}`).
2. **Extract this ZIP** and upload all folders (including `.github/workflows/build-android.yml`) to the root of your repository.
3. **Open the `Actions` tab** on GitHub. Wait ~2 minutes — GitHub's Gradle runner automatically compiles and **commits both binaries straight into `src/`** (and offers one-click Artifact downloads):
   - `src/app-debug.apk` — Download directly on your phone and install for testing
   - `src/app-release.aab` — Ready for Google Play Console upload (add keystore secrets to auto-sign)

## Optional: Auto-Sign `src/app-release.aab` for Google Play
In your GitHub repo go to **Settings → Secrets and variables → Actions** and add:
- `ANDROID_KEYSTORE_BASE64` — base64 of your `.jks` upload keystore
- `ANDROID_KEYSTORE_PASSWORD` — keystore password
- `ANDROID_KEY_ALIAS` — key alias
- `ANDROID_KEY_PASSWORD` — key password

## Local Build Alternative
Run `chmod +x src/build-local.sh && ./src/build-local.sh` on a computer with Node 20, Java 17, and Android SDK installed to output `src/app-debug.apk` and `src/app-release.aab` directly into `src/`.

## Folder Structure
- `src/www/` — Cleaned, auto-bundled web app (`index.html`, assets, `manifest.json`)
- `src/android-config/` — Capacitor configuration (`capacitor.config.json`, `package.json`)
- `src/build-local.sh` — One-command local Gradle APK & AAB compiler writing into `src/`
- `src/OUTPUT_FILES.md` — Details on compiled `src/app-debug.apk` & `src/app-release.aab`
- `.github/workflows/build-android.yml` — Automated cloud Gradle builder that commits real APK & AAB to `src/`
- `assets/icon.png` — Custom app icon (if uploaded)
""".trimIndent()
    }

    fun buildPreviewArtifacts(config: AppConfig): List<GeneratedArtifact> {
        return listOf(
            GeneratedArtifact(
                path = ".github/workflows/build-android.yml",
                title = "build-android.yml",
                content = generateGitHubWorkflow(config),
                language = "YAML"
            ),
            GeneratedArtifact(
                path = "src/build-local.sh",
                title = "build-local.sh",
                content = generateLocalBuildScript(config),
                language = "SH"
            ),
            GeneratedArtifact(
                path = "src/android-config/capacitor.config.json",
                title = "capacitor.config.json",
                content = generateCapacitorConfig(config),
                language = "JSON"
            ),
            GeneratedArtifact(
                path = "src/android-config/package.json",
                title = "package.json",
                content = generatePackageJson(config),
                language = "JSON"
            ),
            GeneratedArtifact(
                path = "src/www/manifest.json",
                title = "manifest.json",
                content = generateWebManifest(config),
                language = "JSON"
            )
        )
    }

    fun writeBuilderZip(
        project: ZipProject,
        config: AppConfig,
        outputStream: OutputStream
    ) {
        ZipOutputStream(outputStream.buffered()).use { zos ->
            // 1. src/www/ — cleaned & auto-bundled index.html + all original assets + manifest.json
            val bundledHtml = project.bundleSummary.bundledHtml.ifEmpty {
                project.files[project.entryPath]?.textContent() ?: ""
            }
            putTextEntry(zos, "src/www/index.html", bundledHtml)
            putTextEntry(zos, "src/www/manifest.json", generateWebManifest(config))

            for ((normalizedPath, file) in project.files) {
                if (normalizedPath == project.entryPath) continue
                putBinaryEntry(zos, "src/www/$normalizedPath", file.bytes)
            }

            if (config.iconBytes != null) {
                putBinaryEntry(zos, "src/www/icon.png", config.iconBytes)
                putBinaryEntry(zos, "assets/icon.png", config.iconBytes)
            }

            // 2. src/android-config/ — Capacitor config & package.json
            putTextEntry(zos, "src/android-config/capacitor.config.json", generateCapacitorConfig(config))
            putTextEntry(zos, "src/android-config/package.json", generatePackageJson(config))

            // 3. src/build-local.sh + src/OUTPUT_FILES.md — local Gradle builder & output path guide
            putTextEntry(zos, "src/build-local.sh", generateLocalBuildScript(config))
            putTextEntry(zos, "src/OUTPUT_FILES.md", generateOutputNotice(config))

            // 4. .github/workflows/build-android.yml — automated cloud builder writing real APK & AAB into src/
            putTextEntry(zos, ".github/workflows/build-android.yml", generateGitHubWorkflow(config))

            // 5. README.md — clear instructions
            putTextEntry(zos, "README.md", generateReadme(config, project))
        }
    }

    private fun putTextEntry(zos: ZipOutputStream, path: String, content: String) {
        putBinaryEntry(zos, path, content.toByteArray(Charsets.UTF_8))
    }

    private fun putBinaryEntry(zos: ZipOutputStream, path: String, bytes: ByteArray) {
        val entry = ZipEntry(path)
        zos.putNextEntry(entry)
        zos.write(bytes)
        zos.closeEntry()
    }
}
