package com.turbodns.app

import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.turbodns.app.catalog.CatalogDnsEntry
import com.turbodns.app.catalog.CatalogRepository
import com.turbodns.app.data.AppSettingsRepository
import com.turbodns.app.data.DnsProfile
import com.turbodns.app.data.DnsProfileRepository
import com.turbodns.app.data.OffDnsMode
import com.turbodns.app.data.ProfileBackupCodec
import com.turbodns.app.network.DotLatencyTester
import com.turbodns.app.network.LatencyResult
import com.turbodns.app.shizuku.ShizukuGrantManager
import com.turbodns.app.system.SystemPrivateDnsManager
import com.turbodns.app.tile.DnsTileService
import com.turbodns.app.ui.CatalogTab
import com.turbodns.app.ui.DnsDetailBottomSheet
import com.turbodns.app.ui.DnsDetailInfo
import com.turbodns.app.ui.EditDnsBottomSheet
import com.turbodns.app.ui.LatencyPill
import com.turbodns.app.ui.SettingsBottomSheet
import com.turbodns.app.ui.TurboDnsTheme
import com.turbodns.app.ui.iconForDnsAccent
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private lateinit var repository: DnsProfileRepository
    private lateinit var settingsRepository: AppSettingsRepository
    private lateinit var catalogRepository: CatalogRepository

    private val hasWriteSecureState = mutableStateOf(false)
    private val backupRefreshTrigger = mutableIntStateOf(0)

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val json = ProfileBackupCodec.exportToJson(
                profiles = repository.getProfiles(),
                activeProfileId = repository.getActiveProfileId(),
                offMode = settingsRepository.getOffDnsMode(),
                catalogUrl = settingsRepository.getCatalogUrl()
            )
            contentResolver.openOutputStream(uri)?.use { os ->
                os.write(json.toByteArray(Charsets.UTF_8))
                os.flush()
            }
            Toast.makeText(this, "Copia de seguridad exportada correctamente", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Error al exportar: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val raw = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: throw IllegalStateException("No se pudo leer el archivo")

            val result = ProfileBackupCodec.importFromJson(raw, repository.getProfiles())
            repository.saveProfiles(result.profiles)
            result.offMode?.let { settingsRepository.setOffDnsMode(it) }
            result.catalogUrl?.let { settingsRepository.setCatalogUrl(it) }
            backupRefreshTrigger.intValue += 1

            val extra = if (result.skippedCount > 0) {
                " (${result.skippedCount} omitidas)"
            } else {
                ""
            }
            Toast.makeText(
                this,
                "Importadas ${result.addedOrUpdatedCount} DNS$extra",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Error al importar: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private val shizukuPermissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == ShizukuGrantManager.SHIZUKU_PERMISSION_REQUEST_CODE &&
                grantResult == PackageManager.PERMISSION_GRANTED
            ) {
                grantPermissionWithShizuku()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = DnsProfileRepository(this)
        settingsRepository = AppSettingsRepository(this)
        catalogRepository = CatalogRepository(this)

        hasWriteSecureState.value = ShizukuGrantManager.hasWriteSecureSettings(this)
        SystemPrivateDnsManager.syncState(this)

        try {
            Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        } catch (_: Exception) {
        }

        setContent {
            val hasPermission by hasWriteSecureState
            val refreshKey by backupRefreshTrigger
            TurboDnsTheme {
                TurboDnsScreen(
                    repository = repository,
                    settingsRepository = settingsRepository,
                    catalogRepository = catalogRepository,
                    refreshKey = refreshKey,
                    hasWriteSecureSettings = hasPermission,
                    onToggleDns = { shouldEnable, profile ->
                        if (!ShizukuGrantManager.hasWriteSecureSettings(this)) {
                            grantPermissionWithShizuku()
                        } else if (shouldEnable) {
                            SystemPrivateDnsManager.enable(this, profile.hostname)
                        } else {
                            SystemPrivateDnsManager.disable(this)
                        }
                    },
                    onActivateProfile = { profile ->
                        if (!ShizukuGrantManager.hasWriteSecureSettings(this)) {
                            grantPermissionWithShizuku()
                        } else {
                            SystemPrivateDnsManager.enable(this, profile.hostname)
                        }
                    },
                    onRequestAddQuickTile = { requestAddQuickSettingsTile() },
                    onGrantShizuku = { grantPermissionWithShizuku() },
                    onExportBackup = {
                        exportBackupLauncher.launch("turbodns-backup.json")
                    },
                    onImportBackup = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onCopyHostname = { host ->
                        copyToClipboard(host)
                    },
                    onOpenUrl = { url ->
                        openExternalUrl(url)
                    },
                    onShowToast = { msg ->
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hasWriteSecureState.value = ShizukuGrantManager.hasWriteSecureSettings(this)
        SystemPrivateDnsManager.syncState(this)
    }

    override fun onDestroy() {
        try {
            Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    private fun grantPermissionWithShizuku() {
        ShizukuGrantManager.grantViaShizuku(this) { success, message ->
            runOnUiThread {
                val granted = success || ShizukuGrantManager.hasWriteSecureSettings(this)
                hasWriteSecureState.value = granted
                if (granted) {
                    SystemPrivateDnsManager.clearError()
                }
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("DNS Hostname", text))
        Toast.makeText(this, "Copiado: $text", Toast.LENGTH_SHORT).show()
    }

    private fun openExternalUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "No se pudo abrir el enlace", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestAddQuickSettingsTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val statusBarManager = getSystemService(StatusBarManager::class.java)
            statusBarManager?.requestAddTileService(
                ComponentName(this, DnsTileService::class.java),
                getString(R.string.tile_label),
                Icon.createWithResource(this, R.drawable.ic_tile_dns),
                mainExecutor
            ) { resultCode ->
                val message = when (resultCode) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                        "¡Botón añadido a los Ajustes Rápidos!"
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                        "El botón ya está en tus Ajustes Rápidos"
                    else -> null
                }
                if (message != null) {
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            Toast.makeText(
                this,
                "Desliza la barra superior, pulsa Editar y añade TurboDNS",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TurboDnsScreen(
    repository: DnsProfileRepository,
    settingsRepository: AppSettingsRepository,
    catalogRepository: CatalogRepository,
    refreshKey: Int,
    hasWriteSecureSettings: Boolean,
    onToggleDns: (Boolean, DnsProfile) -> Unit,
    onActivateProfile: (DnsProfile) -> Unit,
    onRequestAddQuickTile: () -> Unit,
    onGrantShizuku: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCopyHostname: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dnsState by SystemPrivateDnsManager.state.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var profiles by remember(refreshKey) { mutableStateOf(repository.getProfiles()) }
    var activeId by remember(refreshKey) { mutableStateOf(repository.getActiveProfileId()) }

    var offMode by remember(refreshKey) { mutableStateOf(settingsRepository.getOffDnsMode()) }
    var catalogUrl by remember(refreshKey) { mutableStateOf(settingsRepository.getCatalogUrl()) }
    var showPersonalResolvers by remember(refreshKey) {
        mutableStateOf(settingsRepository.getShowPersonalResolvers())
    }
    var lastSyncMillis by remember(refreshKey) {
        mutableLongStateOf(settingsRepository.getLastCatalogSyncMillis())
    }

    var catalogEntries by remember { mutableStateOf(catalogRepository.getCachedEntries()) }
    var isSyncingCatalog by remember { mutableStateOf(false) }
    var syncError by remember { mutableStateOf<String?>(null) }

    val latencyResults = remember { mutableStateMapOf<String, LatencyResult>() }
    var testingHostnames by remember { mutableStateOf(setOf<String>()) }
    var sortMyDnsBySpeed by remember { mutableStateOf(false) }

    var showAddSheet by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<DnsProfile?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var detailInfo by remember { mutableStateOf<DnsDetailInfo?>(null) }

    val selectedProfile = profiles.find { it.id == activeId } ?: profiles.first()
    val savedHostnames = remember(profiles) {
        profiles.map { it.hostname.lowercase() }.toSet()
    }

    val displayedProfiles = remember(profiles, sortMyDnsBySpeed, latencyResults.toMap()) {
        if (sortMyDnsBySpeed) {
            profiles.sortedBy { p ->
                when (val r = latencyResults[p.hostname]) {
                    is LatencyResult.Success -> r.latencyMs
                    is LatencyResult.Failed -> Long.MAX_VALUE - 1
                    null -> Long.MAX_VALUE
                }
            }
        } else {
            profiles
        }
    }

    fun triggerLatencyMeasure(hostnames: List<String>) {
        val unique = hostnames.distinct()
        if (unique.isEmpty()) return
        testingHostnames = testingHostnames + unique
        scope.launch {
            DotLatencyTester.measureAll(unique) { host, result ->
                latencyResults[host] = result
                testingHostnames = testingHostnames - host
            }
        }
    }

    fun saveCatalogEntry(entry: CatalogDnsEntry): DnsProfile {
        val existing = profiles.find { it.hostname.equals(entry.hostname, ignoreCase = true) }
        if (existing != null) {
            onShowToast("${entry.displayName} ya está en Mis DNS")
            return existing
        }
        val newProfile = entry.toDnsProfile()
        profiles = repository.addOrUpdateProfile(newProfile)
        onShowToast("Guardada en Mis DNS: ${newProfile.name}")
        return newProfile
    }

    fun triggerCatalogSync() {
        if (isSyncingCatalog) return
        isSyncingCatalog = true
        syncError = null
        scope.launch {
            val result = catalogRepository.refreshFromWeb(
                url = catalogUrl,
                referenceWebUrl = AppSettingsRepository.DEFAULT_REFERENCE_WEB_URL
            )
            result.onSuccess { syncRes ->
                catalogEntries = syncRes.entries
                lastSyncMillis = syncRes.syncedAtMillis
                onShowToast("Catálogo actualizado: ${syncRes.entries.size} DNS")
            }.onFailure { err ->
                syncError = err.message ?: "No se pudo actualizar"
            }
            isSyncingCatalog = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF2563EB), Color(0xFF7C3AED))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = Color(0xFF69F0AE),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "TurboDNS",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                },
                actions = {
                    if (hasWriteSecureSettings) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Shizuku",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                    FilledTonalIconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Ajustes"
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Dns, contentDescription = null) },
                    label = { Text("Mis DNS", fontWeight = FontWeight.SemiBold) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Explore, contentDescription = null) },
                    label = { Text("Catálogo", fontWeight = FontWeight.SemiBold) }
                )
            }
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { showAddSheet = true },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Nueva DNS", fontWeight = FontWeight.SemiBold) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (selectedTab == 0) {
                val hasAnySavedLatency = profiles.any { latencyResults.containsKey(it.hostname) }
                val isMeasuringSaved = profiles.any { it.hostname in testingHostnames }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 100.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        HeroDnsControlCard(
                            isEnabled = dnsState.isEnabled,
                            rawMode = dnsState.rawMode,
                            profile = selectedProfile,
                            systemHostname = dnsState.activeHostname,
                            lastError = dnsState.lastError,
                            onToggle = { onToggleDns(!dnsState.isEnabled, selectedProfile) }
                        )
                    }

                    if (!hasWriteSecureSettings) {
                        item {
                            ShizukuSetupCard(onGrantClick = onGrantShizuku)
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    triggerLatencyMeasure(profiles.map { it.hostname })
                                },
                                enabled = !isMeasuringSaved,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isMeasuringSaved) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Midiendo...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Medir velocidad")
                                }
                            }

                            OutlinedButton(
                                onClick = onRequestAddQuickTile,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Botón Pixel")
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Tus DNS guardadas",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${profiles.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (hasAnySavedLatency) {
                                FilterChip(
                                    selected = sortMyDnsBySpeed,
                                    onClick = { sortMyDnsBySpeed = !sortMyDnsBySpeed },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Sort,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = { Text("Más rápidas") }
                                )
                            }
                        }
                    }

                    items(displayedProfiles, key = { it.id }) { profile ->
                        DnsProfileCard(
                            profile = profile,
                            isSelected = profile.id == selectedProfile.id,
                            isActive = dnsState.isEnabled && profile.id == selectedProfile.id,
                            latencyResult = latencyResults[profile.hostname],
                            isTestingLatency = profile.hostname in testingHostnames,
                            onSelect = {
                                if (profile.id != activeId) {
                                    repository.setActiveProfileId(profile.id)
                                    activeId = profile.id
                                    if (dnsState.isEnabled) {
                                        onActivateProfile(profile)
                                    }
                                }
                            },
                            onInfo = {
                                val matched = catalogEntries.find {
                                    it.hostname.equals(profile.hostname, ignoreCase = true)
                                }
                                detailInfo = DnsDetailInfo.fromProfile(profile, matched)
                            },
                            onEdit = { editingProfile = profile },
                            onDelete = {
                                val wasSelected = profile.id == activeId
                                profiles = repository.deleteProfile(profile.id)
                                activeId = repository.getActiveProfileId()
                                if (wasSelected && dnsState.isEnabled) {
                                    val next = profiles.find { it.id == activeId } ?: profiles.first()
                                    onActivateProfile(next)
                                }
                            }
                        )
                    }
                }
            } else {
                CatalogTab(
                    entries = catalogEntries,
                    savedHostnames = savedHostnames,
                    showPersonalResolvers = showPersonalResolvers,
                    lastSyncMillis = lastSyncMillis,
                    isSyncing = isSyncingCatalog,
                    syncError = syncError,
                    latencyResults = latencyResults,
                    testingHostnames = testingHostnames,
                    onTogglePersonalResolvers = { enabled ->
                        showPersonalResolvers = enabled
                        settingsRepository.setShowPersonalResolvers(enabled)
                    },
                    onRefreshCatalog = { triggerCatalogSync() },
                    onOpenReferenceWeb = {
                        onOpenUrl(AppSettingsRepository.DEFAULT_REFERENCE_WEB_URL)
                    },
                    onSaveEntry = { entry -> saveCatalogEntry(entry) },
                    onSelectEntryDetail = { entry ->
                        detailInfo = DnsDetailInfo.fromCatalog(entry)
                    },
                    onMeasureHosts = { hosts -> triggerLatencyMeasure(hosts) }
                )
            }
        }
    }

    if (showAddSheet) {
        EditDnsBottomSheet(
            initialProfile = null,
            onDismiss = { showAddSheet = false },
            onSave = { newProfile ->
                profiles = repository.addOrUpdateProfile(newProfile)
                repository.setActiveProfileId(newProfile.id)
                activeId = newProfile.id
                showAddSheet = false
                if (dnsState.isEnabled) {
                    onActivateProfile(newProfile)
                }
            }
        )
    }

    editingProfile?.let { target ->
        EditDnsBottomSheet(
            initialProfile = target,
            onDismiss = { editingProfile = null },
            onSave = { updated ->
                profiles = repository.addOrUpdateProfile(updated)
                editingProfile = null
                if (updated.id == activeId && dnsState.isEnabled) {
                    onActivateProfile(updated)
                }
            }
        )
    }

    if (showSettingsSheet) {
        SettingsBottomSheet(
            currentOffMode = offMode,
            currentCatalogUrl = catalogUrl,
            onSelectOffMode = { mode ->
                offMode = mode
                settingsRepository.setOffDnsMode(mode)
                onShowToast("Al desactivar: ${mode.labelEs}")
            },
            onSaveCatalogUrl = { newUrl ->
                catalogUrl = newUrl
                settingsRepository.setCatalogUrl(newUrl)
                onShowToast("URL del catálogo guardada")
            },
            onResetCatalogUrl = {
                settingsRepository.resetCatalogUrl()
                catalogUrl = AppSettingsRepository.DEFAULT_CATALOG_URL
                onShowToast("Fuente restaurada a AdGuard DNS")
            },
            onOpenReferenceWeb = {
                onOpenUrl(AppSettingsRepository.DEFAULT_REFERENCE_WEB_URL)
            },
            onExportBackup = {
                showSettingsSheet = false
                onExportBackup()
            },
            onImportBackup = {
                showSettingsSheet = false
                onImportBackup()
            },
            onAddQuickTile = {
                showSettingsSheet = false
                onRequestAddQuickTile()
            },
            onDismiss = { showSettingsSheet = false }
        )
    }

    detailInfo?.let { info ->
        val alreadySaved = info.hostname.lowercase() in savedHostnames
        DnsDetailBottomSheet(
            detail = info,
            isSaved = alreadySaved,
            latencyResult = latencyResults[info.hostname],
            isTestingLatency = info.hostname in testingHostnames,
            onDismiss = { detailInfo = null },
            onSaveToMyDns = {
                val entry = info.catalogEntry
                if (entry != null) {
                    saveCatalogEntry(entry)
                }
            },
            onActivateNow = {
                val profileToActivate = info.catalogEntry?.let { saveCatalogEntry(it) }
                    ?: profiles.find { it.hostname.equals(info.hostname, ignoreCase = true) }
                    ?: selectedProfile
                repository.setActiveProfileId(profileToActivate.id)
                activeId = profileToActivate.id
                onActivateProfile(profileToActivate)
                detailInfo = null
            },
            onTestLatency = {
                triggerLatencyMeasure(listOf(info.hostname))
            },
            onCopyHostname = {
                onCopyHostname(info.hostname)
            },
            onOpenReferenceWeb = {
                onOpenUrl(info.referenceUrl)
            }
        )
    }
}

