package org.forescoop.ventus.ui.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GuideIllustration(chapter: GuideChapter, modifier: Modifier = Modifier) {
    Box(modifier.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 360.dp)) {
            when (chapter) {
                GuideChapter.WELCOME -> Welcome()
                GuideChapter.DASHBOARD -> DashboardSketch()
                GuideChapter.GRID -> GridSketch()
                GuideChapter.GRAPH -> GraphSketch()
                GuideChapter.LOCATIONS -> LocationsSketch()
                GuideChapter.MODELS -> ModelsSketch()
                GuideChapter.OVERVIEW -> OverviewSketch()
                GuideChapter.WIDGETS -> WidgetsSketch()
                GuideChapter.SETTINGS -> SettingsSketch()
                GuideChapter.RAIN -> RainSketch()
                GuideChapter.SOURCES -> SourcesSketch()
            }
        }
    }
}

private val accent: Color @Composable get() = MaterialTheme.colorScheme.primary
private val muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

@Composable
private fun Bar(width: Int, color: Color, height: Int = 6) {
    Box(Modifier.width(width.dp).height(height.dp).background(color, CircleShape))
}

@Composable
private fun Welcome() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.Air, null, tint = accent, modifier = Modifier.size(36.dp))
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) { Bar(70 - it * 14, accent.copy(alpha = 0.3f + it * 0.2f)) }
        }
    }
}

@Composable
private fun LocationBar() {
    Row(
        Modifier.fillMaxWidth().background(muted.copy(alpha = 0.12f), RoundedCornerShape(7.dp)).padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Place, null, tint = accent, modifier = Modifier.size(16.dp))
        Text("Bariloche", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Icon(Icons.Outlined.KeyboardArrowDown, null, tint = accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.weight(1f))
        Icon(Icons.Outlined.Map, null, tint = accent, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun LocationsSketch() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LocationBar()
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(true, false, false).forEach { selected ->
                Box(Modifier.width(44.dp).height(16.dp).background(if (selected) accent.copy(alpha = 0.3f) else muted.copy(alpha = 0.12f), CircleShape))
            }
        }
        repeat(3) { row ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(if (row == 0) Icons.Outlined.CheckCircle else Icons.Outlined.Place, null, tint = if (row == 0) accent else muted, modifier = Modifier.size(16.dp))
                Bar(90, muted.copy(alpha = 0.25f))
                Spacer(Modifier.weight(1f))
                if (row < 2) Icon(Icons.Outlined.Star, null, tint = Color(0xFFF2B705), modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun DashboardSketch() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LocationBar()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.WbSunny, null, tint = Color(0xFFF2A33A), modifier = Modifier.size(32.dp))
            Column {
                Text("14°", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("12 kn ↗", fontSize = 12.sp, color = muted)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(6) { hour ->
                Box(Modifier.weight(1f).height(18.dp).background(if (hour == 2) accent.copy(alpha = 0.6f) else muted.copy(alpha = 0.15f), RoundedCornerShape(4.dp)))
            }
        }
    }
}

@Composable
private fun GridSketch() {
    val color = accent
    val gray = muted
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(5) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                Bar(40, color.copy(alpha = 0.55f))
                repeat(6) { column ->
                    val strength = ((row * 2 + column * 3) % 7) / 7f
                    Box(
                        Modifier.weight(1f).height(14.dp)
                            .background(if (row == 0) color.copy(alpha = 0.15f + strength * 0.6f) else gray.copy(alpha = 0.1f + strength * 0.2f), RoundedCornerShape(2.dp))
                            .then(if (column == 2) Modifier.border(1.5.dp, color, RoundedCornerShape(2.dp)) else Modifier)
                    )
                }
            }
        }
    }
}

