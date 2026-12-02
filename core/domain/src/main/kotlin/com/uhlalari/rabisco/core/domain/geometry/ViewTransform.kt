package com.uhlalari.rabisco.core.domain.geometry

/**
 * Transformação entre o espaço do documento e o da tela: `tela = R · S · documento + T`.
 *
 * Os traços são sempre guardados no espaço do documento, então zoom, rotação e
 * deslocamento nunca alteram o desenho, só a forma de olhar para ele.
 */
data class ViewTransform(
    val translation: Vec2 = Vec2.Zero,
    val scale: Float = 1f,
    val rotation: Float = 0f,
) {

    val isIdentity: Boolean get() = this == Identity

    fun toScreen(document: Vec2): Vec2 = (document * scale).rotated(rotation) + translation

    fun toDocument(screen: Vec2): Vec2 = (screen - translation).rotated(-rotation) / scale

    /**
     * Aplica um gesto de pinça mantendo o ponto do documento sob o [pivot] grudado nos dedos.
     */
    fun transformedBy(pan: Vec2, zoom: Float, rotationDelta: Float, pivot: Vec2): ViewTransform {
        val safeZoom = if (zoom.isFinite() && zoom > 0f) zoom else 1f
        val safeRotation = if (rotationDelta.isFinite()) rotationDelta else 0f
        val safePan = if (pan.isFinite) pan else Vec2.Zero
        val documentPivot = toDocument(pivot)
        val newScale = (scale * safeZoom).coerceIn(MIN_SCALE, MAX_SCALE)
        val newRotation = wrapAngle(rotation + safeRotation)
        val newTranslation = pivot + safePan - (documentPivot * newScale).rotated(newRotation)
        return ViewTransform(newTranslation, newScale, newRotation)
    }

    companion object {
        const val MIN_SCALE = 0.25f
        const val MAX_SCALE = 8f
        val Identity = ViewTransform()
    }
}
