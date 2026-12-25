package com.example.model

import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.example.R

enum class SegmentationMode(@StringRes val labelRes: Int) {
    AUTO(R.string.mode_auto),
    PORTRAIT(R.string.mode_portrait),
    SMART_EDGE(R.string.mode_smart_edge)
}

enum class UsedEngine(@StringRes val labelRes: Int) {
    SUBJECT_AI(R.string.engine_subject_ai),
    PORTRAIT_AI(R.string.engine_portrait_ai),
    SMART_EDGE(R.string.engine_smart_edge)
}

sealed interface BackgroundOption {
    data object Transparent : BackgroundOption
    data object White : BackgroundOption
    data class CustomColor(val color: Color) : BackgroundOption
}

data class SamplePhoto(
    val id: String,
    @StringRes val labelRes: Int,
    @DrawableRes val drawableRes: Int,
    val recommendedMode: SegmentationMode = SegmentationMode.AUTO
)

data class PresetSwatch(
    val name: String,
    val color: Color
)

object StudioPresets {
    val samples = listOf(
        SamplePhoto(
            id = "portrait",
            labelRes = R.string.sample_portrait,
            drawableRes = R.drawable.img_sample_portrait_1798128015765,
            recommendedMode = SegmentationMode.AUTO
        ),
        SamplePhoto(
            id = "sneaker",
            labelRes = R.string.sample_sneaker,
            drawableRes = R.drawable.img_sample_sneaker_1798128017217,
            recommendedMode = SegmentationMode.AUTO
        ),
        SamplePhoto(
            id = "cat",
            labelRes = R.string.sample_cat,
            drawableRes = R.drawable.img_sample_cat_1798128018138,
            recommendedMode = SegmentationMode.AUTO
        )
    )

    val colorSwatches = listOf(
        PresetSwatch("Obsidian", Color(0xFF0F172A)),
        PresetSwatch("Sky Blue", Color(0xFF38BDF8)),
        PresetSwatch("Royal", Color(0xFF2563EB)),
        PresetSwatch("Mint", Color(0xFF34D399)),
        PresetSwatch("Emerald", Color(0xFF059669)),
        PresetSwatch("Coral", Color(0xFFFB7185)),
        PresetSwatch("Crimson", Color(0xFFDC2626)),
        PresetSwatch("Sunset", Color(0xFFFB923C)),
        PresetSwatch("Amber", Color(0xFFFBBF24)),
        PresetSwatch("Warm Sand", Color(0xFFF5EFE6)),
        PresetSwatch("Studio Gray", Color(0xFFE5E7EB)),
        PresetSwatch("Lavender", Color(0xFFA78BFA))
    )
}

data class EditorUiState(
    val sourceBitmap: Bitmap? = null,
    val sourceName: String = "photo",
    val cutoutBitmap: Bitmap? = null,
    val isProcessing: Boolean = false,
    val isSaving: Boolean = false,
    val isSharing: Boolean = false,
    val selectedMode: SegmentationMode = SegmentationMode.AUTO,
    val usedEngine: UsedEngine? = null,
    val selectedBackground: BackgroundOption = BackgroundOption.Transparent,
    val customColor: Color = Color(0xFF38BDF8),
    val edgeFeather: Float = 0.35f,
    val colorSensitivity: Float = 0.48f,
    val showComparison: Boolean = true,
    val showColorPicker: Boolean = false,
    val errorMessage: String? = null,
    val savedMessage: String? = null,
    val lastSavedUri: Uri? = null,
    val savedDimensions: Pair<Int, Int>? = null
) {
    val hasPhoto: Boolean get() = sourceBitmap != null
    val hasCutout: Boolean get() = cutoutBitmap != null
}
