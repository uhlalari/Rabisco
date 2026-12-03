package com.uhlalari.rabisco.core.domain.engine

import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Stroke

/**
 * Esfuminho: a ponta carrega a cor que encontra e vai soltando pelo caminho, misturando com
 * a próxima. Como um traço tem uma cor só, o borrão vira uma sequência de trechos curtos,
 * cada um com a cor carregada naquele momento.
 *
 * [colorAt] lê o papel já seco (sem o borrão em andamento), então não há realimentação.
 */
class Smudger(
    private val size: BrushSize,
    private val colorAt: (Vec2) -> InkColor?,
    private val pickup: Float = DEFAULT_PICKUP,
) {
    private val finished = ArrayList<Stroke>()
    private var run = ArrayList<StylusSample>()
    private var runColor: InkColor? = null
    private var carried: InkColor? = null

    fun add(sample: StylusSample) {
        val under = colorAt(sample.position)?.opaque()
        val loaded = carried
        carried = when {
            under == null -> loaded
            loaded == null -> under
            else -> loaded.mix(under, pickup)
        }
        val color = carried ?: return
        val current = runColor
        if (current == null || current.distanceTo(color) > RUN_SPLIT) {
            closeRun()
            run.lastOrNullOf(finished)?.let(run::add)
            runColor = color
        }
        run += sample
    }

    fun strokes(): List<Stroke> = finished + listOfNotNull(currentRun())

    private fun closeRun() {
        currentRun()?.let(finished::add)
        run = ArrayList()
    }

    private fun currentRun(): Stroke? {
        val color = runColor ?: return null
        return run.takeIf { it.isNotEmpty() }?.let { Stroke(it.toList(), BrushKind.SMUDGE, color, size) }
    }

    /** O trecho novo começa onde o anterior terminou, para o borrão não ter falhas. */
    private fun List<StylusSample>.lastOrNullOf(strokes: List<Stroke>): StylusSample? =
        lastOrNull() ?: strokes.lastOrNull()?.samples?.lastOrNull()

    private companion object {
        const val DEFAULT_PICKUP = 0.2f
        const val RUN_SPLIT = 10
    }
}
