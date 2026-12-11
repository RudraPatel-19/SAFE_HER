package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FireTruck
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cloud.CommunityReport
import com.example.features.maps.DataConfidenceLevel
import com.example.features.maps.RealMapEngine
import com.example.features.maps.RealPlaceItem
import com.example.features.maps.RealRouteResult
import com.example.features.maps.RouteComparisonSummary
import com.example.features.maps.RouteRiskPoint
import com.example.features.maps.SafetyZoneArea
import com.example.features.maps.SafetyZoneRiskLevel
import com.example.ui.components.MapMarkerSelection
import com.example.ui.components.SafeMapStyle
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandEmergencySoft
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.EmergencyServiceBlue
import com.example.ui.theme.LavenderCardBg
import com.example.ui.theme.LightLavenderBorder
import com.example.ui.theme.MainLavender
import com.example.ui.theme.PrimaryBorder
import com.example.ui.theme.PrimaryNavyText
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SafetyZoneGreen
import com.example.ui.theme.SafetyZoneGreenSoft
import com.example.ui.theme.SafetyZoneGrey
import com.example.ui.theme.SafetyZoneGreySoft
import com.example.ui.theme.SafetyZoneModerate
import com.example.ui.theme.SafetyZoneModerateSoft
import com.example.ui.theme.SafetyZoneOrange
import com.example.ui.theme.SafetyZoneRed
import com.example.ui.theme.SafetyZoneRedSoft
import com.example.ui.theme.SecondaryGrayText
import com.example.ui.theme.SoftLavender
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatTimestamp(ms: Long?): String {
    if (ms == null || ms <= 0L) return "No verified update timestamp"
    val diffMin = ((System.currentTimeMillis() - ms) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 1L -> "Updated just now"
        diffMin < 60L -> "Updated ${diffMin}m ago"
        diffMin < 24L * 60L -> "Updated ${diffMin / 60L}h ago"
        else -> {
            val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
            "Updated ${fmt.format(Date(ms))}"
        }
    }
}

internal fun riskColorsFor(level: SafetyZoneRiskLevel): Pair<Color, Color> = when (level) {
    SafetyZoneRiskLevel.SAFER -> SafetyZoneGreen to SafetyZoneGreenSoft
    SafetyZoneRiskLevel.MODERATE_RISK -> SafetyZoneOrange to SafetyZoneModerateSoft
    SafetyZoneRiskLevel.HIGHER_RISK -> SafetyZoneRed to SafetyZoneRedSoft
    SafetyZoneRiskLevel.INSUFFICIENT_DATA -> SafetyZoneGrey to SafetyZoneGreySoft
}

internal fun placeCategoryMeta(type: String): Triple<String, ImageVector, Color> = when (type.uppercase(Locale.US)) {
    "POLICE" -> Triple("Police Station", Icons.Default.LocalPolice, PrimaryPurple)
    "HOSPITAL" -> Triple("Hospital", Icons.Default.LocalHospital, EmergencyServiceBlue)
    "FIRE_STATION" -> Triple("Fire Station", Icons.Default.FireTruck, SafetyZoneOrange)
    "VERIFIED_SAFE_PLACE" -> Triple("Verified Safe Place", Icons.Default.VerifiedUser, SafetyZoneGreen)
    "EMERGENCY_ASSISTANCE", "EMERGENCY_MEDICAL" -> Triple("Emergency Assistance", Icons.Default.SupportAgent, DeepPurple)
    "PHARMACY" -> Triple("Pharmacy", Icons.Default.LocalHospital, SafetyZoneGreen)
    else -> Triple("Public Hub", Icons.Default.Shield, PrimaryPurple)
}

/**
 * Area Safety Information Card — shown when the user taps ANY safety zone or map area.
 * Displays all 6 required fields transparently:
 * 1. Area safety score (or Unavailable when insufficient data)
 * 2. Risk classification
 * 3. Recent community safety reports
 * 4. Available emergency services
 * 5. Last updated timestamp (+ outdated/offline indicator)
 * 6. Data confidence level
 */
