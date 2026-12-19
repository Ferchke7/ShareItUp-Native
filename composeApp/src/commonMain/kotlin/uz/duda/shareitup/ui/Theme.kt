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
import androidx.compose.runtime.Composable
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

object ObsidianPalette {
    val BgCanvas = Color(0xFF09090D)
    val BgSidebar = Color(0xFF0E0E14)
    val BgCard = Color(0xFF13131C)
    val BgElevated = Color(0xFF1A1A26)
    val BorderSubtle = Color(0xFF232332)
    val BorderFocus = Color(0xFF5B34B8)
    val AccentViolet = Color(0xFF7C3AED)
    val AccentLavender = Color(0xFFA78BFA)
    val AccentSoftBg = Color(0xFF1E1638)
    val TextPrimary = Color(0xFFF3F3F7)
    val TextSecondary = Color(0xFFA1A1B5)
    val TextMuted = Color(0xFF6B6B80)
    val Emerald = Color(0xFF10B981)
    val EmeraldSoft = Color(0xFF0E2923)
    val Amber = Color(0xFFF59E0B)
    val AmberSoft = Color(0xFF2B200E)
    val Danger = Color(0xFFEF4444)
    val DangerSoft = Color(0xFF2C1216)
}

private val ShareItUpDarkColorScheme = darkColorScheme(
    primary = ObsidianPalette.AccentViolet,
    onPrimary = Color.White,
    secondary = ObsidianPalette.AccentLavender,
    background = ObsidianPalette.BgCanvas,
    surface = ObsidianPalette.BgCard,
    surfaceVariant = ObsidianPalette.BgElevated,
    onBackground = ObsidianPalette.TextPrimary,
    onSurface = ObsidianPalette.TextPrimary,
    onSurfaceVariant = ObsidianPalette.TextSecondary,
    outline = ObsidianPalette.BorderSubtle,
    error = ObsidianPalette.Danger,
)

@Composable
fun ShareItUpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShareItUpDarkColorScheme,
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
        shape = RoundedCornerShape(12.dp),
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
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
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
        shape = RoundedCornerShape(9.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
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
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, ObsidianPalette.BorderSubtle),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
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
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianPalette.BgElevated)
            .border(1.dp, ObsidianPalette.BorderSubtle, RoundedCornerShape(8.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppLocale.entries.forEach { loc ->
            val selected = loc == current
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) ObsidianPalette.AccentViolet else Color.Transparent)
                    .clickable { onSelect(loc) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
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
