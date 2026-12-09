package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AiAssessmentState
import com.example.core.HardwareStatus
import com.example.data.cloud.CommunityReport
import com.example.ui.components.SafeHerCard
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandPrimaryDark
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandWarning
import com.safeher.shared.tracking.SharedOfflineMapMath

@Composable
fun SafetyScoreScreen(
    safetyScore: Int,
    hardwareStatus: HardwareStatus,
    communityReports: List<CommunityReport>,
    aiState: AiAssessmentState,
    onRunAiCheck: () -> Unit,
    onOpenSafeRoutes: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scoreColor = when {
        safetyScore >= 80 -> BrandSuccess
        safetyScore >= 60 -> BrandWarning
        else -> MaterialTheme.colorScheme.error
    }
    val scoreTier = when {
        safetyScore >= 80 -> "High Safety Index"
        safetyScore >= 60 -> "Moderate Caution"
        else -> "Elevated Caution"
    }

    val openNearbyReports = communityReports.count { report ->
        report.status == "OPEN" && (
            if (hardwareStatus.locationAvailable && report.hasRealCoordinates) {
                SharedOfflineMapMath.haversineMeters(
                    hardwareStatus.latitude,
                    hardwareStatus.longitude,
                    report.latitude,
                    report.longitude
                ) <= 5_000.0
            } else {
                !hardwareStatus.locationAvailable
            }
        )
    }
    val reportProximityFactor = (100 - openNearbyReports * 8).coerceIn(30, 100)
    val coverageFactor = if (hardwareStatus.online) 100 else 50
    val readinessFactor = if (hardwareStatus.locationAvailable) 100 else 40

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("safety_score_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("safety_score_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text(
                        text = "Safety Score",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Local area readiness & safety breakdown",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Circular Score Card
        item {
            SafeHerCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(144.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val trackColor = MaterialTheme.colorScheme.outline
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = scoreColor,
                                startAngle = -90f,
                                sweepAngle = 360f * (safetyScore.coerceIn(0, 100) / 100f),
                                useCenter = false,
                                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$safetyScore",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "out of 100",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = scoreColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = scoreColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = scoreTier,
                                style = MaterialTheme.typography.labelMedium,
                                color = scoreColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (hardwareStatus.locationAvailable) {
                                hardwareStatus.locationLabel
                            } else {
                                "Location unavailable (enable GPS for live score)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Factor Breakdown
        item {
            SafeHerCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Score Factors",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    ScoreFactorRow(
                        label = if (hardwareStatus.locationAvailable) "Nearby Open Reports (within 5 km)" else "Open Community Reports",
                        value = reportProximityFactor,
                        caption = "$openNearbyReports open report(s) (community-submitted, unverified)"
                    )
                    ScoreFactorRow(
                        label = "Connectivity & Relay Coverage",
                        value = coverageFactor,
                        caption = if (hardwareStatus.online) "Internet connected + BLE ready" else "Offline mode (BLE/SMS fallback)"
                    )
                    ScoreFactorRow(
                        label = "Device GPS Readiness",
                        value = readinessFactor,
                        caption = if (hardwareStatus.locationAvailable) "Live GPS coordinates available" else "Location unavailable — grant GPS access"
                    )
                }
            }
        }

        // AI Safety Check Card
        item {
            SafeHerCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "AI Check",
                            tint = BrandPrimaryDark
                        )
                        Text(
                            text = "Contextual Safety Check",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    when (aiState) {
                        is AiAssessmentState.Idle -> {
                            Text(
                                text = "Run a quick context check based on current time, battery, connectivity, and nearby reports.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is AiAssessmentState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text("Evaluating safety context…", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is AiAssessmentState.Success -> {
                            val data = aiState.assessment
                            Text(
                                text = "${data.riskLevel} Risk • ${data.advisorySummary}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            data.recommendedActions.take(3).forEach { tip ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = BrandPrimaryDark,
                                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                                    )
                                    Text(
                                        text = tip,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        is AiAssessmentState.Error -> {
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onRunAiCheck,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("safety_score_run_check_button")
                        ) {
                            Text("Run Safety Check")
                        }
                        Button(
                            onClick = onOpenSafeRoutes,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("safety_score_open_routes_button")
                        ) {
                            Text("View Routes")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ScoreFactorRow(label: String, value: Int, caption: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "$value%",
                style = MaterialTheme.typography.labelLarge,
                color = BrandPrimaryDark,
                fontWeight = FontWeight.Bold
            )
        }
        LinearProgressIndicator(
            progress = { value / 100f },
            color = BrandPrimary,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
