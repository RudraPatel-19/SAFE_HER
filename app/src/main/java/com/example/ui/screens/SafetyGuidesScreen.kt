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
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.features.maps.RealPlaceItem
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
    realNearbyPlaces: List<RealPlaceItem> = emptyList(),
    onBack: () -> Unit,
    onDialNumber: (String) -> Unit,
    onOpenLiveSafePlaces: () -> Unit = {},
    onNavigateToRealPlace: (RealPlaceItem) -> Unit = {},
    languageCode: String = if (isHindi) "hi" else "en"
) {
    BackHandler(onBack = onBack)
    val locale = when (languageCode.trim().lowercase()) {
        "hi" -> "hi"
        "gu" -> "gu"
        else -> "en"
    }
    val cachedFragment = remember(locale) {
        IndiaSafetyDirectory.getRenderedSafetyGuidesFragment(locale)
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
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = when (locale) {
                                "hi" -> "वास्तविक निकटतम पुलिस और अस्पताल (GPS)"
                                "gu" -> "નજીકના પોલીસ સ્ટેશન અને હોસ્પિટલ (GPS)"
                                else -> "Live Nearby Police & Hospitals (GPS)"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (realNearbyPlaces.isEmpty()) {
                            Text(
                                text = "Open Live Safe Places with GPS enabled to query real nearby police stations and hospitals around your current location.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onOpenLiveSafePlaces,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                            ) {
                                Text("Open Live Safe Places")
                            }
                        } else {
                            realNearbyPlaces.take(5).forEachIndexed { idx, place ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(place.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${place.distanceLabel} • ${place.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onNavigateToRealPlace(place) }) {
                                        Icon(Icons.Filled.Navigation, contentDescription = "Route to ${place.name}", tint = SafeEmerald)
                                    }
                                    IconButton(onClick = { onDialNumber(place.phone) }) {
                                        Icon(Icons.Filled.Call, contentDescription = "Call ${place.name}", tint = RoyalViolet)
                                    }
                                }
                                if (idx < realNearbyPlaces.take(5).lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                                }
                            }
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