@Composable
private fun GraphSketch() {
    val wind = accent
    val gray = muted
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box {
            Canvas(Modifier.fillMaxWidth().height(90.dp)) {
                fun line(values: List<Float>): Path = Path().apply {
                    values.forEachIndexed { index, value ->
                        val x = size.width * index / (values.size - 1)
                        val y = size.height * value
                        if (index == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(line(listOf(0.6f, 0.45f, 0.5f, 0.3f, 0.2f, 0.35f, 0.5f, 0.4f)), wind, style = Stroke(width = 6f))
                drawPath(line(listOf(0.8f, 0.75f, 0.7f, 0.72f, 0.65f, 0.6f, 0.66f, 0.7f)), Color(0xFFF2A33A), style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))))
                drawLine(gray.copy(alpha = 0.5f), Offset(size.width * 0.57f, 0f), Offset(size.width * 0.57f, size.height), strokeWidth = 2f)
            }
            Text(
                "15 kn · 12°",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(5.dp)).padding(4.dp)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Legend(wind, true)
            Legend(Color(0xFFF2A33A), true)
            Legend(Color(0xFF3A7BF2), false)
        }
    }
}

@Composable
private fun Legend(color: Color, isOn: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(Modifier.size(8.dp).background(if (isOn) color else muted.copy(alpha = 0.3f), CircleShape))
        Bar(36, muted.copy(alpha = if (isOn) 0.4f else 0.15f), 5)
    }
}

@Composable
private fun ModelsSketch() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Tile("GFS", false); Tile("ICON", true); Tile("ECMWF", true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Tile("GFS Wave", true)
        }
    }
}

@Composable
private fun Tile(name: String, isOn: Boolean) {
    val color = if (isOn) accent else muted
    Row(
        Modifier.background(color.copy(alpha = if (isOn) 0.15f else 0.08f), RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(if (isOn) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, tint = color, modifier = Modifier.size(14.dp))
        Text(name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun OverviewSketch() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            listOf(Icons.Outlined.WbSunny, Icons.Outlined.Cloud, Icons.Outlined.Cloud, Icons.Outlined.Air).forEach { icon ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
                    Bar(24, accent.copy(alpha = 0.4f), 5)
                    Bar(18, muted.copy(alpha = 0.25f), 5)
                }
            }
        }
        repeat(3) { Bar(200 - it * 40, muted.copy(alpha = 0.22f), 5) }
    }
}

@Composable
private fun RainSketch() {
    val blue = Color(0xFF3A7BF2)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        RainCell("1.2", 40, blue)
        RainCell("0.4", 20, blue)
        RainCell("<0.1", 6, blue)
        RainCell("≤0.3", 14, muted)
        RainCell("", 0, Color.Transparent)
    }
}

@Composable
private fun RainCell(text: String, height: Int, color: Color) {
    Column(Modifier.height(64.dp), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(26.dp).height(maxOf(height, 1).dp).background(color.copy(alpha = 0.6f), RoundedCornerShape(3.dp)))
        Text(text, fontSize = 10.sp, color = if (color == muted) muted else MaterialTheme.colorScheme.onSurface, modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsSketch() {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        SettingsRow(Icons.Outlined.Thermostat, "°C")
        SettingsRow(Icons.Outlined.Air, "kn")
        SettingsRow(Icons.Outlined.Contrast, null)
        SettingsRow(Icons.Outlined.Language, null)
    }
}

@Composable
private fun SettingsRow(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
        Bar(80, muted.copy(alpha = 0.22f))
        Spacer(Modifier.weight(1f))
        if (value != null) {
            Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent)
        } else {
            Bar(24, accent.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun WidgetsSketch() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            Modifier.size(92.dp).background(accent.copy(alpha = 0.15f), RoundedCornerShape(18.dp)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text("Bariloche", fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Outlined.WbSunny, null, tint = Color(0xFFF2A33A), modifier = Modifier.size(18.dp))
            Text("14°", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("12 kn", fontSize = 10.sp, color = muted)
        }
        Box(Modifier.size(84.dp).background(Color.Black.copy(alpha = 0.85f), CircleShape), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.Air, null, tint = accent, modifier = Modifier.size(18.dp))
                Text("12 kn", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun SourcesSketch() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Outlined.Public, null, tint = accent, modifier = Modifier.size(32.dp))
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = muted)
        Icon(Icons.Outlined.Air, null, tint = accent, modifier = Modifier.size(28.dp))
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = muted)
        Icon(Icons.Outlined.Smartphone, null, tint = accent, modifier = Modifier.size(32.dp))
    }
}
