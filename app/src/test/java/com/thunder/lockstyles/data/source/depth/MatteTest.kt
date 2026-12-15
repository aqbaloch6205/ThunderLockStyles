package com.thunder.lockstyles.data.source.depth

import com.thunder.lockstyles.domain.model.CutoutSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatteTest {

    private fun at(bytes: ByteArray, width: Int, x: Int, y: Int) = bytes[y * width + x].toInt() and 0xFF

    /** 40x40 mask with a solid 20x20 square in the middle. */
    private fun square(): RawMask {
        val bytes = ByteArray(40 * 40)
        for (y in 10 until 30) for (x in 10 until 30) bytes[y * 40 + x] = 255.toByte()
        return RawMask(40, 40, bytes)
    }

    @Test
    fun defaultsKeepSolidAndClearAreas() {
        val out = Matte.refine(square(), CutoutSettings())
        assertEquals(255, at(out, 40, 20, 20))
        assertEquals(0, at(out, 40, 2, 2))
    }

    @Test
    fun highSensitivityKeepsFaintPixelsLowSensitivityDropsThem() {
        val faint = RawMask(1, 1, byteArrayOf(60))
        val kept = Matte.refine(faint, CutoutSettings(sensitivity = 1f, softness = 0f))
        val dropped = Matte.refine(faint, CutoutSettings(sensitivity = 0f, softness = 0f))
        assertTrue(at(kept, 1, 0, 0) > 200)
        assertEquals(0, at(dropped, 1, 0, 0))
    }

    @Test
    fun edgeGrowsAndShrinks() {
        val base = Matte.coverage(Matte.refine(square(), CutoutSettings(softness = 0f)))
        val grown = Matte.coverage(Matte.refine(square(), CutoutSettings(softness = 0f, edge = 1f)))
        val shrunk = Matte.coverage(Matte.refine(square(), CutoutSettings(softness = 0f, edge = -1f)))
        assertTrue(grown >= base)
        assertTrue(shrunk <= base)
    }

    @Test
    fun softnessAddsIntermediateEdgeValues() {
        val crisp = Matte.refine(square(), CutoutSettings(softness = 0f))
        val soft = Matte.refine(square(), CutoutSettings(softness = 1f))
        val crispMid = crisp.count { (it.toInt() and 0xFF) in 20..235 }
        val softMid = soft.count { (it.toInt() and 0xFF) in 20..235 }
        assertTrue(softMid >= crispMid)
    }

    @Test
    fun growAndShrinkOnSingleRow() {
        val row = byteArrayOf(0, 0, 0, 255.toByte(), 0, 0, 0)
        val grown = Matte.grow(row, 7, 1, 1)
        assertEquals(listOf(0, 0, 255, 255, 255, 0, 0), grown.map { it.toInt() and 0xFF })
        val shrunk = Matte.shrink(grown, 7, 1, 1)
        assertEquals(listOf(0, 0, 0, 255, 0, 0, 0), shrunk.map { it.toInt() and 0xFF })
    }

    @Test
    fun blurKeepsFlatAreasAndAverages() {
        val flat = ByteArray(25) { 200.toByte() }
        assertEquals(200, at(Matte.blur(flat, 5, 5, 1), 5, 2, 2))
        val spike = ByteArray(9)
        spike[4] = 90.toByte()
        assertEquals(10, at(Matte.blur(spike, 3, 3, 1), 3, 1, 1))
    }

    @Test
    fun resizeKeepsSizeAndRange() {
        val source = ByteArray(4) { (it * 85).toByte() }
        val up = Matte.resize(source, 2, 2, 6, 6)
        assertEquals(36, up.size)
        assertEquals(0, at(up, 6, 0, 0))
        assertEquals(255, at(up, 6, 5, 5))
    }

    @Test
    fun coverageCountsSolidPixels() {
        val bytes = ByteArray(100)
        for (i in 0 until 10) bytes[i] = 255.toByte()
        assertEquals(0.1f, Matte.coverage(bytes), 0.0001f)
    }
}
