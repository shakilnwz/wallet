package com.shakilnwz.wallet.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.shakilnwz.wallet.BuildConfig
import com.shakilnwz.wallet.data.migration.GioLegacyMigrator
import com.shakilnwz.wallet.data.prefs.ThemeMode
import com.shakilnwz.wallet.data.prefs.UserPrefs
import com.shakilnwz.wallet.domain.SyncStats
import com.shakilnwz.wallet.security.BiometricLockManager
import com.shakilnwz.wallet.ui.theme.TabularNumericStyle
import com.shakilnwz.wallet.ui.theme.WalletThemeExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    userPrefs: UserPrefs,
    syncStats: SyncStats,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetOledDark: (Boolean) -> Unit,
    onSetBiometricLock: (Boolean) -> Unit,
    onSetHideInRecents: (Boolean) -> Unit,
    onSetExcludeTransfers: (Boolean) -> Unit,
    generateCsv: suspend () -> String,
    onImportGioBackup: () -> Unit,
    onClearAllData: () -> Unit,
    onShowMessage: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val financeColors = WalletThemeExtras.financeColors
    var showConfirmDelete by remember { mutableStateOf(false) }

    val legacyDbExists = remember { GioLegacyMigrator.defaultLegacyDbFile(context).isFile }
    val canBiometric = remember { BiometricLockManager.canAuthenticate(context) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val csv = withContext(Dispatchers.IO) { generateCsv() }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open destination file")
                }
            }.onSuccess {
                onShowMessage("Saved CSV backup", false)
            }.onFailure { err ->
                onShowMessage("Export failed: ${err.message}", true)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Appearance Card
        item(key = "appearance") {
            SectionCard(title = "Appearance") {
                Text(
                    text = "Theme Mode",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val modes = listOf(
                        ThemeMode.SYSTEM to "System",
                        ThemeMode.LIGHT to "Light",
                        ThemeMode.DARK to "Dark"
                    )
                    modes.forEachIndexed { idx, (mode, label) ->
                        SegmentedButton(
                            selected = userPrefs.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(idx, modes.size)
                        ) {
                            Text(label)
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Spacer(modifier = Modifier.height(10.dp))
                    SettingsSwitchRow(
                        title = "Material You Dynamic Color",
                        subtitle = "Adapt surfaces and accents to your wallpaper",
                        checked = userPrefs.dynamicColor,
                        onCheckedChange = onSetDynamicColor
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                SettingsSwitchRow(
                    title = "OLED Pure Black",
                    subtitle = "Use true #090A0F black background in dark mode",
                    checked = userPrefs.oledDark,
                    onCheckedChange = onSetOledDark
                )
            }
        }

        // 2. Security & Analytics Preferences
        item(key = "security") {
            SectionCard(title = "Security & Insights") {
                SettingsSwitchRow(
                    title = "Biometric / PIN Lock",
                    subtitle = if (canBiometric) {
                        "Require fingerprint, face, or device PIN on launch"
                    } else {
                        "Set up a screen lock in Android Settings first"
                    },
                    checked = userPrefs.biometricLock,
                    enabled = canBiometric || userPrefs.biometricLock,
                    onCheckedChange = onSetBiometricLock
                )
                Spacer(modifier = Modifier.height(6.dp))
                SettingsSwitchRow(
                    title = "Hide in App Switcher",
                    subtitle = "Mask screen contents in Recents (FLAG_SECURE)",
                    checked = userPrefs.hideInRecents,
                    onCheckedChange = onSetHideInRecents
                )
                Spacer(modifier = Modifier.height(6.dp))
                SettingsSwitchRow(
                    title = "Exclude Transfers from Insights",
                    subtitle = "Keep Bank ⇄ Cash transfers out of income & expense totals",
                    checked = userPrefs.excludeTransfersFromInsights,
                    onCheckedChange = onSetExcludeTransfers
                )
            }
        }

        // 3. Device Identity & Sync Stats
        item(key = "identity") {
            SectionCard(title = "Device Identity & Storage") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = syncStats.deviceId.ifBlank { "Initializing..." },
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumericStyle),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            if (syncStats.deviceId.isNotBlank()) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Device UUID", syncStats.deviceId))
                                onShowMessage("Copied device UUID", false)
                            }
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Device UUID", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCounterTile("Active", syncStats.activeRecords.toString(), financeColors.income, Modifier.weight(1f))
                    StatCounterTile("Tombstones", syncStats.deletedRecords.toString(), MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
                    StatCounterTile("Total", syncStats.totalRecords.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
            }
        }

        // 4. Backup & CSV Export
        item(key = "backup") {
            SectionCard(title = "Backup & CSV Export") {
                Text(
                    text = "Export all ${syncStats.activeRecords} active transactions as standard RFC 4180 CSV.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                            saveCsvLauncher.launch("wallet-export-$ts.csv")
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save")
                    }
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                runCatching {
                                    val csv = withContext(Dispatchers.IO) { generateCsv() }
                                    val outFile = withContext(Dispatchers.IO) {
                                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                        val ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                                        File(dir, "wallet-export-$ts.csv").apply {
                                            writeText(csv, Charsets.UTF_8)
                                        }
                                    }
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        outFile
                                    )
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/csv"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Share Wallet CSV"))
                                }.onFailure { err ->
                                    onShowMessage("Share failed: ${err.message}", true)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                runCatching {
                                    val csv = withContext(Dispatchers.IO) { generateCsv() }
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Wallet CSV", csv))
                                }.onSuccess {
                                    onShowMessage("Copied CSV (${syncStats.activeRecords} records)", false)
                                }.onFailure { err ->
                                    onShowMessage("Copy failed: ${err.message}", true)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy")
                    }
                }

                if (legacyDbExists) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = onImportGioBackup,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Re-import Legacy Gio Backup")
                    }
                }
            }
        }

        // 5. About Card
        item(key = "about") {
            SectionCard(title = "About Wallet v${BuildConfig.VERSION_NAME}") {
                Text(
                    text = "Native Kotlin & Jetpack Compose ledger backed by local Room SQLite (WAL mode) in exact integer paisa. Compatible with Wallet Go desktop over local Wi-Fi (/sync/v2) with zero cloud intermediaries.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 6. Danger Zone
        item(key = "danger") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, financeColors.expense.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Danger Zone",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = financeColors.expense
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Deletes every active transaction on this device and writes sync tombstones so paired devices clear them on their next sync.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { showConfirmDelete = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = financeColors.expense,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Delete All Transactions")
                    }
                }
            }
        }
    }

    if (showConfirmDelete) {
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            title = { Text("Delete All Transactions?") },
            text = {
                Text("This will delete all ${syncStats.activeRecords} active records on this device and propagate tombstones to paired devices on next sync.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDelete = false
                        onClearAllData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = financeColors.expense,
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDelete = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun StatCounterTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.merge(TabularNumericStyle),
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}
