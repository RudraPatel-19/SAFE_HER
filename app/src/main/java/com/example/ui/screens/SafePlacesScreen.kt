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
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.IndiaSafetyDirectory
import com.example.data.local.NearbySafePlace
import com.example.ui.components.SafeHerCard
import com.example.ui.theme.BrandPrimaryDark
import com.example.ui.theme.BrandPrimarySoft
import com.example.ui.theme.BrandSuccessDark
import com.example.ui.theme.BrandSuccessSoft

/**
 * Dedicated Safe Places tab showing verified nearby police stations, hospitals,
 * 24/7 pharmacies, women's help desks, and safe havens with direct Call & Navigate actions.
 */
@Composable
fun SafePlacesScreen(
    onNavigateToPlace: (NearbySafePlace) -> Unit,
    onCallNumber: (String) -> Unit
) {
    val allPlaces = remember { IndiaSafetyDirectory.nearbySafePlaces }
    val categories = remember {
        listOf(
            "ALL" to "All Places",
            "POLICE" to "Police",
            "HOSPITAL" to "Hospitals",
            "PHARMACY" to "Pharmacies",
            "WOMEN_HELP" to "Safe Havens"
        )
    }
    var selectedCategory by remember { mutableStateOf("ALL") }

    val filtered = remember(selectedCategory, allPlaces) {
        when (selectedCategory) {
            "ALL" -> allPlaces
            "WOMEN_HELP" -> allPlaces.filter { it.type in setOf("WOMEN_HELP", "SHELTER", "METRO", "BUS_STATION") }
            else -> allPlaces.filter { it.type == selectedCategory }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("safe_places_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Nearby Safe Places",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Police stations, hospitals, 24/7 pharmacies, and safe havens available even offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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

        // Quick 112 / 181 Helpline Strip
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

        // Safe Places List
        items(filtered, key = { it.id }) { place ->
            val icon = when (place.type) {
                "POLICE" -> Icons.Filled.LocalPolice
                "HOSPITAL" -> Icons.Filled.LocalHospital
                "PHARMACY" -> Icons.Filled.LocalPharmacy
                "WOMEN_HELP", "SHELTER" -> Icons.Filled.Shield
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
                                text = "${place.distanceLabel} • ${place.etaMin} min • ${place.address}",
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
                            onClick = { onCallNumber(place.phone) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("safe_place_call_${place.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = "Call",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Call")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
