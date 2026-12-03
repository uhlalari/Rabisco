package com.uhlalari.rabisco.core.domain.physics

import com.uhlalari.rabisco.core.domain.geometry.Noise
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Stroke
import kotlin.math.sqrt

/**
 * Gota de tinta molhada sobre o papel. [trail] é o caminho que ela já percorreu escorrendo
 * com a cor atual; quando a cor muda (mistura) ou a gota seca, o rastro vira traço.
 */
data class Droplet(
    val position: Vec2,
    val volume: Float,
    val color: InkColor,
    val bornAtMillis: Long,
    val trail: List<StylusSample> = emptyList(),
    val moved: Boolean = false,
) {
    /** Raio visual da poça, em pixels do documento. */
    val radius: Float get() = sqrt(volume) * RADIUS_PER_SQRT_VOLUME

    companion object {
        const val RADIUS_PER_SQRT_VOLUME = 1.5f
    }
}

/** Resultado de um passo: o novo estado e os traços que secaram neste passo. */
data class WetStep(val paint: WetPaint, val dried: List<Stroke>)

/**
 * Tinta líquida com gravidade, em partículas. Pinceladas molhadas deixam gotas onde a pressão
 * acumula tinta; com o aparelho inclinado elas escorrem na direção da gravidade real,
 * perdendo volume pelo caminho, juntando-se com outras gotas e puxando um pouco da cor do
 * papel por onde passam. Tudo em Kotlin puro: o mesmo passo roda no teste e no aparelho.
 *
 * A gravidade chega em m/s², já projetada no plano da folha e no espaço do documento.
 */
class WetPaint private constructor(val droplets: List<Droplet>) {

    constructor() : this(emptyList())

    val isWet: Boolean get() = droplets.isNotEmpty()

    /**
     * Deposita tinta ao longo de uma pincelada. Só pressão acima de [POOL_PRESSURE] forma gota,
     * e a gota cresce com o quadrado da pressão: apertar mais carrega mais tinta.
     */
    fun deposit(samples: List<StylusSample>, color: InkColor, size: BrushSize): WetPaint {
        if (samples.isEmpty()) return this
        val spacing = size.value * POOL_SPACING_FACTOR
        val added = ArrayList<Droplet>()
        var lastPool: Vec2? = null
        for (sample in samples) {
            val pressure = sample.pressure.value
            if (pressure < POOL_PRESSURE) continue
            val previous = lastPool
            if (previous != null && previous.distanceTo(sample.position) < spacing) continue
            lastPool = sample.position
            val load = (pressure - POOL_PRESSURE) / (1f - POOL_PRESSURE)
            added += Droplet(
                position = sample.position,
                volume = size.value * (0.4f + load * load * 1.6f),
                color = color.opaque(),
                bornAtMillis = sample.timeMillis,
            )
        }
        if (added.isEmpty()) return this
        return WetPaint(coalesce(droplets + added))
    }

    /**
     * Avança a simulação [elapsedMillis] milissegundos.
     *
     * @param gravity gravidade no plano da folha, em m/s², no espaço do documento.
     * @param colorUnder cor do papel seco num ponto, para a gota misturar o que encontra.
     */
    fun step(
        gravity: Vec2,
        elapsedMillis: Long,
        nowMillis: Long,
        colorUnder: (Vec2) -> InkColor? = { null },
    ): WetStep {
        if (droplets.isEmpty() || elapsedMillis <= 0) return WetStep(this, emptyList())
        val seconds = elapsedMillis / 1000f
        val pull = gravity.length()
        val flowing = pull > FLOW_THRESHOLD && gravity.isFinite
        val direction = if (flowing) gravity / pull else Vec2.Zero
        val dried = ArrayList<Stroke>()
        val next = ArrayList<Droplet>(droplets.size)

        for (drop in droplets) {
            var current = drop.copy(volume = drop.volume * (1f - EVAPORATION_PER_SECOND * seconds))
            val age = nowMillis - drop.bornAtMillis
            if (current.volume < MIN_VOLUME || age > MAX_WET_MILLIS) {
                current.pool()?.let(dried::add)
                current.trailStroke()?.let(dried::add)
                continue
            }
            if (flowing && current.volume > MIN_FLOW_VOLUME) {
                val speed = (pull - FLOW_THRESHOLD) * SPEED_PER_MS2 * sqrt(current.volume)
                val travel = speed * seconds
                // Um desvio suave e determinístico: a gota contorna a textura do papel em vez de descer reta.
                val wobble = (Noise.value(current.position, MEANDER_CELL, seed = drop.bornAtMillis.toInt()) - 0.5f) * MEANDER
                val position = current.position + direction.rotated(wobble) * travel
                val volume = current.volume - travel * VOLUME_LOST_PER_PX
                val sample = StylusSample(
                    position = position,
                    pressure = Pressure.of((volume / TRAIL_FULL_VOLUME).coerceIn(0.1f, 1f)),
                    timeMillis = nowMillis,
                )
                val trail = if (current.trail.isEmpty()) {
                    listOf(sample.copy(position = current.position), sample)
                } else {
                    current.trail + sample
                }
                current = current.copy(position = position, volume = volume, trail = trail, moved = true)
                val under = colorUnder(position)
                if (under != null && under.alpha > 0 && under.distanceTo(current.color) > MIX_MIN_DIFFERENCE &&
                    !under.isTintOf(current.color)
                ) {
                    current.trailStroke()?.let(dried::add)
                    current = current.copy(color = current.color.mix(under.opaque(), PICKUP), trail = emptyList())
                }
            }
            next += current
        }

        val merged = coalesce(next, onColorChange = { drop -> drop.trailStroke()?.let(dried::add) })
        return WetStep(WetPaint(merged), dried)
    }

