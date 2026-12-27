package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.AndroidPackageGenerator
import com.example.model.AppConfig
import com.example.model.GeneratedArtifact
import com.example.model.ZipProject
import com.example.ui.theme.AmberDimContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanDimContainer
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDimContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseError
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ExportStepContent(
    project: ZipProject,
    appConfig: AppConfig,
    selectedConfigTab: Int,
    isExporting: Boolean,
    lastExportName: String?,
    onAppNameChange: (String) -> Unit,
    onPackageIdChange: (String) -> Unit,
    onVersionNameChange: (String) -> Unit,
    onVersionCodeChange: (String) -> Unit,
    onThemeColorChange: (String) -> Unit,
    onPickAppIcon: () -> Unit,
    onRemoveAppIcon: () -> Unit,
    onLaunchFullscreen: () -> Unit,
    onDownloadZip: () -> Unit,
    onShareZip: () -> Unit,
    onSelectConfigTab: (Int) -> Unit,
    onInspectArtifact: (GeneratedArtifact) -> Unit,
    onCopiedMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val artifacts = remember(appConfig) {
        AndroidPackageGenerator.buildPreviewArtifacts(appConfig)
    }
    val activeArtifact = artifacts.getOrElse(selectedConfigTab) { artifacts.first() }
    val iconBitmap = remember(appConfig.iconBytes) {
        appConfig.iconBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = EmeraldPrimary,
        unfocusedBorderColor = SlateBorder,
        focusedLabelColor = EmeraldBright,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = EmeraldPrimary,
        focusedContainerColor = SlateSurfaceElevated,
        unfocusedContainerColor = SlateSurfaceElevated,
        errorBorderColor = RoseError,
        errorLabelColor = RoseError
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. App Configuration Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, SlateBorder)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(EmeraldDimContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Android,
                            contentDescription = null,
                            tint = EmeraldBright,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "App Configuration",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Embedded into Capacitor, manifest.json & Gradle CI/CD",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                // App Icon Uploader Row
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = SlateSurfaceElevated,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val parsedTheme = remember(appConfig.themeColorHex) {
                            runCatching { Color(AndroidColor.parseColor(appConfig.themeColorHex)) }
                                .getOrDefault(EmeraldPrimary)
                        }
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (iconBitmap == null) {
                                        Brush.linearGradient(
                                            listOf(parsedTheme, parsedTheme.copy(alpha = 0.65f))
                                        )
                                    } else {
                                        Brush.linearGradient(listOf(SlateSurface, SlateSurface))
                                    }
                                )
                                .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                                .clickable(onClick = onPickAppIcon)
                                .testTag("app_icon_preview_box"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (iconBitmap != null) {
                                Image(
                                    bitmap = iconBitmap,
                                    contentDescription = "Selected app icon",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = "Upload PNG app icon",
                                    tint = ObsidianBg,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App Icon (PNG / JPG)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = appConfig.iconFileName ?: "512×512 recommended for Play Store",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (iconBitmap != null) {
                                IconButton(
                                    onClick = onRemoveAppIcon,
                                    modifier = Modifier.testTag("remove_icon_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove app icon",
                                        tint = TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onPickAppIcon,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, SlateBorder),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pick_app_icon_button")
                            ) {
                                Text(
                                    text = if (iconBitmap != null) "Change" else "Upload",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanSecondary
                                )
                            }
                        }
                    }
                }

                // App Name
                OutlinedTextField(
                    value = appConfig.appName,
                    onValueChange = onAppNameChange,
                    label = { Text("App Name (max 30 chars)") },
                    placeholder = { Text("My Awesome App") },
                    singleLine = true,
                    isError = !appConfig.isAppNameValid,
                    supportingText = if (!appConfig.isAppNameValid) {
                        { Text("Enter 2–30 characters for your launcher name.") }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_app_name")
                )

                // Package ID
                OutlinedTextField(
                    value = appConfig.packageId,
                    onValueChange = onPackageIdChange,
                    label = { Text("Package ID (Play Store Unique ID)") },
                    placeholder = { Text("com.company.myapp") },
                    singleLine = true,
                    isError = !appConfig.isPackageIdValid,
                    supportingText = {
                        Text(
                            if (appConfig.isPackageIdValid) {
                                "Valid reverse-domain identifier"
                            } else {
                                "Use lowercase format like com.company.myapp"
                            }
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_package_id")
                )

                // Version Name & Version Code
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = appConfig.versionName,
                        onValueChange = onVersionNameChange,
                        label = { Text("Version Name") },
                        placeholder = { Text("1.0.0") },
                        singleLine = true,
                        isError = !appConfig.isVersionNameValid,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("input_version_name")
                    )

                    OutlinedTextField(
                        value = appConfig.versionCode,
                        onValueChange = onVersionCodeChange,
                        label = { Text("Version Code") },
                        placeholder = { Text("1") },
                        singleLine = true,
                        isError = !appConfig.isVersionCodeValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_version_code")
                    )
                }

                // Theme Color Swatch Picker + Hex Input
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Theme Color",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = appConfig.themeColorHex,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBright
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppConfig.ThemeSwatches.forEach { hex ->
                            val swatchColor = remember(hex) { Color(AndroidColor.parseColor(hex)) }
                            val selected = appConfig.themeColorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else SlateBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { onThemeColorChange(hex) }
                                    .testTag("color_swatch_${hex.removePrefix("#")}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected color $hex",
                                        tint = if (hex == "#0F172A") Color.White else ObsidianBg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = appConfig.themeColorHex,
                        onValueChange = onThemeColorChange,
                        label = { Text("Custom Hex Color") },
                        placeholder = { Text("#10B981") },
                        singleLine = true,
                        isError = !appConfig.isThemeColorValid,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_theme_color")
                    )
                }
            }
        }

        // 2. Primary Export Actions Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Export Your Android Package",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Bundles src/www/ (${project.files.size} files), src/android-config/, src/build-local.sh, and an automated GitHub Actions workflow that outputs real compiled APK & AAB files directly into src/.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = SlateSurfaceElevated,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Compiled Output Targets (Real Gradle Binaries)",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TextMuted
                        )
                        Text(
                            text = "• src/app-debug.apk — Install directly on mobile\n• src/app-release.aab — Google Play Console upload",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 17.sp
                            ),
                            color = EmeraldBright
                        )
                    }
                }

                // Button 1: Launch Fullscreen Web App
                OutlinedButton(
                    onClick = onLaunchFullscreen,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CyanDimContainer.copy(alpha = 0.4f),
                        contentColor = CyanSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("export_launch_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Launch Fullscreen Web App",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                // Button 2: Download Complete Android Builder ZIP + Quick Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onDownloadZip,
                        enabled = appConfig.isValid && !isExporting,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = ObsidianBg,
                            disabledContainerColor = SlateSurfaceElevated,
                            disabledContentColor = TextMuted
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("download_builder_zip_button")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                color = ObsidianBg,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isExporting) "Packaging ZIP…" else "Download Builder ZIP",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SlateSurfaceElevated,
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        IconButton(
                            onClick = onShareZip,
                            enabled = appConfig.isValid && !isExporting,
                            modifier = Modifier
                                .size(56.dp)
                                .testTag("share_builder_zip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share Android Builder ZIP",
                                tint = if (appConfig.isValid) TextPrimary else TextMuted,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = lastExportName != null) {
                    lastExportName?.let { savedName ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldDimContainer,
                            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldBright,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Ready: $savedName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. 3-Step Visual Guide: Get APK & AAB in 2 Minutes
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, SlateBorder)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = AmberDimContainer,
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "FREE CLOUD BUILD",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = AmberWarning,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "Get your APK & AAB in 2 minutes",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                GuideStepRow(
                    number = "1",
                    title = "Upload ZIP contents to GitHub",
                    subtitle = "Create a free repo, unzip the downloaded bundle, and upload all folders (including .github/workflows/).",
                    accent = CyanSecondary,
                    icon = Icons.Rounded.Upload
                )
                GuideStepRow(
                    number = "2",
                    title = "GitHub Actions builds & saves into src/",
                    subtitle = "Cloud servers compile with Gradle and automatically commit real src/app-debug.apk and src/app-release.aab back to your repo.",
                    accent = AmberWarning,
                    icon = Icons.Rounded.PlayArrow
                )
                GuideStepRow(
                    number = "3",
                    title = "Download APK & Play Store AAB",
                    subtitle = "Grab src/app-debug.apk directly on mobile to install, and src/app-release.aab for Google Play Console (or run src/build-local.sh locally).",
                    accent = EmeraldBright,
                    icon = Icons.Rounded.Download
                )
            }
        }

        // 4. Generated Config & Workflow Inspector
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, SlateBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = CyanSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Generated Files Preview",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    IconButton(
                        onClick = {
                            copyToClipboard(context, activeArtifact.title, activeArtifact.content)
                            onCopiedMessage("Copied ${activeArtifact.title}")
                        },
                        modifier = Modifier.testTag("copy_generated_code_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy ${activeArtifact.title}",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    artifacts.forEachIndexed { idx, artifact ->
                        val selected = idx == selectedConfigTab
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) CyanDimContainer else SlateSurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (selected) CyanSecondary.copy(alpha = 0.6f) else SlateBorder
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { onSelectConfigTab(idx) }
                                .testTag("config_tab_$idx")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = artifact.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) CyanSecondary else TextSecondary
                                )
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onInspectArtifact(activeArtifact) },
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeArtifact.path,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "TAP TO EXPAND",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = TextMuted
                            )
                        }
                        Text(
                            text = activeArtifact.content.lineSequence().take(14).joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            ),
                            color = TextSecondary,
                            maxLines = 14,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideStepRow(
    number: String,
    title: String,
    subtitle: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SlateSurfaceElevated)
            .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(17.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Step $number: $title",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}
