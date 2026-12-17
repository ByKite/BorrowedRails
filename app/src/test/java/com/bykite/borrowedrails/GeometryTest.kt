package com.bykite.borrowedrails

import kotlin.math.atan2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometryTest {
    private val pose = Pose(0.0, 0.0, 0.45, 0.0)
    private val a = V(-7.5, 0.0, 0.0)
    private val b = V(7.5, 0.0, 0.0)
    private val eps = 1e-9

    private fun assertPoint(expected: V, actual: V, delta: Double = eps) {
        assertEquals(expected.x, actual.x, delta)
        assertEquals(expected.y, actual.y, delta)
        assertEquals(expected.z, actual.z, delta)
    }

    @Test fun rulerFitsDifferentGapsAt45And60Centimeters() {
        val near = Geometry.fit(pose, 0.15, a, b, 0.0)!!
        assertTrue(near.accepted)
        assertEquals(15.0, near.span, eps)
        val far = pose.copy(depth = 0.60)
        val short = Geometry.fit(far, 0.15, a * 0.75, b * 0.75, eps)!!
        assertTrue(short.accepted)
        assertEquals(11.25, short.span, eps)
        assertFalse(Geometry.fit(far, 0.15, a, b, 0.1)!!.accepted)
    }

    @Test fun movingEyeChangesBothCenterAndMagnification() {
        // Eye at z=46, ruler at z=44: magnification is 23.
        val eye = V(0.1, -0.2, 46.0)
        val p = Pose(0.2, 0.0, 1.0, 0.0)
        val fit = Geometry.fit(p, 0.2, V(0.1, 4.4, 0.0), V(4.7, 4.4, 0.0), eps, eye)!!
        assertTrue(fit.accepted)
        assertPoint(V(2.4, 4.4, 0.0), fit.center)
        assertEquals(4.6, fit.span, eps)
    }

    @Test fun binocularParallaxShiftsBothEndsEqually() {
        val left = Geometry.fit(pose, 0.15, a, b, 0.1, V(-0.032, 0.0, 45.0))!!
        val right = Geometry.fit(pose, 0.15, a, b, 0.1, V(0.032, 0.0, 45.0))!!
        val shift = V(0.064 * 99.0, 0.0, 0.0)
        assertPoint(shift, left.a - right.a)
        assertPoint(shift, left.b - right.b)
        assertFalse(left.accepted)
        assertFalse(right.accepted)
    }

    @Test fun rollIsCounterclockwiseAndEndpointsStayOrdered() {
        val p = Pose(0.01, -0.02, 0.45, 90.0)
        val bottom = V(1.0, -9.5, 0.0)
        val top = V(1.0, 5.5, 0.0)
        assertTrue(Geometry.fit(p, 0.15, bottom, top, eps)!!.accepted)
        assertFalse(Geometry.fit(p.copy(roll = -90.0), 0.15, bottom, top, eps)!!.accepted)
    }

    @Test fun eachEndMustBeWithinInclusiveThreeDimensionalTolerance() {
        val offset = V(0.0, 3.0, 4.0)
        val one = Geometry.fit(pose, 0.15, a, b + offset, 4.99)!!
        assertEquals(0.0, one.errorA, eps)
        assertEquals(5.0, one.errorB, eps)
        assertFalse(one.accepted)
        assertFalse(Geometry.fit(pose, 0.15, a + offset, b, 4.99)!!.accepted)
        assertTrue(Geometry.fit(pose, 0.15, a - offset, b + offset, 5.0)!!.accepted)
    }

    @Test fun invalidGeometryReturnsNull() {
        for (depth in listOf(-1.0, 0.0, 45.0, 46.0, Double.NaN)) {
            assertNull(Geometry.fit(pose.copy(depth = depth), 0.15, a, b, eps))
        }
        for (z in listOf(44.6, 44.5, 0.0, Double.POSITIVE_INFINITY)) {
            assertNull(Geometry.fit(pose.copy(depth = 0.4), 0.15, a, b, eps, V(0.0, 0.0, z)))
        }
        assertNull(Geometry.fit(pose, 0.0, a, b, eps))
        assertNull(Geometry.fit(pose, -0.15, a, b, eps))
        assertNull(Geometry.fit(pose, Double.MAX_VALUE, a, b, eps))
        assertNull(Geometry.fit(pose, 0.15, a, b, -0.1))
        assertNull(Geometry.fit(pose, 0.15, a, b, Double.POSITIVE_INFINITY))
        assertNull(Geometry.fit(pose, 0.15, a.copy(x = Double.NaN), b, eps))
        assertNull(Geometry.fit(pose.copy(roll = Double.NaN), 0.15, a, b, eps))
    }

    @Test fun straightTrackExtendsInBothDirections() {
        for (s in listOf(-1e6, -1.0, 0.0, 1.0, 1e6)) {
            assertPoint(V(s, 0.0, 0.0), Geometry.track(s, false))
            assertEquals(0.0, Geometry.heading(s, false), eps)
        }
    }

    @Test fun curveAndStraightExtensionsMeetAtBothSeams() {
        // Independent numerical integral of ds/dx from x=0 to x=6.
        val seam = 6.39219980158589
        assertPoint(V(0.0, 0.0, -2.0), Geometry.track(0.0, true))
        for (sign in listOf(-1.0, 1.0)) {
            assertPoint(V(sign * 3.0, 0.0, -1.0), Geometry.track(sign * seam / 2, true))
            assertPoint(V(sign * 6.0, 0.0, 0.0), Geometry.track(sign * seam, true))
            assertPoint(V(sign * 106.0, 0.0, 0.0), Geometry.track(sign * (seam + 100), true))
            assertEquals(0.0, Geometry.heading(sign * (seam + 100), true), eps)
            for (d in listOf(-1e-5, 1e-5)) {
                val s = sign * (seam + d)
                assertPoint(V(sign * (6.0 + d), 0.0, 0.0), Geometry.track(s, true))
                assertEquals(0.0, Geometry.heading(s, true), 0.0002)
            }
        }
    }

    @Test fun equalArcStepsKeepSpeedAndHeadingFollowsTangent() {
        val step = 0.01
        for (i in -800..800) {
            val s = i * step
            val chord = Geometry.track(s + step / 2, true) - Geometry.track(s - step / 2, true)
            assertEquals("speed at $s", 1.0, chord.length() / step, 0.0001)
            // The speed chord can straddle a seam where the curvature changes.
            val tangent = Geometry.track(s + 1e-5, true) - Geometry.track(s - 1e-5, true)
            val angle = Math.toDegrees(atan2(-tangent.z, tangent.x))
            assertEquals("heading at $s", angle, Geometry.heading(s, true), 0.0001)
        }
    }
}
