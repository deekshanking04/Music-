package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.domain.model.DynamicColors
import com.example.ui.theme.AmoledBackground
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlbumArtPaletteExtractor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val imageLoader = ImageLoader(context)

    suspend fun extractColors(artUri: Uri?): DynamicColors = withContext(Dispatchers.IO) {
        if (artUri == null) {
            return@withContext defaultColors()
        }
        val request = ImageRequest.Builder(context)
            .data(artUri)
            .allowHardware(false)
            .size(160)
            .build()

        val result = runCatching { imageLoader.execute(request) }.getOrNull()
        val bitmap: Bitmap? = (result as? SuccessResult)
            ?.drawable
            ?.let { it as? BitmapDrawable }
            ?.bitmap

        if (bitmap == null) return@withContext defaultColors()

        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val vibrant = palette.vibrantSwatch?.rgb ?: palette.lightVibrantSwatch?.rgb
        val muted = palette.darkVibrantSwatch?.rgb ?: palette.mutedSwatch?.rgb ?: palette.dominantSwatch?.rgb

        val primaryColor = vibrant?.let { ensureReadableOnDark(Color(it)) } ?: ElectricCyan
        val secondaryColor = muted?.let { ensureReadableOnDark(Color(it)) } ?: ElectricViolet

        val backdropRgb = muted ?: vibrant ?: AmoledBackground.toArgb()
        val darkenedTop = Color(ColorUtils.blendARGB(backdropRgb, AmoledBackground.toArgb(), 0.58f))

        DynamicColors(
            primary = primaryColor,
            secondary = secondaryColor,
            backdropTop = darkenedTop,
            backdropBottom = AmoledBackground
        )
    }

    private fun ensureReadableOnDark(color: Color): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        hsl[1] = hsl[1].coerceIn(0.45f, 0.92f)
        hsl[2] = hsl[2].coerceIn(0.54f, 0.72f)
        return Color(ColorUtils.HSLToColor(hsl))
    }

    private fun defaultColors() = DynamicColors(
        primary = ElectricCyan,
        secondary = ElectricViolet,
        backdropTop = Color(0xFF132238),
        backdropBottom = AmoledBackground
    )
}
