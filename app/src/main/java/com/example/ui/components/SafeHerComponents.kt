package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ActivePurpleBorder
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandEmergencyDark
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.LightLavenderBorder
import com.example.ui.theme.MutedLavenderText
import com.example.ui.theme.PrimaryBorder
import com.example.ui.theme.SafeHerPrimaryGradient

enum class SafeHerTab(
    val labelEn: String,
    val labelHi: String,
    val labelGu: String,
    val tag: String
) {
    HOME("Home", "होम", "હોમ", "tab_home"),
    SAFE_ROUTES("Safe Routes", "सुरक्षित मार्ग", "સુરક્ષિત માર્ગ", "tab_safe_routes"),
    SOS("SOS", "SOS", "SOS", "tab_sos"),
    SAFE_PLACES("Safe Places", "सुरक्षित स्थान", "સુરક્ષિત સ્થળો", "tab_safe_places"),
    PROFILE("Profile", "प्रोफ़ाइल", "પ્રોફાઇલ", "tab_profile");

    fun labelFor(languageCode: String): String = when (languageCode.trim().lowercase()) {
        "hi" -> labelHi
        "gu" -> labelGu
        else -> labelEn
    }
}

/**
 * Soft lavender ambient backdrop with subtle decorative shapes and delicate dotted accents.
 * Adapts automatically to Light and Dark Material 3 color schemes without obstructing controls.
 */
@Composable
fun SafeHerSoftBackdrop(
    modifier: Modifier = Modifier
) {
    val primaryGlow = MaterialTheme.colorScheme.primary
    val containerGlow = MaterialTheme.colorScheme.primaryContainer
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Top-left soft lavender glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryGlow.copy(alpha = 0.11f), Color.Transparent),
                center = Offset(w * 0.05f, h * 0.04f),
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = Offset(w * 0.05f, h * 0.04f)
        )

        // Upper-right organic lavender curve
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(containerGlow.copy(alpha = 0.65f), Color.Transparent),
                center = Offset(w * 0.96f, h * 0.18f),
                radius = w * 0.60f
            ),
            radius = w * 0.60f,
            center = Offset(w * 0.96f, h * 0.18f)
        )

        // Subtle lower-left ambient wash
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryGlow.copy(alpha = 0.06f), Color.Transparent),
                center = Offset(w * 0.12f, h * 0.86f),
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = Offset(w * 0.12f, h * 0.86f)
        )

        // Minimal decorative dot cluster (top-left, subtle lavender)
        val dotColor = primaryGlow.copy(alpha = 0.11f)
        val startX = w * 0.04f
        val startY = h * 0.08f
        val step = 12.dp.toPx()
        for (row in 0 until 3) {
            for (col in 0 until 3) {
                drawCircle(
                    color = dotColor,
                    radius = 2.dp.toPx(),
                    center = Offset(startX + col * step, startY + row * step)
                )
            }
        }
    }
}

/**
 * Unified elevated SafeHer white surface card with thin lavender border and soft shadow.
 * Adapts automatically to Light, Dark, and High-Contrast themes.
 */
@Composable
fun SafeHerCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = LightLavenderBorder,
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 4.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shadowTint = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = elevation,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = shadowTint,
                spotColor = shadowTint
            ),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        content = content
    )
}

/**
 * Consistent section title row with optional trailing action link.
 */
@Composable
fun SafeHerSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Signature SafeHer Primary CTA Button with Purple gradient (#A855E8 -> #8B45D8),
 * tactile spring press animation, soft purple shadow, and ripple feedback.
 */
@Composable
fun VioletGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingArrow: Boolean = false,
    enabled: Boolean = true,
    containerColor: Color = BrandPrimary
) {
    val shape = RoundedCornerShape(16.dp)
    val gradientColors = if (containerColor == BrandPrimary) {
        SafeHerPrimaryGradient
    } else {
        listOf(containerColor, containerColor.copy(alpha = 0.88f))
    }
    val brush = if (enabled) {
        Brush.horizontalGradient(gradientColors)
    } else {
        Brush.horizontalGradient(gradientColors.map { it.copy(alpha = 0.42f) })
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "primary_btn_scale"
    )
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .scale(scale)
            .height(54.dp)
            .shadow(
                elevation = if (enabled) 8.dp else 0.dp,
                shape = shape,
                ambientColor = BrandPrimary.copy(alpha = 0.28f),
                spotColor = BrandPrimary.copy(alpha = 0.34f)
            )
            .clip(shape)
            .background(brush)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                enabled = enabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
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
 * Secondary SafeHer Outlined Button adapting cleanly to Light & Dark surfaces.
 */
@Composable
fun SafeHerOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    borderColor: Color = LightLavenderBorder,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    iconTint: Color = contentColor,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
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
 * Rounded-square top-bar icon button with guaranteed 48dp accessible touch target.
 */
@Composable
fun SafeHerIconSquareButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    badgeCount: Int = 0
) {
    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 1.dp,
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
                    .background(BrandEmergency)
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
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
 * Signature SafeHer purple shield-heart emblem + purple wordmark.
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
        Image(
            painter = painterResource(id = R.drawable.img_safeher_shield_heart),
            contentDescription = "SafeHer Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(shieldSize)
                .clip(RoundedCornerShape(10.dp))
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "SafeHer",
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Standardized Material 3 OutlinedTextField with crisp Cobalt focus ring and dark-theme parity.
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
                color = MutedLavenderText
            )
        },
        leadingIcon = leadingIcon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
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
            focusedBorderColor = ActivePurpleBorder,
            unfocusedBorderColor = PrimaryBorder,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            cursorColor = ActivePurpleBorder
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * Calm tinted callout banner with circular icon container adapting cleanly to theme colors.
 */
