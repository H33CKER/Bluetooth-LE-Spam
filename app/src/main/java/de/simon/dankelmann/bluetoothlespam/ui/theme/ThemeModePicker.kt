package de.simon.dankelmann.bluetoothlespam.ui.theme

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl

enum class ThemeModeOption(val prefValue: String) {
    DEVICE("default"),
    LIGHT("light"),
    DARK("dark"),
    OLED("oled"),
}

@Composable
fun ThemeModePicker(
    selected: ThemeModeOption,
    onSelected: (ThemeModeOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolved = when (selected) {
        // OLED is a dark variant, so the Dark segment represents it here.
        ThemeModeOption.OLED -> ThemeModeOption.DARK
        else -> selected
    }
    GlasmioSegmentedControl(
        items = listOf(
            ThemeModeOption.DEVICE to "Auto",
            ThemeModeOption.LIGHT to "Light",
            ThemeModeOption.DARK to "Dark",
        ),
        selected = resolved,
        onSelected = onSelected,
        modifier = modifier.fillMaxWidth(),
    )
}
