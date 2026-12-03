package com.uhlalari.rabisco.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BrushSizeTest {

    @Test
    fun `slider gives fine control on small sizes`() {
        assertEquals(1f, BrushSize.fromSlider(0f).value)
        assertEquals(64f, BrushSize.fromSlider(1f).value)
        assertEquals(17f, BrushSize.fromSlider(0.5f).value)
        assertEquals(BrushSize.Default, BrushSize.fromSlider(Float.NaN))
        assertEquals(1f, BrushSize.fromSlider(-1f).value)
    }

    @Test
    fun `slider position round trips`() {
        listOf(1f, 4f, 8f, 20f, 64f).forEach {
            assertEquals(it, BrushSize.fromSlider(BrushSize.of(it).sliderPosition).value)
        }
    }

    @Test
    fun `steps grow with the size and stop at the limits`() {
        assertEquals(9f, BrushSize.of(8f).larger().value)
        assertEquals(7f, BrushSize.of(8f).smaller().value)
        assertEquals(14f, BrushSize.of(12f).larger().value)
        assertEquals(11f, BrushSize.of(12f).smaller().value)
        assertEquals(36f, BrushSize.of(32f).larger().value)
        assertEquals(64f, BrushSize.of(64f).larger().value)
        assertEquals(1f, BrushSize.of(1f).smaller().value)
    }
}
