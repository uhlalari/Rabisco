package com.uhlalari.rabisco.feature.canvas.presentation

import com.uhlalari.rabisco.core.domain.fill.PixelSnapshot
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.InkColor

/**
 * Leitura do papel já pintado, no espaço do documento. Quem implementa é a camada de
 * renderização; a ViewModel só pergunta cores (conta-gotas, balde, esfuminho, aquarela).
 */
interface PaperReader {
    fun colorAt(point: Vec2): InkColor?
    fun snapshot(): PixelSnapshot?

    companion object {
        val Blank = object : PaperReader {
            override fun colorAt(point: Vec2): InkColor? = null
            override fun snapshot(): PixelSnapshot? = null
        }
    }
}

/** Desenhos de colorir disponíveis e o carregamento do contorno no papel. */
interface ColoringPages {
    fun catalog(): List<ColoringSource>

    /** Carrega o contorno no tamanho do documento; `null` tira o desenho. */
    suspend fun load(source: ColoringSource?, width: Int, height: Int): Boolean

    companion object {
        val None = object : ColoringPages {
            override fun catalog(): List<ColoringSource> = emptyList()
            override suspend fun load(source: ColoringSource?, width: Int, height: Int): Boolean = source == null
        }
    }
}

sealed interface ColoringSource {
    /** Casinha, sol e montanhas, desenhado em código. */
    data object HouseSunMountains : ColoringSource

    /** Imagem embutida em `assets/coloring`. */
    data class Asset(val path: String) : ColoringSource {
        val title: String get() = path.substringAfterLast('/').substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
    }

    /** Imagem escolhida da galeria pelo seletor de fotos. */
    data class Picked(val uri: String) : ColoringSource
}
