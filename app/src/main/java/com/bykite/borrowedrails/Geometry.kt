package com.bykite.borrowedrails

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.withSign

data class V(val x: Double, val y: Double, val z: Double) {
    operator fun plus(v: V) = V(x + v.x, y + v.y, z + v.z)
    operator fun minus(v: V) = V(x - v.x, y - v.y, z - v.z)
    operator fun times(k: Double) = V(x * k, y * k, z * k)
    fun length(): Double = hypot(hypot(x, y), z)
}

data class Pose(val x: Double, val y: Double, val depth: Double, val roll: Double)

data class Fit(val a: V, val b: V, val errorA: Double, val errorB: Double, val accepted: Boolean) {
    val center: V get() = a * 0.5 + b * 0.5
    val span: Double get() = (b - a).length()
}

object Geometry {
    fun fit(
        p: Pose, size: Double, a: V, b: V, tolerance: Double,
        eye: V = V(0.0, 0.0, 45.0)
    ): Fit? {
        if (!size.isFinite() || size <= 0.0 || !tolerance.isFinite() || tolerance < 0.0) return null
        if (p.depth <= 0.0 || p.depth >= 45.0 || eye.z <= 45.0 - p.depth) return null
        // Subtract the reference eye position first to preserve precision at short depths.
        val gap = (eye.z - 45.0) + p.depth
        val scale = eye.z / gap
        val angle = Math.toRadians(p.roll % 360.0)
        val dx = cos(angle)
        val dy = sin(angle)
        fun project(offset: Double) = V(
            eye.x + (p.x + offset * dx - eye.x) * scale,
            eye.y + (p.y + offset * dy - eye.y) * scale,
            0.0
        )

        val left = project(-size / 2)
        val right = project(size / 2)
        val errorA = (left - a).length()
        val errorB = (right - b).length()
        if (!errorA.isFinite() || !errorB.isFinite()) return null
        val span = (right - left).length()
        if (!span.isFinite() || span == 0.0) return null
        return Fit(left, right, errorA, errorB, errorA <= tolerance && errorB <= tolerance)
    }

    private const val HALF = 6.0
    private const val K = PI / HALF
    private const val STEPS = 1024
    private const val DX = HALF / STEPS
    private fun slope(x: Double) = K * sin(K * x)

    // Integrate ds/dx on the positive half; the other half is its mirror.
    private val arc = DoubleArray(STEPS + 1).apply {
        var previous = 1.0
        for (i in 1..STEPS) {
            val speed = hypot(1.0, slope(i * DX))
            this[i] = this[i - 1] + (previous + speed) * DX / 2
            previous = speed
        }
    }

    private fun curveX(s: Double): Double {
        val distance = abs(s)
        val index = arc.binarySearch(distance)
        if (index >= 0) return (index * DX).withSign(s)
        val lo = -index - 2
        val fraction = (distance - arc[lo]) / (arc[lo + 1] - arc[lo])
        return ((lo + fraction) * DX).withSign(s)
    }

    fun track(s: Double, curved: Boolean): V {
        if (!curved || !s.isFinite()) return V(s, 0.0, 0.0)
        if (abs(s) >= arc.last()) return V((HALF + (abs(s) - arc.last())).withSign(s), 0.0, 0.0)
        val x = curveX(s)
        return V(x, 0.0, -(1.0 + cos(K * x)))
    }

    fun heading(s: Double, curved: Boolean): Double {
        if (!curved || !s.isFinite() || abs(s) >= arc.last()) return 0.0
        return Math.toDegrees(atan(-slope(curveX(s))))
    }
}
