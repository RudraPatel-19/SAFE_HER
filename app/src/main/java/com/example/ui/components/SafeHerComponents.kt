package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CardBorderLavender
import com.example.ui.theme.CardWhite
import com.example.ui.theme.InputBorderLavender
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.LavenderSurfaceTint
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.MutedLilacText
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.RoyalVioletDark
import com.example.ui.theme.RoyalVioletLight
import com.example.ui.theme.SafeHerPrimaryGradient
import com.example.ui.theme.SlateLavender
import com.example.ui.theme.SosCrimson
import com.example.ui.theme.SosCrimsonDark
import com.example.ui.theme.VioletGlow

enum class SafeHerTab(val labelEn: String, val labelHi: String, val tag: String) {
    HOME("Home", "होम", "tab_home"),
    MAP("Journey", "यात्रा", "tab_map"),
    SOS("SOS", "SOS", "tab_sos"),
    ALERTS("Reports", "रिपोर्ट", "tab_alerts"),
    PROFILE("Profile", "प्रोफ़ाइल", "tab_profile")
}

/**
 * Reusable subtle lavender decorative backdrop matching the SafeHer Login, Guardian Setup,
 * and OTP Verification master screenshots: light lavender curved shapes, soft circles,
 * subtle dotted patterns, thin curved orbit lines, and delicate 4-point sparkle stars.
 */
@Composable
fun SafeHerSoftBackdrop(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Top-left soft lavender organic blob
        drawCircle(
            color = LavenderSurfaceTint.copy(alpha = 0.72f),
            radius = w * 0.36f,
            center = Offset(x = w * 0.06f, y = h * 0.04f)
        )

        // Top-right gentle lavender crescent halo
        drawCircle(
            color = LavenderSurfaceTint.copy(alpha = 0.50f),
            radius = w * 0.42f,
            center = Offset(x = w * 0.96f, y = h * 0.14f)
        )

        // Soft bottom-left decorative lavender circle
        drawCircle(
            color = LavenderSurfaceTint.copy(alpha = 0.45f),
            radius = w * 0.34f,
            center = Offset(x = w * 0.02f, y = h * 0.88f)
        )

        // Subtle curved accent arcs (matching OTP & Guardian reference orbit lines)
        val topCurve = Path().apply {
            moveTo(w * 0.68f, 0f)
            quadraticTo(w * 0.76f, h * 0.09f, w, h * 0.11f)
        }
        drawPath(
            path = topCurve,
            color = VioletGlow.copy(alpha = 0.48f),
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        )

        val midCurve = Path().apply {
            moveTo(0f, h * 0.16f)
            quadraticTo(w * 0.14f, h * 0.19f, w * 0.24f, h * 0.13f)
        }
        drawPath(
            path = midCurve,
            color = VioletGlow.copy(alpha = 0.38f),
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        )

        // Subtle dotted matrix in upper-left margin (matching Login screen top-left dots)
        val dotSpacing = 12.dp.toPx()
        val dotRadius = 1.6.dp.toPx()
        for (row in 0 until 4) {
            for (col in 0 until 4) {
                drawCircle(
                    color = RoyalVioletLight.copy(alpha = 0.16f),
                    radius = dotRadius,
                    center = Offset(
                        x = 18.dp.toPx() + col * dotSpacing,
                        y = 24.dp.toPx() + row * dotSpacing
                    )
                )
            }
        }

        // Delicate 4-point lavender sparkle stars (matching OTP screen aesthetic)
        fun drawSparkle(cx: Float, cy: Float, r: Float, alpha: Float) {
            val sparkle = Path().apply {
                moveTo(cx, cy - r)
                quadraticTo(cx, cy, cx + r, cy)
                quadraticTo(cx, cy, cx, cy + r)
                quadraticTo(cx, cy, cx - r, cy)
                quadraticTo(cx, cy, cx, cy - r)
                close()
            }
            drawPath(sparkle, color = RoyalVioletLight.copy(alpha = alpha))
        }

        drawSparkle(w * 0.86f, h * 0.07f, 6.dp.toPx(), 0.28f)
        drawSparkle(w * 0.78f, h * 0.12f, 3.8.dp.toPx(), 0.22f)
        drawSparkle(w * 0.16f, h * 0.11f, 4.2.dp.toPx(), 0.20f)
    }
}

/**
 * Unified SafeHer White Card matching all reference screens:
 * crisp white surface, 20dp rounded corners, thin #E5E1EA border, subtle soft shadow.
 */
@Composable
fun SafeHerCard(
    modifier: Modifier = Modifier,
    containerColor: Color = CardWhite,
    borderColor: Color = CardBorderLavender,
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 2.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = elevation,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = RoyalViolet.copy(alpha = 0.08f),
                spotColor = RoyalViolet.copy(alpha = 0.10f)
            ),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        content = content
    )
}

