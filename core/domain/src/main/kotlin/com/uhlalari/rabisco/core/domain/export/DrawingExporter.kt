package com.uhlalari.rabisco.core.domain.export

import com.uhlalari.rabisco.core.domain.model.Stroke

sealed interface ExportResult {
    /** @param uri endereço do arquivo salvo, para compartilhar (o vídeo do time-lapse usa). */
    data class Success(val fileName: String, val uri: String? = null) : ExportResult
    data object Failure : ExportResult
}

fun interface DrawingExporter {
    suspend fun export(strokes: List<Stroke>, width: Int, height: Int): ExportResult
}

/** Gera o vídeo do time-lapse a partir dos traços. [onProgress] vai de 0 a 1. */
fun interface TimelapseExporter {
    suspend fun export(strokes: List<Stroke>, width: Int, height: Int, onProgress: (Float) -> Unit): ExportResult
}
