/*
 * Copyright (c) 2026 lzq20121022-tech (Reference WebGL2 GLSL shader algorithms:
 * https://github.com/lzq20121022-tech/the-best-liquid-glass, MIT License)
 * Adapted and translated from WebGL2 GLSL ES 3.00 to Android RuntimeShader AGSL by Nine Moons Music.
 *
 * Original upstream algorithms adapted here:
 * - Superellipse continuous-curvature signed distance function (`sdSuperEllipse`)
 * - Convex squircle / circular arc / lip surface height profile (`surfaceProfile`)
 * - Snell's law vector refraction with optional medial-axis inversion guard (`noInvert`)
 * - Multi-wavelength spectral chromatic dispersion recombination
 * - Fresnel grazing reflection & refracted inner contact shadow rim
 * - Luminance-preserving specular glare & directional rim catchlight
 *
 * Native Android adaptations:
 * - Android 13+ (API 33+) AGSL `RuntimeShader` using `content.eval(...)`
 * - Area-preserving jelly stretch deformation along gesture velocity
 * - Touch glow illumination and floating selection capsule integration
 */
package com.ninemoonsmusic.dbmeter.ui.liquidglass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi

@RequiresApi(33)
internal object SharedNativeAgslPrograms {
    val compileResult: Result<RuntimeShader> by lazy {
        runCatching { RuntimeShader(NativeLiquidGlassBodyShader) }
    }
}

/**
 * Returns null on Android 13+ (API 33+) when [NativeLiquidGlassBodyShader] compiles cleanly,
 * or a human-readable fallback reason on older devices / unsupported GPUs.
 */
fun nativeLiquidGlassShaderError(): String? {
    if (Build.VERSION.SDK_INT < 33) {
        return "API ${Build.VERSION.SDK_INT}: AGSL optical refraction requires Android 13 (API 33+)"
    }
    return SharedNativeAgslPrograms.compileResult.exceptionOrNull()?.let { it.message ?: it.toString() }
}

/**
 * Progressive rendering tier label for diagnostics and unit verification.
 */
fun nativeGlassTierNameForApi(apiLevel: Int, shaderError: String? = null): String = when {
    apiLevel >= 33 && shaderError == null ->
        "Native AGSL Snell-Refraction Optical Glass (Android 13+ API $apiLevel)"
    apiLevel >= 31 ->
        "RenderEffect Optical Blur Approximation (Android 12 API $apiLevel; per-pixel Snell refraction, spectral dispersion & OKLab glare unavailable below API 33)"
    else ->
        "Multi-Pass Optical Canvas Fallback (API $apiLevel; live backdrop blur, Snell refraction & spectral dispersion unavailable below API 31/33)"
}

fun activeNativeGlassTierName(): String =
    nativeGlassTierNameForApi(Build.VERSION.SDK_INT, nativeLiquidGlassShaderError())

/**
 * Android AGSL Shader implementing physical Liquid Glass optics on API 33+.
 */
