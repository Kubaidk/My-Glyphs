package io.github.kubaidk.myglyphs.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kubaidk.myglyphs.R

/**
 * Doto (SIL OFL 1.1, licence in assets/licenses) is a dot-matrix font. It is only used for
 * headlines: at body sizes the dots make text hard to read.
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val DotFont = FontFamily(
    Font(
        R.font.doto,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Bold.weight)),
    ),
)

private val base = Typography()

val Typography = Typography(
    displaySmall = base.displaySmall.copy(fontFamily = DotFont, fontWeight = FontWeight.Bold),
    headlineLarge = base.headlineLarge.copy(fontFamily = DotFont, fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontFamily = DotFont, fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontFamily = DotFont, fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontFamily = DotFont, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Medium),
)

val Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
