package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.CronoFormat
import com.example.data.model.CronoLogPrefs
import com.example.data.model.DigitFontOption
import com.example.data.model.SaveMode
import com.example.data.model.ThemeMode
import com.example.ui.theme.ConfirmGreen
import com.example.ui.theme.DigitColorPresets
import com.example.ui.theme.LocalCronoColors
import com.example.ui.theme.SurfaceColorPresets
import com.example.ui.theme.TABULAR_NO_SLASH_ZERO
import com.example.ui.theme.fontFamilyFor
import com.example.ui.theme.fontWeightFromInt
import com.example.util.ShareAndExportHelper
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    prefs: CronoLogPrefs,
    isOverlayVisible: Boolean,
    hasMicPerm: Boolean,
    hasOverlayPerm: Boolean,
    hasNotifPerm: Boolean,
    onDismiss: () -> Unit,
    onOpacityChange: (Int) -> Unit,
    onDigitFontChange: (DigitFontOption) -> Unit,
    onDigitWeightChange: (Int) -> Unit,
    onDigitColorChange: (String) -> Unit,
    onSurfaceColorChange: (String) -> Unit,
    onShowUnitsChange: (Boolean) -> Unit,
    onResetStyle: () -> Unit,
    onBlurEnabledChange: (Boolean) -> Unit,
    onCompactChange: (Boolean) -> Unit,
    onSyncAudioChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSaveModeChange: (SaveMode) -> Unit,
    onPickSafFolder: () -> Unit,
    onClearSafFolder: () -> Unit,
    onToggleOverlay: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = LocalCronoColors.current

    var customHexTarget by remember { mutableStateOf<CustomHexTarget?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.panelSurface,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.action_settings),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = colors.textSecondary
                    )
                }
            }

            HorizontalDivider(color = colors.subtleBorder)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                // A. Transparencia
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(stringResource(R.string.settings_section_transparency))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_opacity_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${prefs.opacity}%",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFeatureSettings = TABULAR_NO_SLASH_ZERO
                            ),
                            color = colors.textPrimary
                        )
                    }

                    Slider(
                        value = prefs.opacity.toFloat(),
                        onValueChange = { onOpacityChange(it.roundToInt()) },
                        valueRange = 5f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.textPrimary,
                            activeTrackColor = colors.textPrimary,
                            inactiveTrackColor = colors.subtleBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("opacity_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PresetOptionButton(
                            label = "${stringResource(R.string.settings_preset_glass)} 18%",
                            selected = prefs.opacity == 18,
                            onClick = { onOpacityChange(18) },
                            modifier = Modifier.weight(1f)
                        )
                        PresetOptionButton(
                            label = "${stringResource(R.string.settings_preset_subtle)} 55%",
                            selected = prefs.opacity == 55,
                            onClick = { onOpacityChange(55) },
                            modifier = Modifier.weight(1f)
                        )
                        PresetOptionButton(
                            label = "${stringResource(R.string.settings_preset_solid)} 96%",
                            selected = prefs.opacity == 96,
                            onClick = { onOpacityChange(96) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = colors.subtleBorder)

                // B. Tipografía y colores
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsSectionHeader(stringResource(R.string.settings_section_style))
                        TextButton(onClick = onResetStyle) {
                            Text(
                                text = stringResource(R.string.action_restore_defaults),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textSecondary
                            )
                        }
                    }

                    // 5 fonts with live "05:24" preview
                    Text(
                        text = stringResource(R.string.settings_digit_font),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DigitFontOption.entries.forEach { option ->
                            val selected = prefs.fontOption == option
                            Surface(
                                onClick = { onDigitFontChange(option) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) colors.textPrimary else colors.canvas,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) colors.textPrimary else colors.subtleBorder
                                ),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "05:24",
                                        fontFamily = fontFamilyFor(option),
                                        fontWeight = fontWeightFromInt(prefs.digitWeight),
                                        fontSize = 20.sp,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFeatureSettings = TABULAR_NO_SLASH_ZERO
                                        ),
                                        color = if (selected) colors.canvas else colors.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) colors.canvas.copy(alpha = 0.8f) else colors.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Weight selector
                    Text(
                        text = stringResource(R.string.settings_digit_weight),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val weights = listOf(
                            400 to stringResource(R.string.settings_weight_light),
                            600 to stringResource(R.string.settings_weight_medium),
                            700 to stringResource(R.string.settings_weight_bold)
                        )
                        weights.forEach { (weight, label) ->
                            PresetOptionButton(
                                label = label,
                                selected = prefs.digitWeight == weight,
                                onClick = { onDigitWeightChange(weight) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Digit color presets + custom hex
                    ColorSwatchSelector(
                        title = stringResource(R.string.settings_digit_color),
                        presets = DigitColorPresets,
                        selectedValue = prefs.digitColor,
                        isDarkTheme = prefs.isDarkTheme,
                        autoColorPreview = if (prefs.isDarkTheme) Color.White else Color.Black,
                        onSelectPreset = onDigitColorChange,
                        onSelectCustom = {
                            customHexTarget = CustomHexTarget.DIGIT
                        }
                    )

                    // Surface color presets + custom hex
                    ColorSwatchSelector(
                        title = stringResource(R.string.settings_surface_color),
                        presets = SurfaceColorPresets,
                        selectedValue = prefs.surfaceColor,
                        isDarkTheme = prefs.isDarkTheme,
                        autoColorPreview = if (prefs.isDarkTheme) Color(0xFF0C0F16) else Color.White,
                        onSelectPreset = onSurfaceColorChange,
                        onSelectCustom = {
                            customHexTarget = CustomHexTarget.SURFACE
                        }
                    )

                    SwitchSettingRow(
                        title = stringResource(R.string.settings_show_units),
                        checked = prefs.showUnitLabels,
                        onCheckedChange = onShowUnitsChange
                    )
                }

                HorizontalDivider(color = colors.subtleBorder)

                // C. Preferencias generales
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(stringResource(R.string.settings_section_general))

                    SwitchSettingRow(
                        title = stringResource(R.string.settings_frosted_glass),
                        checked = prefs.blurEnabled,
                        onCheckedChange = onBlurEnabledChange
                    )
                    SwitchSettingRow(
                        title = stringResource(R.string.settings_compact_mode),
                        checked = prefs.isCompact,
                        onCheckedChange = onCompactChange
                    )
                    SwitchSettingRow(
                        title = stringResource(R.string.settings_sync_audio),
                        subtitle = stringResource(R.string.settings_sync_audio_desc),
                        checked = prefs.syncRecordWithTimer,
                        onCheckedChange = onSyncAudioChange
                    )

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.settings_appearance),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PresetOptionButton(
                            label = stringResource(R.string.settings_theme_dark),
                            selected = prefs.isDarkTheme,
                            onClick = { onThemeModeChange(ThemeMode.DARK) },
                            modifier = Modifier.weight(1f)
                        )
                        PresetOptionButton(
                            label = stringResource(R.string.settings_theme_light),
                            selected = !prefs.isDarkTheme,
                            onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = colors.subtleBorder)

                // D. Dónde guardar las grabaciones
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(stringResource(R.string.settings_section_storage))

                    StorageModeOption(
                        title = stringResource(R.string.settings_storage_app),
                        subtitle = stringResource(R.string.settings_storage_app_desc),
                        selected = prefs.saveModeOption == SaveMode.APP,
                        onClick = { onSaveModeChange(SaveMode.APP) }
                    )
                    StorageModeOption(
                        title = stringResource(R.string.settings_storage_folder),
                        subtitle = if (!prefs.saveFolderUri.isNullOrBlank()) {
                            stringResource(
                                R.string.settings_folder_selected,
                                ShareAndExportHelper.readableFolderName(prefs.saveFolderUri)
                            )
                        } else {
                            stringResource(R.string.settings_storage_folder_desc)
                        },
                        selected = prefs.saveModeOption == SaveMode.FOLDER,
                        onClick = {
                            if (prefs.saveFolderUri.isNullOrBlank()) {
                                onPickSafFolder()
                            } else {
                                onSaveModeChange(SaveMode.FOLDER)
                            }
                        }
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickSafFolder,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            border = BorderStroke(1.dp, colors.subtleBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(
                                    if (prefs.saveFolderUri.isNullOrBlank()) R.string.settings_folder_choose
                                    else R.string.settings_folder_change
                                ),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (!prefs.saveFolderUri.isNullOrBlank()) {
                            TextButton(onClick = onClearSafFolder) {
                                Text(
                                    text = stringResource(R.string.settings_folder_remove),
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    StorageModeOption(
                        title = stringResource(R.string.settings_storage_public),
                        subtitle = stringResource(R.string.settings_storage_public_desc),
                        selected = prefs.saveModeOption == SaveMode.PUBLIC,
                        onClick = { onSaveModeChange(SaveMode.PUBLIC) }
                    )
                }

                HorizontalDivider(color = colors.subtleBorder)

                // E. Modo flotante
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(stringResource(R.string.settings_section_overlay))
                    Button(
                        onClick = onToggleOverlay,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.textPrimary,
                            contentColor = colors.canvas
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureInPictureAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (isOverlayVisible) R.string.settings_overlay_close
                                else R.string.settings_overlay_open
                            ),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                HorizontalDivider(color = colors.subtleBorder)

                // F. Privacidad y segundo plano (Play-ready transparency)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader(stringResource(R.string.settings_section_privacy))

                    Text(
                        text = stringResource(R.string.settings_privacy_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PermissionStatusText(stringResource(R.string.settings_perm_status_mic), hasMicPerm)
                        PermissionStatusText(stringResource(R.string.settings_perm_status_overlay), hasOverlayPerm)
                        PermissionStatusText(stringResource(R.string.settings_perm_status_notif), hasNotifPerm)
                    }

                    OutlinedButton(
                        onClick = onOpenBatterySettings,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.subtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BatterySaver,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_battery_guide),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.settings_battery_guide_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 2
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                    )
                }
            }
        }
    }

    // Custom Hex Color Dialog
    customHexTarget?.let { target ->
        val initial = if (target == CustomHexTarget.DIGIT) {
            if (prefs.digitColor.equals("auto", true)) "#FFFFFF" else prefs.digitColor
        } else {
            if (prefs.surfaceColor.equals("auto", true)) "#0C0F16" else prefs.surfaceColor
        }
        var hexInput by remember(target) { mutableStateOf(initial) }
        val parsedInt = CronoFormat.parseHexColorInt(hexInput)

        AlertDialog(
            onDismissRequest = { customHexTarget = null },
            containerColor = colors.panelSurface,
            title = {
                Text(
                    if (target == CustomHexTarget.DIGIT) {
                        stringResource(R.string.settings_digit_color)
                    } else {
                        stringResource(R.string.settings_surface_color)
                    }
                )
            },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(parsedInt?.let { Color(it) } ?: colors.subtleBorder)
                            .border(1.dp, colors.subtleBorder, CircleShape)
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { if (it.length <= 9) hexInput = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.settings_hex_hint)) },
                        isError = hexInput.isNotBlank() && parsedInt == null,
                        modifier = Modifier.weight(1f)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = if (hexInput.startsWith("#")) hexInput.uppercase() else "#${hexInput.uppercase()}"
                        if (target == CustomHexTarget.DIGIT) {
                            onDigitColorChange(cleaned)
                        } else {
                            onSurfaceColorChange(cleaned)
                        }
                        customHexTarget = null
                    },
                    enabled = parsedInt != null
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { customHexTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

private enum class CustomHexTarget { DIGIT, SURFACE }

@Composable
private fun SettingsSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = LocalCronoColors.current.textPrimary
    )
}

