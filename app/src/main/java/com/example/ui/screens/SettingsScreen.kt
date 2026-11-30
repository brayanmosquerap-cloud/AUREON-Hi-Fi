package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppearancePreferences
import com.example.model.OutputDeviceInfo
import com.example.model.SidebarSection
import com.example.model.UserPreferences
import com.example.ui.components.AccentColorCustomizationSection
import com.example.ui.components.AppearanceLivePreview
import com.example.ui.components.SidebarCustomizationSection
import com.example.ui.theme.AureonColors
import com.example.ui.theme.AureonMonoFontFamily
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters

/**
 * Simplified, design-protected SettingsScreen covering Appearance (AMOLED theme, Dynamic Colors,
 * Accent Color customization with live preview, Sidebar customization), Library, Audio, and Application.
 * Locked visual parameters and gesture physics are intentionally omitted to protect AUREON Hi-Fi's identity.
 */
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    appearance: AppearancePreferences,
    outputDevices: List<OutputDeviceInfo>,
    cacheSizeBytes: Long,
    totalTracksCount: Int,
    totalAlbumsCount: Int,
    onUpdatePreferences: ((UserPreferences) -> UserPreferences) -> Unit,
    onSetAmoledMode: (Boolean) -> Unit,
    onSetDynamicColorsEnabled: (Boolean) -> Unit,
    onSelectPresetAccent: (Int) -> Unit,
    onApplyCustomAccent: (Int) -> Unit,
    onSetSidebarSectionVisible: (SidebarSection, Boolean) -> Unit,
    onResetSidebarDefaults: () -> Unit,
    onResetAll: () -> Unit,
    onOpenFolders: () -> Unit,
    onRescanLibrary: () -> Unit,
    onClearCaches: () -> Unit,
    onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Configuración",
                color = AureonColors.TextPrimary,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "Personalización cromática, barra lateral, biblioteca local y motor de reproducción Media3.",
                color = AureonColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        // 1. APARIENCIA (Tema, Colores dinámicos, Color de acento, Vista previa en tiempo real, Barra lateral)
        item {
            SettingsSectionCard(title = "Apariencia") {
                SettingsSwitchRow(
                    title = "Fondo AMOLED puro (#000000)",
                    subtitle = "Desactívalo para utilizar fondo grafito oscuro (#09090B).",
                    checked = appearance.amoledMode,
                    onCheckedChange = onSetAmoledMode,
                    switchTestTag = "settings_amoled_switch",
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_dynamic_colors_title),
                    subtitle = stringResource(R.string.settings_dynamic_colors_desc),
                    checked = appearance.dynamicColorsEnabled,
                    onCheckedChange = onSetDynamicColorsEnabled,
                    switchTestTag = "settings_dynamic_colors_switch",
                )
                AccentColorCustomizationSection(
                    appearance = appearance,
                    onSelectPresetColor = onSelectPresetAccent,
                    onApplyCustomColor = onApplyCustomAccent,
                )
                AppearanceLivePreview()
                Spacer(modifier = Modifier.height(4.dp))
                SidebarCustomizationSection(
                    sidebarPreferences = appearance.sidebarPreferences,
                    onToggleSectionVisibility = onSetSidebarSectionVisible,
                    onResetDefaults = onResetSidebarDefaults,
                )
            }
        }

        // 2. BIBLIOTECA
        item {
            SettingsSectionCard(title = "Biblioteca local") {
                Text(
                    text = "Indexado local: ${Formatters.formatAlbumCount(totalAlbumsCount)} · ${Formatters.formatTrackCount(totalTracksCount)}",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Caché de carátulas en disco: ${Formatters.formatFileSize(cacheSizeBytes)}",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onOpenFolders,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extended.dynamicAccent,
                            contentColor = extended.onDynamicAccent,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gestionar carpetas")
                    }
                    OutlinedButton(onClick = onRescanLibrary, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = AureonColors.TextPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Escaneo manual", color = AureonColors.TextPrimary)
                    }
                    OutlinedButton(onClick = onClearCaches, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = AureonColors.TextPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Limpiar caché", color = AureonColors.TextPrimary)
                    }
                }
            }
        }

        // 3. AUDIO
        item {
            SettingsSectionCard(title = "Audio y motor de reproducción") {
                SettingsSwitchRow(
                    title = "Reproducir al seleccionar álbum",
                    subtitle = "Inicia automáticamente la reproducción al confirmar un álbum centrado. Si se desactiva, puedes explorar álbumes sin interrumpir la canción actual.",
                    checked = preferences.autoPlayOnAlbumSelect,
                    onCheckedChange = { v -> onUpdatePreferences { it.copy(autoPlayOnAlbumSelect = v) } },
                    switchTestTag = "settings_autoplay_switch",
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ecualizador del procesador de audio",
                            color = AureonColors.TextPrimary,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "Enlazado a la sesión real de ExoPlayer. El volumen se ajusta con los botones físicos del dispositivo.",
                            color = AureonColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = onOpenEqualizer,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extended.dynamicAccent,
                            contentColor = extended.onDynamicAccent,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("settings_open_equalizer"),
                    ) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ecualizador")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Motor activo: AndroidX Media3 / ExoPlayer + MediaSessionService (reproducción continua / gapless nativa en cola Media3).",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "Salidas detectadas: " + if (outputDevices.isEmpty()) {
                        "Salida estándar de Android"
                    } else {
                        outputDevices.joinToString(" · ") { "${it.typeLabel} (${it.name})" }
                    },
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "Nota técnica: La salida de audio utiliza el mezclador estándar de Android (AudioTrack). No se declara reproducción bit-perfect exclusiva USB-DAC.",
                    color = AureonColors.TextSecondary.copy(alpha = 0.78f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        // 4. APLICACIÓN
        item {
            SettingsSectionCard(title = "Aplicación") {
                Text(
                    text = "AUREON Hi-Fi · Versión ${BuildConfig.VERSION_NAME} (Compilación ${BuildConfig.VERSION_CODE})",
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AureonMonoFontFamily),
                )
                Text(
                    text = "Reproductor 100 % local sin conexión, sin cuentas, sin publicidad y sin dependencias externas.",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onResetAll,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("settings_reset_all"),
                ) {
                    Text("Restablecer toda la configuración", color = AureonColors.ErrorRed)
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AureonColors.SecondarySurface)
            .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(18.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            color = AureonColors.TextPrimary,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
        content()
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null,
) {
    val extended = LocalAureonColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, color = AureonColors.TextPrimary, style = MaterialTheme.typography.titleSmall)
            Text(text = subtitle, color = AureonColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = extended.onDynamicAccent,
                checkedTrackColor = extended.dynamicAccent,
                uncheckedThumbColor = AureonColors.TextSecondary,
                uncheckedTrackColor = AureonColors.ContainerSurface,
                uncheckedBorderColor = extended.borderSubtle,
            ),
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier,
        )
    }
}
