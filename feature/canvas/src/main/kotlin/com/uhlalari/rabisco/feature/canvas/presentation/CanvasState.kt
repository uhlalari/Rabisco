package com.uhlalari.rabisco.feature.canvas.presentation

import androidx.compose.runtime.Immutable
import com.uhlalari.rabisco.core.domain.engine.Footprint
import com.uhlalari.rabisco.core.domain.engine.StabilizerLevel
import com.uhlalari.rabisco.core.domain.engine.SymmetryMode
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.ViewTransform
import com.uhlalari.rabisco.core.domain.guide.Ruler
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Stroke
import com.uhlalari.rabisco.core.domain.physics.Droplet
import com.uhlalari.rabisco.core.domain.replay.ReplayFrame
import com.uhlalari.rabisco.core.domain.stamp.StampShape

@Immutable
data class CanvasState(
    val activeStroke: ActiveStroke? = null,
    val canRedo: Boolean = false,
    val canUndo: Boolean = false,
    val coloringCatalog: List<ColoringSource> = emptyList(),
    val coloringPage: ColoringSource? = null,
    val compassPin: Vec2? = null,
    val documentSize: DocumentSize? = null,
    val droplets: List<Droplet> = emptyList(),
    val eyedropper: Eyedropper? = null,
    val hover: HoverCursor? = null,
    val isExporting: Boolean = false,
    val radialMenuAnchor: Vec2? = null,
    val replay: ReplayState? = null,
    val ruler: Ruler? = null,
    val strokes: List<Stroke> = emptyList(),
    val telemetry: StylusTelemetry? = null,
    val tool: ToolSettings = ToolSettings(),
    val transform: ViewTransform = ViewTransform.Identity,
    val videoProgress: Float? = null,
) {
    /** Modo zen: com a caneta na tela, toda a interface some e sobra só o papel. */
    val isChromeHidden: Boolean get() = (tool.zenMode && activeStroke != null) || replay != null

    val hasDust: Boolean get() = strokes.any { it.brush == BrushKind.DUST }

    /** Sensores que a tela precisa agora: cada um só liga quando há o que fazer com ele. */
    val needsGravity: Boolean get() = droplets.isNotEmpty()
    val needsMotion: Boolean get() = tool.shakeToClean && hasDust
    val needsRotation: Boolean get() = tool.paperMode == PaperMode.HORIZON
    val needsMicrophone: Boolean get() = tool.blowToClean && hasDust
}

/**
 * @param segments trechos já fechados do traço (o esfuminho troca de cor pelo caminho);
 * nos demais pincéis fica vazio e o traço é só [samples].
 */
@Immutable
data class ActiveStroke(
    val brush: BrushKind,
    val color: InkColor,
    val predicted: List<StylusSample>,
    val samples: List<StylusSample>,
    val size: BrushSize,
    val snapped: Boolean = false,
    val segments: List<Stroke> = emptyList(),
)

@Immutable
data class DocumentSize(val width: Int, val height: Int) {
    val center: Vec2 get() = Vec2(width / 2f, height / 2f)
}

/** Lupa do conta-gotas: aparece com o botão segurado no ar e mostra a cor sob a ponta. */
@Immutable
data class Eyedropper(val position: Vec2, val color: InkColor?)

@Immutable
data class HoverCursor(
    val brush: BrushKind,
    val footprint: Footprint,
    val position: Vec2,
    val stamp: List<Vec2>? = null,
)

/** Replay em andamento: o quadro atual e quanto já foi (0 a 1). */
@Immutable
data class ReplayState(val frame: ReplayFrame, val progress: Float)

@Immutable
data class StylusTelemetry(val orientationDegrees: Float, val pressure: Float, val tiltDegrees: Float)

/** Como a folha se relaciona com o mundo real. */
enum class PaperMode {
    FREE,

    /** A folha gira na tela para ficar parada no mundo, mantendo o horizonte. */
    HORIZON,

    /** Alfinete no centro da tela: o raio trava ao encostar e todo traço vira arco perfeito. */
    COMPASS,
}

@Immutable
data class ToolSettings(
    val blowToClean: Boolean = false,
    val brush: BrushKind = BrushKind.PENCIL,
    val color: InkColor = InkColor.Black,
    val hapticTexture: Boolean = true,
    val paperMode: PaperMode = PaperMode.FREE,
    val previousBrush: BrushKind = BrushKind.TECHNICAL_PEN,
    val shakeToClean: Boolean = true,
    val size: BrushSize = BrushSize.Default,
    val stabilizer: StabilizerLevel = StabilizerLevel.OFF,
    val stamp: StampShape = StampShape.STAR,
    val stylusOnly: Boolean = true,
    val symmetry: SymmetryMode = SymmetryMode.OFF,
    val zenMode: Boolean = true,
)
