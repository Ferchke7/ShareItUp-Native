package uz.duda.shareitup.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.duda.shareitup.i18n.AppLocale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Reactive theme mode holder so all Compose components reading [ObsidianPalette]
 * switch instantaneously between Obsidian Dark and Paper Light without stale colors.
 */
object ThemeModeState {
    var isDark by mutableStateOf(true)
}

object ObsidianPalette {
    val BgCanvas: Color
        get() = if (ThemeModeState.isDark) Color(0xFF101016) else Color(0xFFFBFBFD)
    val BgSidebar: Color
        get() = if (ThemeModeState.isDark) Color(0xFF0C0C11) else Color(0xFFF3F3F8)
    val BgCard: Color
        get() = if (ThemeModeState.isDark) Color(0xFF16161F) else Color(0xFFFFFFFF)
    val BgElevated: Color
        get() = if (ThemeModeState.isDark) Color(0xFF1F1F2B) else Color(0xFFF0F0F6)
    val BorderSubtle: Color
        get() = if (ThemeModeState.isDark) Color(0xFF242433) else Color(0xFFE6E6F0)
    val BorderStrong: Color
        get() = if (ThemeModeState.isDark) Color(0xFF323246) else Color(0xFFD2D2E2)
    val BorderFocus: Color
        get() = if (ThemeModeState.isDark) Color(0xFF7C3AED) else Color(0xFF6D28D9)
    val AccentViolet: Color
        get() = if (ThemeModeState.isDark) Color(0xFF7C3AED) else Color(0xFF6D28D9)
    val AccentLavender: Color
        get() = if (ThemeModeState.isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
    val AccentSoftBg: Color
        get() = if (ThemeModeState.isDark) Color(0xFF22193D) else Color(0xFFF2ECFF)
    val TextPrimary: Color
        get() = if (ThemeModeState.isDark) Color(0xFFF3F3FA) else Color(0xFF14141F)
    val TextSecondary: Color
        get() = if (ThemeModeState.isDark) Color(0xFFA6A6BC) else Color(0xFF5A5A72)
    val TextMuted: Color
        get() = if (ThemeModeState.isDark) Color(0xFF6E6E86) else Color(0xFF8C8CA3)
    val Emerald: Color
        get() = if (ThemeModeState.isDark) Color(0xFF34D399) else Color(0xFF059669)
    val EmeraldSoft: Color
        get() = if (ThemeModeState.isDark) Color(0xFF102A22) else Color(0xFFE7F8F1)
    val Amber: Color
        get() = if (ThemeModeState.isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val AmberSoft: Color
        get() = if (ThemeModeState.isDark) Color(0xFF2B200E) else Color(0xFFFEF4E1)
    val Danger: Color
        get() = if (ThemeModeState.isDark) Color(0xFFF87171) else Color(0xFFDC2626)
    val DangerSoft: Color
        get() = if (ThemeModeState.isDark) Color(0xFF2C1216) else Color(0xFFFEE2E2)
}

private val ShareItUpDarkColorScheme = darkColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color.White,
    secondary = Color(0xFFC4B5FD),
    background = Color(0xFF101016),
    surface = Color(0xFF16161F),
    surfaceVariant = Color(0xFF1F1F2B),
    onBackground = Color(0xFFF3F3FA),
    onSurface = Color(0xFFF3F3FA),
    onSurfaceVariant = Color(0xFFA6A6BC),
    outline = Color(0xFF242433),
    error = Color(0xFFF87171),
)

private val ShareItUpLightColorScheme = lightColorScheme(
    primary = Color(0xFF6D28D9),
    onPrimary = Color.White,
    secondary = Color(0xFF6D28D9),
    background = Color(0xFFFBFBFD),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF0F0F6),
    onBackground = Color(0xFF14141F),
    onSurface = Color(0xFF14141F),
    onSurfaceVariant = Color(0xFF5A5A72),
    outline = Color(0xFFE6E6F0),
    error = Color(0xFFDC2626),
)

@Composable
fun ShareItUpTheme(
    isDark: Boolean = ThemeModeState.isDark,
    content: @Composable () -> Unit,
) {
    ThemeModeState.isDark = isDark
    MaterialTheme(
        colorScheme = if (isDark) ShareItUpDarkColorScheme else ShareItUpLightColorScheme,
        content = content,
    )
}

fun fmtNum(value: Double): String {
    val roundedInt = value.roundToInt()
    return if (abs(value - roundedInt.toDouble()) < 0.05) {
        roundedInt.toString()
    } else {
        val tenths = (value * 10.0).roundToInt()
        "${tenths / 10}.${abs(tenths % 10)}"
    }
}

fun fmtTimer(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    val mm = m.toString().padStart(2, '0')
    val ss = s.toString().padStart(2, '0')
    return "$mm:$ss"
}

@Composable
fun MinimalCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    borderColor: Color = ObsidianPalette.BorderSubtle,
    backgroundColor: Color = ObsidianPalette.BgCard,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        color = backgroundColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

@Composable
fun PillBadge(
    text: String,
    textColor: Color = ObsidianPalette.AccentLavender,
    bgColor: Color = ObsidianPalette.AccentSoftBg,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
fun PrimaryActionBtn(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ObsidianPalette.AccentViolet,
            contentColor = Color.White,
            disabledContainerColor = ObsidianPalette.BgElevated,
            disabledContentColor = ObsidianPalette.TextMuted,
        ),
    ) {
        Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun GhostActionBtn(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, ObsidianPalette.BorderStrong),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = ObsidianPalette.TextPrimary,
            disabledContentColor = ObsidianPalette.TextMuted,
        ),
    ) {
        Text(text = text, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun LanguageSelectorPill(
    current: AppLocale,
    onSelect: (AppLocale) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(ObsidianPalette.BgElevated)
            .border(1.dp, ObsidianPalette.BorderSubtle, RoundedCornerShape(999.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppLocale.entries.forEach { loc ->
            val selected = loc == current
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) ObsidianPalette.AccentViolet else Color.Transparent)
                    .clickable { onSelect(loc) }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = loc.label,
                    color = if (selected) Color.White else ObsidianPalette.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}