/**
 * Signature SafeHer Primary Gradient Button (#A855E8 -> #8B45D8) matching Send OTP,
 * Continue, and Verify & Continue across the master reference screenshots.
 */
@Composable
fun VioletGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingArrow: Boolean = false,
    enabled: Boolean = true,
    containerColor: Color = RoyalViolet
) {
    val shape = RoundedCornerShape(15.dp)
    val gradientColors = if (containerColor == RoyalViolet) {
        SafeHerPrimaryGradient
    } else {
        listOf(containerColor.copy(alpha = 0.90f), containerColor)
    }
    val brush = if (enabled) {
        Brush.horizontalGradient(gradientColors)
    } else {
        Brush.horizontalGradient(gradientColors.map { it.copy(alpha = 0.42f) })
    }

    Box(
        modifier = modifier
            .height(52.dp)
            .shadow(
                elevation = if (enabled) 7.dp else 0.dp,
                shape = shape,
                ambientColor = containerColor.copy(alpha = 0.28f),
                spotColor = containerColor.copy(alpha = 0.36f)
            )
            .clip(shape)
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (enabled) 1f else 0.85f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = if (enabled) 1f else 0.85f),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingArrow) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (enabled) 1f else 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Secondary SafeHer Button: crisp white surface, purple text/icon, thin lavender border.
 */
@Composable
fun SafeHerOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    borderColor: Color = InputBorderLavender,
    contentColor: Color = RoyalViolet,
    iconTint: Color = RoyalViolet,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = CardWhite,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier.height(50.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Crisp white rounded-square top-bar icon button seen across all reference screens
 * (Back arrow, Notification bell, etc.) with guaranteed 48dp accessible touch target.
 */
@Composable
fun SafeHerIconSquareButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MidnightIndigo,
    badgeCount: Int = 0
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(13.dp),
            color = CardWhite,
            border = BorderStroke(1.dp, CardBorderLavender),
            shadowElevation = 2.dp,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(RoyalViolet)
                    .border(1.5.dp, CardWhite, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeCount.coerceAtMost(9).toString(),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Signature SafeHer emblem + purple wordmark displaying the custom SafeHer shield logo
 * consistently across Home, Verification, and secondary headers.
 */
@Composable
fun SafeHerBrandMark(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val shieldSize = if (compact) 32.dp else 38.dp
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFFDF5FD),
            border = BorderStroke(1.dp, CardBorderLavender),
            shadowElevation = 2.dp,
            modifier = Modifier.size(shieldSize)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_safeher_logo_shield),
                contentDescription = "SafeHer Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "SafeHer",
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            color = RoyalViolet,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Standardized SafeHer OutlinedTextField matching the clean crisp white forms in
 * Login, Guardian Setup, and OTP screens.
 */
@Composable
fun SafeHerTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    leadingIcon: ImageVector? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = label?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedLilacText
            )
        },
        leadingIcon = leadingIcon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = RoyalViolet,
                    modifier = Modifier.size(20.dp)
                )
            }
        },
        trailingIcon = trailingContent,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = RoyalViolet,
            unfocusedBorderColor = InputBorderLavender,
            focusedContainerColor = CardWhite,
            unfocusedContainerColor = CardWhite,
            focusedTextColor = MidnightIndigo,
            unfocusedTextColor = MidnightIndigo,
            cursorColor = RoyalViolet
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * Soft lavender info callout banner with shield/lock circle badge matching
 * Guardian Setup and OTP Verification reference screens.
 */
