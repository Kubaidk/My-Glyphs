package io.github.kubaidk.myglyphs.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.kubaidk.myglyphs.core.model.Animation
import kotlinx.coroutines.delay

/** On-screen preview that plays [animation] in a loop (independent of the real matrix). */
@Composable
fun AnimatedMatrixPreview(animation: Animation, modifier: Modifier = Modifier) {
    var index by remember(animation) { mutableIntStateOf(0) }
    LaunchedEffect(animation) {
        while (true) {
            delay(animation.frames[index].durationMs)
            index = (index + 1) % animation.frames.size
        }
    }
    MatrixPreview(frame = animation.frames[index], modifier = modifier)
}
