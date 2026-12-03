package com.uhlalari.rabisco.core.domain.history

import com.uhlalari.rabisco.core.domain.model.Stroke

/**
 * Histórico imutável baseado em comandos. Cada operação devolve um novo histórico.
 *
 * O documento ([strokes]) é a verdade; as pilhas guardam só como desfazer cada edição.
 * Quando a pilha passa do [limit], a edição mais antiga deixa de ser reversível, mas o
 * desenho continua intacto: memória limitada sem perder trabalho.
 */
class DrawingHistory private constructor(
    val strokes: List<Stroke>,
    private val done: List<Edit>,
    private val undone: List<Edit>,
    val limit: Int,
) {

    constructor(limit: Int = DEFAULT_LIMIT) : this(emptyList(), emptyList(), emptyList(), limit)

    init {
        require(limit > 0) { "limit deve ser positivo" }
    }

    val canUndo: Boolean get() = done.isNotEmpty()
    val canRedo: Boolean get() = undone.isNotEmpty()

    fun add(newStrokes: List<Stroke>): DrawingHistory {
        if (newStrokes.isEmpty()) return this
        return DrawingHistory(strokes + newStrokes, pushDone(Edit.AddStrokes(newStrokes)), emptyList(), limit)
    }

    fun clear(): DrawingHistory {
        if (strokes.isEmpty()) return this
        return DrawingHistory(emptyList(), pushDone(Edit.Clear(strokes)), emptyList(), limit)
    }

    /**
     * Troca traços existentes por outros numa edição só, preservando a ordem de desenho:
     * cada substituto entra no lugar do primeiro traço removido. Usado pelo pó do carvão,
     * que muda de lugar quando o aparelho é sacudido ou alguém assopra.
     */
    fun replace(removed: List<Stroke>, added: List<Stroke>): DrawingHistory {
        val removedSet = removed.toSet()
        if (removedSet.none { it in strokes } && added.isEmpty()) return this
        val firstIndex = strokes.indexOfFirst { it in removedSet }.takeIf { it >= 0 } ?: strokes.size
        val kept = strokes.filterNot { it in removedSet }
        val insertAt = strokes.take(firstIndex).count { it !in removedSet }
        val after = kept.take(insertAt) + added + kept.drop(insertAt)
        return DrawingHistory(after, pushDone(Edit.Replace(strokes, after)), emptyList(), limit)
    }

    fun undo(): DrawingHistory {
        val edit = done.lastOrNull() ?: return this
        val restored = when (edit) {
            is Edit.AddStrokes -> strokes.subList(0, (strokes.size - edit.strokes.size).coerceAtLeast(0)).toList()
            is Edit.Clear -> edit.previous
            is Edit.Replace -> edit.before
        }
        return DrawingHistory(restored, done.dropLast(1), undone + edit, limit)
    }

    fun redo(): DrawingHistory {
        val edit = undone.lastOrNull() ?: return this
        val reapplied = when (edit) {
            is Edit.AddStrokes -> strokes + edit.strokes
            is Edit.Clear -> emptyList()
            is Edit.Replace -> edit.after
        }
        return DrawingHistory(reapplied, done + edit, undone.dropLast(1), limit)
    }

    private fun pushDone(edit: Edit): List<Edit> = (done + edit).takeLast(limit)

    private sealed interface Edit {
        class AddStrokes(val strokes: List<Stroke>) : Edit
        class Clear(val previous: List<Stroke>) : Edit
        class Replace(val before: List<Stroke>, val after: List<Stroke>) : Edit
    }

    companion object {
        const val DEFAULT_LIMIT = 100
    }
}
