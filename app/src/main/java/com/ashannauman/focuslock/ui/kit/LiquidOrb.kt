package com.ashannauman.focuslock.ui.kit

import android.graphics.RuntimeShader
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.ashannauman.focuslock.ui.Liquid
import com.ashannauman.focuslock.ui.LocalAppExtras
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// A glass sphere part-filled with liquid. All motion uses whole multiples of `t`,
// so the loop has no visible seam.
private const val ORB = """
uniform float2 size;
uniform float t;
uniform float level;
uniform float amp;
uniform float dark;
layout(color) uniform half4 topColor;
layout(color) uniform half4 deepColor;
layout(color) uniform half4 glassColor;

float wave(float x, float phase) {
    return sin(x * 2.6 + t * 2.0 + phase) * 0.62 + sin(x * 4.7 - t * 3.0 + phase * 1.7) * 0.38;
}

half4 main(float2 p) {
    float half_ = min(size.x, size.y) * 0.5;
    float2 uv = (p - size * 0.5) / half_;
    const float R = 0.84;
    float r = length(uv) / R;
    float px = 1.5 / (half_ * R);
    float2 q = uv / R;

    // Light the liquid throws on the page around the sphere.
    float halo = exp(-max(r - 1.0, 0.0) * 9.0) * smoothstep(1.19, 1.0, r) * mix(0.20, 0.30, dark);
    half4 outside = half4(mix(topColor.rgb, deepColor.rgb, 0.25) * halo, halo);
    if (r > 1.0 + px) return outside;

    float z = sqrt(max(0.0, 1.0 - r * r));

    // Empty glass.
    float shade = 0.5 + 0.5 * q.y;
    half3 body = mix(glassColor.rgb, mix(glassColor.rgb, topColor.rgb, 0.42), half(shade * 0.8));
    float bodyA = mix(0.72, 0.85, dark);
    half4 col = half4(body * bodyA, bodyA);

    // Liquid: a far edge seen through the glass, then the near one.
    float surfaceY = 1.06 - 2.12 * level;
    float back = surfaceY - 0.075 * z + wave(q.x + 0.9, 2.1) * amp;
    float front = surfaceY + 0.03 * z + wave(q.x, 0.0) * amp;
    float backM = smoothstep(back - px, back + px, q.y);
    float frontM = smoothstep(front - px, front + px, q.y);

    half3 sheet = mix(topColor.rgb, half3(1.0), 0.28);
    col = mix(col, half4(sheet, 1.0), half(backM * 0.62));

    float depth = clamp((q.y - front) / 1.55, 0.0, 1.0);
    half3 liquid = mix(topColor.rgb, deepColor.rgb, half(pow(depth, 0.72)));
    // Slow bands of light moving through it.
    float band = sin(q.x * 3.1 + q.y * 2.3 + t * 1.0) * sin(q.x * 1.7 - q.y * 3.7 - t * 2.0);
    liquid += half3(0.055 * band * (1.0 - depth));
    // Bubbles.
    for (int i = 0; i < 5; i++) {
        float fi = float(i);
        float rise = fract(t / 6.2831853 * (1.0 + mod(fi, 2.0)) + fi * 0.37);
        float bx = -0.5 + fi * 0.24 + 0.035 * sin(t * 3.0 + fi * 2.0);
        float2 c = float2(bx, mix(0.95, front, rise));
        float br = 0.012 + 0.006 * mod(fi * 1.7, 3.0);
        float d = length(q - c);
        float ring = smoothstep(br + px, br, d) * (0.35 + 0.65 * smoothstep(br * 0.4, br, d));
        liquid += half3(0.34 * ring * smoothstep(0.0, 0.15, rise) * (1.0 - smoothstep(0.86, 1.0, rise)));
    }
    float lip = smoothstep(0.035, 0.0, abs(q.y - front)) * 0.30;
    liquid += half3(lip);
    col = mix(col, half4(liquid, 1.0), half(frontM));

    // Glass over everything: darker limb, lit rim, one soft window.
    float limb = pow(r, 5.0);
    col.rgb = mix(col.rgb, deepColor.rgb * col.a, half(limb * mix(0.22, 0.34, dark)));
    float rim = smoothstep(0.93, 0.995, r) * (0.35 + 0.65 * smoothstep(0.5, -1.0, q.y));
    col.rgb = mix(col.rgb, half3(1.0) * col.a, half(rim * mix(0.62, 0.34, dark)));
    float2 w = (q - float2(-0.36, -0.62)) / float2(0.34, 0.13);
    w = float2(w.x * 0.90 + w.y * 0.30, w.y * 0.95 - w.x * 0.52);
    float glare = exp(-dot(w, w) * 1.7) * mix(0.55, 0.22, dark);
    col.rgb = mix(col.rgb, half3(1.0) * col.a, half(glare));

    float edge = 1.0 - smoothstep(1.0 - px, 1.0 + px, r);
    return mix(outside, col, half(edge));
}
"""

