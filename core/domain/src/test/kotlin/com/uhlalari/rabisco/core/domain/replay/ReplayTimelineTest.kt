package com.uhlalari.rabisco.core.domain.replay

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.model.Stroke
import com.uhlalari.rabisco.core.domain.model.StylusSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayTimelineTest {

    private fun stroke(from: Long, to: Long, count: Int = 10) = Stroke(
        samples = (0 until count).map {
            StylusSample(Vec2(it.toFloat(), 0f), timeMillis = from + (to - from) * it / (count - 1))
        },
        brush = BrushKind.PENCIL,
        color = InkColor.Black,
        size = BrushSize.Default,
    )

    @Test
    fun `replays strokes in order with long pauses shortened`() {
        val first = stroke(0, 500)
        val second = stroke(60_000, 60_500)
        val timeline = ReplayTimeline(listOf(first, second))
        assertEquals(500L + 250L + 500L, timeline.totalMillis)

        val middle = timeline.frameAt(250)
        assertTrue(middle.completed.isEmpty())
        assertTrue(middle.partial!!.samples.size in 1..9)

        val pause = timeline.frameAt(600)
        assertEquals(listOf(first), pause.completed)
        assertNull(pause.partial)

        val end = timeline.frameAt(10_000)
        assertEquals(2, end.strokeCount)
        assertNull(end.partial)
    }

    @Test
    fun `replay is deterministic`() {
        val strokes = listOf(stroke(0, 300), stroke(400, 900))
        val a = ReplayTimeline(strokes).frameAt(500)
        val b = ReplayTimeline(strokes).frameAt(500)
        assertEquals(a.completed, b.completed)
        assertEquals(a.partial?.samples, b.partial?.samples)
    }

    @Test
    fun `instant strokes get a minimum duration`() {
        val timeline = ReplayTimeline(listOf(stroke(0, 0, count = 2)))
        assertTrue(timeline.totalMillis >= 60L)
        assertEquals(1, timeline.frameAt(0).strokeCount)
    }

    @Test
    fun `speed fits long drawings into the target`() {
        val strokes = listOf(stroke(0, 4_000), stroke(4_100, 8_100))
        val speed = ReplayTimeline.speedToFit(strokes, targetMillis = 2_000)
        assertTrue(speed > 1f)
        assertTrue(ReplayTimeline(strokes, speed).totalMillis <= 2_000)
        assertEquals(1f, ReplayTimeline.speedToFit(strokes, targetMillis = 60_000))
    }
}
