package com.uhlalari.rabisco.core.domain.model

/**
 * Traço confirmado no documento.
 *
 * Não é `data class` de propósito: um traço é uma entidade e a igualdade é por identidade.
 * Isso deixa a comparação de estados O(1) por traço (o `StateFlow` compara estados a cada
 * evento da caneta) e permite ao cache de bitmap saber exatamente o que já foi desenhado.
 */
class Stroke(
    samples: List<StylusSample>,
    val brush: BrushKind,
    val color: InkColor,
    val size: BrushSize,
) {
    val samples: List<StylusSample> = samples.take(MAX_SAMPLES)

    companion object {
        /** Teto por traço contra exaustão de memória (cerca de um minuto contínuo a 240 Hz). */
        const val MAX_SAMPLES = 20_000
    }
}
