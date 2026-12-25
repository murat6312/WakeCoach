package com.mehmetmetintekin.gorevlialarm.ui.parts

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

/** The phone's own clock and buttons lie on our pages: dark icons on light ones, and the other way round. */
@Composable
fun SystemBars(darkTop: Boolean, darkBottom: Boolean = darkTop) {
    val activity = LocalContext.current as? ComponentActivity ?: return
    LaunchedEffect(darkTop, darkBottom) {
        fun style(dark: Boolean) =
            if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        activity.enableEdgeToEdge(style(darkTop), style(darkBottom))
    }
}
