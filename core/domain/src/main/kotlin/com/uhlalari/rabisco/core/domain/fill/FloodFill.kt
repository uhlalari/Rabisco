package com.uhlalari.rabisco.core.domain.fill

import com.uhlalari.rabisco.core.domain.model.InkColor

/**
 * Região guardada em faixas horizontais (run-length): cada linha tem pares `[início, fim)`.
 * Um balde numa folha inteira ocupa poucos KB, em vez de um bit por pixel.
 */
class RegionMask(
    val width: Int,
    val height: Int,
    private val rowStart: IntArray,
    private val spans: IntArray,
) {
    init {
        require(rowStart.size == height + 1) { "rowStart precisa de height + 1 posições" }
    }

    val isEmpty: Boolean get() = spans.isEmpty()

    val area: Int
        get() {
            var total = 0
            for (i in spans.indices step 2) total += spans[i + 1] - spans[i]
            return total
        }

    fun contains(x: Int, y: Int): Boolean {
        if (y !in 0 until height) return false
        var i = rowStart[y]
        while (i < rowStart[y + 1]) {
            if (x >= spans[i] && x < spans[i + 1]) return true
            i += 2
        }
        return false
    }

    /** Percorre cada faixa como `(linha, início, fim exclusivo)`. */
    inline fun forEachSpan(action: (y: Int, startX: Int, endX: Int) -> Unit) {
        for (y in 0 until height) {
            var i = rowStartOf(y)
            val end = rowStartOf(y + 1)
            while (i < end) {
                action(y, spanAt(i), spanAt(i + 1))
                i += 2
            }
        }
    }

    @PublishedApi
    internal fun rowStartOf(y: Int): Int = rowStart[y]

    @PublishedApi
    internal fun spanAt(index: Int): Int = spans[index]
}

/** Retrato do papel em ARGB, linha a linha, usado pelo balde, pelo conta-gotas e pelo esfuminho. */
class PixelSnapshot(val width: Int, val height: Int, val pixels: IntArray) {
    init {
        require(pixels.size == width * height) { "pixels não bate com width x height" }
    }

    fun colorAt(x: Int, y: Int): InkColor? =
        if (x in 0 until width && y in 0 until height) InkColor(pixels[y * width + x]) else null
}

/**
 * Balde de tinta por varredura de linhas: pinta a área contígua com cor parecida com a do ponto
 * tocado. Os contornos (do desenho de colorir ou dos traços) seguram a tinta.
 */
object FloodFill {

    /** Cada faixa cresce [BLEED] pixels para os lados, cobrindo o serrilhado do contorno. */
    private const val BLEED = 1

    fun fill(snapshot: PixelSnapshot, seedX: Int, seedY: Int, tolerance: Int = DEFAULT_TOLERANCE): RegionMask? {
        val width = snapshot.width
        val height = snapshot.height
        if (seedX !in 0 until width || seedY !in 0 until height) return null
        val pixels = snapshot.pixels
        val target = InkColor(pixels[seedY * width + seedX])
        val visited = BooleanArray(width * height)
        val rows = Array(height) { ArrayList<Int>(2) }

        fun matches(index: Int) = !visited[index] && InkColor(pixels[index]).distanceTo(target) <= tolerance

        val stack = ArrayDeque<Int>()
        stack.addLast(seedY * width + seedX)
        while (stack.isNotEmpty()) {
            val start = stack.removeLast()
            if (!matches(start)) continue
            val y = start / width
            var left = start % width
            var right = left
            while (left > 0 && matches(y * width + left - 1)) left--
            while (right < width - 1 && matches(y * width + right + 1)) right++
            for (x in left..right) visited[y * width + x] = true
            rows[y] += maxOf(0, left - BLEED)
            rows[y] += minOf(width, right + 1 + BLEED)
            for (neighbor in intArrayOf(y - 1, y + 1)) {
                if (neighbor !in 0 until height) continue
                var x = left
                while (x <= right) {
                    if (matches(neighbor * width + x)) {
                        stack.addLast(neighbor * width + x)
                        while (x <= right && matches(neighbor * width + x)) x++
                    }
                    x++
                }
            }
        }
        return toMask(width, height, rows)
    }

    private fun toMask(width: Int, height: Int, rows: Array<ArrayList<Int>>): RegionMask? {
        val rowStart = IntArray(height + 1)
        val spans = ArrayList<Int>()
        for (y in 0 until height) {
            rowStart[y] = spans.size
            mergeRow(rows[y]).let(spans::addAll)
        }
        rowStart[height] = spans.size
        if (spans.isEmpty()) return null
        return RegionMask(width, height, rowStart, spans.toIntArray())
    }

    /** Ordena e junta faixas sobrepostas da mesma linha (o sangramento pode encostar uma na outra). */
    private fun mergeRow(raw: List<Int>): List<Int> {
        if (raw.isEmpty()) return raw
        val pairs = raw.chunked(2).sortedBy { it[0] }
        val merged = ArrayList<Int>(raw.size)
        var start = pairs[0][0]
        var end = pairs[0][1]
        for (pair in pairs.drop(1)) {
            if (pair[0] <= end) {
                end = maxOf(end, pair[1])
            } else {
                merged += start
                merged += end
                start = pair[0]
                end = pair[1]
            }
        }
        merged += start
        merged += end
        return merged
    }

    const val DEFAULT_TOLERANCE = 48
}
