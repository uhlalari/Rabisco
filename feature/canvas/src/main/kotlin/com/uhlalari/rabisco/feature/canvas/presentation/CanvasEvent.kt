package com.uhlalari.rabisco.feature.canvas.presentation

import com.uhlalari.rabisco.core.domain.haptics.HapticPulse
import com.uhlalari.rabisco.core.domain.model.BrushKind

sealed interface CanvasEvent {
    data object ColoringPageFailed : CanvasEvent
    data object ColorPicked : CanvasEvent
    data object DustScattered : CanvasEvent
    data object ExportFailed : CanvasEvent
    data object NothingToExport : CanvasEvent
    data object ShapeSnapped : CanvasEvent
    data object VideoFailed : CanvasEvent

    /** Primeira vez que um pincel com truque (carvão, aquarela) é escolhido: explica como usar. */
    data class BrushHint(val brush: BrushKind) : CanvasEvent

    data class ExportSucceeded(val fileName: String) : CanvasEvent

    /** Micro-pulso da textura tátil do pincel ou da raspagem na régua. */
    data class Haptic(val pulse: HapticPulse) : CanvasEvent

    /** Vídeo do time-lapse pronto para compartilhar. */
    data class VideoReady(val uri: String) : CanvasEvent
}