@Composable
fun AreaSafetyInfoSheet(
    zone: SafetyZoneArea,
    onDismiss: () -> Unit,
    onRouteHere: (Double, Double, String) -> Unit,
    onReportHere: (Double, Double, String) -> Unit,
    onDialPlace: (String) -> Unit,
    onRouteToPlace: (RealPlaceItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val (fgColor, bgColor) = riskColorsFor(zone.riskLevel)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("area_safety_info_sheet"),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = PureWhite,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, LightLavenderBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 470.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Drag handle + header
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(LightLavenderBorder)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Score badge (or "--" when insufficient data — never fabricated)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bgColor,
                    border = BorderStroke(1.5.dp, fgColor.copy(alpha = 0.5f)),
                    modifier = Modifier.size(62.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = zone.safetyScore?.toString() ?: "—",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = fgColor
                        )
                        Text(
                            text = if (zone.safetyScore != null) "/100" else "NO DATA",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = fgColor
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = zone.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryNavyText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = bgColor
                        ) {
                            Text(
                                text = zone.riskLevel.displayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = fgColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = LavenderCardBg
                        ) {
                            Text(
                                text = zone.confidence.displayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = DeepPurple,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_area_safety_sheet")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close area safety details", tint = SecondaryGrayText)
                }
            }

            // Summary & explicit zero-fabrication notice
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MainLavender,
                border = BorderStroke(1.dp, LightLavenderBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = zone.summaryReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = PrimaryNavyText,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (zone.isOfflineCached) Icons.Default.CloudOff else Icons.Default.Schedule,
                                contentDescription = null,
                                tint = if (zone.isOutdated) SafetyZoneOrange else SecondaryGrayText,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = formatTimestamp(zone.lastUpdatedAtMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (zone.isOutdated) SafetyZoneOrange else SecondaryGrayText,
                                fontWeight = if (zone.isOutdated) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                        Text(
                            text = "${zone.signalCount} verified signal(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepPurple,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (zone.isOutdated || zone.isOfflineCached) {
                        Text(
                            text = if (zone.isOfflineCached) {
                                "Offline cached snapshot — reconnect to refresh live Supabase reports and services."
                            } else {
                                "Safety information may be outdated (older than 24h). Use caution and verify surroundings."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SafetyZoneOrange,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Available Emergency Services
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Available Emergency Services (${zone.availableServices.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryNavyText
                )
                if (zone.availableServices.isEmpty()) {
                    Text(
                        text = "No verified police, hospital, fire station, or emergency hub detected within this zone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryGrayText
                    )
                } else {
                    zone.availableServices.take(4).forEach { svc ->
                        val (catLabel, icon, tint) = placeCategoryMeta(svc.type)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SoftLavender,
                            border = BorderStroke(1.dp, PrimaryBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = catLabel, tint = tint, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = svc.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PrimaryNavyText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$catLabel · ${svc.distanceLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SecondaryGrayText
                                    )
                                }
                                if (svc.phone.isNotBlank()) {
                                    IconButton(
                                        onClick = { onDialPlace(svc.phone) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = "Call ${svc.name}", tint = PrimaryPurple, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(
                                    onClick = { onRouteToPlace(svc) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Default.Directions, contentDescription = "Route to ${svc.name}", tint = DeepPurple, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Recent Community Safety Reports
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Recent Community Safety Reports (${zone.recentReports.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryNavyText
                )
                if (zone.recentReports.isEmpty()) {
                    Text(
                        text = "No recent community reports recorded here. Lack of reports alone does not guarantee safety.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryGrayText
                    )
                } else {
                    zone.recentReports.take(3).forEach { rep ->
                        val isHigh = rep.severity.equals("HIGH", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isHigh) SafetyZoneRedSoft.copy(alpha = 0.65f) else SoftLavender,
                            border = BorderStroke(1.dp, if (isHigh) SafetyZoneRed.copy(alpha = 0.35f) else PrimaryBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${rep.category.replace('_', ' ')} · ${rep.severity}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isHigh) SafetyZoneRed else PrimaryNavyText
                                    )
                                    Text(
                                        text = formatTimestamp(rep.createdAt?.toDate()?.time),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SecondaryGrayText
                                    )
                                }
                                if (rep.description.isNotBlank()) {
                                    Text(
                                        text = rep.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PrimaryNavyText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onRouteHere(zone.centerLat, zone.centerLng, zone.name) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("area_route_here_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Safe Route Here", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { onReportHere(zone.centerLat, zone.centerLng, zone.name) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("area_report_here_button"),
                    border = BorderStroke(1.2.dp, PrimaryPurple),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.ReportProblem, contentDescription = null, tint = PrimaryPurple, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Report Safety", color = PrimaryPurple, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/**
 * Nearby Safe Locations Bottom Sheet — displays Police, Hospitals, Fire Stations,
 * Verified Public Safe Places, and Emergency Assistance Centers.
 */
@Composable
fun NearbySafePlacesSheet(
    places: List<RealPlaceItem>,
    placesLoading: Boolean,
    placesLastUpdatedMs: Long?,
    isOnline: Boolean,
    onRefresh: () -> Unit,
    onSelectPlace: (RealPlaceItem) -> Unit,
    onRouteToPlace: (RealPlaceItem) -> Unit,
    onDialPlace: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf("ALL") }
    val categories = listOf(
        "ALL" to "All",
        "POLICE" to "Police",
        "HOSPITAL" to "Hospitals",
        "FIRE_STATION" to "Fire",
        "VERIFIED_SAFE_PLACE" to "Verified Safe",
        "EMERGENCY_ASSISTANCE" to "Assistance"
    )
    val filtered = remember(places, selectedCategory) {
        if (selectedCategory == "ALL") {
            places
        } else if (selectedCategory == "EMERGENCY_ASSISTANCE") {
            places.filter { it.type == "EMERGENCY_ASSISTANCE" || it.type == "EMERGENCY_MEDICAL" }
        } else {
            places.filter { it.type.equals(selectedCategory, ignoreCase = true) }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nearby_safe_places_sheet"),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = PureWhite,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, LightLavenderBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(LightLavenderBorder)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nearby Safe Locations",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryNavyText
                    )
                    Text(
                        text = if (!isOnline) {
                            "Offline cached list · ${formatTimestamp(placesLastUpdatedMs)}"
                        } else {
                            "${filtered.size} locations · ${formatTimestamp(placesLastUpdatedMs)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!isOnline) SafetyZoneOrange else SecondaryGrayText
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(48.dp).testTag("refresh_safe_places_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh nearby safe places", tint = PrimaryPurple)
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp).testTag("close_safe_places_sheet")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close nearby safe places", tint = SecondaryGrayText)
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 8.dp)
            ) {
                items(categories) { (key, label) ->
                    val active = selectedCategory == key
                    FilterChip(
                        selected = active,
                        onClick = { selectedCategory = key },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryPurple,
                            selectedLabelColor = PureWhite,
                            containerColor = MainLavender,
                            labelColor = PrimaryNavyText
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = active,
                            borderColor = LightLavenderBorder
                        ),
                        modifier = Modifier.testTag("safe_place_filter_${key.lowercase(Locale.US)}")
                    )
                }
            }

            if (placesLoading && filtered.isEmpty()) {
                Text(
                    text = "Scanning verified police stations, hospitals, fire stations & safe hubs near you...",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryGrayText,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else if (filtered.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MainLavender,
                    border = BorderStroke(1.dp, LightLavenderBorder)
                ) {
                    Text(
                        text = "No verified locations found in this category within 5 km. Tap Refresh when online or switch to All.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PrimaryNavyText,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(filtered.take(25), key = { it.id }) { place ->
                        val (catLabel, icon, tint) = placeCategoryMeta(place.type)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MainLavender,
                            border = BorderStroke(1.dp, LightLavenderBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectPlace(place) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = tint.copy(alpha = 0.14f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(icon, contentDescription = catLabel, tint = tint, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = place.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryNavyText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$catLabel · ${place.distanceLabel}" + if (place.open24x7) " · 24/7" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SecondaryGrayText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (place.phone.isNotBlank()) {
                                    IconButton(
                                        onClick = { onDialPlace(place.phone) },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = "Call ${place.name}", tint = PrimaryPurple)
                                    }
                                }
                                IconButton(
                                    onClick = { onRouteToPlace(place) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Default.Directions, contentDescription = "Safe route to ${place.name}", tint = DeepPurple)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Map Layers Control Sheet — toggles safety zones, safe locations, heatmap, map style & offline maps.
 */
@Composable
fun MapLayersSheet(
    showSafetyZones: Boolean,
    showSafePlaces: Boolean,
    showHeatmap: Boolean,
    mapStyle: SafeMapStyle,
    usingGoogleMaps: Boolean,
    onToggleSafetyZones: (Boolean) -> Unit,
    onToggleSafePlaces: (Boolean) -> Unit,
    onToggleHeatmap: (Boolean) -> Unit,
    onSelectMapStyle: (SafeMapStyle) -> Unit,
    onDownloadOfflineMap: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("map_layers_sheet"),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = PureWhite,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, LightLavenderBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(LightLavenderBorder)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Layers, contentDescription = null, tint = PrimaryPurple)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Map Layers & Safety Overlays",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryNavyText
                    )
                    Text(
                        text = if (usingGoogleMaps) "Renderer: Google Maps SDK" else "Renderer: Offline-Ready Street Map (OSM)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryGrayText
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp).testTag("close_map_layers_sheet")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close map layers", tint = SecondaryGrayText)
                }
            }

            LayerToggleRow(
                title = "Default Safety Zones",
                subtitle = "Green (Safer), Yellow/Orange (Moderate), Red (Higher Risk), Grey (Insufficient Data)",
                checked = showSafetyZones,
                onCheckedChange = onToggleSafetyZones,
                testTag = "toggle_safety_zones"
            )
            LayerToggleRow(
                title = "Nearby Safe Locations",
                subtitle = "Police stations, hospitals, fire stations, verified safe places & assistance centers",
                checked = showSafePlaces,
                onCheckedChange = onToggleSafePlaces,
                testTag = "toggle_safe_places"
            )
            LayerToggleRow(
                title = "Community Incident Heatmap",
                subtitle = "Thermal density overlay from live Supabase safety reports & active SOS",
                checked = showHeatmap,
                onCheckedChange = onToggleHeatmap,
                testTag = "toggle_heatmap_layer"
            )

            if (usingGoogleMaps) {
                Text(
                    text = "Google Maps Base Style",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryNavyText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SafeMapStyle.entries.forEach { style ->
                        FilterChip(
                            selected = mapStyle == style,
                            onClick = { onSelectMapStyle(style) },
                            label = { Text(style.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryPurple,
                                selectedLabelColor = PureWhite,
                                containerColor = MainLavender,
                                labelColor = PrimaryNavyText
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = PrimaryBorder)

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onDownloadOfflineMap()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("layers_offline_maps_button"),
                border = BorderStroke(1.2.dp, PrimaryPurple),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.CloudDownload, contentDescription = null, tint = PrimaryPurple)
                Spacer(Modifier.width(8.dp))
                Text("Download Offline Maps & Safety Cache", color = PrimaryPurple, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun LayerToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryNavyText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryGrayText
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = PrimaryPurple
            )
        )
    }
}

/**
 * Smart Route Comparison & Safety Navigation Sheet:
 * - Compares Safest vs Shortest route
 * - Alternative route tabs
 * - Highlighted risky locations along selected route
 * - Nearby emergency assistance locations along selected route
 * - Collapsible turn-by-turn steps & Start Safe Journey
 */
@Composable
fun SmartRouteComparisonCard(
    destinationLabel: String,
    routes: List<RealRouteResult>,
    selectedRoute: RealRouteResult,
    comparison: RouteComparisonSummary?,
    onSelectRoute: (RealRouteResult) -> Unit,
    onFocusRiskPoint: (RouteRiskPoint) -> Unit,
    onRouteToEmergencyPlace: (RealPlaceItem) -> Unit,
    onDialPlace: (String) -> Unit,
    onStartJourney: (RealRouteResult, String) -> Unit,
    onClearRoute: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSteps by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_route_comparison_card"),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = PureWhite,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, LightLavenderBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = destinationLabel.ifBlank { "Safe Route Navigation" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryNavyText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${selectedRoute.travelMode} · ${selectedRoute.etaMinutes} min · ${selectedRoute.distanceKm} km · ${selectedRoute.safetyConfidence.displayLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryGrayText
                    )
                }
                IconButton(
                    onClick = onClearRoute,
                    modifier = Modifier.size(48.dp).testTag("clear_route_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Clear route", tint = SecondaryGrayText)
                }
            }

            // Safest vs Shortest Comparison Banner
            if (comparison != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MainLavender,
                    border = BorderStroke(1.dp, LightLavenderBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = PrimaryPurple, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Safest vs. Shortest Comparison",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = DeepPurple
                            )
                        }
                        Text(
                            text = comparison.headline,
                            style = MaterialTheme.typography.bodySmall,
                            color = PrimaryNavyText
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ComparisonMiniPill(
                                title = "Safest",
                                metric = "${comparison.safestRoute.etaMinutes}m · ${comparison.safestRoute.distanceKm}km",
                                badge = "${comparison.safestRoute.heatmapWarnings} risk · Score ${comparison.safestRoute.safetyScore}",
                                accent = SafetyZoneGreen,
                                bg = SafetyZoneGreenSoft,
                                selected = selectedRoute.id == comparison.safestRoute.id,
                                onClick = { onSelectRoute(comparison.safestRoute) },
                                modifier = Modifier.weight(1f)
                            )
                            if (!comparison.sameRoute) {
                                ComparisonMiniPill(
                                    title = "Shortest",
                                    metric = "${comparison.shortestRoute.etaMinutes}m · ${comparison.shortestRoute.distanceKm}km",
                                    badge = "${comparison.shortestRoute.heatmapWarnings} risk · Score ${comparison.shortestRoute.safetyScore}",
                                    accent = if (comparison.shortestRoute.heatmapWarnings > 0) SafetyZoneOrange else PrimaryPurple,
                                    bg = if (comparison.shortestRoute.heatmapWarnings > 0) SafetyZoneModerateSoft else LavenderCardBg,
                                    selected = selectedRoute.id == comparison.shortestRoute.id,
                                    onClick = { onSelectRoute(comparison.shortestRoute) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Alternative Route Selector Chips
            if (routes.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(routes, key = { it.id }) { route ->
                        val active = route.id == selectedRoute.id
                        FilterChip(
                            selected = active,
                            onClick = { onSelectRoute(route) },
                            label = {
                                Text(
                                    text = "${route.label} · ${route.etaMinutes}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryPurple,
                                selectedLabelColor = PureWhite,
                                containerColor = SoftLavender,
                                labelColor = PrimaryNavyText
                            ),
                            modifier = Modifier.testTag("route_option_${route.id}")
                        )
                    }
                }
            }

            // Highlighted Risky Locations Along Route
            if (selectedRoute.riskyLocations.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SafetyZoneRedSoft.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, SafetyZoneRed.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = SafetyZoneRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Risky Locations Highlighted (${selectedRoute.riskyLocations.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SafetyZoneRed
                            )
                        }
                        selectedRoute.riskyLocations.take(3).forEach { risk ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onFocusRiskPoint(risk) }
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = SafetyZoneRed, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${risk.label} — ${risk.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryNavyText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "View",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SafetyZoneRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Nearby Emergency Assistance Along Route
            if (selectedRoute.nearbyEmergencyPlaces.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Emergency Assistance Along Route (${selectedRoute.nearbyEmergencyPlaces.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryNavyText
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(selectedRoute.nearbyEmergencyPlaces.take(6), key = { it.id }) { hub ->
                            val (catLabel, icon, tint) = placeCategoryMeta(hub.type)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SoftLavender,
                                border = BorderStroke(1.dp, LightLavenderBorder),
                                modifier = Modifier.clickable { onRouteToEmergencyPlace(hub) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(icon, contentDescription = catLabel, tint = tint, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Column {
                                        Text(
                                            text = hub.name.take(20),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryNavyText,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "$catLabel · ${RealMapEngine.formatDistance(hub.distanceMeters)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = SecondaryGrayText
                                        )
                                    }
                                    if (hub.phone.isNotBlank()) {
                                        Spacer(Modifier.width(6.dp))
                                        IconButton(
                                            onClick = { onDialPlace(hub.phone) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Call, contentDescription = "Call ${hub.name}", tint = PrimaryPurple, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Turn-by-Turn Directions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showSteps = !showSteps }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Turn-by-turn directions (${selectedRoute.steps.size} steps)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = DeepPurple,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (showSteps) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Toggle directions",
                    tint = DeepPurple
                )
            }
            if (showSteps) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    selectedRoute.steps.take(10).forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = PrimaryNavyText
                        )
                    }
                }
            }

            Button(
                onClick = { onStartJourney(selectedRoute, destinationLabel.ifBlank { "Destination" }) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("start_safe_journey_button"),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Start Safe Journey (${selectedRoute.etaMinutes} min)", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ComparisonMiniPill(
    title: String,
    metric: String,
    badge: String,
    accent: Color,
    bg: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) bg else PureWhite,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else PrimaryBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent)
                Spacer(Modifier.weight(1f))
                if (selected) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = accent, modifier = Modifier.size(14.dp))
                }
            }
            Text(metric, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = PrimaryNavyText)
            Text(badge, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = SecondaryGrayText)
        }
    }
}

/**
 * Compact detail sheet when user taps an individual marker (Place, Incident, Active SOS, etc.).
 */
@Composable
fun MapMarkerDetailSheet(
    selection: MapMarkerSelection,
    onDismiss: () -> Unit,
    onRouteTo: (Double, Double, String) -> Unit,
    onDial: (String) -> Unit,
    onInspectArea: (Double, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("map_marker_detail_sheet"),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = PureWhite,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, LightLavenderBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selection) {
                is MapMarkerSelection.Place -> {
                    val place = selection.item
                    val (catLabel, icon, tint) = placeCategoryMeta(place.type)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = catLabel, tint = tint, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(place.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryNavyText)
                            Text("$catLabel · ${place.distanceLabel}", style = MaterialTheme.typography.labelSmall, color = SecondaryGrayText)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = SecondaryGrayText)
                        }
                    }
                    Text(place.address, style = MaterialTheme.typography.bodySmall, color = SecondaryGrayText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRouteTo(place.latitude, place.longitude, place.name) },
                            modifier = Modifier.weight(1f).height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Safe Route")
                        }
                        if (place.phone.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onDial(place.phone) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.2.dp, PrimaryPurple),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null, tint = PrimaryPurple, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Call", color = PrimaryPurple)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onInspectArea(place.latitude, place.longitude) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.2.dp, PrimaryPurple),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = PrimaryPurple, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Area Safety", color = PrimaryPurple)
                            }
                        }
                    }
                }

                is MapMarkerSelection.Incident -> {
                    val rep = selection.report
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = SafetyZoneOrange, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rep.locationLabel.ifBlank { rep.category.replace('_', ' ') }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryNavyText)
                            Text("${rep.category.replace('_', ' ')} · ${rep.severity} · ${rep.status}", style = MaterialTheme.typography.labelSmall, color = SafetyZoneOrange)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = SecondaryGrayText)
                        }
                    }
                    if (rep.description.isNotBlank()) {
                        Text(rep.description, style = MaterialTheme.typography.bodySmall, color = PrimaryNavyText)
                    }
                    OutlinedButton(
                        onClick = { onInspectArea(rep.latitude, rep.longitude) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        border = BorderStroke(1.2.dp, PrimaryPurple),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Inspect Full Area Safety Score", color = PrimaryPurple)
                    }
                }

                is MapMarkerSelection.ActiveSos -> {
                    val ev = selection.event
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = BrandEmergency, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Active Emergency SOS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BrandEmergency)
                            Text(ev.location.label.ifBlank { "Live SOS location" }, style = MaterialTheme.typography.labelSmall, color = SecondaryGrayText)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = SecondaryGrayText)
                        }
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = BrandEmergencySoft) {
                        Text(
                            text = "An active SOS alert is logged near this coordinate. Avoid this area or contact emergency services (112) if safe to assist.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PrimaryNavyText,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                is MapMarkerSelection.Volunteer -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = PrimaryPurple, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selection.profile.displayName.ifBlank { "Community Volunteer" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryNavyText)
                            Text("Verified Volunteer · ${selection.profile.areaLabel.ifBlank { "Nearby" }}", style = MaterialTheme.typography.labelSmall, color = SecondaryGrayText)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = SecondaryGrayText)
                        }
                    }
                }

                is MapMarkerSelection.LiveShare -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = EmergencyServiceBlue, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selection.share.ownerName.ifBlank { "Shared Live Location" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryNavyText)
                            Text(selection.share.locationLabel, style = MaterialTheme.typography.labelSmall, color = SecondaryGrayText)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = SecondaryGrayText)
                        }
                    }
                }

                is MapMarkerSelection.Cluster -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Layers, contentDescription = null, tint = PrimaryPurple, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${selection.cluster.count} Safety Locations Clustered", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryNavyText)
                            Text("Zoom in or inspect area safety score", style = MaterialTheme.typography.labelSmall, color = SecondaryGrayText)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = SecondaryGrayText)
                        }
                    }
                    OutlinedButton(
                        onClick = { onInspectArea(selection.cluster.centerLat, selection.cluster.centerLng) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        border = BorderStroke(1.2.dp, PrimaryPurple),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Inspect Area Safety Info", color = PrimaryPurple)
                    }
                }
            }
        }
    }
}

