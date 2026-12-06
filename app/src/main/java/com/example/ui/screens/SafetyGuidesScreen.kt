package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.IndiaSafetyDirectory
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.StatusPill
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SosCrimson
import com.example.ui.theme.SosCrimsonSoft

@Composable
fun SafetyGuidesAndHelplinesScreen(
    isHindi: Boolean,
    onBack: () -> Unit,
    onDialNumber: (String) -> Unit,
    onNavigateToPlace: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val locale = if (isHindi) "hi" else "en"
    val cachedFragment = remember(locale) {
        IndiaSafetyDirectory.getRenderedSafetyGuidesFragment(locale)
    }
    val nearbyPolice = remember {
        IndiaSafetyDirectory.nearbySafePlaces.filter { it.type == "POLICE" || it.type == "WOMEN_HELP" }
    }
    val nearbyHospitals = remember {
        IndiaSafetyDirectory.nearbySafePlaces.filter { it.type == "HOSPITAL" || it.type == "PHARMACY" }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SafeHerSoftBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { SubScreenTopBar(cachedFragment.screenTitle, onBack) }

            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = cachedFragment.directoryHeading,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        cachedFragment.helplines.forEachIndexed { idx, h ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (h.isPrimaryEmergency) SosCrimsonSoft else MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = h.number,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (h.isPrimaryEmergency) SosCrimson else RoyalViolet,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(h.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text(h.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDialNumber(h.number) }) {
                                    Icon(Icons.Filled.Call, contentDescription = "Call ${h.number}", tint = RoyalViolet)
                                }
                            }
                            if (idx < cachedFragment.helplines.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }

            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LavenderIconBadge(Icons.Filled.LocalPolice, tint = RoyalViolet, containerColor = MaterialTheme.colorScheme.primaryContainer, sizeDp = 36)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (isHindi) "निकटतम पुलिस स्टेशन और महिला हेल्प डेस्क" else "Nearby Police Stations & Help Desks",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text("Cached offline for rapid dispatch & safe rerouting", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        nearbyPolice.forEachIndexed { idx, place ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(place.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${place.distanceLabel} • ${place.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onNavigateToPlace(place.name) }) {
                                    Icon(Icons.Filled.Navigation, contentDescription = "Directions to ${place.name}", tint = SafeEmerald)
                                }
                                IconButton(onClick = { onDialNumber(place.phone) }) {
                                    Icon(Icons.Filled.Call, contentDescription = "Call ${place.name}", tint = RoyalViolet)
                                }
                            }
                            if (idx < nearbyPolice.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        }
                    }
                }
            }

            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LavenderIconBadge(Icons.Filled.LocalHospital, tint = SosCrimson, containerColor = SosCrimsonSoft, sizeDp = 36)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (isHindi) "निकटतम अस्पताल और चिकित्सा सहायता" else "Nearby Hospitals & Medical Care",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text("24x7 emergency wards & pharmacies", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        nearbyHospitals.forEachIndexed { idx, place ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(place.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${place.distanceLabel} • ${place.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onNavigateToPlace(place.name) }) {
                                    Icon(Icons.Filled.Navigation, contentDescription = "Directions to ${place.name}", tint = SafeEmerald)
                                }
                                IconButton(onClick = { onDialNumber(place.phone) }) {
                                    Icon(Icons.Filled.Call, contentDescription = "Call ${place.name}", tint = SosCrimson)
                                }
                            }
                            if (idx < nearbyHospitals.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        }
                    }
                }
            }

            items(cachedFragment.guides, key = { it.id }) { guide ->
                SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        StatusPill(guide.category, MaterialTheme.colorScheme.primaryContainer, RoyalViolet)
                        Spacer(Modifier.height(8.dp))
                        Text(guide.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(guide.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        guide.bulletPoints.forEach { b ->
                            Text("• $b", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }
        }
    }
}