@Composable
fun SafeHerCalloutBanner(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    title: String? = null,
    containerColor: Color = LavenderSurfaceTint,
    borderColor: Color = VioletGlow,
    iconTint: Color = RoyalViolet
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(CardWhite)
                    .border(1.dp, borderColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MidnightIndigo
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateLavender
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LavenderIconBadge(
    icon: ImageVector,
    tint: Color = RoyalViolet,
    containerColor: Color = LavenderSurfaceTint,
    sizeDp: Int = 42,
    cornerRadiusDp: Int = 13
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(cornerRadiusDp.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size((sizeDp * 0.50f).dp)
        )
    }
}

@Composable
fun SafeHerBottomBar(
    selectedTab: SafeHerTab,
    isHindi: Boolean,
    sosActive: Boolean,
    unreadAlertsCount: Int,
    onSelectTab: (SafeHerTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
    ) {
        Surface(
            color = CardWhite,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, CardBorderLavender),
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(68.dp)
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomBarItem(
                    tab = SafeHerTab.HOME,
                    selected = selectedTab == SafeHerTab.HOME,
                    isHindi = isHindi,
                    activeIcon = Icons.Filled.Home,
                    inactiveIcon = Icons.Outlined.Home,
                    onClick = { onSelectTab(SafeHerTab.HOME) }
                )
                BottomBarItem(
                    tab = SafeHerTab.MAP,
                    selected = selectedTab == SafeHerTab.MAP,
                    isHindi = isHindi,
                    activeIcon = Icons.Filled.Map,
                    inactiveIcon = Icons.Outlined.Map,
                    onClick = { onSelectTab(SafeHerTab.MAP) }
                )

                // Center SOS slot spacer + crisp label under raised circular SOS trigger
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .width(68.dp)
                        .height(56.dp)
                        .clickable { onSelectTab(SafeHerTab.SOS) }
                ) {
                    Spacer(Modifier.height(34.dp))
                    Text(
                        text = if (sosActive) "ACTIVE" else "SOS",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sosActive || selectedTab == SafeHerTab.SOS) SosCrimson else SlateLavender,
                        fontWeight = FontWeight.Bold
                    )
                }

                BottomBarItem(
                    tab = SafeHerTab.ALERTS,
                    selected = selectedTab == SafeHerTab.ALERTS,
                    isHindi = isHindi,
                    activeIcon = Icons.Filled.Notifications,
                    inactiveIcon = Icons.Outlined.Notifications,
                    badgeCount = unreadAlertsCount,
                    onClick = { onSelectTab(SafeHerTab.ALERTS) }
                )
                BottomBarItem(
                    tab = SafeHerTab.PROFILE,
                    selected = selectedTab == SafeHerTab.PROFILE,
                    isHindi = isHindi,
                    activeIcon = Icons.Filled.Person,
                    inactiveIcon = Icons.Outlined.Person,
                    onClick = { onSelectTab(SafeHerTab.PROFILE) }
                )
            }
        }

        // Raised tactile circular emergency SOS trigger with crisp white halo border
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp)
                .size(60.dp)
                .shadow(elevation = 8.dp, shape = CircleShape, spotColor = SosCrimson.copy(alpha = 0.45f))
                .clip(CircleShape)
                .background(CardWhite)
                .padding(4.dp)
                .clip(CircleShape)
                .background(if (sosActive) SosCrimsonDark else SosCrimson)
                .clickable { onSelectTab(SafeHerTab.SOS) }
                .testTag(SafeHerTab.SOS.tag),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "SOS",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                letterSpacing = 0.8.sp
            )
        }
    }
}

@Composable
private fun BottomBarItem(
    tab: SafeHerTab,
    selected: Boolean,
    isHindi: Boolean,
    activeIcon: ImageVector,
    inactiveIcon: ImageVector,
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(tab.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box {
            Icon(
                imageVector = if (selected) activeIcon else inactiveIcon,
                contentDescription = tab.labelEn,
                tint = if (selected) RoyalViolet else SlateLavender,
                modifier = Modifier.size(23.dp)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-3).dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(RoyalViolet)
                        .border(1.dp, CardWhite, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeCount.coerceAtMost(9).toString(),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = if (isHindi) tab.labelHi else tab.labelEn,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) RoyalViolet else SlateLavender,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
fun SafeHerNavigationRail(
    selectedTab: SafeHerTab,
    isHindi: Boolean,
    sosActive: Boolean,
    onSelectTab: (SafeHerTab) -> Unit
) {
    NavigationRail(
        containerColor = CardWhite,
        contentColor = MidnightIndigo
    ) {
        Spacer(Modifier.height(16.dp))
        SafeHerTab.entries.forEach { tab ->
            if (tab == SafeHerTab.SOS) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(if (sosActive) SosCrimsonDark else SosCrimson)
                        .clickable { onSelectTab(SafeHerTab.SOS) }
                        .testTag(tab.tag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (sosActive) "ON" else "SOS",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
            } else {
                val icon = when (tab) {
                    SafeHerTab.HOME -> if (selectedTab == tab) Icons.Filled.Home else Icons.Outlined.Home
                    SafeHerTab.MAP -> if (selectedTab == tab) Icons.Filled.Map else Icons.Outlined.Map
                    SafeHerTab.ALERTS -> if (selectedTab == tab) Icons.Filled.Notifications else Icons.Outlined.Notifications
                    SafeHerTab.PROFILE -> if (selectedTab == tab) Icons.Filled.Person else Icons.Outlined.Person
                    SafeHerTab.SOS -> Icons.Filled.Home
                }
                NavigationRailItem(
                    selected = selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    icon = { Icon(icon, contentDescription = tab.labelEn) },
                    label = { Text(if (isHindi) tab.labelHi else tab.labelEn) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = RoyalViolet,
                        selectedTextColor = RoyalViolet,
                        indicatorColor = LavenderSurfaceTint,
                        unselectedIconColor = SlateLavender,
                        unselectedTextColor = SlateLavender
                    ),
                    modifier = Modifier.testTag(tab.tag)
                )
            }
        }
    }
}