@Composable
private fun HeroDnsControlCard(
    isEnabled: Boolean,
    rawMode: String,
    profile: DnsProfile,
    systemHostname: String?,
    lastError: String?,
    onToggle: () -> Unit
) {
    val isAuto = !isEnabled && rawMode == SystemPrivateDnsManager.MODE_OPPORTUNISTIC
    val accentColor = Color(profile.accent.hex)
    val animatedStart by animateColorAsState(
        targetValue = when {
            isEnabled -> accentColor
            isAuto -> Color(0xFF1E40AF)
            else -> Color(0xFF1E293B)
        },
        animationSpec = tween(450),
        label = "gradStart"
    )
    val animatedEnd by animateColorAsState(
        targetValue = when {
            isEnabled -> Color(0xFF1D4ED8)
            isAuto -> Color(0xFF0F766E)
            else -> Color(0xFF0F172A)
        },
        animationSpec = tween(450),
        label = "gradEnd"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val badgeText = when {
        isEnabled -> "DNS ACTIVA"
        isAuto -> "AUTOMÁTICO"
        else -> "DESACTIVADA"
    }
    val dotColor = when {
        isEnabled -> Color(0xFF69F0AE)
        isAuto -> Color(0xFF93C5FD)
        else -> Color(0xFF94A3B8)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(animatedStart, animatedEnd)
                )
            )
            .padding(22.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = if (isEnabled || isAuto) 0.22f else 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = if (isEnabled && !systemHostname.isNullOrBlank()) {
                                systemHostname
                            } else {
                                profile.hostname
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(86.dp)
                ) {
                    if (isEnabled) {
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggle),
                        shape = CircleShape,
                        color = if (isEnabled) Color.White else Color.White.copy(alpha = 0.16f),
                        shadowElevation = if (isEnabled) 10.dp else 0.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = if (isEnabled) "Desactivar DNS" else "Activar DNS",
                                tint = if (isEnabled) accentColor else Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = when {
                    isEnabled -> "DNS Privado del sistema encendido • Toca el botón para apagar"
                    isAuto -> "Modo Automático de Pixel activo • Toca para usar ${profile.name}"
                    else -> "Toca el botón de encendido para aplicar esta DNS en tu Pixel"
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.82f)
            )

            if (lastError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFDC2626).copy(alpha = 0.85f)
                ) {
                    Text(
                        text = lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ShizukuSetupCard(onGrantClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.tertiary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Conecta con Shizuku (solo 1 vez)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "Permite a TurboDNS cambiar el DNS privado del sistema sin usar VPN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                    )
                }
            }

            Button(
                onClick = onGrantClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                )
            ) {
                Text("Autorizar con Shizuku", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DnsProfileCard(
    profile: DnsProfile,
    isSelected: Boolean,
    isActive: Boolean,
    latencyResult: LatencyResult?,
    isTestingLatency: Boolean,
    onSelect: () -> Unit,
    onInfo: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val accentColor = Color(profile.accent.hex)
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        label = "cardBorder"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                accentColor.copy(alpha = 0.10f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isSelected) accentColor else accentColor.copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else iconForDnsAccent(profile.accent),
                    contentDescription = null,
                    tint = if (isSelected) Color.White else accentColor,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (isActive) "En uso" else profile.tag,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = profile.hostname,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isTestingLatency || latencyResult != null) {
                        LatencyPill(result = latencyResult, isTesting = isTestingLatency)
                    }
                }

                if (profile.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = profile.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onInfo,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Detalles",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Editar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Eliminar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}