@Composable
private fun PresetOptionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCronoColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) colors.textPrimary else colors.canvas,
        border = BorderStroke(1.dp, if (selected) colors.textPrimary else colors.subtleBorder),
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = TABULAR_NO_SLASH_ZERO,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) colors.canvas else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ColorSwatchSelector(
    title: String,
    presets: List<Pair<String, String>>,
    selectedValue: String,
    isDarkTheme: Boolean,
    autoColorPreview: Color,
    onSelectPreset: (String) -> Unit,
    onSelectCustom: () -> Unit
) {
    val colors = LocalCronoColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presets.forEach { (hex, name) ->
                val isSelected = selectedValue.equals(hex, ignoreCase = true)
                val swatchColor = if (hex == "auto") {
                    autoColorPreview
                } else {
                    CronoFormat.parseHexColorInt(hex)?.let { Color(it) } ?: autoColorPreview
                }
                val isLight = CronoFormat.isLightColor(
                    if (hex == "auto") {
                        if (isDarkTheme && title.contains("números", true)) 0xFFFFFFFF.toInt()
                        else if (!isDarkTheme && title.contains("números", true)) 0xFF000000.toInt()
                        else if (isDarkTheme) 0xFF0C0F16.toInt() else 0xFFFFFFFF.toInt()
                    } else {
                        CronoFormat.parseHexColorInt(hex) ?: 0xFF000000.toInt()
                    }
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectPreset(hex) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) colors.textPrimary else colors.subtleBorder,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = if (isLight) Color.Black else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) colors.textPrimary else colors.textSecondary
                    )
                }
            }

            // Custom hex "Otro"
            val isCustom = presets.none { it.first.equals(selectedValue, ignoreCase = true) }
            val customColor = CronoFormat.parseHexColorInt(selectedValue)?.let { Color(it) }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onSelectCustom)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(customColor ?: colors.canvas)
                        .border(
                            width = if (isCustom) 2.5.dp else 1.dp,
                            color = if (isCustom) colors.textPrimary else colors.subtleBorder,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isCustom && customColor != null) {
                            if (CronoFormat.isLightColor(CronoFormat.parseHexColorInt(selectedValue) ?: 0)) Color.Black else Color.White
                        } else colors.textSecondary
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.settings_color_custom),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCustom) colors.textPrimary else colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalCronoColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StorageModeOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalCronoColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = colors.canvas,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) colors.textPrimary else colors.subtleBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusText(label: String, granted: Boolean) {
    val colors = LocalCronoColors.current
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Text(
            text = stringResource(
                if (granted) R.string.settings_perm_granted else R.string.settings_perm_missing
            ),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (granted) ConfirmGreen else colors.textSecondary
        )
    }
}
