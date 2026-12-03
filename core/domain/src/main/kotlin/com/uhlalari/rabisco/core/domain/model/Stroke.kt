package com.uhlalari.rabisco.core.domain.model

import com.uhlalari.rabisco.core.domain.fill.RegionMask

/**
 * Traço confirmado no documento.
 *
 * Não é `data class` de propósito: um traço é uma entidade e a igualdade é por identidade.
 * Isso deixa a comparação de estados O(1) por traço (o `StateFlow` compara estados a cada
 * evento da caneta) e permite ao cache de bitmap saber exatamente o que já foi desenhado.
 *
 * @param region área pintada pelo balde ([BrushKind.FILL]); nos demais pincéis é nula.
 */
class Stroke(
    samples: List<StylusSample>,
    val brush: BrushKind,
    val color: InkColor,
    val size: BrushSize,
    val region: RegionMask? = null,
) {
    val samples: List<StylusSample> = samples.take(MAX_SAMPLES)

    /** Instante da primeira amostra, usado pelo replay. */
    val startMillis: Long get() = samples.firstOrNull()?.timeMillis ?: 0L

    companion object {
        /** Teto por traço contra exaustão de memória (cerca de um minuto contínuo a 240 Hz). */
        const val MAX_SAMPLES = 20_000
    }
}
