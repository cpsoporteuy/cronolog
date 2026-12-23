package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Dark palette (default)
val DarkCanvas = Color(0xFF0D0F14)
val DarkPanelSurface = Color(0xFF14171F)
val DarkStageBg = Color(0xFF0F1219)
val DarkGridLine = Color(0x0BFFFFFF) // rgba(255,255,255,0.045)
val DarkTextPrimary = Color(0xFFF1F5F9)
val DarkTextSecondary = Color(0xFF94A3B8)
val DarkSubtleBorder = Color(0x1AFFFFFF) // rgba(255,255,255,0.10)
val DarkDefaultSurface = Color(0xFF0C0F16)

// Light palette
val LightCanvas = Color(0xFFF4F5F7)
val LightPanelSurface = Color(0xFFFFFFFF)
val LightStageBg = Color(0xFFE9ECF1)
val LightGridLine = Color(0x0D0F172A) // rgba(15,23,42,0.05)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF64748B)
val LightSubtleBorder = Color(0x1A0F172A) // rgba(15,23,42,0.10)
val LightDefaultSurface = Color(0xFFFFFFFF)

// Functional accents (strictly reserved for recording, pause, confirmation)
val RecordRed = Color(0xFFDC2626)
val RecordRedBright = Color(0xFFEF4444)
val AudioPauseAmber = Color(0xFFF59E0B)
val ConfirmGreen = Color(0xFF10B981)

// Preset swatches for Settings
val DigitColorPresets: List<Pair<String, String>> = listOf(
    "auto" to "Auto",
    "#FFFFFF" to "Blanco",
    "#000000" to "Negro",
    "#EF4444" to "Rojo",
    "#F59E0B" to "Ámbar",
    "#22C55E" to "Verde",
    "#06B6D4" to "Cian",
    "#3B82F6" to "Azul"
)

val SurfaceColorPresets: List<Pair<String, String>> = listOf(
    "auto" to "Auto",
    "#000000" to "Negro",
    "#0F172A" to "Noche",
    "#1E293B" to "Pizarra",
    "#064E3B" to "Bosque",
    "#450A0A" to "Burdeos",
    "#FFFFFF" to "Blanco"
)
