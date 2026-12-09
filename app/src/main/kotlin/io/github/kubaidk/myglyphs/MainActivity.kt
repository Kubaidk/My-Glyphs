package io.github.kubaidk.myglyphs

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import io.github.kubaidk.myglyphs.debug.SdkTestScreen
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyGlyphsTheme {
                SdkTestScreen()
            }
        }
    }
}