internal const val NativeLiquidGlassBodyShader = """
uniform shader content;
uniform float2 origin;
uniform float4 bounds;      // left, top, right, bottom in local px
uniform float2 radii;       // cornerRadius, cornerExponent (e.g. 3.25)
uniform float4 jelly;       // stretchAngle, stretchAmount, zoom, noInvert (1 or 0)
uniform float4 optics;      // ior, bezelPx, thicknessPx, basePx
uniform float4 optics2;     // refrScale, profileId, disp, dispActive (1 or 0)
uniform float4 mat;         // sat, bright, veil, adaptIntensity
uniform float4 tint;        // r, g, b, amount
uniform float4 lightDir;    // lx, ly, rimI, rimW
uniform float4 glareCfg;    // glareI, glareR, glareConv, glareFar
uniform float4 rimCfg;      // rimFar, fresnel, contact, darkMode (1 or 0)
uniform float4 glow;        // cx, cy, radiusPx, intensity
uniform float4 selRect;     // left, top, right, bottom
uniform float4 selStyle;    // selOn, selR, selG, selB
uniform float4 disp0;
uniform float4 disp1;
uniform float4 disp2;
uniform float4 disp3;
uniform float4 disp4;

float sdSuperEllipse(float2 p, float2 halfExt, float r, float nExp) {
    float rr = min(r, min(halfExt.x, halfExt.y));
    float2 d = abs(p) - halfExt + rr;
    float2 m = max(d, float2(0.0));
    float corner = 0.0;
    if (m.x > 0.0 && m.y > 0.0) {
        if (nExp <= 2.02) {
            corner = length(m);
        } else {
            float mx = max(m.x, m.y);
            float2 mm = m / max(mx, 0.0001);
            corner = mx * pow(pow(mm.x, nExp) + pow(mm.y, nExp), 1.0 / nExp);
        }
    } else {
        corner = max(m.x, m.y);
    }
    return corner + min(max(d.x, d.y), 0.0) - rr;
}

float evalShape(float2 localPt, float2 center, float2 halfExt, float r, float nExp, float angle, float stretch) {
    float2 q = localPt - center;
    float sc = 1.0;
    if (stretch > 0.0005) {
        float2 u = float2(cos(angle), sin(angle));
        float2 v = float2(-u.y, u.x);
        float su = 1.0 + stretch;
        float sv = 1.0 / sqrt(su);
        float a = dot(q, u) / su;
        float b = dot(q, v) / sv;
        q = a * u + b * v;
        sc = min(su, sv);
    }
    return sdSuperEllipse(q, halfExt, r, nExp) * sc;
}

float surfaceProfile(float x, float profileId) {
    float xc = clamp(x, 0.0, 1.0);
    if (profileId > 0.5 && profileId < 1.5) {
        return sqrt(max(1.0 - (1.0 - xc) * (1.0 - xc), 0.0));
    }
    float cv = pow(max(1.0 - pow(1.0 - xc, 4.0), 0.0), 0.25);
    if (profileId >= 1.5) {
        float sm = xc * xc * xc * (xc * (xc * 6.0 - 15.0) + 10.0);
        return cv * (1.0 - 0.30 * sm);
    }
    return cv;
}

float lumaVal(float3 c) {
    return dot(c, float3(0.2126, 0.7152, 0.0722));
}

// Fast perceptual OKLab luminance & chroma glare approximation adapted from
// `the-best-liquid-glass` (MIT License) without per-pixel transcendent pow() bottlenecks.
float3 rgb2oklabFast(float3 cIn) {
    float3 c = cIn * cIn;
    float l = 0.4122214708 * c.r + 0.5363325363 * c.g + 0.0514459929 * c.b;
    float m = 0.2119034982 * c.r + 0.6806995451 * c.g + 0.1073969566 * c.b;
    float s = 0.0883024619 * c.r + 0.2817188376 * c.g + 0.6299787005 * c.b;
    l = sqrt(max(l, 0.0));
    m = sqrt(max(m, 0.0));
    s = sqrt(max(s, 0.0));
    return float3(
        0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
        1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
        0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
    );
}

float3 oklab2rgbFast(float3 L) {
    float l = L.x + 0.3963377774 * L.y + 0.2158037573 * L.z;
    float m = L.x - 0.1055613458 * L.y - 0.0638541728 * L.z;
    float s = L.x - 0.0894841775 * L.y - 1.2914855480 * L.z;
    l = l * l;
    m = m * m;
    s = s * s;
    float3 c = float3(
         4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
        -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
    );
    return sqrt(max(c, float3(0.0)));
}

half4 main(float2 fc) {
    float2 q = fc - origin;
    float2 center = (bounds.xy + bounds.zw) * 0.5;
    float2 halfExt = max((bounds.zw - bounds.xy) * 0.5, float2(1.0));
    float r = min(radii.x, min(halfExt.x, halfExt.y));
    float nExp = max(radii.y, 2.0);
    float sAngle = jelly.x;
    float sAmt = jelly.y;
    float zoom = max(jelly.z, 0.25);
    float noInvert = jelly.w;

    float d = evalShape(q, center, halfExt, r, nExp, sAngle, sAmt);
    if (d > 1.2) {
        return half4(0.0);
    }

    float dIn = max(-d, 0.0);
    float inr = min(halfExt.x, halfExt.y);
    float w = clamp(optics.y, 1.0, max(inr * 0.98, 1.0));
    float T = optics.z * (w / max(optics.y, 1.0));
    float x = dIn / w;

    float2 n2 = float2(0.0);
    float glareCheck = max(w, glareCfg.y * 3.0) + 2.5;
    if (dIn < glareCheck) {
        float eps = 0.75;
        float2 gr = float2(
            evalShape(q + float2(eps, 0.0), center, halfExt, r, nExp, sAngle, sAmt) -
            evalShape(q - float2(eps, 0.0), center, halfExt, r, nExp, sAngle, sAmt),
            evalShape(q + float2(0.0, eps), center, halfExt, r, nExp, sAngle, sAmt) -
            evalShape(q - float2(0.0, eps), center, halfExt, r, nExp, sAngle, sAmt)
        );
        float gl = length(gr);
        if (gl > 0.0001) {
            n2 = gr / gl;
        }
    }

    float profId = optics2.y;
    float hgt = 1.0;
    float slope = 0.0;
    if (x < 1.0) {
        float xc = max(x, 0.002);
        hgt = surfaceProfile(xc, profId);
        float e = 0.003;
        float xa = max(xc - e, 0.0);
        float xb = min(xc + e, 1.0);
        slope = (surfaceProfile(xb, profId) - surfaceProfile(xa, profId)) / max(xb - xa, 0.0001) * (T / w);
    }

    float3 N = normalize(float3(n2 * slope, 1.0));
    float depth = hgt * T + optics.w;
    float3 I = float3(0.0, 0.0, -1.0);
    float baseIor = max(optics.x, 1.01);
    float refrScale = optics2.x;

    float3 R0 = refract(I, N, 1.0 / baseIor);
    float2 dispVec0 = (R0.xy / max(-R0.z, 0.08)) * depth * refrScale;
    float dLen = length(dispVec0);
    float axisLimit = max(inr - dIn, 0.0) * 0.90 + 0.5;
    float dk = (noInvert > 0.5 && dLen > axisLimit) ? (axisLimit / max(dLen, 0.0001)) : 1.0;
    dispVec0 *= dk;

    // Flat center magnification around center
    float2 centeredFc = origin + center + (q - center) / zoom;

    float3 col;
    float dispAmt = optics2.z;
    if (optics2.w < 0.5 || dispAmt <= 0.005 || dLen < 0.35) {
        col = content.eval(centeredFc + dispVec0).rgb;
    } else {
        col = float3(0.0);
        // 5-tap Gaussian spectral recombination (red -> amber -> green -> cyan -> violet)
        float3 r0 = refract(I, N, 1.0 / max(baseIor + dispAmt * (disp0.w - 0.5), 1.01));
        col += content.eval(centeredFc + (r0.xy / max(-r0.z, 0.08)) * depth * refrScale * dk).rgb * disp0.rgb;

        float3 r1 = refract(I, N, 1.0 / max(baseIor + dispAmt * (disp1.w - 0.5), 1.01));
        col += content.eval(centeredFc + (r1.xy / max(-r1.z, 0.08)) * depth * refrScale * dk).rgb * disp1.rgb;

        float3 r2 = refract(I, N, 1.0 / max(baseIor + dispAmt * (disp2.w - 0.5), 1.01));
        col += content.eval(centeredFc + (r2.xy / max(-r2.z, 0.08)) * depth * refrScale * dk).rgb * disp2.rgb;

        float3 r3 = refract(I, N, 1.0 / max(baseIor + dispAmt * (disp3.w - 0.5), 1.01));
        col += content.eval(centeredFc + (r3.xy / max(-r3.z, 0.08)) * depth * refrScale * dk).rgb * disp3.rgb;

        float3 r4 = refract(I, N, 1.0 / max(baseIor + dispAmt * (disp4.w - 0.5), 1.01));
        col += content.eval(centeredFc + (r4.xy / max(-r4.z, 0.08)) * depth * refrScale * dk).rgb * disp4.rgb;
    }

    // Vibrancy & Adaptive Tint
    float l = lumaVal(col);
    col = mix(float3(l), col, mat.x) * mat.y;
    col = mix(col, tint.rgb * (0.52 + 0.85 * l), clamp(tint.a, 0.0, 1.0));

    // Dark/Light adaptive veil for crisp foreground typography
    float darkMode = rimCfg.w;
    float3 veilColor = mix(float3(1.0), float3(0.03, 0.06, 0.12), darkMode);
    float veilStrength = clamp(mat.z * mix(1.0, 1.15, darkMode * mat.w), 0.0, 0.65);
    col = mix(col, veilColor, veilStrength);

    // Fresnel grazing edge reflection (mirrors outer backdrop tones along steep perimeter)
    float f0 = pow((baseIor - 1.0) / (baseIor + 1.0), 2.0);
    float fresnelFactor = f0 + (1.0 - f0) * pow(1.0 - clamp(N.z, 0.0, 1.0), 3.0);
    float fresnelAlpha = clamp(fresnelFactor * rimCfg.y, 0.0, 1.0);
    if (fresnelAlpha > 0.002) {
        float2 mirrorPt = fc + n2 * (dIn * 1.55 + w * 0.34);
        float3 env = content.eval(mirrorPt).rgb;
        env = mix(env, float3(1.0), 0.12) * 1.06;
        col = mix(col, env, fresnelAlpha);
    }

    // Refracted Contact Shadow Ring (port of mapAll(bp + d0) + outer rim wrap from shaders.js)
    float contactAmt = rimCfg.z;
    if (contactAmt > 0.001) {
        float2 bpLocal = center + (q - center) / zoom;
        float dRefr = evalShape(bpLocal + dispVec0, center, halfExt, r, nExp, sAngle, sAmt);
        float band = max(w * 0.16, 2.4);
        float csRefr = (dRefr < 0.0) ? exp(dRefr / band) : 1.0 - smoothstep(0.0, band * 1.6, dRefr);
        float csRim = exp(-dIn / max(band * 0.55, 1.4)) * 0.85;
        float cs = max(csRefr, csRim);
        col *= 1.0 - clamp(cs * contactAmt * 0.26, 0.0, 0.52);
    }

    // Perceptual OKLab luminance-boosted content-aware specular glare
    float2 light2 = normalize(lightDir.xy + float2(0.0001));
    float nl = dot(n2, light2);
    float ang = pow(max(nl, 0.0), glareCfg.z) + glareCfg.w * pow(max(-nl, 0.0), glareCfg.z);
    float geo = exp(-dIn / max(glareCfg.y, 0.5));
    float gla = clamp(ang * geo * glareCfg.x, 0.0, 1.0);
    if (gla > 0.01) {
        float3 lab = rgb2oklabFast(col);
        lab.x += (1.02 - lab.x) * 0.88 * gla;
        lab.yz *= 1.0 + 1.35 * gla;
        col = clamp(oklab2rgbFast(lab), float3(0.0), float3(1.0));
        col = mix(col, float3(1.0), gla * gla * 0.30);
    }

    // Directional crisp Rim Line (brightest facing key light)
    float rimMask = 1.0 - smoothstep(lightDir.w * 0.3, lightDir.w, dIn);
    float rimFacing = mix(0.28, 1.0, pow(abs(nl), 1.6)) * (nl >= 0.0 ? 1.0 : rimCfg.x);
    col = mix(col, float3(1.0), clamp(rimMask * rimFacing * lightDir.z, 0.0, 1.0));

    // Integrated Sliding Liquid Selection Capsule inside Tab/Nav/Button surfaces
    float selOn = selStyle.x;
    if (selOn > 0.01 && selRect.z > selRect.x) {
        float2 sc = (selRect.xy + selRect.zw) * 0.5;
        float2 sb = max((selRect.zw - selRect.xy) * 0.5, float2(1.0));
        float selCorner = min(radii.x, min(sb.x, sb.y));
        float selExp = (radii.x < 400.0) ? radii.y : 2.8;
        float ds = sdSuperEllipse(q - sc, sb, selCorner, selExp);
        float pillBody = 1.0 - smoothstep(-1.5, 1.5, ds);
        float pillRim = (1.0 - smoothstep(0.0, 2.2, abs(ds))) * 0.72;
        float3 selTint = selStyle.yzw;
        col = mix(col, selTint, clamp(selOn * pillBody * 0.34, 0.0, 0.60));
        col += selTint * (selOn * pillRim * 0.32);
    }

    // Interactive Touch Glow expanding from tap coordinates
    if (glow.w > 0.002) {
        float dist = length(q - glow.xy) / max(glow.z, 1.0);
        float gWeight = exp(-dist * dist) * glow.w;
        col += float3(0.24) * gWeight;
        col = mix(col, float3(1.0), clamp(rimMask * gWeight * 0.75, 0.0, 1.0));
    }

    float edgeAlpha = clamp(0.55 - d, 0.0, 1.0);
    return half4(half3(col * edgeAlpha), half(edgeAlpha));
}
"""
