package uz.duda.shareitup

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension

fun main() = application {
    val windowState = rememberWindowState(width = 1220.dp, height = 820.dp)
    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "ShareItUp — Minimalist APS Planner & Workspace",
    ) {
        window.minimumSize = Dimension(860, 620)
        ShareItUpApp()
    }
}
