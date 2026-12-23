package io.github.kubaidk.myglyphs

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import io.github.kubaidk.myglyphs.share.sharedContent
import io.github.kubaidk.myglyphs.ui.theme.MyGlyphsTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark, so the system bars always get light icons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // After a rotation the navigation state already contains what was shared.
        val shared = if (savedInstanceState == null) intent.sharedContent() else null
        setContent {
            MyGlyphsTheme {
                MyGlyphsNavHost(shared)
            }
        }
    }
}
