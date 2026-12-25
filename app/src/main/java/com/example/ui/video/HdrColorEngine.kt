package com.example.ui.video

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.os.Build
import android.view.View
import android.webkit.WebView

enum class HdrColorPreset(
    val titleAr: String,
    val badge: String,
    val saturation: Float,
    val contrast: Float,
    val brightnessOffset: Float,
    val cssBrightness: Float,
    val redGain: Float = 1.0f,
    val greenGain: Float = 1.0f,
    val blueGain: Float = 1.0f,
    val sharpenFace: Boolean = true
) {
    FACE_CLARITY(
        titleAr = "توضيح الملامح والوجه فائق الوضوح",
        badge = "ملامح+",
        saturation = 1.26f,
        contrast = 1.34f,
        brightnessOffset = 32f,
        cssBrightness = 1.10f,
        redGain = 1.06f,
        greenGain = 1.01f,
        blueGain = 0.98f,
        sharpenFace = true
    ),
    HDR_VIVID(
        titleAr = "HDR تباين سينمائي مشرق",
        badge = "HDR+",
        saturation = 1.40f,
        contrast = 1.24f,
        brightnessOffset = 28f,
        cssBrightness = 1.12f,
        redGain = 1.03f,
        greenGain = 1.02f,
        blueGain = 1.02f,
        sharpenFace = true
    ),
    DOLBY_BRIGHT(
        titleAr = "Dolby Vision سطوع وتباين عالي",
        badge = "DOLBY",
        saturation = 1.50f,
        contrast = 1.28f,
        brightnessOffset = 36f,
        cssBrightness = 1.18f,
        redGain = 1.04f,
        greenGain = 1.03f,
        blueGain = 1.04f,
        sharpenFace = true
    ),
    CRYSTAL_CONTRAST(
        titleAr = "تباين كريستالي واضح",
        badge = "CRYSTAL",
        saturation = 1.28f,
        contrast = 1.32f,
        brightnessOffset = 34f,
        cssBrightness = 1.10f,
        sharpenFace = true
    ),
    WARM_CINEMA(
        titleAr = "ألوان سينمائية دافئة",
        badge = "WARM",
        saturation = 1.34f,
        contrast = 1.20f,
        brightnessOffset = 26f,
        cssBrightness = 1.10f,
        redGain = 1.06f,
        greenGain = 1.03f,
        blueGain = 0.95f,
        sharpenFace = false
    ),
    ORIGINAL(
        titleAr = "الوضع الأصلي (بدون تعزيز)",
        badge = "STD",
        saturation = 1.0f,
        contrast = 1.0f,
        brightnessOffset = 0f,
        cssBrightness = 1.0f,
        sharpenFace = false
    );

    fun next(): HdrColorPreset {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

object HdrColorEngine {

    fun buildColorMatrix(preset: HdrColorPreset): ColorMatrix {
        if (preset == HdrColorPreset.ORIGINAL) {
            return ColorMatrix()
        }

        val finalMatrix = ColorMatrix()

        val satMatrix = ColorMatrix().apply {
            setSaturation(preset.saturation)
        }
        finalMatrix.postConcat(satMatrix)

        val c = preset.contrast
        // Contrast pivot around mid-gray (127.5) + positive shadow lift to avoid black crush
        val shift = (1f - c) * 127.5f + preset.brightnessOffset
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                c * preset.redGain, 0f, 0f, 0f, shift,
                0f, c * preset.greenGain, 0f, 0f, shift,
                0f, 0f, c * preset.blueGain, 0f, shift,
                0f, 0f, 0f, 1f, 0f
            )
        )
        finalMatrix.postConcat(contrastMatrix)
        return finalMatrix
    }

    /**
     * Applies single-pass GPU-accelerated HDR contrast onto a Video Surface / View without double-filtering.
     */
    fun applyToView(view: View, preset: HdrColorPreset) {
        if (preset == HdrColorPreset.ORIGINAL) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.setRenderEffect(null)
            }
            view.setLayerPaint(null)
            view.setLayerType(View.LAYER_TYPE_NONE, null)
            return
        }

        val colorMatrix = buildColorMatrix(preset)
        val filter = ColorMatrixColorFilter(colorMatrix)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // RenderEffect applies directly to the View's RenderNode without needing an extra LAYER_TYPE_HARDWARE FBO
            view.setLayerPaint(null)
            view.setLayerType(View.LAYER_TYPE_NONE, null)
            view.setRenderEffect(RenderEffect.createColorFilterEffect(filter))
        } else {
            val paint = Paint().apply {
                isAntiAlias = false
                isFilterBitmap = true
                colorFilter = filter
            }
            view.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
        }
    }

    fun applyToWebView(webView: WebView, preset: HdrColorPreset) {
        applyToView(webView, preset)
        injectCssVideoFilter(webView, preset)
    }

    fun injectCssVideoFilter(webView: WebView, preset: HdrColorPreset) {
        val cssFilter = if (preset == HdrColorPreset.ORIGINAL) {
            "none"
        } else {
            "contrast(${preset.contrast}) saturate(${preset.saturation}) brightness(${preset.cssBrightness})"
        }

        val js = """
            (function() {
                var styleId = 'cinema-tv-hdr-style';
                var existing = document.getElementById(styleId);
                if (!existing) {
                    existing = document.createElement('style');
                    existing.id = styleId;
                    (document.head || document.documentElement).appendChild(existing);
                }
                existing.textContent = 'video { filter: $cssFilter !important; -webkit-filter: $cssFilter !important; image-rendering: -webkit-optimize-contrast !important; image-rendering: crisp-edges !important; transform: translateZ(0); }';
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }
}
