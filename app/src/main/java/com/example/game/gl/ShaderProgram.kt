package com.example.game.gl

import android.opengl.GLES20

class LitShaderProgram {
    val programId: Int
    val aPos: Int
    val aNorm: Int
    val aColor: Int
    val uMvp: Int
    val uModel: Int
    val uSunDir: Int
    val uSunColor: Int
    val uAmbientSky: Int
    val uAmbientGround: Int
    val uFogColor: Int
    val uFogDensity: Int
    val uCameraPos: Int
    val uSpecPower: Int
    val uHeadlightOn: Int
    val uHeadlightPos: Int
    val uHeadlightDir: Int
    val uWetness: Int

    init {
        programId = compileProgram(VERTEX_SRC, FRAGMENT_SRC)
        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aNorm = GLES20.glGetAttribLocation(programId, "aNorm")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uModel = GLES20.glGetUniformLocation(programId, "uModel")
        uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(programId, "uSunColor")
        uAmbientSky = GLES20.glGetUniformLocation(programId, "uAmbientSky")
        uAmbientGround = GLES20.glGetUniformLocation(programId, "uAmbientGround")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uSpecPower = GLES20.glGetUniformLocation(programId, "uSpecPower")
        uHeadlightOn = GLES20.glGetUniformLocation(programId, "uHeadlightOn")
        uHeadlightPos = GLES20.glGetUniformLocation(programId, "uHeadlightPos")
        uHeadlightDir = GLES20.glGetUniformLocation(programId, "uHeadlightDir")
        uWetness = GLES20.glGetUniformLocation(programId, "uWetness")
    }

    fun release() {
        GLES20.glDeleteProgram(programId)
    }

    companion object {
        private const val VERTEX_SRC = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec4 aColor;
            varying vec3 vWorldPos;
            varying vec3 vWorldNorm;
            varying vec4 vColor;
            void main() {
                vec4 world = uModel * vec4(aPos, 1.0);
                vWorldPos = world.xyz;
                vWorldNorm = normalize(mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNorm);
                vColor = aColor;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SRC = """
            precision mediump float;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uAmbientSky;
            uniform vec3 uAmbientGround;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uCameraPos;
            uniform float uSpecPower;
            uniform float uHeadlightOn;
            uniform vec3 uHeadlightPos;
            uniform vec3 uHeadlightDir;
            uniform float uWetness;
            varying vec3 vWorldPos;
            varying vec3 vWorldNorm;
            varying vec4 vColor;
            void main() {
                vec3 n = normalize(vWorldNorm);
                vec3 sunD = normalize(uSunDir);
                float ndl = max(dot(n, sunD), 0.0);
                float hemi = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 ambient = mix(uAmbientGround, uAmbientSky, hemi);

                vec3 viewDir = normalize(uCameraPos - vWorldPos);
                vec3 halfDir = normalize(sunD + viewDir);
                float specAmt = (uSpecPower > 0.0) ? pow(max(dot(n, halfDir), 0.0), mix(16.0, 48.0, uWetness)) * (uSpecPower + uWetness * 0.25) : 0.0;

                vec3 color = vColor.rgb * (ambient + uSunColor * ndl) + uSunColor * specAmt;

                // Dual tractor headlight beam illumination (real-time night driving cone)
                if (uHeadlightOn > 0.5) {
                    vec3 toFrag = vWorldPos - uHeadlightPos;
                    float dist = length(toFrag);
                    if (dist < 38.0 && dist > 0.3) {
                        vec3 fragDir = toFrag / dist;
                        float cone = dot(fragDir, normalize(uHeadlightDir));
                        float spot = smoothstep(0.68, 0.94, cone);
                        float atten = clamp(1.0 - dist / 38.0, 0.0, 1.0);
                        float lightNdl = max(dot(n, -fragDir), 0.25);
                        color += vColor.rgb * vec3(1.0, 0.90, 0.65) * spot * atten * atten * 2.2 * lightNdl;
                    }
                }

                // Exponential atmospheric perspective fog
                float camDist = length(uCameraPos - vWorldPos);
                float fog = clamp(1.0 - exp(-uFogDensity * uFogDensity * camDist * camDist), 0.0, 1.0);
                color = mix(color, uFogColor, fog);

                gl_FragColor = vec4(clamp(color, 0.0, 1.0), vColor.a);
            }
        """

        fun compileProgram(vertSrc: String, fragSrc: String): Int {
            val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
            val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
            val prog = GLES20.glCreateProgram()
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
            return prog
        }

        private fun compileShader(type: Int, src: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, src)
            GLES20.glCompileShader(shader)
            return shader
        }
    }
}

