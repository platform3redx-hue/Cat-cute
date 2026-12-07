package com.example.render3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Mesh(
    vertices: FloatArray, // interleaved: x, y, z, nx, ny, nz
    indices: ShortArray,
) {
    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(vertices)
        .apply { position(0) }

    private val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
        .order(ByteOrder.nativeOrder())
        .asShortBuffer()
        .put(indices)
        .apply { position(0) }

    val indexCount: Int = indices.size

    fun draw(posHandle: Int, normHandle: Int) {
        val stride = 6 * 4
        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)

        vertexBuffer.position(3)
        GLES20.glEnableVertexAttribArray(normHandle)
        GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)

        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, indexBuffer)
    }
}

object MeshPrimitives {

    fun createSphere(stacks: Int = 18, slices: Int = 24): Mesh {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()

        for (i in 0..stacks) {
            val v = i.toFloat() / stacks
            val phi = v * PI.toFloat()
            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val theta = u * 2f * PI.toFloat()

                val x = cos(theta) * sin(phi)
                val y = cos(phi)
                val z = sin(theta) * sin(phi)

                verts.add(x); verts.add(y); verts.add(z)
                verts.add(x); verts.add(y); verts.add(z)
            }
        }

        val ring = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * ring + j).toShort()
                val b = ((i + 1) * ring + j).toShort()
                val c = ((i + 1) * ring + j + 1).toShort()
                val d = (i * ring + j + 1).toShort()
                idx.add(a); idx.add(b); idx.add(d)
                idx.add(b); idx.add(c); idx.add(d)
            }
        }
        return Mesh(verts.toFloatArray(), idx.toShortArray())
    }

    fun createCylinder(slices: Int = 20, topRadius: Float = 1f, bottomRadius: Float = 1f): Mesh {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()

        // Side wall
        for (i in 0..1) {
            val y = if (i == 0) -0.5f else 0.5f
            val r = if (i == 0) bottomRadius else topRadius
            for (j in 0..slices) {
                val theta = (j.toFloat() / slices) * 2f * PI.toFloat()
                val cx = cos(theta)
                val cz = sin(theta)
                verts.add(cx * r); verts.add(y); verts.add(cz * r)
                verts.add(cx); verts.add(0.15f); verts.add(cz)
            }
        }
        val ring = slices + 1
        for (j in 0 until slices) {
            val a = j.toShort()
            val b = (ring + j).toShort()
            val c = (ring + j + 1).toShort()
            val d = (j + 1).toShort()
            idx.add(a); idx.add(b); idx.add(d)
            idx.add(b); idx.add(c); idx.add(d)
        }

        // Top & bottom caps
        val topCenterIdx = (verts.size / 6).toShort()
        verts.add(0f); verts.add(0.5f); verts.add(0f)
        verts.add(0f); verts.add(1f); verts.add(0f)
        for (j in 0..slices) {
            val theta = (j.toFloat() / slices) * 2f * PI.toFloat()
            verts.add(cos(theta) * topRadius); verts.add(0.5f); verts.add(sin(theta) * topRadius)
            verts.add(0f); verts.add(1f); verts.add(0f)
        }
        for (j in 0 until slices) {
            idx.add(topCenterIdx)
            idx.add((topCenterIdx + 1 + j + 1).toShort())
            idx.add((topCenterIdx + 1 + j).toShort())
        }

        val botCenterIdx = (verts.size / 6).toShort()
        verts.add(0f); verts.add(-0.5f); verts.add(0f)
        verts.add(0f); verts.add(-1f); verts.add(0f)
        for (j in 0..slices) {
            val theta = (j.toFloat() / slices) * 2f * PI.toFloat()
            verts.add(cos(theta) * bottomRadius); verts.add(-0.5f); verts.add(sin(theta) * bottomRadius)
            verts.add(0f); verts.add(-1f); verts.add(0f)
        }
        for (j in 0 until slices) {
            idx.add(botCenterIdx)
            idx.add((botCenterIdx + 1 + j).toShort())
            idx.add((botCenterIdx + 1 + j + 1).toShort())
        }

        return Mesh(verts.toFloatArray(), idx.toShortArray())
    }

    fun createCone(slices: Int = 20): Mesh = createCylinder(slices = slices, topRadius = 0.04f, bottomRadius = 1f)

    fun createTorus(majorSegs: Int = 24, minorSegs: Int = 12, minorRadius: Float = 0.22f): Mesh {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        for (i in 0..majorSegs) {
            val u = (i.toFloat() / majorSegs) * 2f * PI.toFloat()
            val cu = cos(u)
            val su = sin(u)
            for (j in 0..minorSegs) {
                val v = (j.toFloat() / minorSegs) * 2f * PI.toFloat()
                val cv = cos(v)
                val sv = sin(v)
                val x = (1f + minorRadius * cv) * cu
                val y = minorRadius * sv
                val z = (1f + minorRadius * cv) * su
                val nx = cv * cu
                val ny = sv
                val nz = cv * su
                verts.add(x); verts.add(y); verts.add(z)
                verts.add(nx); verts.add(ny); verts.add(nz)
            }
        }
        val ring = minorSegs + 1
        for (i in 0 until majorSegs) {
            for (j in 0 until minorSegs) {
                val a = (i * ring + j).toShort()
                val b = ((i + 1) * ring + j).toShort()
                val c = ((i + 1) * ring + j + 1).toShort()
                val d = (i * ring + j + 1).toShort()
                idx.add(a); idx.add(b); idx.add(d)
                idx.add(b); idx.add(c); idx.add(d)
            }
        }
        return Mesh(verts.toFloatArray(), idx.toShortArray())
    }

    fun createBox(): Mesh {
        val p = 0.5f
        val verts = floatArrayOf(
            // Front (+Z)
            -p, -p, p, 0f, 0f, 1f,
            p, -p, p, 0f, 0f, 1f,
            p, p, p, 0f, 0f, 1f,
            -p, p, p, 0f, 0f, 1f,
            // Back (-Z)
            p, -p, -p, 0f, 0f, -1f,
            -p, -p, -p, 0f, 0f, -1f,
            -p, p, -p, 0f, 0f, -1f,
            p, p, -p, 0f, 0f, -1f,
            // Top (+Y)
            -p, p, p, 0f, 1f, 0f,
            p, p, p, 0f, 1f, 0f,
            p, p, -p, 0f, 1f, 0f,
            -p, p, -p, 0f, 1f, 0f,
            // Bottom (-Y)
            -p, -p, -p, 0f, -1f, 0f,
            p, -p, -p, 0f, -1f, 0f,
            p, -p, p, 0f, -1f, 0f,
            -p, -p, p, 0f, -1f, 0f,
            // Right (+X)
            p, -p, p, 1f, 0f, 0f,
            p, -p, -p, 1f, 0f, 0f,
            p, p, -p, 1f, 0f, 0f,
            p, p, p, 1f, 0f, 0f,
            // Left (-X)
            -p, -p, -p, -1f, 0f, 0f,
            -p, -p, p, -1f, 0f, 0f,
            -p, p, p, -1f, 0f, 0f,
            -p, p, -p, -1f, 0f, 0f,
        )
        val idx = ShortArray(36)
        for (f in 0 until 6) {
            val base = (f * 4).toShort()
            val o = f * 6
            idx[o] = base
            idx[o + 1] = (base + 1).toShort()
            idx[o + 2] = (base + 2).toShort()
            idx[o + 3] = base
            idx[o + 4] = (base + 2).toShort()
            idx[o + 5] = (base + 3).toShort()
        }
        return Mesh(verts, idx)
    }
}