/**
 * The app's centrepiece. [level] is how full it is (0..1) and is read while drawing,
 * so it can change every frame for free.
 *
 * [content] is laid out once and drawn in two colours that meet exactly at the water line,
 * so words stay readable whether they are above the liquid or under it.
 */
@Composable
fun LiquidOrb(
    level: () -> Float,
    liquid: Liquid,
    modifier: Modifier = Modifier,
    turbulence: () -> Float = { 0f },
    breathing: Boolean = true,
    content: (@Composable (Color) -> Unit)? = null
) {
    val extras = LocalAppExtras.current
    val shader = remember { RuntimeShader(ORB) }
    val brush = remember(shader) { ShaderBrush(shader) }
    val loop = rememberLoop(13_000)
    val top by animateColorAsState(liquid.top, tween(900), label = "liquidTop")
    val deep by animateColorAsState(liquid.deep, tween(900), label = "liquidDeep")
    val amplitude = { 0.030f + 0.075f * turbulence().coerceIn(0f, 1f) }

    Box(
        modifier.graphicsLayer {
            val s = if (breathing) 1f + 0.012f * sin(loop.value * 4f * PI.toFloat()) else 1f
            scaleX = s
            scaleY = s
        },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    shader.setFloatUniform("size", size.width, size.height)
                    shader.setFloatUniform("t", loop.value * 2f * PI.toFloat())
                    shader.setFloatUniform("level", level().coerceIn(0f, 1f))
                    shader.setFloatUniform("amp", amplitude())
                    shader.setFloatUniform("dark", if (extras.isDark) 1f else 0f)
                    shader.setColorUniform("topColor", top.toArgb())
                    shader.setColorUniform("deepColor", deep.toArgb())
                    shader.setColorUniform("glassColor", extras.glass.toArgb())
                    drawRect(brush)
                }
        )
        if (content != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clipAtWaterLine(level, amplitude, loop, keepBelow = false),
                contentAlignment = Alignment.Center
            ) { content(MaterialTheme.colorScheme.onSurface) }
            Box(
                Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics { }
                    .clipAtWaterLine(level, amplitude, loop, keepBelow = true),
                contentAlignment = Alignment.Center
            ) { content(Color.White) }
        }
    }
}

/** Repeats the shader's near wave so text can be cut along the same line. */
private fun Modifier.clipAtWaterLine(
    level: () -> Float,
    amplitude: () -> Float,
    loop: State<Float>,
    keepBelow: Boolean
): Modifier = composed {
    val path = remember { Path() }
    drawWithContent {
        val radius = min(size.width, size.height) * 0.5f * 0.84f
        val t = loop.value * 2f * PI.toFloat()
        val surface = 1.06f - 2.12f * level().coerceIn(0f, 1f)
        val amp = amplitude()
        path.rewind()
        val steps = 24
        for (i in 0..steps) {
            val x = -1f + 2f * i / steps
            val z = sqrt(max(0f, 1f - x * x - surface * surface))
            val wave = sin(x * 2.6f + t * 2f) * 0.62f + sin(x * 4.7f - t * 3f) * 0.38f
            val px = center.x + x * radius
            val py = center.y + (surface + 0.03f * z + wave * amp) * radius
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        val edge = if (keepBelow) size.height * 2f else -size.height
        path.lineTo(center.x + radius * 2f, edge)
        path.lineTo(center.x - radius * 2f, edge)
        path.close()
        clipPath(path) { this@drawWithContent.drawContent() }
    }
}
