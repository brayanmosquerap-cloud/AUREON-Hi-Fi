package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AudioFolder
import com.example.ui.theme.AureonColors
import com.example.ui.theme.LocalAureonColors
import com.example.utilities.Formatters

@Composable
fun FolderBrowser(
    folders: List<AudioFolder>,
    onPickSafFolder: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onRescanLibrary: () -> Unit,
    onToggleFolderExcluded: (AudioFolder) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalAureonColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("folder_browser_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Carpetas musicales",
                    color = AureonColors.TextPrimary,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Importa directorios locales mediante Storage Access Framework o excluye carpetas del escaneo.",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onPickSafFolder,
                colors = ButtonDefaults.buttonColors(
                    containerColor = extended.dynamicAccent,
                    contentColor = extended.onDynamicAccent,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("folder_pick_saf_button"),
            ) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Seleccionar carpeta")
            }

            OutlinedButton(
                onClick = onImportAudioFiles,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("folder_import_files_button"),
            ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = AureonColors.TextPrimary)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Importar archivos", color = AureonColors.TextPrimary)
            }

            OutlinedButton(
                onClick = onRescanLibrary,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("folder_rescan_button"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = AureonColors.TextPrimary)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Escanear ahora", color = AureonColors.TextPrimary)
            }
        }

        if (folders.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No se detectaron carpetas musicales todavía. Pulsa \"Seleccionar carpeta\" para autorizar tu colección.",
                    color = AureonColors.TextSecondary,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(folders, key = { it.path }) { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AureonColors.SecondarySurface)
                            .border(1.dp, AureonColors.SubtleBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (folder.isExcluded) Icons.Rounded.FolderOff else Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = if (folder.isExcluded) AureonColors.InactiveElement else extended.dynamicAccentSoft,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.displayName,
                                color = if (folder.isExcluded) AureonColors.TextSecondary else AureonColors.TextPrimary,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${folder.path} · ${Formatters.formatTrackCount(folder.trackCount)}" +
                                    if (folder.isSafTree) " · SAF" else "",
                                color = AureonColors.TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (folder.isExcluded) "Excluida" else "Activa",
                                color = AureonColors.TextSecondary,
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Switch(
                                checked = !folder.isExcluded,
                                onCheckedChange = { onToggleFolderExcluded(folder) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = extended.onDynamicAccent,
                                    checkedTrackColor = extended.dynamicAccent,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