@Composable
fun SafeHerCalloutBanner(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    title: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    iconTint: Color = MaterialTheme.colorScheme.primary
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
                    .background(MaterialTheme.colorScheme.surface)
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
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
    tint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    sizeDp: Int = 42,
    cornerRadiusDp: Int = 12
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
    onSelectTab: (SafeHerTab) -> Unit,
    languageCode: String = if (isHindi) "hi" else "en"
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outline
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
    ) {
        Surface(
            color = surfaceColor,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, borderColor),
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
                    languageCode = languageCode,
                    activeIcon = Icons.Filled.Home,
                    inactiveIcon = Icons.Outlined.Home,
                    onClick = { onSelectTab(SafeHerTab.HOME) }
                )
                BottomBarItem(
                    tab = SafeHerTab.SAFE_ROUTES,
                    selected = selectedTab == SafeHerTab.SAFE_ROUTES,
                    languageCode = languageCode,
                    activeIcon = Icons.Filled.Map,
                    inactiveIcon = Icons.Outlined.Map,
                    onClick = { onSelectTab(SafeHerTab.SAFE_ROUTES) }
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
                        color = if (sosActive || selectedTab == SafeHerTab.SOS) {
                            BrandEmergency
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = FontWeight.Bold
                    )
                }

                BottomBarItem(
                    tab = SafeHerTab.SAFE_PLACES,
                    selected = selectedTab == SafeHerTab.SAFE_PLACES,
                    languageCode = languageCode,
                    activeIcon = Icons.Filled.Place,
                    inactiveIcon = Icons.Outlined.Place,
                    badgeCount = unreadAlertsCount,
                    onClick = { onSelectTab(SafeHerTab.SAFE_PLACES) }
                )
                BottomBarItem(
                    tab = SafeHerTab.PROFILE,
                    selected = selectedTab == SafeHerTab.PROFILE,
                    languageCode = languageCode,
                    activeIcon = Icons.Filled.Person,
                    inactiveIcon = Icons.Outlined.Person,
                    onClick = { onSelectTab(SafeHerTab.PROFILE) }
                )
            }
        }

        // Raised tactile circular emergency SOS trigger with press-scale & haptic feedback
        val sosInteraction = remember { MutableInteractionSource() }
        val sosPressed by sosInteraction.collectIsPressedAsState()
        val sosScale by animateFloatAsState(
            targetValue = if (sosPressed) 0.93f else 1f,
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            label = "sos_fab_scale"
        )
        val haptic = LocalHapticFeedback.current
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-15).dp)
                .scale(sosScale)
                .size(62.dp)
                .shadow(elevation = 10.dp, shape = CircleShape, spotColor = BrandEmergency.copy(alpha = 0.45f))
                .clip(CircleShape)
                .background(surfaceColor)
                .padding(4.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        if (sosActive) listOf(BrandEmergencyDark, BrandEmergencyDark)
                        else listOf(BrandEmergency, BrandEmergencyDark)
                    )
                )
                .clickable(
                    interactionSource = sosInteraction,
                    indication = androidx.compose.material3.ripple(color = Color.White),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelectTab(SafeHerTab.SOS)
                    }
                )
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
    languageCode: String,
    activeIcon: ImageVector,
    inactiveIcon: ImageVector,
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    val pillBg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "nav_pill_bg"
    )
    val contentTint by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 180),
        label = "nav_content_tint"
    )

    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(tab.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(pillBg)
                .padding(horizontal = 12.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) activeIcon else inactiveIcon,
                contentDescription = tab.labelEn,
                tint = contentTint,
                modifier = Modifier.size(22.dp)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-4).dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(BrandEmergency)
                        .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape),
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
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.labelFor(languageCode),
            style = MaterialTheme.typography.labelSmall,
            color = contentTint,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SafeHerNavigationRail(
    selectedTab: SafeHerTab,
    isHindi: Boolean,
    sosActive: Boolean,
    onSelectTab: (SafeHerTab) -> Unit,
    languageCode: String = if (isHindi) "hi" else "en"
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Spacer(Modifier.height(16.dp))
        SafeHerTab.entries.forEach { tab ->
            if (tab == SafeHerTab.SOS) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(if (sosActive) BrandEmergencyDark else BrandEmergency)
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
                    SafeHerTab.SAFE_ROUTES -> if (selectedTab == tab) Icons.Filled.Map else Icons.Outlined.Map
                    SafeHerTab.SAFE_PLACES -> if (selectedTab == tab) Icons.Filled.Place else Icons.Outlined.Place
                    SafeHerTab.PROFILE -> if (selectedTab == tab) Icons.Filled.Person else Icons.Outlined.Person
                    SafeHerTab.SOS -> Icons.Filled.Home
                }
                NavigationRailItem(
                    selected = selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    icon = { Icon(icon, contentDescription = tab.labelEn) },
                    label = { Text(tab.labelFor(languageCode), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag(tab.tag)
                )
            }
        }
    }
}
