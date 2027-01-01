package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.archive.LogEntry
import com.example.data.archive.LogLevel
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.ConsoleBg
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.DeepPurpleBg
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassWhite05
import com.example.ui.theme.GlassWhite15
import com.example.ui.theme.HotPinkNeon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MidnightViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletGlow

/**
 * Full-bleed animated vibrant mesh gradient backdrop (#1A0033 -> #FF35C8 -> #00D9FF).
 */
@Composable
fun NeonGradientBackground(
    modifier: Modifier = Modifier,
    animateOrbs: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val drift = if (animateOrbs) {
        val transition = rememberInfiniteTransition(label = "bg_orbs")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb_phase"
        )
        value
    } else 0.4f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(MidnightViolet, DeepPurpleBg, Color(0xFF2B084D), Color(0xFF0E133D))
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Top-right hot pink aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(HotPinkNeon.copy(alpha = 0.40f), Color.Transparent),
                    center = Offset(w * (0.85f - 0.14f * drift), h * (0.14f + 0.08f * drift)),
                    radius = w * 0.78f
                ),
                center = Offset(w * (0.85f - 0.14f * drift), h * (0.14f + 0.08f * drift)),
                radius = w * 0.78f
            )
            // Bottom-left cyan aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(CyanNeon.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(w * (0.12f + 0.18f * drift), h * (0.84f - 0.08f * drift)),
                    radius = w * 0.82f
                ),
                center = Offset(w * (0.12f + 0.18f * drift), h * (0.84f - 0.08f * drift)),
                radius = w * 0.82f
            )
            // Center violet sheen
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(VioletGlow.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(w * 0.5f, h * (0.48f + 0.05f * drift)),
                    radius = w * 0.65f
                ),
                center = Offset(w * 0.5f, h * (0.48f + 0.05f * drift)),
                radius = w * 0.65f
            )
        }
        content()
    }
}

/**
 * Frosted glassmorphism card with 15% white alpha overlay, 20dp corners, and 1dp glowing border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = CyanNeon,
    cornerRadius: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    testTag: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.96f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "glass_scale"
    )
    val shape = RoundedCornerShape(cornerRadius)

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(color = borderColor.copy(alpha = 0.35f)),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        )
    } else Modifier

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .scale(scale)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(GlassWhite15, GlassWhite05)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        borderColor.copy(alpha = 0.90f),
                        Color.White.copy(alpha = 0.25f),
                        borderColor.copy(alpha = 0.35f)
                    )
                ),
                shape = shape
            )
            .then(clickableModifier)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Primary neon gradient action button with cyan/pink glow shadow and press scale feedback.
 */
@Composable
fun NeonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color1: Color = HotPinkNeon,
    color2: Color = CyanNeon,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = tween(100),
        label = "neon_btn_scale"
    )
    val shape = RoundedCornerShape(16.dp)
    val alpha = if (enabled) 1f else 0.42f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .scale(scale)
            .heightIn(min = 50.dp)
            .shadow(
                elevation = if (enabled) 14.dp else 0.dp,
                shape = shape,
                spotColor = color2.copy(alpha = 0.75f),
                ambientColor = color1.copy(alpha = 0.75f)
            )
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(color1.copy(alpha = alpha), color2.copy(alpha = alpha))
                )
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (enabled) 0.38f else 0.14f),
                shape = shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
            )
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Secondary outlined glass action pill with guaranteed >= 48dp touch height.
 */
@Composable
fun GlassActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = CyanNeon,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(accent.copy(alpha = if (enabled) 0.16f else 0.06f))
            .border(
                width = 1.dp,
                color = accent.copy(alpha = if (enabled) 0.72f else 0.25f),
                shape = shape
            )
            .clickable(
                enabled = enabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accent else TextMuted,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) TextPrimary else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Shared top navigation bar for all tool screens.
 */
@Composable
fun StudioTopBar(
    title: String,
    subtitle: String,
    badge: String,
    accentColor: Color,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .testTag("back_button")
                .clip(CircleShape)
                .background(GlassWhite15)
                .border(1.dp, accentColor.copy(alpha = 0.55f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = TextPrimary
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Reusable live neon progress card showing status, percentage, and item counter.
 */
@Composable
fun StudioProgressCard(
    progress: Float,
    processedCount: Int,
    totalCount: Int,
    statusText: String,
    isRunning: Boolean,
    isPaused: Boolean,
    accentColor: Color = CyanNeon,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(220),
        label = "op_progress"
    )
    val percent = (animatedProgress * 100f).toInt()
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = if (isPaused) AmberWarn else accentColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isPaused -> AmberWarn
                                    isRunning -> EmeraldSuccess
                                    else -> accentColor
                                }
                            )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (totalCount > 0) "$percent% • $processedCount/$totalCount" else "$percent%",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = accentColor
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (isPaused) AmberWarn else accentColor,
                trackColor = Color.White.copy(alpha = 0.14f),
                strokeCap = StrokeCap.Round
            )
        }
    }
}

/**
 * Scrollable frosted monospace log console card.
 */
@Composable
fun StudioLogConsole(
    logs: List<LogEntry>,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 170.dp,
    maxHeight: Dp = 240.dp
) {
    val listState = rememberLazyListState()
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = VioletGlow,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = null,
                    tint = CyanNeon,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "CONSOLE LOG",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = CyanNeon,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("clear_logs_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Clear logs",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight, max = maxHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ConsoleBg)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                if (logs.isEmpty()) {
                    Text(
                        text = "> Ready. Select an archive or load the demo bundle to start.",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(logs, key = { it.id }) { entry ->
                            val color = when (entry.level) {
                                LogLevel.INFO -> TextSecondary
                                LogLevel.SUCCESS -> EmeraldSuccess
                                LogLevel.WARN -> AmberWarn
                                LogLevel.ERROR -> CoralError
                            }
                            Text(
                                text = "[${entry.timestamp}] ${entry.message}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                fontWeight = if (entry.level == LogLevel.SUCCESS || entry.level == LogLevel.ERROR) {
                                    FontWeight.Medium
                                } else FontWeight.Normal,
                                color = color
                            )
                        }
                    }
                }
            }
        }
    }
}
