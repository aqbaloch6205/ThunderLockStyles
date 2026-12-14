package com.drdisagree.xmorphclock.data.mapper

import com.drdisagree.xmorphclock.domain.model.NodeTransform
import com.drdisagree.xmorphclock.domain.model.StackNode
import org.junit.Assert.assertEquals
import org.junit.Test

class NodeTransformJsonTest {

    private val json = """
        {
          "name": "Tilted",
          "layers": [{ "id": "time", "type": "TIME" }],
          "large": {
            "stack": { "children": [{ "layer": "time", "size": 0.2 }] },
            "alpha": 0.6, "rotation": 15, "tiltX": -20, "tiltY": 10
          },
          "small": { "stack": { "children": [{ "layer": "time", "size": 0.1 }] } }
        }
    """.trimIndent()

    @Test
    fun containerTransformParses() {
        val face = ClockFaceJsonMapper.fromJson(json)!!
        assertEquals(NodeTransform(alpha = 0.6f, rotation = 15f, tiltX = -20f, tiltY = 10f), (face.large as StackNode).transform)
        assertEquals(NodeTransform(), (face.small as StackNode).transform)
    }

    @Test
    fun containerTransformRoundTrips() {
        val face = ClockFaceJsonMapper.fromJson(json)!!
        assertEquals(face, ClockFaceJsonMapper.fromJson(ClockFaceJsonMapper.toJson(face)))
    }
}
