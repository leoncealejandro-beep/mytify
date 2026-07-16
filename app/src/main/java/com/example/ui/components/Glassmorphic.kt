package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassBorderDark
import com.example.ui.theme.GlassBorderLight

@Composable
fun glassModifier(
    shape: Shape = RoundedCornerShape(16.dp),
    borderWidth: Dp = 1.dp,
    blurRadius: Dp = 15.dp,
    transparency: Float = 0.15f
): Modifier {
    val isDark = isSystemInDarkTheme()
    
    // Smooth translucent background colors
    val bgColor = if (isDark) {
        Color(0xFF131324).copy(alpha = transparency)
    } else {
        Color(0xFFFFFFFF).copy(alpha = transparency * 2.5f)
    }
    
    val borderColor = if (isDark) GlassBorderDark else GlassBorderLight

    val baseModifier = Modifier
        .clip(shape)
        .background(bgColor)
        .border(borderWidth, borderColor, shape)
        
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > 0.dp) {
        baseModifier.blur(blurRadius, edgeTreatment = androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
    } else {
        baseModifier
    }
}

@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    borderWidth: Dp = 1.dp,
    blurRadius: Dp = 12.dp,
    transparency: Float = 0.12f,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.then(glassModifier(shape, borderWidth, blurRadius, transparency)),
        contentAlignment = contentAlignment,
        content = content
    )
}

@Composable
fun GlassCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    borderWidth: Dp = 1.dp,
    blurRadius: Dp = 12.dp,
    transparency: Float = 0.12f,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .then(glassModifier(shape, borderWidth, blurRadius, transparency))
            .clickable(onClick = onClick),
        content = content
    )
}

/**
 * Gradient background builder for high atmosphere premium backgrounds
 */
@Composable
fun Modifier.ambientBackground(): Modifier {
    val isDark = isSystemInDarkTheme()
    val primaryColor = if (isDark) Color(0xFF0F0F1E) else Color(0xFFE8EAFF)
    val secondaryColor = if (isDark) Color(0xFF05050A) else Color(0xFFF3F4F9)
    val accentColor = if (isDark) Color(0x227000FF) else Color(0x157000FF)
    val pinkAccent = if (isDark) Color(0x15FF007F) else Color(0x0AFF007F)

    return this.drawBehind {
        // Main dark gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(primaryColor, secondaryColor)
            )
        )
        // Upper-right accent radial glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentColor, Color.Transparent),
                radius = size.width * 1.2f
            ),
            radius = size.width * 1.2f,
            center = androidx.compose.ui.geometry.Offset(size.width * 0.9f, size.height * 0.1f)
        )
        // Bottom-left accent radial glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(pinkAccent, Color.Transparent),
                radius = size.width * 0.8f
            ),
            radius = size.width * 0.8f,
            center = androidx.compose.ui.geometry.Offset(size.width * 0.1f, size.height * 0.8f)
        )
    }
}
