package com.ejemplo.moldes

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View

class MoldView(context: Context) : View(context) {
    private val paintBorde = Paint().apply {
        color = Color.parseColor("#0f766e")
        style = Paint.Style.STROKE
        strokeWidth = 4f
        isAntiAlias = true
    }
    
    private val paintRelleno = Paint().apply {
        color = Color.parseColor("#2dd4bf")
        style = Paint.Style.FILL
        alpha = 80
        isAntiAlias = true
    }

    private var anchoPecho = 92f
    private var largoPrenda = 70f
    private val escala = 5f

    fun dibujarMolde(pecho: Float, largo: Float) {
        anchoPecho = pecho
        largoPrenda = largo
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        canvas.translate(width / 2f - (anchoPecho * escala) / 4f, 100f)

        val path = Path()
        val bw = (anchoPecho / 4f) * escala
        val L = largoPrenda * escala
        val nw = (anchoPecho / 12f) * escala
        val sl = (anchoPecho / 18f) * escala
        
        // Curva de escote y sisa
        path.moveTo(0f, 15f * escala)
        path.quadTo(0f, 0f, nw, 0f)
        path.lineTo(bw * 0.6f, sl)
        path.quadTo(bw, sl + (20f * escala), bw, (largoPrenda / 3f) * escala)
        path.lineTo(bw, L)
        path.lineTo(0f, L)
        path.lineTo(0f, 15f * escala)

        canvas.drawPath(path, paintRelleno)
        canvas.drawPath(path, paintBorde)
    }
}
