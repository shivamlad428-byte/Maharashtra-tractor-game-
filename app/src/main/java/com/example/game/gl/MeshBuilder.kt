package com.example.game.gl

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex buffer: position(3) + normal(3) + color(4) = 10 floats / vertex.
 */
class GlMesh(
    data: FloatArray,
    val vertexCount: Int,
    val drawMode: Int = GLES20.GL_TRIANGLES,
) {
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }

    var vboId: Int = 0
        private set

    fun uploadToGpu() {
        if (vboId != 0) return
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vboId = ids[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, buffer.capacity() * 4, buffer, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun draw(aPos: Int, aNorm: Int, aColor: Int) {
        if (vertexCount <= 0) return
        if (vboId == 0) uploadToGpu()
        val stride = 10 * 4
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        if (aNorm >= 0) {
            GLES20.glEnableVertexAttribArray(aNorm)
            GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
        }
        if (aColor >= 0) {
            GLES20.glEnableVertexAttribArray(aColor)
            GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, stride, 6 * 4)
        }
        GLES20.glDrawArrays(drawMode, 0, vertexCount)
        GLES20.glDisableVertexAttribArray(aPos)
        if (aNorm >= 0) GLES20.glDisableVertexAttribArray(aNorm)
        if (aColor >= 0) GLES20.glDisableVertexAttribArray(aColor)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun release() {
        if (vboId != 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
            vboId = 0
        }
    }
}

class MeshBuilder(initialFloats: Int = 4096) {
    private var data = FloatArray(initialFloats)
    private var size = 0

    private fun ensure(extra: Int) {
        if (size + extra > data.size) {
            val next = FloatArray(maxOf(data.size * 2, size + extra + 1024))
            System.arraycopy(data, 0, next, 0, size)
            data = next
        }
    }

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
    ) {
        ensure(10)
        data[size++] = x
        data[size++] = y
        data[size++] = z
        data[size++] = nx
        data[size++] = ny
        data[size++] = nz
        data[size++] = r
        data[size++] = g
        data[size++] = b
        data[size++] = a
    }

    fun addTri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
    ) {
        val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
        val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
        addVertex(x1, y1, z1, nx, ny, nz, r, g, b, a)
        addVertex(x2, y2, z2, nx, ny, nz, r, g, b, a)
        addVertex(x3, y3, z3, nx, ny, nz, r, g, b, a)
    }

    fun addQuad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
    ) {
        addTri(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a)
        addTri(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b, a)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        topBrighten: Float = 1.07f,
        bottomDarken: Float = 0.72f,
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // +Z front
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a)
        // -Z back
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r * 0.94f, g * 0.94f, b * 0.94f, a)
        // +X right
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r * 0.9f, g * 0.9f, b * 0.9f, a)
        // -X left
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r * 0.88f, g * 0.88f, b * 0.88f, a)
        // +Y top
        addQuad(
            x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0,
            (r * topBrighten).coerceAtMost(1f),
            (g * topBrighten).coerceAtMost(1f),
            (b * topBrighten).coerceAtMost(1f),
            a,
        )
        // -Y bottom
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * bottomDarken, g * bottomDarken, b * bottomDarken, a)
    }

    /**
     * Vertical cylinder along Y axis.
     */
    fun addCylinderY(
        cx: Float, y0: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
        capTop: Boolean = true, capBottom: Boolean = false,
    ) {
        val y1 = y0 + height
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val bx0 = cx + c0 * radiusBottom; val bz0 = cz + s0 * radiusBottom
            val bx1 = cx + c1 * radiusBottom; val bz1 = cz + s1 * radiusBottom
            val tx0 = cx + c0 * radiusTop; val tz0 = cz + s0 * radiusTop
            val tx1 = cx + c1 * radiusTop; val tz1 = cz + s1 * radiusTop
            addVertex(bx0, y0, bz0, c0, 0f, s0, r, g, b, a)
            addVertex(bx1, y0, bz1, c1, 0f, s1, r, g, b, a)
            addVertex(tx1, y1, tz1, c1, 0f, s1, r, g, b, a)
            addVertex(bx0, y0, bz0, c0, 0f, s0, r, g, b, a)
            addVertex(tx1, y1, tz1, c1, 0f, s1, r, g, b, a)
            addVertex(tx0, y1, tz0, c0, 0f, s0, r, g, b, a)
            if (capTop && radiusTop > 0.001f) {
                addVertex(cx, y1, cz, 0f, 1f, 0f, r * 1.05f, g * 1.05f, b * 1.05f, a)
                addVertex(tx1, y1, tz1, 0f, 1f, 0f, r * 1.05f, g * 1.05f, b * 1.05f, a)
                addVertex(tx0, y1, tz0, 0f, 1f, 0f, r * 1.05f, g * 1.05f, b * 1.05f, a)
            }
            if (capBottom && radiusBottom > 0.001f) {
                addVertex(cx, y0, cz, 0f, -1f, 0f, r * 0.7f, g * 0.7f, b * 0.7f, a)
                addVertex(bx0, y0, bz0, 0f, -1f, 0f, r * 0.7f, g * 0.7f, b * 0.7f, a)
                addVertex(bx1, y0, bz1, 0f, -1f, 0f, r * 0.7f, g * 0.7f, b * 0.7f, a)
            }
        }
    }

    /**
     * Horizontal cylinder along X axis (great for tractor wheels, axles, exhaust elbows).
     */
    fun addCylinderX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float,
        segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
        capColorR: Float = r, capColorG: Float = g, capColorB: Float = b,
        withTread: Boolean = false,
    ) {
        val x0 = cx - width * 0.5f
        val x1 = cx + width * 0.5f
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val shade = if (withTread && i % 2 == 0) 0.78f else 1.0f
            val rr = r * shade; val gg = g * shade; val bb = b * shade
            val y0 = cy + c0 * radius; val z0 = cz + s0 * radius
            val y1 = cy + c1 * radius; val z1 = cz + s1 * radius
            addVertex(x0, y0, z0, 0f, c0, s0, rr, gg, bb, a)
            addVertex(x0, y1, z1, 0f, c1, s1, rr, gg, bb, a)
            addVertex(x1, y1, z1, 0f, c1, s1, rr, gg, bb, a)
            addVertex(x0, y0, z0, 0f, c0, s0, rr, gg, bb, a)
            addVertex(x1, y1, z1, 0f, c1, s1, rr, gg, bb, a)
            addVertex(x1, y0, z0, 0f, c0, s0, rr, gg, bb, a)
            // Outer X+ cap
            addVertex(x1, cy, cz, 1f, 0f, 0f, capColorR, capColorG, capColorB, a)
            addVertex(x1, y0, z0, 1f, 0f, 0f, capColorR, capColorG, capColorB, a)
            addVertex(x1, y1, z1, 1f, 0f, 0f, capColorR, capColorG, capColorB, a)
            // Inner X- cap
            addVertex(x0, cy, cz, -1f, 0f, 0f, capColorR * 0.85f, capColorG * 0.85f, capColorB * 0.85f, a)
            addVertex(x0, y1, z1, -1f, 0f, 0f, capColorR * 0.85f, capColorG * 0.85f, capColorB * 0.85f, a)
            addVertex(x0, y0, z0, -1f, 0f, 0f, capColorR * 0.85f, capColorG * 0.85f, capColorB * 0.85f, a)
        }
    }

    /**
     * Slanted triangular roof prism (great for Indian village terracotta houses).
     */
    fun addGableRoof(
        cx: Float, yBase: Float, cz: Float,
        widthX: Float, depthZ: Float, ridgeHeight: Float,
        r: Float, g: Float, b: Float,
    ) {
        val hx = widthX * 0.5f; val hz = depthZ * 0.5f
        val yTop = yBase + ridgeHeight
        // Left slope
        addQuad(cx - hx, yBase, cz - hz, cx - hx, yBase, cz + hz, cx, yTop, cz + hz, cx, yTop, cz - hz, r, g, b)
        // Right slope
        addQuad(cx + hx, yBase, cz + hz, cx + hx, yBase, cz - hz, cx, yTop, cz - hz, cx, yTop, cz + hz, r * 0.92f, g * 0.92f, b * 0.92f)
        // Front gable
        addTri(cx - hx, yBase, cz + hz, cx + hx, yBase, cz + hz, cx, yTop, cz + hz, r * 0.78f, g * 0.78f, b * 0.78f)
        // Back gable
        addTri(cx + hx, yBase, cz - hz, cx - hx, yBase, cz - hz, cx, yTop, cz - hz, r * 0.74f, g * 0.74f, b * 0.74f)
    }

    fun addPyramid(
        cx: Float, yBase: Float, cz: Float,
        baseSize: Float, height: Float,
        r: Float, g: Float, b: Float,
    ) {
        val h = baseSize * 0.5f
        val yTop = yBase + height
        addTri(cx - h, yBase, cz + h, cx + h, yBase, cz + h, cx, yTop, cz, r, g, b)
        addTri(cx + h, yBase, cz + h, cx + h, yBase, cz - h, cx, yTop, cz, r * 0.9f, g * 0.9f, b * 0.9f)
        addTri(cx + h, yBase, cz - h, cx - h, yBase, cz - h, cx, yTop, cz, r * 0.85f, g * 0.85f, b * 0.85f)
        addTri(cx - h, yBase, cz - h, cx - h, yBase, cz + h, cx, yTop, cz, r * 0.92f, g * 0.92f, b * 0.92f)
    }

    fun build(drawMode: Int = GLES20.GL_TRIANGLES): GlMesh {
        val out = FloatArray(size)
        System.arraycopy(data, 0, out, 0, size)
        return GlMesh(out, size / 10, drawMode)
    }
}
