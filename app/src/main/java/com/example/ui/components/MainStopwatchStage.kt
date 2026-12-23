package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CronoFormat
import com.example.data.model.CronoLogPrefs
import com.example.data.model.TimerRuntimeState
import com.example.ui.theme.AudioPauseAmber
import com.example.ui.theme.DmSansFontFamily
import com.example.ui.theme.LocalCronoColors
import com.example.ui.theme.RecordRed
import com.example.ui.theme.RecordRedBright
import com.example.ui.theme.TABULAR_NO_SLASH_ZERO
import com.example.ui.theme.fontFamilyFor
import com.example.ui.theme.fontWeightFromInt

@Composable
fun ArchitecturalGridBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = LocalCronoColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.stageBg)
            .drawBehind {
                val stepPx = 36.dp.toPx()
                val stroke = 1.dp.toPx()
                var x = 0f
                while (x <= size.width) {
                    drawLine(
                        color = colors.gridLine,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = stroke
                    )
                    x += stepPx
                }
                var y = 0f
                while (y <= size.height) {
                    drawLine(
                        color = colors.gridLine,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = stroke
                    )
                    y += stepPx
                }
            }
    ) {
        content()
    }
}

@Composable
fun StopwatchHeroCard(
    state: TimerRuntimeState,
    prefs: CronoLogPrefs,
    onToggleTimer: () -> Unit,
    onToggleRecord: () -> Unit,
    onToggleRecPause: () -> Unit,
    onReset: () -> Unit,
    onAddLap: () -> Unit,
    onToggleCompact: () -> Unit,
    onFloatClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cronoColors = LocalCronoColors.current
    val baseSurfaceInt = CronoFormat.resolveSurfaceColorInt(prefs.surfaceColor, prefs.isDarkTheme)
    val baseSurface = Color(baseSurfaceInt)
    val isSurfaceLight = CronoFormat.isLightColor(baseSurfaceInt)
    val alphaFraction = (prefs.opacity.coerceIn(5, 100)) / 100f
    val cardBg = baseSurface.copy(alpha = alphaFraction)

    val digitColorInt = CronoFormat.resolveDigitColorInt(prefs.digitColor, prefs.isDarkTheme)
    val digitColor = Color(digitColorInt)
    val isDigitLight = CronoFormat.isLightColor(digitColorInt)
    val shadowColor = if (isDigitLight) Color(0xCC000000) else Color(0xCCFFFFFF)

    // Choose legible chrome colors based on card opacity + stage background luminance
    val effectiveChromeLight = if (alphaFraction < 0.35f) !cronoColors.isDark else isSurfaceLight
    val chromePrimary = if (effectiveChromeLight) Color(0xFF0F172A) else Color(0xFFF1F5F9)
    val chromeSecondary = if (effectiveChromeLight) Color(0xFF475569) else Color(0xFF94A3B8)
    val cardBorderColor = if (effectiveChromeLight) Color(0x260F172A) else Color(0x24FFFFFF)

    val cardPaddingV by animateDpAsState(
        targetValue = if (prefs.isCompact) 16.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.85f),
        label = "card_pad_v"
    )
    val digitSize = if (prefs.isCompact) 66.sp else 84.sp
    val shape = RoundedCornerShape(24.dp)

    val frostedBrush = if (prefs.blurEnabled) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (effectiveChromeLight) 0.24f else 0.10f),
                Color.Transparent,
                Color.Black.copy(alpha = if (effectiveChromeLight) 0.02f else 0.08f)
            )
        )
    } else {
        Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
    }

    val statusText = when {
        state.isRecording && state.isRecPaused ->
            stringResource(R.string.status_rec_paused, CronoFormat.formatMmSs(state.recDurationMs))
        state.isRecording ->
            stringResource(R.string.status_recording, CronoFormat.formatMmSs(state.recDurationMs))
        state.isRunning -> stringResource(R.string.status_running)
        state.elapsedMs > 0L -> stringResource(R.string.status_paused)
        else -> stringResource(R.string.status_ready)
    }

    val statusColor = when {
        state.isRecording && state.isRecPaused -> AudioPauseAmber
        state.isRecording -> RecordRedBright
        else -> chromeSecondary
    }

    val pulseTransition = rememberInfiniteTransition(label = "rec_dot_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_dot_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .clip(shape)
            .background(cardBg)
            .background(frostedBrush)
            .border(width = 1.dp, color = cardBorderColor, shape = shape)
            .padding(horizontal = 20.dp, vertical = cardPaddingV)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Card Header: status left, expand/compact + Flotar right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.isRecording && !state.isRecPaused) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(RecordRedBright)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = TABULAR_NO_SLASH_ZERO,
                            fontWeight = if (state.isRecording) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleCompact,
                        modifier = Modifier.testTag("toggle_compact_button")
                    ) {
                        Icon(
                            imageVector = if (prefs.isCompact) {
                                Icons.Outlined.OpenInFull
                            } else {
                                Icons.Outlined.CloseFullscreen
                            },
                            contentDescription = stringResource(
                                if (prefs.isCompact) R.string.action_expand else R.string.action_compact
                            ),
                            tint = chromeSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    TextButton(
                        onClick = onFloatClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("float_overlay_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureInPictureAlt,
                            contentDescription = null,
                            tint = chromePrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(
                                if (state.isOverlayVisible) R.string.action_close_overlay
                                else R.string.action_float
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = DmSansFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = chromePrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (prefs.isCompact) 8.dp else 18.dp))

            // Main MM:SS Display (strict tabular, non-slashed zero, subtle contrast shadow)
            val mmSsText = CronoFormat.formatMmSs(state.elapsedMs)
            val digitTextStyle = TextStyle(
                fontFamily = fontFamilyFor(prefs.fontOption),
                fontWeight = fontWeightFromInt(prefs.digitWeight),
                fontSize = digitSize,
                lineHeight = digitSize,
                letterSpacing = (-1.2).sp,
                fontFeatureSettings = TABULAR_NO_SLASH_ZERO,
                shadow = Shadow(
                    color = shadowColor,
                    offset = Offset(0f, 2f),
                    blurRadius = if (prefs.opacity < 45) 14f else 6f
                )
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = mmSsText,
                    style = digitTextStyle,
                    color = digitColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.testTag("stopwatch_digits")
                )

                if (prefs.showUnitLabels) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (prefs.isCompact) 58.dp else 76.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.unit_min),
                            style = MaterialTheme.typography.labelSmall,
                            color = chromeSecondary
                        )
                        Text(
                            text = stringResource(R.string.unit_seg),
                            style = MaterialTheme.typography.labelSmall,
                            color = chromeSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (prefs.isCompact) 14.dp else 20.dp))

            // 18-bar live audio level meter
            AudioWaveformMeter(
                levels = state.audioLevels,
                isRecording = state.isRecording,
                isRecPaused = state.isRecPaused,
                idleColor = chromeSecondary.copy(alpha = 0.25f),
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .height(28.dp)
            )

            Spacer(modifier = Modifier.height(if (prefs.isCompact) 16.dp else 24.dp))

            // Primary Controls Row (every interactive target >= 48dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Reset
                val resetDesc = stringResource(R.string.action_reset)
                Surface(
                    onClick = onReset,
                    enabled = state.hasActivity,
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (state.hasActivity) cardBorderColor else cardBorderColor.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("reset_button")
                        .semantics { contentDescription = resetDesc }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = if (state.hasActivity) chromePrimary else chromeSecondary.copy(alpha = 0.45f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                // Start / Resume / Pause solid high-contrast main button
                val playLabel = when {
                    state.isRunning -> stringResource(R.string.action_pause)
                    state.elapsedMs > 0L -> stringResource(R.string.action_resume)
                    else -> stringResource(R.string.action_start)
                }
                val primaryBtnBg = if (effectiveChromeLight) Color(0xFF0F172A) else Color(0xFFFFFFFF)
                val primaryBtnFg = if (effectiveChromeLight) Color(0xFFFFFFFF) else Color(0xFF0D0F14)
                Button(
                    onClick = onToggleTimer,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryBtnBg,
                        contentColor = primaryBtnFg
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = if (state.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = playLabel,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }

                // Record / Stop button (functional red accent #DC2626)
                val recordDesc = stringResource(
                    if (state.isRecording) R.string.action_stop else R.string.action_record
                )
                Surface(
                    onClick = onToggleRecord,
                    shape = CircleShape,
                    color = if (state.isRecording) RecordRed else RecordRed.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, if (state.isRecording) RecordRed else RecordRedBright),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("record_button")
                        .semantics { contentDescription = recordDesc }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isRecording) {
                                Icons.Rounded.Stop
                            } else {
                                Icons.Rounded.FiberManualRecord
                            },
                            contentDescription = null,
                            tint = if (state.isRecording) Color.White else RecordRedBright,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Pause / Resume Audio (visible ONLY while recording)
                AnimatedVisibility(
                    visible = state.isRecording,
                    enter = fadeIn(tween(180)) + expandHorizontally(),
                    exit = fadeOut(tween(150)) + shrinkHorizontally()
                ) {
                    val recPauseDesc = stringResource(
                        if (state.isRecPaused) R.string.action_resume_audio else R.string.action_pause_audio
                    )
                    Surface(
                        onClick = onToggleRecPause,
                        shape = CircleShape,
                        color = if (state.isRecPaused) AudioPauseAmber.copy(alpha = 0.22f) else Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (state.isRecPaused) AudioPauseAmber else cardBorderColor
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("record_pause_button")
                            .semantics { contentDescription = recPauseDesc }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.isRecPaused) {
                                    Icons.Rounded.PlayArrow
                                } else {
                                    Icons.Rounded.Pause
                                },
                                contentDescription = null,
                                tint = if (state.isRecPaused) AudioPauseAmber else chromePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Lap / Flag marker button
                val lapDesc = stringResource(R.string.action_lap)
                Surface(
                    onClick = onAddLap,
                    enabled = state.hasActivity,
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (state.hasActivity) cardBorderColor else cardBorderColor.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lap_button")
                        .semantics { contentDescription = lapDesc }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Flag,
                            contentDescription = null,
                            tint = if (state.hasActivity) chromePrimary else chromeSecondary.copy(alpha = 0.45f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Discreet lap summary line (no pills)
            AnimatedVisibility(visible = state.laps.isNotEmpty()) {
                val lastLap = state.laps.lastOrNull()
                if (lastLap != null) {
                    val lastTime = CronoFormat.formatMmSs(lastLap.timeMs)
                    val summary = if (state.laps.size == 1) {
                        stringResource(R.string.lap_summary_single, lastTime)
                    } else {
                        stringResource(R.string.lap_summary_plural, state.laps.size, lastTime)
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = TABULAR_NO_SLASH_ZERO
                        ),
                        color = chromeSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioWaveformMeter(
    levels: List<Float>,
    isRecording: Boolean,
    isRecPaused: Boolean,
    idleColor: Color,
    modifier: Modifier = Modifier
) {
    val barColor = when {
        isRecording && isRecPaused -> AudioPauseAmber
        isRecording -> RecordRedBright
        else -> idleColor
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val count = TimerRuntimeState.AUDIO_BAR_COUNT
        for (i in 0 until count) {
            val raw = levels.getOrNull(i) ?: 0f
            val fraction = when {
                isRecording && !isRecPaused -> raw.coerceIn(0.14f, 1f)
                isRecording && isRecPaused -> (raw * 0.55f).coerceIn(0.14f, 0.5f)
                else -> 0.16f
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height((28.dp * fraction).coerceAtLeast(4.dp))
                    .clip(RoundedCornerShape(3.dp))
                    .background(barColor)
            )
        }
    }
}
