package com.turbodns.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.turbodns.app.catalog.CatalogDnsEntry
import com.turbodns.app.catalog.CatalogTier
import com.turbodns.app.catalog.DnsFeature
import com.turbodns.app.network.LatencyResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CatalogTab(
    entries: List<CatalogDnsEntry>,
    savedHostnames: Set<String>,
    showPersonalResolvers: Boolean,
    lastSyncMillis: Long,
    isSyncing: Boolean,
    syncError: String?,
    latencyResults: Map<String, LatencyResult>,
    testingHostnames: Set<String>,
    onTogglePersonalResolvers: (Boolean) -> Unit,
    onRefreshCatalog: () -> Unit,
    onOpenReferenceWeb: () -> Unit,
    onSaveEntry: (CatalogDnsEntry) -> Unit,
    onSelectEntryDetail: (CatalogDnsEntry) -> Unit,
    onMeasureHosts: (List<String>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFeature by remember { mutableStateOf<DnsFeature?>(null) }
    var sortBySpeed by remember { mutableStateOf(false) }

    val personalCount = remember(entries) {
        entries.count { it.tier == CatalogTier.PERSONAL }
    }

    val filteredEntries = remember(
        entries,
        showPersonalResolvers,
        searchQuery,
        selectedFeature,
        sortBySpeed,
        latencyResults
    ) {
        val base = entries.filter { entry ->
            val tierOk = showPersonalResolvers || entry.tier != CatalogTier.PERSONAL
            val featureOk = selectedFeature == null || selectedFeature in entry.features
            val q = searchQuery.trim().lowercase()
            val queryOk = q.isEmpty() ||
                entry.displayName.lowercase().contains(q) ||
                entry.provider.lowercase().contains(q) ||
                entry.hostname.lowercase().contains(q) ||
                entry.spanishSummary.lowercase().contains(q) ||
                entry.features.any { it.labelEs.lowercase().contains(q) }
            tierOk && featureOk && queryOk
        }

        if (sortBySpeed) {
            base.sortedBy { entry ->
                when (val r = latencyResults[entry.hostname]) {
                    is LatencyResult.Success -> r.latencyMs
                    is LatencyResult.Failed -> Long.MAX_VALUE - 1
                    null -> Long.MAX_VALUE
                }
            }
        } else {
            base
        }
    }

    val hasAnyLatency = filteredEntries.any { latencyResults.containsKey(it.hostname) }
    val isBatchTesting = filteredEntries.any { it.hostname in testingHostnames }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & Sync card
        item {
            CatalogSyncHeaderCard(
                totalEntries = entries.size,
                visibleCount = filteredEntries.size,
                lastSyncMillis = lastSyncMillis,
                isSyncing = isSyncing,
                syncError = syncError,
                onRefresh = onRefreshCatalog,
                onOpenWeb = onOpenReferenceWeb
            )
        }

        // Search input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar DNS, proveedor o uso...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Limpiar búsqueda")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Feature filter chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedFeature == null,
                        onClick = { selectedFeature = null },
                        label = { Text("Todas") }
                    )
                }
                items(DnsFeature.entries, key = { it.name }) { feature ->
                    FilterChip(
                        selected = selectedFeature == feature,
                        onClick = {
                            selectedFeature = if (selectedFeature == feature) null else feature
                        },
                        label = { Text(feature.labelEs) }
                    )
                }
            }
        }

        // Community/personal resolvers switch
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTogglePersonalResolvers(!showPersonalResolvers) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Servidores comunitarios",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (personalCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "+$personalCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Incluye resolvers pequeños (ej: HaGeZi, FFMUC, Hostux)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = showPersonalResolvers,
                        onCheckedChange = onTogglePersonalResolvers
                    )
                }
            }
        }

        // Latency benchmark + sort controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onMeasureHosts(filteredEntries.take(25).map { it.hostname })
                    },
                    enabled = !isBatchTesting && filteredEntries.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isBatchTesting) {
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
                        Text("Medir velocidad (${minOf(25, filteredEntries.size)})")
                    }
                }

                if (hasAnyLatency) {
                    FilterChip(
                        selected = sortBySpeed,
                        onClick = { sortBySpeed = !sortBySpeed },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Sort,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Más rápidas") }
                    )
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No hay DNS que coincidan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Prueba otro filtro o activa los servidores comunitarios.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredEntries, key = { it.id }) { entry ->
                CatalogDnsCard(
                    entry = entry,
                    isSaved = entry.hostname.lowercase() in savedHostnames,
                    latencyResult = latencyResults[entry.hostname],
                    isTesting = entry.hostname in testingHostnames,
                    onClick = { onSelectEntryDetail(entry) },
                    onSave = { onSaveEntry(entry) }
                )
            }
        }
    }
}

@Composable
private fun CatalogSyncHeaderCard(
    totalEntries: Int,
    visibleCount: Int,
    lastSyncMillis: Long,
    isSyncing: Boolean,
    syncError: String?,
    onRefresh: () -> Unit,
    onOpenWeb: () -> Unit
) {
    val syncLabel = remember(lastSyncMillis) { formatSyncLabel(lastSyncMillis) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0F766E), Color(0xFF1D4ED8))
                )
            )
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AdGuard DNS Knowledge Base",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = "$syncLabel • $visibleCount de $totalEntries DNS",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                IconButton(
                    onClick = onOpenWeb
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = "Ver web de referencia",
                        tint = Color.White
                    )
                }
            }

            if (syncError != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFDC2626).copy(alpha = 0.85f)
                ) {
                    Text(
                        text = syncError,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRefresh,
                    enabled = !isSyncing,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0F172A)
                    )
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF0F172A)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Actualizando...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Actualizar lista", fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = onOpenWeb,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White
                    )
                ) {
                    Text("Ver web")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogDnsCard(
    entry: CatalogDnsEntry,
    isSaved: Boolean,
    latencyResult: LatencyResult?,
    isTesting: Boolean,
    onClick: () -> Unit,
    onSave: () -> Unit
) {
    val accentColor = Color(entry.suggestedAccent.hex)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForDnsAccent(entry.suggestedAccent),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = entry.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (entry.recommendedByPrivacyGuides) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = "Recomendada por Privacy Guides",
                                tint = Color(0xFF059669),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = entry.hostname,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isSaved, onClick = onSave),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSaved) {
                        Color(0xFF10B981).copy(alpha = 0.16f)
                    } else {
                        accentColor.copy(alpha = 0.14f)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (isSaved) Color(0xFF059669) else accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isSaved) "Guardada" else "Guardar",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSaved) Color(0xFF059669) else accentColor
                        )
                    }
                }
            }

            Text(
                text = entry.spanishSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = entry.tier.labelEs,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                entry.features
                    .filterNot { it == DnsFeature.PRIVACY_GUIDES }
                    .take(3)
                    .forEach { feat ->
                        val fc = Color(feat.accentHex)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = fc.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = feat.labelEs,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = fc,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                if (isTesting || latencyResult != null) {
                    LatencyPill(result = latencyResult, isTesting = isTesting)
                }
            }
        }
    }
}

private fun formatSyncLabel(millis: Long): String {
    if (millis <= 0L) return "Catálogo integrado"
    val formatter = SimpleDateFormat("dd/MM HH:mm", Locale("es", "ES"))
    return "Actualizado ${formatter.format(Date(millis))}"
}
