package com.uhlalari.rabisco.core.domain.export

import com.uhlalari.rabisco.core.domain.model.Stroke

sealed interface ExportResult {
    data class Success(val fileName: String) : ExportResult
    data object Failure : ExportResult
}

fun interface DrawingExporter {
    suspend fun export(strokes: List<Stroke>, width: Int, height: Int): ExportResult
}
