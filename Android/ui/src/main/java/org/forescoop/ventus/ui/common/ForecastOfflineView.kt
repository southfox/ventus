//
//  ForecastOfflineView.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-11-30.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.common

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SignalWifiConnectedNoInternet4
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.forescoop.ventus.ui.R

@Composable
fun ForecastOfflineView(
    onRetry: () -> Unit,
    onSearch: () -> Unit,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val gradientColors = if (isDark) {
        listOf(Color(0xFF0D1421), Color(0xFF301F21))
    } else {
        listOf(Color(0xFF63AED1), Color(0xFFF59452))
    }

    val infiniteTransition = rememberInfiniteTransition(label = "offline_wind")
    val windOffset by infiniteTransition.animateFloat(
        initialValue = -0.26f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wind_offset"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(gradientColors))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Sun circle
            val sunAlpha = if (isDark) 0.40f else 0.85f
            drawCircle(
                color = Color.Yellow.copy(alpha = sunAlpha),
                radius = 39.dp.toPx(),
                center = Offset(w * 0.76f, h * 0.28f)
            )

            // Desert dune 1 (back dune)
            drawOval(
                color = Color(0xFFBF5929),
                topLeft = Offset(-w * 0.30f, h * 0.55f),
                size = Size(w * 1.6f, 210.dp.toPx())
            )

            // Desert dune 2 (front dune)
            drawOval(
                color = Color(0xFFEC923D),
                topLeft = Offset(w * 0.05f, h * 0.65f),
                size = Size(w * 1.7f, 210.dp.toPx())
            )
        }

        // Floating wind icon
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 180.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Air,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.58f),
                modifier = Modifier
                    .size(58.dp)
                    .offset(x = (windOffset * 200).dp, y = (-40).dp)
            )
        }

        // Foreground content card
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(28.dp)
                .widthIn(max = 340.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.SignalWifiConnectedNoInternet4,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(46.dp)
            )

            Text(
                text = stringResource(R.string.cant_reach_forecast_service),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.check_connection_try_again),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )

            if (!errorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.82f),
                        textAlign = TextAlign.Center,
                        maxLines = 4
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.92f),
                    contentColor = Color(0xFFE65100)
                ),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.retry),
                    fontWeight = FontWeight.Bold
                )
            }

            TextButton(onClick = onSearch) {
                Text(
                    text = stringResource(R.string.search_placeholder),
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
fun ForecastEmptyView(
    onRetry: () -> Unit,
    onSearch: () -> Unit,
    message: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.CloudQueue,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = stringResource(R.string.forecast_unavailable),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (!message.isNullOrBlank()) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
        Button(onClick = onRetry) {
            Text(stringResource(R.string.retry))
        }
        TextButton(onClick = onSearch) {
            Text(stringResource(R.string.search_placeholder))
        }
    }
}
