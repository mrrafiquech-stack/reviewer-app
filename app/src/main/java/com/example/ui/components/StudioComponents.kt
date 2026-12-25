package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BackgroundOption
import com.example.model.UsedEngine
import com.example.ui.theme.CheckerDark
import com.example.ui.theme.CheckerDarkNight
import com.example.ui.theme.CheckerLight
import com.example.ui.theme.CheckerLightNight
import com.example.ui.theme.StudioCobalt
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhatsAppGreenDark
import kotlin.math.roundToInt

/**
 * Draws a crisp transparency checkerboard pattern filling the DrawScope bounds.
 */
fun DrawScope.drawCheckerboard(
    cellSizePx: Float,
    lightColor: Color,
    darkColor: Color
) {
    drawRect(color = lightColor)
    val cols = (size.width / cellSizePx).toInt() + 1
    val rows = (size.height / cellSizePx).toInt() + 1
    for (r in 0..rows) {
        for (c in 0..cols) {
            if ((r + c) % 2 == 1) {
                drawRect(
                    color = darkColor,
                    topLeft = Offset(c * cellSizePx, r * cellSizePx),
                    size = Size(cellSizePx, cellSizePx)
                )
            }
        }
    }
}

/**
 * Minimal geometric ClearCut logo mark echoing our peeling transparency app icon.
 */
@Composable
fun StudioLogoMark(modifier: Modifier = Modifier.size(34.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(w * 0.24f, w * 0.24f)

        // Back layer: subtle checkerboard square
        drawRoundRect(
            color = Color(0xFFE2E8F0),
            topLeft = Offset(w * 0.18f, h * 0.06f),
            size = Size(w * 0.76f, h * 0.76f),
            cornerRadius = corner
        )
        drawRoundRect(
            color = Color(0xFFCBD5E1),
            topLeft = Offset(w * 0.56f, h * 0.06f),
            size = Size(w * 0.38f, h * 0.38f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        // Front layer: vibrant cobalt-to-cyan square
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(StudioCobalt, StudioCyan),
                start = Offset(0f, h),
                end = Offset(w * 0.8f, h * 0.18f)
            ),
            topLeft = Offset(w * 0.06f, h * 0.2f),
            size = Size(w * 0.74f, h * 0.74f),
            cornerRadius = corner
        )
        // Minimal 4-point sparkle in white
        val cx = w * 0.43f
        val cy = h * 0.57f
        val outer = w * 0.2f
        val inner = w * 0.065f
        val star = Path().apply {
            moveTo(cx, cy - outer)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + outer, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + outer)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - outer, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        drawPath(star, color = Color.White)
    }
}

/**
 * Interactive studio photo stage supporting:
 * - Transparent checkerboard, pure White, or any Custom Color live preview
 * - Smooth Before/After draggable split slider
 * - Animated cobalt laser scan sweep while removing background
 */
