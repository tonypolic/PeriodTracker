package com.example.periodtracker.ui.components

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.window.core.layout.WindowSizeClass
import com.example.periodtracker.data.model.FlowLevel
import com.example.periodtracker.data.model.Mood
import com.example.periodtracker.data.model.Symptom
import java.time.LocalDate

enum class WindowLayoutMode {
    COMPACT,
    MEDIUM,
    EXPANDED
}

@Composable
fun rememberWindowLayoutMode(): WindowLayoutMode {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    return when {
        windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) ->
            WindowLayoutMode.EXPANDED
        windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) ->
            WindowLayoutMode.MEDIUM
        else -> WindowLayoutMode.COMPACT
    }
}

val LocalDateSaver: Saver<LocalDate, String> = Saver(
    save = { it.toString() },
    restore = { LocalDate.parse(it) }
)

val SymptomSetSaver: Saver<Set<Symptom>, ArrayList<String>> = Saver(
    save = { set -> ArrayList(set.map { it.name }) },
    restore = { list -> list.mapNotNull { runCatching { Symptom.valueOf(it) }.getOrNull() }.toSet() }
)

val FlowLevelSaver: Saver<FlowLevel, String> = Saver(
    save = { it.name },
    restore = { runCatching { FlowLevel.valueOf(it) }.getOrDefault(FlowLevel.MEDIUM) }
)

val NullableMoodSaver: Saver<Mood?, String> = Saver(
    save = { it?.name ?: "" },
    restore = { raw -> if (raw.isBlank()) null else runCatching { Mood.valueOf(raw) }.getOrNull() }
)
