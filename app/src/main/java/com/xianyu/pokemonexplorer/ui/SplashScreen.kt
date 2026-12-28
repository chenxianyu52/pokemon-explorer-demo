package com.xianyu.pokemonexplorer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Launch splash screen: a centered Poké Ball with the app name underneath.
 */
@Composable
fun SplashScreen(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxSize().testTag("splash_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Pokeball(
                modifier = Modifier
                    .size(180.dp)
                    .testTag("splash_pokeball"),
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = "Pokémon Explorer",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

/**
 * Draws a classic Poké Ball: red top half, white bottom half, black band and center button.
 */
@Composable
fun Pokeball(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val outline = radius * 0.09f
        val bandHalf = radius * 0.1f
        val center = Offset(size.width / 2f, size.height / 2f)
        val ballPath = Path().apply { addOval(Rect(center = center, radius = radius)) }

        drawCircle(color = Color.White, radius = radius, center = center)
        clipPath(ballPath) {
            drawRect(
                color = Color(0xFFE3350D),
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius),
            )
            drawRect(
                color = Color(0xFF1F2937),
                topLeft = Offset(center.x - radius, center.y - bandHalf),
                size = Size(radius * 2f, bandHalf * 2f),
            )
        }
        drawCircle(
            color = Color(0xFF1F2937),
            radius = radius,
            center = center,
            style = Stroke(width = outline),
        )
        drawCircle(color = Color.White, radius = radius * 0.3f, center = center)
        drawCircle(
            color = Color(0xFF1F2937),
            radius = radius * 0.3f,
            center = center,
            style = Stroke(width = outline * 0.85f),
        )
        drawCircle(color = Color(0xFFE2E8F0), radius = radius * 0.12f, center = center)
    }
}
