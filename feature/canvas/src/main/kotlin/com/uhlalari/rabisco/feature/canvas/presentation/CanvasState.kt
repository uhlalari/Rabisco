package com.uhlalari.rabisco.feature.canvas.presentation

import androidx.compose.runtime.Immutable
import com.uhlalari.rabisco.core.domain.engine.Footprint
import com.uhlalari.rabisco.core.domain.engine.StabilizerLevel
import com.uhlalari.rabisco.core.domain.engine.SymmetryMode
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.ViewTransform
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Stroke

@Immutable
data class CanvasState(
    val activeStroke: ActiveStroke? = null,
    val canRedo: Boolean = false,
    val canUndo: Boolean = false,
    val documentSize: DocumentSize? = null,
    val hover: HoverCursor? = null,
    val isExporting: Boolean = false,
    val radialMenuAnchor: Vec2? = null,
    val strokes: List<Stroke> = emptyList(),
    val telemetry: StylusTelemetry? = null,
    val tool: ToolSettings = ToolSettings(),
    val transform: ViewTransform = ViewTransform.Identity,
) {
    /** Modo zen: com a caneta na tela, toda a interface some e sobra só o papel. */
    val isChromeHidden: Boolean get() = tool.zenMode && activeStroke != null
}

@Immutable
data class ActiveStroke(
    val brush: BrushKind,
    val color: InkColor,
    val predicted: List<StylusSample>,
    val samples: List<StylusSample>,
    val size: BrushSize,
    val snapped: Boolean = false,
)

@Immutable
data class DocumentSize(val width: Int, val height: Int) {
    val center: Vec2 get() = Vec2(width / 2f, height / 2f)
}

@Immutable
data class HoverCursor(val brush: BrushKind, val footprint: Footprint, val position: Vec2)

@Immutable
data class StylusTelemetry(val orientationDegrees: Float, val pressure: Float, val tiltDegrees: Float)

@Immutable
data class ToolSettings(
    val brush: BrushKind = BrushKind.PENCIL,
    val color: InkColor = InkColor.Black,
    val previousBrush: BrushKind = BrushKind.TECHNICAL_PEN,
    val size: BrushSize = BrushSize.Default,
    val stabilizer: StabilizerLevel = StabilizerLevel.OFF,
    val stylusOnly: Boolean = true,
    val symmetry: SymmetryMode = SymmetryMode.OFF,
    val zenMode: Boolean = true,
)
