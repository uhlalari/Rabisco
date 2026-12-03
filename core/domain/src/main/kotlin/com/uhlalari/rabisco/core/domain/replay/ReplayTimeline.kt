package com.uhlalari.rabisco.core.domain.replay

import com.uhlalari.rabisco.core.domain.model.Stroke

/** O que aparece num instante do replay: os traços completos e o pedaço do traço em andamento. */
data class ReplayFrame(val completed: List<Stroke>, val partial: Stroke?) {
    val strokeCount: Int get() = completed.size + if (partial != null) 1 else 0
}

/**
 * Time-lapse determinístico: como cada traço guarda posição, pressão, inclinação e tempo, o
 * replay é só redesenhar na ordem, sem gravar vídeo. Pausas longas entre traços são
 * encurtadas e traços sem tempo próprio (formas encaixadas, carimbos) ganham uma duração
 * mínima, para nada piscar.
 */
class ReplayTimeline(private val strokes: List<Stroke>, private val speed: Float = 1f) {

    private val starts = LongArray(strokes.size)
    private val durations = LongArray(strokes.size)

    val totalMillis: Long

    init {
        require(speed.isFinite() && speed > 0f) { "speed deve ser positivo" }
        var cursor = 0L
        var previousEnd: Long? = null
        strokes.forEachIndexed { index, stroke ->
            val first = stroke.samples.firstOrNull()?.timeMillis ?: 0L
            val last = stroke.samples.lastOrNull()?.timeMillis ?: 0L
            val natural = (last - first).coerceAtLeast(0L)
            val duration = natural.coerceAtLeast(stroke.samples.size * MIN_MS_PER_SAMPLE)
                .coerceIn(MIN_STROKE_MS, MAX_STROKE_MS)
            val gap = previousEnd?.let { (first - it).coerceIn(0L, MAX_GAP_MS) } ?: 0L
            cursor += gap
            starts[index] = cursor
            durations[index] = duration
            cursor += duration
            previousEnd = last
        }
        totalMillis = (cursor / speed).toLong()
    }

    fun frameAt(elapsedMillis: Long): ReplayFrame {
        val time = (elapsedMillis.coerceAtLeast(0L) * speed).toLong()
        var completed = 0
        while (completed < strokes.size && starts[completed] + durations[completed] <= time) completed++
        if (completed == strokes.size) return ReplayFrame(strokes, null)
        val current = strokes[completed]
        if (time < starts[completed]) return ReplayFrame(strokes.subList(0, completed), null)
        val progress = (time - starts[completed]).toFloat() / durations[completed]
        val visible = (current.samples.size * progress).toInt().coerceIn(1, current.samples.size)
        val partial = Stroke(current.samples.take(visible), current.brush, current.color, current.size, current.region)
        return ReplayFrame(strokes.subList(0, completed), partial)
    }

    companion object {
        /** Velocidade que encaixa o desenho em até [targetMillis], sem ficar mais lento que o real. */
        fun speedToFit(strokes: List<Stroke>, targetMillis: Long): Float {
            val natural = ReplayTimeline(strokes).totalMillis
            return if (natural <= targetMillis || targetMillis <= 0) 1f else natural.toFloat() / targetMillis
        }

        private const val MIN_MS_PER_SAMPLE = 1L
        private const val MIN_STROKE_MS = 60L
        private const val MAX_STROKE_MS = 4_000L
        private const val MAX_GAP_MS = 250L
    }
}