class SkyShaderProgram {
    val programId: Int
    val aPos: Int
    val uMvp: Int
    val uTopColor: Int
    val uHorizonColor: Int
    val uSunDir: Int
    val uSunColor: Int
    val uNightFactor: Int
    val uRainFactor: Int

    init {
        programId = LitShaderProgram.compileProgram(VERTEX_SRC, FRAGMENT_SRC)
        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uTopColor = GLES20.glGetUniformLocation(programId, "uTopColor")
        uHorizonColor = GLES20.glGetUniformLocation(programId, "uHorizonColor")
        uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(programId, "uSunColor")
        uNightFactor = GLES20.glGetUniformLocation(programId, "uNightFactor")
        uRainFactor = GLES20.glGetUniformLocation(programId, "uRainFactor")
    }

    fun release() {
        GLES20.glDeleteProgram(programId)
    }

    companion object {
        private const val VERTEX_SRC = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            varying vec3 vDir;
            void main() {
                vDir = normalize(aPos);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SRC = """
            precision mediump float;
            uniform vec3 uTopColor;
            uniform vec3 uHorizonColor;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform float uNightFactor;
            uniform float uRainFactor;
            varying vec3 vDir;
            void main() {
                vec3 d = normalize(vDir);
                float h = clamp(d.y, 0.0, 1.0);
                vec3 sky = mix(uHorizonColor, uTopColor, pow(h, 0.55));

                // Sun / Moon disc & warm atmospheric halo
                float sunDot = dot(d, normalize(uSunDir));
                float halo = pow(max(sunDot, 0.0), 10.0) * 0.45 * (1.0 - uRainFactor * 0.85);
                float disc = smoothstep(0.9965, 0.9988, sunDot) * (1.0 - uRainFactor * 0.9);
                sky += uSunColor * (halo + disc * 1.3);

                // Subtle starfield at night
                if (uNightFactor > 0.2 && d.y > 0.08 && uRainFactor < 0.7) {
                    float starHash = fract(sin(dot(floor(d.xz / (d.y + 0.1) * 48.0), vec2(12.9898, 78.233))) * 43758.5453);
                    if (starHash > 0.992) {
                        float twinkle = (starHash - 0.992) * 125.0;
                        sky += vec3(0.85, 0.90, 1.0) * twinkle * uNightFactor * (1.0 - uRainFactor);
                    }
                }

                // Soft drifting cloud bands
                if (d.y > 0.04) {
                    vec2 uv = d.xz / (d.y + 0.25);
                    float c = sin(uv.x * 2.1 + 1.3) * cos(uv.y * 1.7 - 0.5) * 0.5 + 0.5;
                    float cloudAmt = smoothstep(0.55, 0.92, c) * smoothstep(0.04, 0.25, d.y);
                    vec3 cloudCol = mix(vec3(0.96, 0.94, 0.90), vec3(0.28, 0.31, 0.36), max(uNightFactor * 0.8, uRainFactor * 0.75));
                    sky = mix(sky, cloudCol, cloudAmt * (0.28 + uRainFactor * 0.35));
                }

                gl_FragColor = vec4(clamp(sky, 0.0, 1.0), 1.0);
            }
        """
    }
}

class ParticleShaderProgram {
    val programId: Int
    val aPos: Int
    val aColor: Int
    val uMvp: Int

    init {
        programId = LitShaderProgram.compileProgram(VERTEX_SRC, FRAGMENT_SRC)
        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
    }

    fun release() {
        GLES20.glDeleteProgram(programId)
    }

    companion object {
        private const val VERTEX_SRC = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute vec4 aColor;
            varying vec4 vColor;
            void main() {
                vColor = aColor;
                gl_Position = uMvp * vec4(aPos, 1.0);
                gl_PointSize = 9.0;
            }
        """

        private const val FRAGMENT_SRC = """
            precision mediump float;
            varying vec4 vColor;
            void main() {
                gl_FragColor = vColor;
            }
        """
    }
}
