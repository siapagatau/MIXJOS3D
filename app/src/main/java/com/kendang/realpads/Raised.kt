package com.kendang.realpads

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

// =====================================================================================================================
// GAYA 3D BERSAMA ("raised / sunken") - meniru grading tombol & bagian GP Mix (common.css):
//   - badan = gradasi tegak: atas lebih terang, bawah lebih gelap
//   - 1 px garis terang di tepi atas bagian dalam, 1 px garis gelap mengelilingi
//   - satu bayangan kecil di bawah (tanpa blur, murah digambar)
//   - ON = gradasi warna indikator + cahaya tipis (glow)
//   - sunken = kebalikannya (lubang): atas gelap, bawah sedikit terang. Dipakai untuk alur fader, meter, nilai, wadah.
// Semuanya digambar lewat drawBehind (tanpa layer / blur), jadi ringan untuk panel floating dan geseran fader.
// Hanya TAMPILAN. Tidak ada logika sentuh / audio yang diubah.
// =====================================================================================================================

fun Color.lighten(f: Float): Color = lerp(this, Color.White, f.coerceIn(0f, 1f)).copy(alpha = alpha)

fun Color.darken(f: Float): Color = lerp(this, Color.Black, f.coerceIn(0f, 1f)).copy(alpha = alpha)

/**
 * Permukaan timbul (tombol, kartu, panel).
 * [lift] 1 = tombol (gradasi jelas), 0.5 = kartu besar (gradasi halus). [pressed] = tampil tertekan (gradasi dibalik + bayangan dalam).
 * [glow] bukan Unspecified -> cahaya tipis di sekeliling (keadaan ON).
 */
fun Modifier.raised(
    shape: Shape,
    base: Color,
    pressed: Boolean = false,
    lift: Float = 1f,
    glow: Color = Color.Unspecified,
    shadow: Boolean = true
): Modifier = this.drawBehind {
    val a = base.alpha
    if (a <= 0f) return@drawBehind
    val outline = shape.createOutline(size, layoutDirection, this)
    val px = 1.dp.toPx()

    // cahaya (ON)
    if (glow != Color.Unspecified && !pressed) {
        drawOutline(outline, glow.copy(alpha = 0.22f * a), style = Stroke(width = 4.5.dp.toPx()))
        drawOutline(outline, glow.copy(alpha = 0.30f * a), style = Stroke(width = 2.5.dp.toPx()))
    }
    // bayangan kecil di bawah
    if (shadow && !pressed) {
        translate(0f, px) { drawOutline(outline, Color.Black.copy(alpha = 0.45f * a)) }
    }
    // badan bergradasi
    val top = if (pressed) base.darken(0.16f * lift) else base.lighten(0.15f * lift)
    val bottom = if (pressed) base.darken(0.04f * lift) else base.darken(0.20f * lift)
    drawOutline(outline, Brush.verticalGradient(listOf(top, bottom)))
    // garis gelap mengelilingi
    drawOutline(outline, Color.Black.copy(alpha = 0.55f * a), style = Stroke(width = px))
    // garis terang 1 px di dalam, kuat di atas lalu hilang ke bawah
    if (!pressed) {
        val inner = shape.createOutline(Size(size.width - 2f * px, size.height - 2f * px), layoutDirection, this)
        translate(px, px) {
            drawOutline(
                inner,
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.30f * lift.coerceAtMost(1f) * a),
                    0.45f to Color.White.copy(alpha = 0.05f * a),
                    1f to Color.Transparent
                ),
                style = Stroke(width = px)
            )
        }
    } else {
        // tertekan: bayangan dalam di atas
        val inner = shape.createOutline(Size(size.width - 2f * px, size.height - 2f * px), layoutDirection, this)
        translate(px, px) {
            drawOutline(
                inner,
                Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.55f * a), 0.5f to Color.Transparent),
                style = Stroke(width = 2f * px)
            )
        }
    }
}

/** Permukaan tenggelam (lubang): wadah meter, kotak nilai, alur, latar fader. */
fun Modifier.sunken(shape: Shape, base: Color = Color(0xFF16161A)): Modifier = this.drawBehind {
    val a = base.alpha
    if (a <= 0f) return@drawBehind
    val outline = shape.createOutline(size, layoutDirection, this)
    val px = 1.dp.toPx()
    drawOutline(outline, Brush.verticalGradient(listOf(base.darken(0.35f), base, base.lighten(0.05f))))
    // bayangan dalam di tepi atas
    val inner = shape.createOutline(Size(size.width - 2f * px, size.height - 2f * px), layoutDirection, this)
    translate(px, px) {
        drawOutline(
            inner,
            Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.60f * a), 0.35f to Color.Transparent),
            style = Stroke(width = 2f * px)
        )
    }
    // tepi gelap + kilau tipis di bawah
    drawOutline(outline, Color.Black.copy(alpha = 0.65f * a), style = Stroke(width = px))
    translate(0f, px) {
        drawOutline(
            outline,
            Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.White.copy(alpha = 0.10f * a)),
            style = Stroke(width = px)
        )
    }
}

/** Latar bar lebar (strip navigasi, bar atas): gradasi halus + garis terang di atas dan garis gelap di bawah. */
fun Modifier.barSurface(base: Color = CtrlPanelColor): Modifier = this.drawBehind {
    val px = 1.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(base.lighten(0.07f), base, base.darken(0.14f))))
    drawRect(Color.White.copy(alpha = 0.10f), Offset.Zero, Size(size.width, px))
    drawRect(Color.Black.copy(alpha = 0.55f), Offset(0f, size.height - px), Size(size.width, px))
}

/** Garis ukir (gelap + terang) untuk pemisah di bawah judul kartu. */
fun Modifier.engravedLine(): Modifier = this.drawBehind {
    val px = 1.dp.toPx()
    drawRect(Color.Black.copy(alpha = 0.55f), Offset(0f, size.height - 2f * px), Size(size.width, px))
    drawRect(Color.White.copy(alpha = 0.08f), Offset(0f, size.height - px), Size(size.width, px))
}

/**
 * Tombol timbul pengganti Button Material3 (bentuk & isi sama, hanya tampilan: gradasi, tekan = tenggelam).
 * [base] = warna dasar (PanelColor, IndicatorGreen saat ON, warna TEMA, dst). [glow] untuk keadaan ON.
 */
@Composable
fun RaisedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    base: Color = PanelColor,
    contentColor: Color = Color.White,
    enabled: Boolean = true,
    shape: Shape = BtnShape,
    glow: Color = Color.Unspecified,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Row(
            modifier = modifier
                .defaultMinSize(minHeight = 40.dp)
                .alpha(if (enabled) 1f else 0.4f)
                .raised(shape, base, pressed = pressed && enabled, glow = glow)
                .clip(shape)
                .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/** Pita judul bagian besar berwarna TEMA: gradasi + garis terang di atas dan garis gelap di bawah (seperti judul strip GP Mix). */
fun Modifier.accentBar(accent: Color): Modifier = this.drawBehind {
    val px = 1.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(accent.lighten(0.22f), accent, accent.darken(0.22f))))
    drawRect(Color.White.copy(alpha = 0.35f), Offset.Zero, Size(size.width, px))
    drawRect(Color.Black.copy(alpha = 0.55f), Offset(0f, size.height - px), Size(size.width, px))
}

/** Kenop slider timbul (pengganti kenop bulat datar bawaan Material). Dipakai lewat parameter thumb = { SliderThumbRaised(warna) }. */
@Composable
fun SliderThumbRaised(color: Color) {
    Box(Modifier.size(22.dp).raised(CircleShape, color, lift = 1.2f))
}
