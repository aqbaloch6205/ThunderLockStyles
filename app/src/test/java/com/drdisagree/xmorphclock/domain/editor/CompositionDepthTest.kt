package com.drdisagree.xmorphclock.domain.editor

import com.drdisagree.xmorphclock.data.mapper.ClockFaceJsonMapper
import com.drdisagree.xmorphclock.data.mapper.CompositionJsonMapper
import com.drdisagree.xmorphclock.domain.model.ClockFace
import com.drdisagree.xmorphclock.domain.model.ColumnNode
import com.drdisagree.xmorphclock.domain.model.ComposedFaces
import com.drdisagree.xmorphclock.domain.model.Composition
import com.drdisagree.xmorphclock.domain.model.CompositionItem
import com.drdisagree.xmorphclock.domain.model.FaceLayer
import com.drdisagree.xmorphclock.domain.model.FaceLayerType
import com.drdisagree.xmorphclock.domain.model.FacePlacement
import com.drdisagree.xmorphclock.domain.model.LayerNode
import com.drdisagree.xmorphclock.domain.model.OrderPosition
import com.drdisagree.xmorphclock.domain.model.UngroupedItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompositionDepthTest {

    private val clock = ClockFace(
        name = "Clock",
        layers = listOf(FaceLayer("hours", FaceLayerType.HOURS)),
        large = ColumnNode(children = listOf(LayerNode("hours", 0.3f))),
        small = ColumnNode(children = listOf(LayerNode("hours", 0.15f)))
    )

    private val widget = ClockFace(
        name = "Widget",
        layers = listOf(FaceLayer("text", FaceLayerType.TEXT)),
        large = ColumnNode(children = listOf(LayerNode("text", 0.1f))),
        small = ColumnNode(children = listOf(LayerNode("text", 0.05f)))
    )

    private val composition = Composition(
        items = listOf(
            CompositionItem(id = 1, style = WIDGET),
            CompositionItem(id = 0, clock = true),
            CompositionItem(id = 2, style = WIDGET)
        ),
        nextId = 3
    )

    @Test
    fun legacyWidgetsFrontPutsOnlyTheClockBehind() {
        val ordered = composition.depthOrdered(widgetsFront = true)
        assertEquals(listOf(0, 1, 2), ordered.items.map { it.id })
        assertEquals(setOf(0), ordered.behindDepth)
        assertEquals(OrderPosition(0, 4), ordered.depthPosition(0))
        assertEquals(OrderPosition(2, 4), ordered.depthPosition(1))
    }

    @Test
    fun legacyWidgetsBehindPutsEverythingBehind() {
        val ordered = composition.depthOrdered(widgetsFront = false)
        assertEquals(setOf(1, 0, 2), ordered.behindDepth)
        assertEquals(OrderPosition(1, 4), ordered.depthPosition(0))
    }

    @Test
    fun movingPastTheSubjectChangesSide() {
        val ordered = composition.depthOrdered(widgetsFront = true)
        val back = ordered.moveAroundDepth(2, -3)
        assertEquals(listOf(2, 0, 1), back.items.map { it.id })
        assertEquals(setOf(2, 0), back.behindDepth)
        val front = back.moveAroundDepth(0, 1)
        assertEquals(setOf(2), front.behindDepth)
        assertEquals(OrderPosition(2, 4), front.depthPosition(0))
    }

    @Test
    fun plainMoveKeepsTheSubjectSlot() {
        val ordered = composition.depthOrdered(widgetsFront = true).move(1, -1)
        assertEquals(listOf(1, 0, 2), ordered.items.map { it.id })
        assertEquals(setOf(1), ordered.behindDepth)
    }

    @Test
    fun removeGroupAndUngroupKeepSides() {
        val ordered = composition.depthOrdered(widgetsFront = false).moveAroundDepth(2, 1)
        assertEquals(setOf(1, 0), ordered.behindDepth)
        assertEquals(setOf(0), ordered.remove(1).behindDepth)
        val grouped = ordered.group(listOf(1, 0), GROUP)
        assertEquals(setOf(3), grouped.behindDepth)
        val member = UngroupedItem(WIDGET, FacePlacement(), FacePlacement(), null, null, emptySet())
        val split = grouped.ungroup(3, listOf(member, member))
        assertEquals(setOf(4, 5), split.behindDepth)
    }

    @Test
    fun composedFaceCarriesBehindKeysAndRoundTrips() {
        val ordered = composition.depthOrdered(widgetsFront = true).moveAroundDepth(1, -3)
        val face = FaceComposer.compose(ComposedFaces(clock, mapOf(WIDGET to widget), ordered))
        assertEquals(setOf(ItemGroups.keyOfItem(1, false), ItemGroups.keyOfItem(0, true)), face.depthBehind)
        assertEquals(face.depthBehind, ClockFaceJsonMapper.fromJson(ClockFaceJsonMapper.toJson(face))?.depthBehind)
        assertEquals(ordered.behindDepth, CompositionJsonMapper.fromJson(CompositionJsonMapper.toJson(ordered)).behindDepth)
        assertNull(FaceComposer.decompose(face, ComposedFaces(clock, mapOf(WIDGET to widget), ordered)).clock.depthBehind)
    }

    @Test
    fun unorderedCompositionLeavesFaceUnordered() {
        val face = FaceComposer.compose(ComposedFaces(clock, mapOf(WIDGET to widget), composition))
        assertNull(face.depthBehind)
        assertNull(CompositionJsonMapper.fromJson(CompositionJsonMapper.toJson(composition)).behindDepth)
    }

    private companion object {
        const val WIDGET = 4000
        const val GROUP = 4001
    }
}
