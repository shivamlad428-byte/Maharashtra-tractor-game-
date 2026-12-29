package com.example.game.gl

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object GlMath {
    const val DEG2RAD = (PI / 180.0).toFloat()
    const val RAD2DEG = (180.0 / PI).toFloat()

    fun clamp(v: Float, min: Float, max: Float): Float = if (v < min) min else if (v > max) max else v

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun wrapAngleDeg(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }

    fun lerpAngleDeg(a: Float, b: Float, t: Float): Float = a + wrapAngleDeg(b - a) * t

    fun dist2D(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x2 - x1
        val dz = z2 - z1
        return sqrt(dx * dx + dz * dz)
    }

    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = clamp((x - edge0) / (edge1 - edge0), 0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun normalize3(out: FloatArray, x: Float, y: Float, z: Float) {
        val len = sqrt(x * x + y * y + z * z)
        if (len > 1e-6f) {
            out[0] = x / len
            out[1] = y / len
            out[2] = z / len
        } else {
            out[0] = 0f; out[1] = 1f; out[2] = 0f
        }
    }

    fun sinDeg(deg: Float): Float = sin(deg * DEG2RAD)
    fun cosDeg(deg: Float): Float = cos(deg * DEG2RAD)
}