@Composable
fun BeforeAfterPreviewStage(
    sourceBitmap: Bitmap,
    cutoutBitmap: Bitmap?,
    selectedBackground: BackgroundOption,
    isProcessing: Boolean,
    showComparison: Boolean,
    usedEngine: UsedEngine?,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val checkerLight = if (isDark) CheckerLightNight else CheckerLight
    val checkerDark = if (isDark) CheckerDarkNight else CheckerDark
    val density = LocalDensity.current
    val checkerCellPx = with(density) { 12.dp.toPx() }

    val imageRatio = remember(sourceBitmap) {
        (sourceBitmap.width.toFloat() / sourceBitmap.height.toFloat()).coerceIn(0.65f, 1.55f)
    }
    var splitFraction by remember(cutoutBitmap) { mutableFloatStateOf(0.42f) }

    val sourceImageBitmap = remember(sourceBitmap) { sourceBitmap.asImageBitmap() }
    val cutoutImageBitmap = remember(cutoutBitmap) { cutoutBitmap?.asImageBitmap() }

    val infiniteTransition = rememberInfiniteTransition(label = "scan")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanProgress"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(imageRatio),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    when (selectedBackground) {
                        is BackgroundOption.Transparent -> {
                            drawCheckerboard(checkerCellPx, checkerLight, checkerDark)
                        }
                        is BackgroundOption.White -> {
                            drawRect(color = Color.White)
                        }
                        is BackgroundOption.CustomColor -> {
                            drawRect(color = selectedBackground.color)
                        }
                    }
                }
        ) {
            val stageWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val stageHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            if (cutoutImageBitmap != null) {
                // Full "After" cutout layer
                Image(
                    bitmap = cutoutImageBitmap,
                    contentDescription = stringResource(R.string.after_label),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )

                // Clipped "Before" original layer when comparing
                if (showComparison) {
                    Image(
                        bitmap = sourceImageBitmap,
                        contentDescription = stringResource(R.string.before_label),
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                clipRect(right = size.width * splitFraction) {
                                    this@drawWithContent.drawContent()
                                }
                            },
                        contentScale = ContentScale.Fit
                    )

                    // Vertical crisp white divider line + draggable handle
                    val lineX = (stageWidthPx * splitFraction).roundToInt()
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(lineX - with(density) { 1.dp.toPx() }.roundToInt(), 0) }
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(Color.White.copy(alpha = 0.95f))
                    )

                    val handleSizePx = with(density) { 48.dp.toPx() }.roundToInt()
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (lineX - handleSizePx / 2).coerceIn(0, (stageWidthPx - handleSizePx).roundToInt().coerceAtLeast(0)),
                                    y = ((stageHeightPx - handleSizePx) / 2f).roundToInt()
                                )
                            }
                            .size(48.dp)
                            .pointerInput(stageWidthPx) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    change.consume()
                                    splitFraction = (splitFraction + dragAmount / stageWidthPx)
                                        .coerceIn(0.06f, 0.94f)
                                }
                            }
                            .pointerInput(stageWidthPx) {
                                detectTapGestures { /* absorb tap */ }
                            }
                            .testTag("comparison_slider_handle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.size(34.dp),
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.5.dp, StudioCobalt.copy(alpha = 0.45f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.CompareArrows,
                                    contentDescription = stringResource(R.string.compare_toggle),
                                    tint = StudioCobalt,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Before / After corner labels
                    StagePillLabel(
                        text = stringResource(R.string.before_label),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    )
                    StagePillLabel(
                        text = stringResource(R.string.after_label),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    )
                }
            } else {
                // Original photo before removal
                Image(
                    bitmap = sourceImageBitmap,
                    contentDescription = stringResource(R.string.before_label),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }

            // Bottom subtle info pills: engine used + resolution HD
            if (cutoutImageBitmap != null && !isProcessing) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (usedEngine != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF0F172A).copy(alpha = 0.78f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = stringResource(usedEngine.labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF0F172A).copy(alpha = 0.68f)
                    ) {
                        Text(
                            text = "${sourceBitmap.width}×${sourceBitmap.height} HD",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Animated laser scan overlay while processing
            AnimatedVisibility(
                visible = isProcessing,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(200)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0F172A).copy(alpha = 0.42f))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val y = size.height * scanProgress
                        val trailHeight = 64.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    StudioCyan.copy(alpha = 0.35f),
                                    Color.Transparent
                                ),
                                startY = (y - trailHeight).coerceAtLeast(0f),
                                endY = (y + trailHeight).coerceAtMost(size.height)
                            ),
                            topLeft = Offset(0f, (y - trailHeight).coerceAtLeast(0f)),
                            size = Size(size.width, trailHeight * 2f)
                        )
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, Color(0xFF38BDF8), Color.White, Color(0xFF38BDF8), Color.Transparent)
                            ),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 3.dp.toPx()
                        )
                    }

                    Surface(
                        modifier = Modifier.align(Alignment.Center),
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF0F172A).copy(alpha = 0.88f),
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color(0xFF38BDF8),
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = stringResource(R.string.removing_background),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StagePillLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = Color(0xFF0F172A).copy(alpha = 0.72f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

/**
 * Floating WhatsApp button placed at bottom-right with exact required caption right above it:
 * "HD Photo Ke Liye WhatsApp Karein"
 */
@Composable
fun WhatsAppFloatingWidget(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentDesc = stringResource(R.string.whatsapp_button_cd)
    val pulseTransition = rememberInfiniteTransition(label = "whatsappPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseScale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseAlpha"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Required label directly above the green WhatsApp button
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, WhatsAppGreen.copy(alpha = 0.5f)),
            shadowElevation = 6.dp,
            modifier = Modifier.testTag("whatsapp_caption_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(WhatsAppGreen)
                )
                Text(
                    text = stringResource(R.string.whatsapp_cta_caption),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Green floating WhatsApp button with subtle pulse ring
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(64.dp)) {
                drawCircle(
                    color = WhatsAppGreen.copy(alpha = pulseAlpha),
                    radius = (size.minDimension / 2f) * pulseScale * 0.88f
                )
            }
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(WhatsAppGreen, WhatsAppGreenDark)
                        )
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = Color.White),
                        role = Role.Button,
                        onClick = onClick
                    )
                    .semantics { contentDescription = contentDesc }
                    .testTag("whatsapp_fab"),
                contentAlignment = Alignment.Center
            ) {
                WhatsAppGlyph(modifier = Modifier.size(30.dp))
            }
        }
    }
}

/**
 * Crisp WhatsApp chat bubble + phone handset vector drawn cleanly in Canvas.
 */
@Composable
private fun WhatsAppGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.095f

        // Chat bubble contour with bottom-left tail
        val cx = w * 0.51f
        val cy = h * 0.47f
        val r = w * 0.39f
        val bubble = Path().apply {
            moveTo(cx - r * 0.72f, cy + r * 0.68f)
            lineTo(cx - r * 0.96f, h * 0.92f)
            lineTo(cx - r * 0.28f, cy + r * 0.93f)
        }
        drawCircle(
            color = Color.White,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = bubble,
            color = Color.White,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Phone handset inside bubble
        val handset = Path().apply {
            moveTo(w * 0.37f, h * 0.34f)
            cubicTo(
                w * 0.34f, h * 0.45f,
                w * 0.50f, h * 0.62f,
                w * 0.64f, h * 0.58f
            )
            lineTo(w * 0.69f, h * 0.52f)
            lineTo(w * 0.60f, h * 0.46f)
            lineTo(w * 0.55f, h * 0.50f)
            cubicTo(
                w * 0.50f, h * 0.48f,
                w * 0.45f, h * 0.43f,
                w * 0.43f, h * 0.38f
            )
            lineTo(w * 0.47f, h * 0.33f)
            lineTo(w * 0.42f, h * 0.26f)
            close()
        }
        drawPath(path = handset, color = Color.White)
    }
}

/**
 * Miniature preview chip rendering a crisp checkerboard tile.
 */
@Composable
fun CheckerboardMiniPreview(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val light = if (isDark) CheckerLightNight else CheckerLight
    val dark = if (isDark) CheckerDarkNight else CheckerDark
    val density = LocalDensity.current
    val cellPx = with(density) { 6.dp.toPx() }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .drawBehind {
                drawCheckerboard(cellPx, light, dark)
            }
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
    )
}