@Composable
fun GeoSafetyReportDialog(
    initialLat: Double,
    initialLng: Double,
    initialLabel: String,
    onDismiss: () -> Unit,
    onSubmit: (
        category: String,
        severity: String,
        locationLabel: String,
        description: String,
        anonymous: Boolean,
        latitude: Double,
        longitude: Double
    ) -> Unit
) {
    var category by remember { mutableStateOf("UNSAFE_LOCATION") }
    var severity by remember { mutableStateOf("MEDIUM") }
    var locationLabel by remember(initialLabel) { mutableStateOf(initialLabel) }
    var description by remember { mutableStateOf("") }
    var anonymous by remember { mutableStateOf(true) }

    val categories = listOf(
        "UNSAFE_LOCATION" to "Unsafe Area",
        "POOR_LIGHTING" to "Poor Lighting",
        "HARASSMENT" to "Harassment",
        "SUSPICIOUS_ACTIVITY" to "Suspicious",
        "SAFE_HAVEN" to "Safe Spot"
    )
    val severities = listOf("LOW", "MEDIUM", "HIGH")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = "Report Safety Information",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PrimaryNavyText
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "Pin: %.4f, %.4f", initialLat, initialLng),
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryGrayText
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { (key, label) ->
                        FilterChip(
                            selected = category == key,
                            onClick = { category = key },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryPurple,
                                selectedLabelColor = PureWhite,
                                containerColor = MainLavender
                            )
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    severities.forEach { sev ->
                        FilterChip(
                            selected = severity == sev,
                            onClick = { severity = sev },
                            label = { Text(sev, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (sev == "HIGH") SafetyZoneRed else PrimaryPurple,
                                selectedLabelColor = PureWhite,
                                containerColor = SoftLavender
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = locationLabel,
                    onValueChange = { locationLabel = it },
                    label = { Text("Area / Landmark") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("What did you observe?") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Submit anonymously", style = MaterialTheme.typography.bodySmall, color = PrimaryNavyText)
                    Switch(checked = anonymous, onCheckedChange = { anonymous = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val desc = description.trim().ifBlank { "Community safety observation reported via SafeHer map." }
                    onSubmit(
                        category,
                        severity,
                        locationLabel.trim().ifBlank { "Marked Map Location" },
                        desc,
                        anonymous,
                        initialLat,
                        initialLng
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple)
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SecondaryGrayText)
            }
        }
    )
}
