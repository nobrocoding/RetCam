package com.example.graphics

/**
 * Shared GLSL ES 2.0 vertex and fragment shaders implementing RetCam's instant-film pipeline
 * plus Pro Mode manual color grading (Kelvin/Tint, Flat-Log/Mono profiles, Contrast/Saturation/
 * Sharpness, 3D `.cube` LUT lookup) and live viewfinder GPU assists (Focus Peaking, Zebra Stripes,
 * and Focus Magnifier Loupe).
 */
object FilmShaderSource {

    const val VERTEX_SHADER = """
        attribute vec4 aPosition;
        attribute vec2 aTexCoord;
        uniform mat4 uTexMatrix;
        uniform vec2 uCropScale;
        uniform float uFocusLoupeZoom;
        varying vec2 vViewUv;
        varying vec2 vSampleUv;

        void main() {
            gl_Position = aPosition;
            vViewUv = aTexCoord;
            float loupe = max(uFocusLoupeZoom, 1.0);
            vec2 zoomedView = (aTexCoord - 0.5) / loupe + 0.5;
            vec2 cropped = (zoomedView - 0.5) * uCropScale + 0.5;
            vSampleUv = (uTexMatrix * vec4(cropped, 0.0, 1.0)).xy;
        }
    """

    private fun buildFragmentShader(isExternalOes: Boolean): String {
        val header = if (isExternalOes) {
            """
            #extension GL_OES_EGL_image_external : require
            precision highp float;
            uniform samplerExternalOES uTexture;
            """
        } else {
            """
            precision highp float;
            uniform sampler2D uTexture;
            """
        }

        val liveAssistsBlock = if (isExternalOes) {
            """
                // Live Viewfinder-only GPU Assists (never baked into saved captures)
                // A. Focus Peaking (real-time Sobel edge magnitude detector)
                if (uFocusPeakingMode > 0.5) {
                    vec2 pStep = max(uTexelSize, vec2(0.0022)) * 1.45;
                    float tl = luminance(sampleSource(vViewUv + vec2(-pStep.x,  pStep.y)));
                    float t  = luminance(sampleSource(vViewUv + vec2( 0.0,      pStep.y)));
                    float tr = luminance(sampleSource(vViewUv + vec2( pStep.x,  pStep.y)));
                    float l  = luminance(sampleSource(vViewUv + vec2(-pStep.x,  0.0)));
                    float r  = luminance(sampleSource(vViewUv + vec2( pStep.x,  0.0)));
                    float bl = luminance(sampleSource(vViewUv + vec2(-pStep.x, -pStep.y)));
                    float b  = luminance(sampleSource(vViewUv + vec2( 0.0,     -pStep.y)));
                    float br = luminance(sampleSource(vViewUv + vec2( pStep.x, -pStep.y)));
                    float gx = -tl - 2.0 * l - bl + tr + 2.0 * r + br;
                    float gy = -tl - 2.0 * t - tr + bl + 2.0 * b + br;
                    float edge = sqrt(gx * gx + gy * gy);
                    float peakMask = smoothstep(0.24, 0.52, edge);
                    if (peakMask > 0.02) {
                        vec3 peakColor = vec3(1.0, 0.22, 0.22); // 1 = Red
                        if (uFocusPeakingMode > 1.5 && uFocusPeakingMode < 2.5) {
                            peakColor = vec3(1.0, 0.88, 0.14); // 2 = Yellow
                        } else if (uFocusPeakingMode >= 2.5) {
                            peakColor = vec3(0.18, 0.96, 0.42); // 3 = Green
                        }
                        color = mix(color, peakColor, peakMask * 0.88);
                    }
                }

                // B. Zebra Stripes (animated 45-degree clipping warning)
                if (uZebraMode > 0.5) {
                    float outLuma = luminance(color);
                    float stripeCoord = (vViewUv.x + vViewUv.y) * 95.0 - uTime * 3.5;
                    float stripe = step(0.5, fract(stripeCoord));
                    bool clipHigh = (uZebraMode < 1.5 || uZebraMode >= 2.5) && outLuma >= 0.95;
                    bool clipLow = (uZebraMode >= 1.5) && outLuma <= 0.045;
                    if (clipHigh) {
                        vec3 zCol = mix(vec3(0.12), vec3(1.0, 0.28, 0.20), stripe);
                        color = mix(color, zCol, 0.72);
                    } else if (clipLow) {
                        vec3 zCol = mix(vec3(0.08), vec3(0.20, 0.62, 1.0), stripe);
                        color = mix(color, zCol, 0.72);
                    }
                }
            """
        } else {
            ""
        }

        return """
            $header

            varying vec2 vViewUv;
            varying vec2 vSampleUv;

            uniform mat4 uTexMatrix;
            uniform vec2 uCropScale;
            uniform vec2 uTexelSize;
            uniform float uTime;
            uniform float uFocusLoupeZoom;

            // FilmPack uniforms
            uniform float uExposureBias;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uWarmth;
            uniform float uTint;
            uniform float uLiftedBlacks;
            uniform float uGrainIntensity;
            uniform float uVignette;
            uniform float uHalation;
            uniform float uIsMonochrome;
            uniform float uDoubleVisionOffset;
            uniform float uVhsScanlines;
            uniform float uDirectFlashFalloff;

            // Pro Mode independent color/optics & live assist uniforms
            uniform float uProEnabled;
            uniform float uProWbWarmth;
            uniform float uProTintShift;
            uniform float uProColorProfile;   // 0=Standard, 1=Flat/Log, 2=Mono
            uniform float uProContrast;       // -1..+1
            uniform float uProSaturation;     // -1..+1
            uniform float uProSharpness;      // -1..+1
            uniform float uLutEnabled;        // 0 or 1
            uniform float uLutSize;           // e.g. 17.0
            uniform sampler2D uLutTexture;
            uniform float uFocusPeakingMode;  // 0=Off, 1=Red, 2=Yellow, 3=Green
            uniform float uZebraMode;         // 0=Off, 1=Highlights, 2=Shadows, 3=Both

            vec2 mapViewToSample(vec2 viewUv) {
                vec2 clampedView = clamp(viewUv, vec2(0.0), vec2(1.0));
                float loupe = max(uFocusLoupeZoom, 1.0);
                vec2 zoomedView = (clampedView - 0.5) / loupe + 0.5;
                vec2 cropped = (zoomedView - 0.5) * uCropScale + 0.5;
                return clamp((uTexMatrix * vec4(cropped, 0.0, 1.0)).xy, vec2(0.0), vec2(1.0));
            }

            float luminance(vec3 c) {
                return dot(c, vec3(0.2126, 0.7152, 0.0722));
            }

            float hash12(vec2 p) {
                vec3 p3 = fract(vec3(p.xyx) * 0.1031);
                p3 += dot(p3, p3.yzx + 33.33);
                return fract((p3.x + p3.y) * p3.z);
            }

            vec3 sampleSource(vec2 viewUv) {
                return texture2D(uTexture, mapViewToSample(viewUv)).rgb;
            }

            vec3 sampleCubeLut(vec3 rgb, float lutSize) {
                float N = max(lutSize, 2.0);
                vec3 c = clamp(rgb, 0.0, 1.0);
                float blueSlice = c.b * (N - 1.0);
                float slice0 = floor(blueSlice);
                float slice1 = min(slice0 + 1.0, N - 1.0);
                float fracB = blueSlice - slice0;

                float invWidth = 1.0 / (N * N);
                float rCoord = (c.r * (N - 1.0) + 0.5);
                float gCoord = (c.g * (N - 1.0) + 0.5) / N;

                vec2 uv0 = vec2((slice0 * N + rCoord) * invWidth, gCoord);
                vec2 uv1 = vec2((slice1 * N + rCoord) * invWidth, gCoord);
                vec3 col0 = texture2D(uLutTexture, uv0).rgb;
                vec3 col1 = texture2D(uLutTexture, uv1).rgb;
                return mix(col0, col1, fracB);
            }

            void main() {
                // Base sample
                vec3 color = texture2D(uTexture, vSampleUv).rgb;

                // Optional Pro Mode Sharpness (unsharp mask before grading)
                if (uProEnabled > 0.5 && abs(uProSharpness) > 0.02) {
                    vec2 sStep = max(uTexelSize, vec2(0.0015));
                    vec3 blur = (
                        sampleSource(vViewUv + vec2(sStep.x, 0.0)) +
                        sampleSource(vViewUv - vec2(sStep.x, 0.0)) +
                        sampleSource(vViewUv + vec2(0.0, sStep.y)) +
                        sampleSource(vViewUv - vec2(0.0, sStep.y))
                    ) * 0.25;
                    color = clamp(color + (color - blur) * (uProSharpness * 1.15), 0.0, 1.0);
                }

                // Optional creative sampling: Double Vision ghosting / VHS chromatic offset (UV units)
                if (uDoubleVisionOffset > 0.0005) {
                    vec2 shift = vec2(uDoubleVisionOffset, uDoubleVisionOffset * 0.16);
                    vec3 ghostLeft = sampleSource(vViewUv - shift);
                    vec3 ghostRight = sampleSource(vViewUv + shift);
                    vec3 splitGhost = vec3(ghostLeft.r, color.g, ghostRight.b);
                    float ghostMix = clamp(0.18 + uDoubleVisionOffset * 18.0, 0.0, 0.65);
                    color = mix(color, splitGhost, ghostMix);
                }

                // 1. Exposure & White Balance (Warmth / Tint)
                float expMul = pow(2.0, clamp(uExposureBias, -3.0, 3.0));
                if (uDirectFlashFalloff > 0.001) {
                    vec2 flashUv = (vViewUv - 0.5) * 2.0;
                    float flashDist = length(flashUv);
                    float centerMask = 1.0 - smoothstep(0.06, 0.64, flashDist);
                    float flashScale = clamp(uDirectFlashFalloff / 0.75, 0.0, 1.35);
                    expMul *= pow(2.0, 0.20 * centerMask * flashScale);
                }
                color *= expMul;

                float effectiveWarmth = uWarmth + (uProEnabled > 0.5 ? uProWbWarmth : 0.0);
                float effectiveTint = uTint + (uProEnabled > 0.5 ? uProTintShift : 0.0);
                color.r *= (1.0 + effectiveWarmth * 0.34);
                color.b *= (1.0 - effectiveWarmth * 0.34);
                color.g *= (1.0 - effectiveTint * 0.28);
                color.r *= (1.0 + effectiveTint * 0.10);
                color.b *= (1.0 + effectiveTint * 0.10);

                color = max(color, vec3(0.0));

                // 2. Tone Curve (Lifted Blacks + Contrast + Creamy Polaroid Highlight Roll-off)
                float lift = clamp(uLiftedBlacks, 0.0, 1.0) * 0.72;
                color = clamp(color, 0.0, 1.55);
                vec3 rolled = color / (1.0 + max(color - 0.80, vec3(0.0)) * 0.52);
                color = mix(vec3(lift), vec3(1.0), clamp(rolled, 0.0, 1.0));
                color = (color - 0.5) * max(uContrast, 0.1) + 0.5;
                color = clamp(color, 0.0, 1.0);

                // Creamy warm highlight sheen & gentle vintage shadow warmth
                if (uIsMonochrome < 0.5) {
                    float hiMask = smoothstep(0.55, 0.98, luminance(color));
                    float warmAmount = clamp(max(uWarmth, 0.0) * 0.55 + uLiftedBlacks * 0.35, 0.0, 0.22);
                    color += vec3(0.09, 0.055, -0.045) * hiMask * warmAmount;
                    float shMask = 1.0 - smoothstep(0.0, 0.38, luminance(color));
                    color += vec3(0.025, 0.015, 0.03) * shMask * clamp(uLiftedBlacks * 1.4, 0.0, 0.25);
                    color = clamp(color, 0.0, 1.0);
                }

                // 3. Color / Saturation / Monochrome
                float luma = luminance(color);
                if (uIsMonochrome > 0.5) {
                    vec3 mono = vec3(luma);
                    mono.r *= (1.0 + uWarmth * 0.32);
                    mono.g *= (1.0 + uWarmth * 0.08 - uTint * 0.10);
                    mono.b *= (1.0 - uWarmth * 0.36);
                    color = mix(mono, color, clamp(uSaturation, 0.0, 0.35));
                    color = clamp(color, 0.0, 1.0);
                } else {
                    color = mix(vec3(luma), color, max(uSaturation, 0.0));
                    color = clamp(color, 0.0, 1.0);
                }

                // 3b. Pro Mode Independent Color Profiles, Fine Contrast/Saturation, & 3D .cube LUT
                if (uProEnabled > 0.5) {
                    // Color Profile: Flat/Log (1.0) or Monochrome (2.0)
                    if (uProColorProfile > 0.5 && uProColorProfile < 1.5) {
                        // Gentle Log-like curve lifting shadows and compressing highlights
                        vec3 logTone = log2(1.0 + color * 7.0) / 3.0;
                        color = mix(color, mix(vec3(0.08), vec3(0.92), logTone), 0.72);
                        float flatLuma = luminance(color);
                        color = mix(vec3(flatLuma), color, 0.72);
                    } else if (uProColorProfile >= 1.5) {
                        float proMono = luminance(color);
                        color = vec3(proMono);
                    }

                    // Pro Contrast & Saturation adjustments
                    if (abs(uProContrast) > 0.01) {
                        float cFactor = 1.0 + uProContrast * 0.55;
                        color = clamp((color - 0.5) * cFactor + 0.5, 0.0, 1.0);
                    }
                    if (abs(uProSaturation) > 0.01 && uProColorProfile < 1.5) {
                        float sLuma = luminance(color);
                        color = clamp(mix(vec3(sLuma), color, max(1.0 + uProSaturation * 0.85, 0.0)), 0.0, 1.0);
                    }
                }

                // 3c. Custom 3D .cube LUT lookup (from Pro Mode or imported FilmPack .cube)
                if (uLutEnabled > 0.5 && uLutSize >= 2.0) {
                    color = sampleCubeLut(color, uLutSize);
                }

                // 4a. Halation (warm red-amber glow bleeding softly from bright highlights)
                if (uHalation > 0.005) {
                    vec2 stepUv = max(uTexelSize, vec2(0.003)) * (3.0 + uHalation * 9.0);
                    vec3 h1 = sampleSource(vViewUv + vec2(stepUv.x, 0.0));
                    vec3 h2 = sampleSource(vViewUv - vec2(stepUv.x, 0.0));
                    vec3 h3 = sampleSource(vViewUv + vec2(0.0, stepUv.y));
                    vec3 h4 = sampleSource(vViewUv - vec2(0.0, stepUv.y));
                    vec3 h5 = sampleSource(vViewUv + vec2(stepUv.x, stepUv.y) * 0.707);
                    vec3 h6 = sampleSource(vViewUv - vec2(stepUv.x, stepUv.y) * 0.707);
                    vec3 avgNeighborhood = (h1 + h2 + h3 + h4 + h5 + h6) / 6.0;
                    float brightMask = smoothstep(0.60, 0.95, luminance(avgNeighborhood));
                    vec3 halationTint = (uIsMonochrome > 0.5) ? vec3(0.95) : vec3(1.0, 0.36, 0.14);
                    color += halationTint * brightMask * uHalation * 1.28;
                }

                // 4b. Organic Multi-Scale Film Grain (strongest in midtones & soft shadows)
                if (uGrainIntensity > 0.005) {
                    vec2 timeJitter = vec2(fract(uTime * 13.37) * 97.0, fract(uTime * 7.13) * 53.0);
                    float fine = (hash12(floor(vViewUv * 540.0) + timeJitter) - 0.5) * 2.0;
                    float clump = (hash12(floor(vViewUv * 240.0) + timeJitter * 0.5) - 0.5) * 2.0;
                    float organicNoise = fine * 0.65 + clump * 0.35;
                    float midtoneWeight = 1.0 - abs(luminance(color) - 0.48) * 1.05;
                    color += vec3(organicNoise * uGrainIntensity * 0.25 * clamp(midtoneWeight, 0.28, 1.0));
                }

                // 4c. Optical Vignette
                if (uVignette > 0.005) {
                    vec2 centered = (vViewUv - 0.5) * 2.0;
                    float dist = length(centered);
                    float vigMask = smoothstep(0.50, 1.44, dist);
                    color *= (1.0 - vigMask * clamp(uVignette, 0.0, 1.0) * 0.94);
                }

                // 4d. Direct Flash Inverse-Radial Fall-off & Center Specular Highlight Bloom
                if (uDirectFlashFalloff > 0.001) {
                    float falloffStrength = clamp(uDirectFlashFalloff, 0.0, 1.0);
                    vec2 flashCoord = (vViewUv - 0.5) * 2.0;
                    float flashR = length(flashCoord);

                    float centerMask = 1.0 - smoothstep(0.08, 0.62, flashR);
                    float specMask = smoothstep(0.56, 0.96, luminance(color)) * centerMask;
                    color += vec3(0.10, 0.094, 0.084) * specMask * falloffStrength;

                    float radialExcess = max(flashR - 0.14, 0.0) * 1.48;
                    float invRadial = 1.0 / (1.0 + pow(radialExcess, 2.2) * falloffStrength * 2.35);
                    float falloffCurve = mix(1.0, invRadial, smoothstep(0.16, 0.96, flashR));
                    color *= falloffCurve;
                }

                // 5. Optional Creative Effects: VHS Scanlines
                if (uVhsScanlines > 0.005) {
                    float scanWave = sin(vViewUv.y * 540.0 + uTime * 2.5) * 0.5 + 0.5;
                    float lineDarken = mix(1.0, 0.72 + 0.28 * scanWave, clamp(uVhsScanlines, 0.0, 1.0));
                    float bandNoise = (hash12(vec2(floor(vViewUv.y * 120.0), floor(uTime * 8.0))) - 0.5) * 0.07 * uVhsScanlines;
                    color = color * lineDarken + vec3(bandNoise);
                }

                color = clamp(color, 0.0, 1.0);
                $liveAssistsBlock
                gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
            }
        """.trimIndent()
    }

    val FRAGMENT_SHADER_OES: String = buildFragmentShader(isExternalOes = true)
    val FRAGMENT_SHADER_2D: String = buildFragmentShader(isExternalOes = false)
}
