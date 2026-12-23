package com.example.data.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DigitFontOption(
    val key: String,
    val label: String,
    val sampleWeightNote: String
) {
    OUTFIT("outfit", "Moderna", "Outfit"),
    OSWALD("oswald", "Condensada", "Oswald"),
    SORA("sora", "Digital", "Sora"),
    DM_SANS("dm_sans", "Limpia", "DM Sans"),
    IBM_PLEX_MONO("ibm_plex_mono", "Mono", "IBM Plex Mono");

    companion object {
        fun fromKey(key: String?): DigitFontOption =
            entries.firstOrNull { it.key == key } ?: OUTFIT
    }
}

enum class SaveMode(val key: String) {
    APP("app"),
    FOLDER("folder"),
    PUBLIC("public");

    companion object {
        fun fromKey(key: String?): SaveMode =
            entries.firstOrNull { it.key == key } ?: APP
    }
}

enum class ThemeMode(val key: String) {
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

@Immutable
data class LapMarker(
    val id: String,
    val timeMs: Long,
    val label: String
) {
    companion object {
        fun toJson(laps: List<LapMarker>): String {
            val array = JSONArray()
            for (lap in laps) {
                val obj = JSONObject()
                    .put("id", lap.id)
                    .put("timeMs", lap.timeMs)
                    .put("label", lap.label)
                array.put(obj)
            }
            return array.toString()
        }

        fun fromJson(json: String?): List<LapMarker> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val array = JSONArray(json)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id", "lap_$i")
                        val timeMs = obj.optLong("timeMs", 0L)
                        val label = obj.optString("label", "Marca ${i + 1}")
                        add(LapMarker(id = id, timeMs = timeMs, label = label))
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Immutable
data class CronoLogPrefs(
    val opacity: Int = 55,
    val blurEnabled: Boolean = true,
    val isCompact: Boolean = false,
    val syncRecordWithTimer: Boolean = true,
    val themeMode: String = ThemeMode.DARK.key,
    val saveMode: String = SaveMode.APP.key,
    val saveFolderUri: String? = null,
    val digitFont: String = DigitFontOption.OUTFIT.key,
    val digitWeight: Int = 700,
    val digitColor: String = "auto",
    val surfaceColor: String = "auto",
    val showUnitLabels: Boolean = true,
    val overlayPosX: Int = 40,
    val overlayPosY: Int = 180
) {
    val isDarkTheme: Boolean get() = themeMode != ThemeMode.LIGHT.key
    val fontOption: DigitFontOption get() = DigitFontOption.fromKey(digitFont)
    val saveModeOption: SaveMode get() = SaveMode.fromKey(saveMode)
}

@Immutable
data class RecordingItem(
    val id: String,
    val title: String,
    val createdAt: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val fileUri: String,
    val laps: List<LapMarker>
)

@Immutable
data class TimerRuntimeState(
    val elapsedMs: Long = 0L,
    val isRunning: Boolean = false,
    val isRecording: Boolean = false,
    val isRecPaused: Boolean = false,
    val recDurationMs: Long = 0L,
    val audioLevels: List<Float> = List(AUDIO_BAR_COUNT) { 0f },
    val laps: List<LapMarker> = emptyList(),
    val isOverlayVisible: Boolean = false
) {
    val hasActivity: Boolean get() = elapsedMs > 0L || isRunning || isRecording

    companion object {
        const val AUDIO_BAR_COUNT = 18
    }
}

object CronoFormat {
    private val spanishLocale = Locale.forLanguageTag("es-ES")

    /**
     * Strict MM:SS format. Never shows hours or milliseconds.
     * Minutes continue growing naturally past 99 (e.g. 102:05).
     */
    fun formatMmSs(ms: Long): String {
        val safeSeconds = (ms.coerceAtLeast(0L)) / 1000L
        val minutes = safeSeconds / 60L
        val seconds = safeSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun formatMinutesOnly(ms: Long): String {
        val minutes = (ms.coerceAtLeast(0L)) / 60_000L
        return String.format(Locale.US, "%02d", minutes)
    }

    fun formatSecondsOnly(ms: Long): String {
        val seconds = ((ms.coerceAtLeast(0L)) / 1000L) % 60L
        return String.format(Locale.US, "%02d", seconds)
    }

    fun formatFileSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.0f KB", safe / 1024.0)
            else -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
        }
    }

    fun formatDateShort(epochMs: Long): String {
        val sdf = SimpleDateFormat("d MMM, HH:mm", spanishLocale)
        return sdf.format(Date(epochMs)).replace(".", "")
    }

    fun formatTimeOfDay(epochMs: Long): String {
        val sdf = SimpleDateFormat("HH:mm", spanishLocale)
        return sdf.format(Date(epochMs))
    }

    fun formatFileNameTimestamp(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US)
        return "cronolog_${sdf.format(Date(epochMs))}.m4a"
    }

    fun parseHexColorInt(hex: String?): Int? {
        if (hex.isNullOrBlank() || hex.equals("auto", ignoreCase = true)) return null
        val cleaned = hex.trim().removePrefix("#")
        if (cleaned.length != 6 && cleaned.length != 8) return null
        return try {
            val fullHex = if (cleaned.length == 6) "#FF$cleaned" else "#$cleaned"
            android.graphics.Color.parseColor(fullHex)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun resolveDigitColorInt(digitColorPref: String, isDark: Boolean): Int {
        parseHexColorInt(digitColorPref)?.let { return it }
        return if (isDark) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    }

    fun resolveSurfaceColorInt(surfaceColorPref: String, isDark: Boolean): Int {
        parseHexColorInt(surfaceColorPref)?.let { return it }
        return if (isDark) 0xFF0C0F16.toInt() else 0xFFFFFFFF.toInt()
    }

    fun isLightColor(colorInt: Int): Boolean {
        val r = android.graphics.Color.red(colorInt) / 255.0
        val g = android.graphics.Color.green(colorInt) / 255.0
        val b = android.graphics.Color.blue(colorInt) / 255.0
        val luminance = 0.299 * r + 0.587 * g + 0.114 * b
        return luminance > 0.55
    }

    fun Color.toArgbInt(): Int {
        val a = (alpha * 255f).toInt().coerceIn(0, 255)
        val r = (red * 255f).toInt().coerceIn(0, 255)
        val g = (green * 255f).toInt().coerceIn(0, 255)
        val b = (blue * 255f).toInt().coerceIn(0, 255)
        return android.graphics.Color.argb(a, r, g, b)
    }

    fun buildShareSummary(item: RecordingItem): String {
        val sb = StringBuilder()
        sb.appendLine(item.title)
        sb.appendLine("Duración: ${formatMmSs(item.durationMs)} · ${formatDateShort(item.createdAt)} · ${formatFileSize(item.sizeBytes)}")
        if (item.laps.isNotEmpty()) {
            val marksText = item.laps.joinToString(", ") { "${formatMmSs(it.timeMs)} (${it.label})" }
            sb.appendLine("Marcas: $marksText")
        }
        sb.append("Grabado con CronoLog")
        return sb.toString()
    }
}
