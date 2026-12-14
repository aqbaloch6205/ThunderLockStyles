package com.drdisagree.xmorphclock.xposed.clock

import com.drdisagree.xmorphclock.domain.model.ClockFace
import com.drdisagree.xmorphclock.domain.model.ColumnNode
import com.drdisagree.xmorphclock.domain.model.FaceNode
import com.drdisagree.xmorphclock.domain.model.FaceTextEffect
import com.drdisagree.xmorphclock.domain.model.LayerNode
import com.drdisagree.xmorphclock.domain.model.RowNode
import com.drdisagree.xmorphclock.domain.model.StackNode

internal object BackdropNeeds {

    fun of(face: ClockFace): Boolean =
        (face.layers.map { it.effect } + effectsOf(face.large) + effectsOf(face.small)).any { it.usesBackdrop() }

    private fun effectsOf(node: FaceNode): List<FaceTextEffect> = when (node) {
        is LayerNode -> listOfNotNull(node.effect)
        is RowNode -> node.children.flatMap(::effectsOf)
        is ColumnNode -> node.children.flatMap(::effectsOf)
        is StackNode -> node.children.flatMap(::effectsOf)
    }

    private fun FaceTextEffect.usesBackdrop(): Boolean = this == FaceTextEffect.BLEND || this == FaceTextEffect.GLASS
}
