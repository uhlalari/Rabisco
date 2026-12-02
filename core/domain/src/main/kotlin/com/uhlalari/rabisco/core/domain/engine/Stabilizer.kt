package com.uhlalari.rabisco.core.domain.engine

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.lerp
import com.uhlalari.rabisco.core.domain.model.StylusSample

/**
 * Filtro aplicado a cada amostra do traço em andamento. Retorna `null` quando a amostra
 * não deve gerar ponto (por exemplo, enquanto a "corda" do estabilizador está frouxa).
 */
fun interface Stabilizer {
    fun process(sample: StylusSample): StylusSample?

    companion object {
        val None = Stabilizer { it }
    }
}

/**
 * Estabilizador de corda: a ponta do pincel é puxada por uma corda invisível de
 * comprimento fixo. Tremores menores que a corda somem e as curvas ficam limpas.
 * Pressão e inclinação vêm sempre da amostra real.
 */
class RopeStabilizer(private val ropeLength: Float) : Stabilizer {

    init {
        require(ropeLength > 0f) { "ropeLength deve ser positivo" }
    }

    private var brush: Vec2? = null

    override fun process(sample: StylusSample): StylusSample? {
        val current = brush ?: return sample.also { brush = it.position }
        val distance = current.distanceTo(sample.position)
        if (distance <= ropeLength) return null
        val next = lerp(current, sample.position, (distance - ropeLength) / distance)
        brush = next
        return sample.copy(position = next)
    }
}

enum class StabilizerLevel(val ropeLength: Float) {
    OFF(0f),
    LOW(6f),
    MEDIUM(16f),
    HIGH(32f),
    ;

    fun create(): Stabilizer = if (this == OFF) Stabilizer.None else RopeStabilizer(ropeLength)
}
