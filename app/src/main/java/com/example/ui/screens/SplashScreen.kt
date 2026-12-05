package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.theme.CardBorderLavender
import com.example.ui.theme.CardWhite
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.LavenderSurfaceTint
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SlateLavender
import kotlinx.coroutines.delay

@Composable
fun SafeHerSplashScreen(
    onFinished: () -> Unit
) {
    val scale = remember { Animatable(0.86f) }
    val alpha = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(360))
    }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = tween(950, easing = FastOutSlowInEasing))
        delay(120L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        LavenderCanvas,
                        CardWhite
                    )
                )
            )
            .clickable { onFinished() }
            .testTag("safeher_splash_screen")
    ) {
        SafeHerSoftBackdrop()

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp)
                .widthIn(max = 420.dp)
                .scale(scale.value)
                .alpha(alpha.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Custom SafeHer Logo Lockup (Shield + SAFEHER + Stay Alert. Stay Safe. We've Got You.)
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = Color(0xFFFDF5FD),
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, CardBorderLavender),
                modifier = Modifier.size(218.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_safeher_logo_full),
                        contentDescription = "SafeHer - Stay Alert. Stay Safe. We've Got You.",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "AI Safe Routes • Guardian Network • Offline SOS",
                style = MaterialTheme.typography.bodySmall,
                color = SlateLavender,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(32.dp))

            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier
                    .fillMaxWidth(0.58f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = RoyalViolet,
                trackColor = LavenderSurfaceTint
            )
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = CardWhite,
            border = BorderStroke(1.dp, CardBorderLavender),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = "Safety Shield",
                    tint = RoyalViolet,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Your safety is our priority",
                    style = MaterialTheme.typography.labelMedium,
                    color = MidnightIndigo,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