    /** Seca tudo na hora (limpar a tela, sair do app): devolve poças e rastros como traços. */
    fun dryAll(): WetStep =
        WetStep(WetPaint(), droplets.flatMap { listOfNotNull(it.pool(), it.trailStroke()) })

    /** Junta gotas que se encostam: volumes somam e a cor é a média ponderada pelo volume. */
    private fun coalesce(input: List<Droplet>, onColorChange: (Droplet) -> Unit = {}): List<Droplet> {
        val result = ArrayList<Droplet>(input.size)
        for (drop in input) {
            val index = result.indexOfFirst { it.position.distanceTo(drop.position) < (it.radius + drop.radius) * 0.6f }
            if (index < 0) {
                result += drop
                continue
            }
            val other = result[index]
            val total = other.volume + drop.volume
            val bigger = if (other.volume >= drop.volume) other else drop
            val color = other.color.mix(drop.color, drop.volume / total)
            if (color != bigger.color) {
                onColorChange(other)
                onColorChange(drop)
            }
            result[index] = Droplet(
                position = bigger.position,
                volume = total,
                color = color,
                bornAtMillis = maxOf(other.bornAtMillis, drop.bornAtMillis),
                trail = if (color == bigger.color) bigger.trail else emptyList(),
                moved = other.moved || drop.moved,
            )
        }
        return result
    }

    /**
     * A gota que escorreu termina numa conta mais escura, como a borda que a aquarela deixa ao
     * secar. A que não andou já faz parte da pincelada e seca sem deixar marca extra.
     */
    private fun Droplet.pool(): Stroke? = if (!moved) {
        null
    } else {
        Stroke(
            samples = listOf(StylusSample(position, Pressure.of(POOL_PRESSURE_DRIED), timeMillis = bornAtMillis)),
            brush = BrushKind.WATERCOLOR,
            color = color,
            size = BrushSize.of(radius * POOL_WIDTH_FACTOR),
        )
    }

    private fun Droplet.trailStroke(): Stroke? =
        trail.takeIf { it.size >= 2 }?.let {
            Stroke(it, BrushKind.WATERCOLOR, color, BrushSize.of(TRAIL_WIDTH))
        }

    companion object {
        const val POOL_PRESSURE = 0.55f
        const val FLOW_THRESHOLD = 1.6f

        /** Espessura base do rastro; a pressão de cada ponto (o volume que sobrou) afina a ponta. */
        const val TRAIL_WIDTH = 3f
        private const val POOL_SPACING_FACTOR = 6f
        private const val SPEED_PER_MS2 = 2.6f
        private const val VOLUME_LOST_PER_PX = 0.05f
        private const val MEANDER = 0.6f
        private const val MEANDER_CELL = 24f
        private const val POOL_PRESSURE_DRIED = 0.8f
        private const val EVAPORATION_PER_SECOND = 0.08f
        private const val MIN_VOLUME = 0.6f
        private const val MIN_FLOW_VOLUME = 2.5f
        private const val MAX_WET_MILLIS = 12_000L
        private const val TRAIL_FULL_VOLUME = 12f
        private const val POOL_WIDTH_FACTOR = 0.5f
        private const val PICKUP = 0.25f
        private const val MIX_MIN_DIFFERENCE = 24
    }
}
