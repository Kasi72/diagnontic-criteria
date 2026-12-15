package org.psychiatryreference.design

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.sqrt

object Squircle : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val r = minOf(with(density) { 18.dp.toPx() }, w / 2, h / 2)
        val k = r * 0.38f
        return Outline.Generic(Path().apply {
            moveTo(r, 0f)
            lineTo(w - r, 0f)
            cubicTo(w - k, 0f, w, k, w, r)
            lineTo(w, h - r)
            cubicTo(w, h - k, w - k, h, w - r, h)
            lineTo(r, h)
            cubicTo(k, h, 0f, h - k, 0f, h - r)
            lineTo(0f, r)
            cubicTo(0f, k, k, 0f, r, 0f)
            close()
        })
    }
}

@Composable
fun ReferenceTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) darkColorScheme(
        background = Color(0xFF22272F), surface = Color(0xFF292F39),
        primary = Color(0xFF8CE1D4), onSurface = Color(0xFFF0F4F7)
    ) else lightColorScheme(
        background = Color(0xFFDEE7F0), surface = Color(0xFFE4ECF4),
        primary = Color(0xFF006B63), onSurface = Color(0xFF182833)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun SoftSurface(
    modifier: Modifier = Modifier,
    inset: Boolean = false,
    accent: Color = Color.Unspecified,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val base = colors.background
    val fill = if (accent != Color.Unspecified) lerp(base, accent, 0.10f) else base
    val dark = colors.background.luminance() < 0.4f
    val shade = if (dark) Color(0xB0080B10) else Color(0x66758AA1)
    val light = if (dark) Color(0x80586476) else Color(0xEFFFFFFF)
    Box(
        modifier.drawWithCache {
            val path = (Squircle.createOutline(size, layoutDirection, this) as Outline.Generic).path
            val blur = 5.dp.toPx()
            val lift = if (inset) 2.8.dp.toPx() else 4.dp.toPx()
            val margin = blur * 3 + lift
            val bounds = RectF(-margin, -margin, size.width + margin, size.height + margin)
            val shadows = if (size.width > 0 && size.height > 0) {
                softShadows(path.asAndroidPath(), bounds, blur, lift, inset, light, shade)
            } else null
            val composite = Paint(Paint.FILTER_BITMAP_FLAG)
            val fillBrush = Brush.linearGradient(
                if (inset) listOf(lerp(fill, shade, 0.19f), fill, lerp(fill, light, 0.08f))
                else listOf(lerp(fill, light, 0.22f), fill, lerp(fill, shade, 0.06f)),
                end = Offset(size.width, size.height)
            )
            onDrawBehind {
                if (!inset && shadows != null) drawIntoCanvas {
                    it.nativeCanvas.drawBitmap(shadows, null, bounds, composite)
                }
                drawPath(path, fillBrush)
                if (inset && shadows != null) clipPath(path) {
                    drawIntoCanvas { it.nativeCanvas.drawBitmap(shadows, null, bounds, composite) }
                }
            }
        }.clip(Squircle),
        content = content
    )
}

private fun softShadows(
    shape: AndroidPath,
    bounds: RectF,
    blur: Float,
    lift: Float,
    inset: Boolean,
    light: Color,
    shade: Color
): Bitmap {
    // Cap the cached mask for long document surfaces.
    val scale = minOf(1f, sqrt(800_000f / (bounds.width() * bounds.height())),
        4096f / maxOf(bounds.width(), bounds.height()))
    val bitmap = Bitmap.createBitmap(
        ceil(bounds.width() * scale).toInt(), ceil(bounds.height() * scale).toInt(), Bitmap.Config.ARGB_8888
    )
    val canvas = Canvas(bitmap)
    canvas.scale(bitmap.width / bounds.width(), bitmap.height / bounds.height())
    canvas.translate(-bounds.left, -bounds.top)
    val mask = if (inset) AndroidPath().apply {
        fillType = AndroidPath.FillType.EVEN_ODD
        addRect(bounds, AndroidPath.Direction.CW)
        addPath(shape)
    } else shape
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    }
    canvas.save()
    canvas.translate(-lift, -lift)
    paint.color = light.toArgb()
    canvas.drawPath(mask, paint)
    canvas.restore()
    canvas.translate(lift, lift)
    paint.color = shade.toArgb()
    canvas.drawPath(mask, paint)
    return bitmap
}

@Composable
fun SoftAction(label: String, onClick: () -> Unit, selected: Boolean = false) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val accent = MaterialTheme.colorScheme.primary
    SoftSurface(
        Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        inset = selected || pressed,
        accent = if (selected) accent else Color.Unspecified
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 15.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = accent)
        }
    }
}
