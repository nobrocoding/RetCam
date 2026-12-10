package com.example.graphics

/**
 * Shared GLSL ES 2.0 vertex and fragment shaders implementing RetCam's fixed instant-film pipeline:
 * 1. Exposure & White Balance (warmth / tint)
 * 2. Tone Curve (lifted blacks & contrast)
 * 3. Color / Saturation / Monochrome
 * 4. Film Grain, Highlight Halation & Optical Vignette
 * 5. Optional Creative Effects (Double Vision & VHS Scanlines)
 *
 * The same grading pipeline runs both on the live CameraX OES viewfinder ([FRAGMENT_SHADER_OES])
 * and on high-resolution still captures ([FRAGMENT_SHADER_2D]).
 */
object FilmShaderSource {

    const val VERTEX_SHADER = """
        attribute vec4 aPosition;
        attribute vec2 aTexCoord;
        uniform mat4 uTexMatrix;
        uniform vec2 uCropScale;
        varying vec2 vViewUv;
        varying vec2 vSampleUv;

        void main() {
            gl_Position = aPosition;
            vViewUv = aTexCoord;
            vec2 cropped = (aTexCoord - 0.5) * uCropScale + 0.5;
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

        return """
            $header

            varying vec2 vViewUv;
            varying vec2 vSampleUv;

            uniform mat4 uTexMatrix;
            uniform vec2 uCropScale;
            uniform vec2 uTexelSize;
            uniform float uTime;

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

            vec2 mapViewToSample(vec2 viewUv) {
                vec2 clampedView = clamp(viewUv, vec2(0.0), vec2(1.0));
                vec2 cropped = (clampedView - 0.5) * uCropScale + 0.5;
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

            void main() {
                // Base sample
                vec3 color = texture2D(uTexture, vSampleUv).rgb;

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

                color.r *= (1.0 + uWarmth * 0.34);
                color.b *= (1.0 - uWarmth * 0.34);
                color.g *= (1.0 - uTint * 0.28);
                color.r *= (1.0 + uTint * 0.10);
                color.b *= (1.0 + uTint * 0.10);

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

                // 3. Color / Saturation / Monochrome (with warm vintage silver-gelatin toning)
                float luma = luminance(color);
                if (uIsMonochrome > 0.5) {
                    vec3 mono = vec3(luma);
                    // Apply sepia/warm toning when warmth > 0 (e.g. Ilford Vintage Tone)
                    mono.r *= (1.0 + uWarmth * 0.32);
                    mono.g *= (1.0 + uWarmth * 0.08 - uTint * 0.10);
                    mono.b *= (1.0 - uWarmth * 0.36);
                    color = mix(mono, color, clamp(uSaturation, 0.0, 0.35));
                    color = clamp(color, 0.0, 1.0);
                } else {
                    color = mix(vec3(luma), color, max(uSaturation, 0.0));
                    color = clamp(color, 0.0, 1.0);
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

                    // Subtle glossy highlight bloom across the flash-lit center subject
                    float centerMask = 1.0 - smoothstep(0.08, 0.62, flashR);
                    float specMask = smoothstep(0.56, 0.96, luminance(color)) * centerMask;
                    color += vec3(0.10, 0.094, 0.084) * specMask * falloffStrength;

                    // Aggressive inverse-radial darkening of outer background and frame edges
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

                gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
            }
        """.trimIndent()
    }

    val FRAGMENT_SHADER_OES: String = buildFragmentShader(isExternalOes = true)
    val FRAGMENT_SHADER_2D: String = buildFragmentShader(isExternalOes = false)
}
