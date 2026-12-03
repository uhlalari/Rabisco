package com.uhlalari.rabisco.feature.canvas.coloring

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * O desenho clássico do paint de criança, para colorir: casinha, sol, montanhas, nuvens,
 * árvore e flores. Desenhado em código num quadro lógico de 1000 x 1400, encaixado na folha,
 * com formas fechadas para o balde funcionar.
 */
internal object HouseSunMountainsPage {

    private const val FRAME_WIDTH = 1000f
    private const val FRAME_HEIGHT = 1400f

    fun draw(canvas: Canvas, area: RectF) {
        val scale = min(area.width() / FRAME_WIDTH, area.height() / FRAME_HEIGHT)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 7f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        canvas.save()
        canvas.translate(area.centerX() - FRAME_WIDTH * scale / 2f, area.centerY() - FRAME_HEIGHT * scale / 2f)
        canvas.scale(scale, scale)
        canvas.drawRect(0f, 0f, FRAME_WIDTH, FRAME_HEIGHT, paint)
        mountains(canvas, paint)
        sun(canvas, paint)
        cloud(canvas, paint, 210f, 230f, 1f)
        cloud(canvas, paint, 520f, 140f, 0.8f)
        ground(canvas, paint)
        house(canvas, paint)
        tree(canvas, paint)
        flower(canvas, paint, 620f, 1180f)
        flower(canvas, paint, 720f, 1250f)
        flower(canvas, paint, 880f, 1170f)
        canvas.restore()
    }

    private fun mountains(canvas: Canvas, paint: Paint) {
        canvas.drawPath(
            polyline(0f to 820f, 230f to 470f, 400f to 680f, 610f to 380f, 820f to 690f, 1000f to 520f),
            paint,
        )
        canvas.drawPath(polyline(170f to 560f, 205f to 540f, 230f to 575f, 260f to 535f, 290f to 560f), paint)
        canvas.drawPath(polyline(540f to 485f, 575f to 455f, 610f to 495f, 645f to 450f, 680f to 490f), paint)
    }

    private fun sun(canvas: Canvas, paint: Paint) {
        val cx = 820f
        val cy = 210f
        canvas.drawCircle(cx, cy, 85f, paint)
        repeat(12) { i ->
            val angle = i * Math.PI.toFloat() / 6f
            canvas.drawLine(
                cx + cos(angle) * 110f, cy + sin(angle) * 110f,
                cx + cos(angle) * 160f, cy + sin(angle) * 160f,
                paint,
            )
        }
        canvas.drawArc(RectF(cx - 40f, cy - 10f, cx + 40f, cy + 45f), 20f, 140f, false, paint)
        canvas.drawCircle(cx - 28f, cy - 22f, 8f, paint)
        canvas.drawCircle(cx + 28f, cy - 22f, 8f, paint)
    }

    private fun cloud(canvas: Canvas, paint: Paint, x: Float, y: Float, size: Float) {
        val path = Path().apply {
            moveTo(x - 120f * size, y + 30f * size)
            cubicTo(x - 170f * size, y + 30f * size, x - 160f * size, y - 50f * size, x - 100f * size, y - 40f * size)
            cubicTo(x - 90f * size, y - 110f * size, x + 10f * size, y - 110f * size, x + 20f * size, y - 50f * size)
            cubicTo(x + 60f * size, y - 90f * size, x + 140f * size, y - 60f * size, x + 120f * size, y)
            cubicTo(x + 170f * size, y + 10f * size, x + 160f * size, y + 30f * size, x + 120f * size, y + 30f * size)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun ground(canvas: Canvas, paint: Paint) {
        val path = Path().apply {
            moveTo(0f, 1040f)
            cubicTo(250f, 1000f, 600f, 1080f, 1000f, 1020f)
        }
        canvas.drawPath(path, paint)
        val trail = Path().apply {
            moveTo(300f, 1050f)
            cubicTo(260f, 1180f, 200f, 1280f, 120f, 1400f)
            moveTo(380f, 1050f)
            cubicTo(380f, 1180f, 360f, 1300f, 330f, 1400f)
        }
        canvas.drawPath(trail, paint)
    }

    private fun house(canvas: Canvas, paint: Paint) {
        canvas.drawRect(130f, 760f, 530f, 1050f, paint)
        canvas.drawPath(polyline(90f to 770f, 330f to 560f, 570f to 770f, 90f to 770f), paint)
        canvas.drawPath(polyline(430f to 660f, 430f to 580f, 490f to 580f, 490f to 712f), paint)
        canvas.drawRect(290f, 900f, 380f, 1050f, paint)
        canvas.drawCircle(365f, 980f, 7f, paint)
        canvas.drawRect(170f, 820f, 250f, 900f, paint)
        canvas.drawLine(210f, 820f, 210f, 900f, paint)
        canvas.drawLine(170f, 860f, 250f, 860f, paint)
        canvas.drawRect(410f, 820f, 490f, 900f, paint)
        canvas.drawLine(450f, 820f, 450f, 900f, paint)
        canvas.drawLine(410f, 860f, 490f, 860f, paint)
        canvas.drawCircle(330f, 680f, 38f, paint)
    }

    private fun tree(canvas: Canvas, paint: Paint) {
        canvas.drawPath(polyline(740f to 1045f, 750f to 900f, 790f to 900f, 800f to 1035f), paint)
        val crown = Path().apply {
            moveTo(700f, 905f)
            cubicTo(620f, 900f, 630f, 800f, 690f, 790f)
            cubicTo(680f, 720f, 780f, 690f, 810f, 750f)
            cubicTo(880f, 730f, 920f, 820f, 870f, 860f)
            cubicTo(900f, 920f, 830f, 940f, 800f, 905f)
            close()
        }
        canvas.drawPath(crown, paint)
        canvas.drawCircle(720f, 830f, 14f, paint)
        canvas.drawCircle(830f, 800f, 14f, paint)
    }

    private fun flower(canvas: Canvas, paint: Paint, x: Float, y: Float) {
        canvas.drawLine(x, y + 22f, x, y + 90f, paint)
        repeat(5) { i ->
            val angle = i * 2f * Math.PI.toFloat() / 5f
            canvas.drawCircle(x + cos(angle) * 26f, y + sin(angle) * 26f, 16f, paint)
        }
        canvas.drawCircle(x, y, 12f, paint)
    }

    private fun polyline(vararg points: Pair<Float, Float>): Path = Path().apply {
        points.forEachIndexed { index, (x, y) -> if (index == 0) moveTo(x, y) else lineTo(x, y) }
    }
}
