package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.HardwareStatus
import com.example.features.maps.RealPlaceItem
import com.example.ui.components.SafeHerCard
import com.example.ui.theme.BrandPrimaryDark
import com.example.ui.theme.BrandPrimarySoft
import com.example.ui.theme.BrandSuccessDark
import com.example.ui.theme.BrandSuccessSoft
import com.example.ui.theme.SosCrimson

/**
 * Real-data Safe Places screen populated dynamically from live GPS + OpenStreetMap Overpass API.
 * Zero hardcoded cities or static sample places.
 */
@Composable
fun SafePlacesScreen(
    hardware: HardwareStatus,
    places: List<RealPlaceItem>,
    isLoading: Boolean,
    errorMessage: String?,
    onRefreshPlaces: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onNavigateToPlace: (RealPlaceItem) -> Unit,
    onCallNumber: (String) -> Unit
) {
    val categories = remember {
        listOf(
            "ALL" to "All Nearby",
            "POLICE" to "Police",
            "HOSPITAL" to "Hospitals",
            "EMERGENCY_MEDICAL" to "Clinics",
            "PHARMACY" to "Pharmacies",
            "FIRE_STATION" to "Fire",
            "TRANSIT" to "Transit"
        )
    }
    var selectedCategory by remember { mutableStateOf("ALL") }

    val filtered = remember(selectedCategory, places) {
        if (selectedCategory == "ALL") places
        else places.filter { it.type == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("safe_places_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nearby Safe Places",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (hardware.locationAvailable) {
                            "Live emergency services near ${hardware.locationLabel}"
                        } else {
                            "Enable GPS to discover real nearby police stations, hospitals, and pharmacies."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onRefreshPlaces,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("safe_places_refresh_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh", modifier = Modifier.size(16.dp))
                }
            }
        }

        // Category Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { (key, label) ->
                    FilterChip(
                        selected = selectedCategory == key,
                        onClick = { selectedCategory = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("safe_places_filter_${key.lowercase()}")
                    )
                }
            }
        }

        // Quick 112 / 181 Official National Emergency Helpline Strip
        item {
            SafeHerCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "24/7 National Emergency Helplines",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "112 Police / ERSS • 181 Women Helpline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onCallNumber("181") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("safe_places_call_181")
                        ) {
                            Text("181")
                        }
                        Button(
                            onClick = { onCallNumber("112") },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark),
                            modifier = Modifier.testTag("safe_places_call_112")
                        ) {
                            Text("112")
                        }
                    }
                }
            }
        }

        if (!hardware.locationAvailable) {
            item {
                SafeHerCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.LocationOff, contentDescription = null, tint = SosCrimson, modifier = Modifier.size(36.dp))
                        Text(
                            text = if (!hardware.permissionGranted) "Location Permission Required" else "Waiting for Live GPS Fix",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "SafeHer never shows fake or hardcoded places. Allow GPS access to query real emergency facilities around your location.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = if (!hardware.permissionGranted) onRequestLocationPermission else onRefreshPlaces,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark)
                        ) {
                            Text(if (!hardware.permissionGranted) "Grant Location Permission" else "Retry GPS Lookup")
                        }
                    }
                }
            }
        } else if (isLoading && places.isEmpty()) {
            item {
                SafeHerCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.4.dp, color = BrandPrimaryDark)
                        Text("Searching real nearby hospitals, police stations & pharmacies...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else if (errorMessage != null && filtered.isEmpty()) {
            item {
                SafeHerCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Unable to fetch nearby places", style = MaterialTheme.typography.titleSmall, color = SosCrimson, fontWeight = FontWeight.Bold)
                        Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(
                            onClick = onRefreshPlaces,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark)
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
        } else if (filtered.isEmpty()) {
            item {
                SafeHerCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("No matching places within 5 km", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Try selecting All Nearby or tap refresh to re-query OpenStreetMap data for your current coordinates.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { place ->
                val icon = when (place.type) {
                    "POLICE" -> Icons.Filled.LocalPolice
                    "HOSPITAL", "EMERGENCY_MEDICAL" -> Icons.Filled.LocalHospital
                    "PHARMACY" -> Icons.Filled.LocalPharmacy
                    "FIRE_STATION" -> Icons.Filled.LocalFireDepartment
                    else -> Icons.Filled.Place
                }

                SafeHerCard(modifier = Modifier.testTag("safe_place_card_${place.id}")) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BrandPrimarySoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = place.type,
                                    tint = BrandPrimaryDark,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = place.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${place.distanceLabel} • ${place.address}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (place.open24x7) {
                                Surface(
                                    color = BrandSuccessSoft,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "24/7",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandSuccessDark,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onNavigateToPlace(place) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("safe_place_nav_${place.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Directions,
                                    contentDescription = "Navigate",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Safe Route")
                            }
                            OutlinedButton(
                                onClick = { if (place.phone.isNotBlank()) onCallNumber(place.phone) },
                                enabled = place.phone.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("safe_place_call_${place.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Call,
                                    contentDescription = if (place.phone.isNotBlank()) "Call" else "No phone listed",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (place.phone.isNotBlank()) "Call" else "No phone")
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
