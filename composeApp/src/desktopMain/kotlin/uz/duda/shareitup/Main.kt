package uz.duda.shareitup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.isTraySupported
import androidx.compose.ui.window.rememberWindowState
import uz.duda.shareitup.state.WorkspaceController
import uz.duda.shareitup.ui.fmtTimer
import java.awt.Dimension

private object ShareItUpTrayIcon : Painter() {
    override val intrinsicSize: Size = Size(32f, 32f)

    override fun DrawScope.onDraw() {
        drawRoundRect(
            color = Color(0xFF7C3AED),
            cornerRadius = CornerRadius(8f, 8f),
        )
        drawCircle(
            color = Color.White,
            radius = size.minDimension * 0.22f,
        )
    }
}

fun main() = application {
    val scope = rememberCoroutineScope()
    val controller = remember { WorkspaceController(scope) }
    val mainWindowState = rememberWindowState(width = 1280.dp, height = 840.dp)
    val widgetWindowState = rememberWindowState(width = 368.dp, height = 340.dp)

    var showMainWindow by remember { mutableStateOf(true) }
    var showMiniWidget by remember { mutableStateOf(false) }

    if (isTraySupported) {
        val s = controller.strings
        Tray(
            icon = ShareItUpTrayIcon,
            tooltip = "ShareItUp · ${fmtTimer(controller.timerSecondsLeft)}",
            onAction = { showMiniWidget = !showMiniWidget },
            menu = {
                Item(s.trayOpenApp) {
                    showMainWindow = true
                }
                Item(if (showMiniWidget) s.trayHideWidget else s.trayShowWidget) {
                    showMiniWidget = !showMiniWidget
                }
                Item(
                    if (controller.isTimerRunning) {
                        "${s.pauseTimer} (${fmtTimer(controller.timerSecondsLeft)})"
                    } else {
                        "${s.startTimer} 25:00"
                    }
                ) {
                    controller.toggleTimer()
                }
                Separator()
                Item(s.trayQuitApp, onClick = ::exitApplication)
            },
        )
    }

    if (showMainWindow) {
        Window(
            onCloseRequest = {
                if (isTraySupported && showMiniWidget) {
                    showMainWindow = false
                } else {
                    exitApplication()
                }
            },
            state = mainWindowState,
            title = "ShareItUp 3.0 — Minimalist APS Book & Notes Workspace",
            onPreviewKeyEvent = { ev ->
                if (
                    ev.type == KeyEventType.KeyDown &&
                    ev.isShiftPressed &&
                    (ev.isMetaPressed || ev.isCtrlPressed) &&
                    ev.key == Key.Spacebar
                ) {
                    showMiniWidget = !showMiniWidget
                    true
                } else {
                    false
                }
            },
        ) {
            window.minimumSize = Dimension(880, 620)
            ShareItUpApp(
                externalController = controller,
                onToggleMiniWidget = { showMiniWidget = !showMiniWidget },
            )
        }
    }

    if (showMiniWidget) {
        Window(
            onCloseRequest = { showMiniWidget = false },
            state = widgetWindowState,
            title = controller.strings.miniWidgetTitle,
            alwaysOnTop = true,
            resizable = false,
        ) {
            MiniFocusWidgetSurface(
                controller = controller,
                onOpenMainWindow = { showMainWindow = true },
            )
        }
    }
}
