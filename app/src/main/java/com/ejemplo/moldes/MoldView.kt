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
        alpha = 60
        isAntiAlias = true
    }

    private val paintTexto = Paint().apply {
        color = Color.BLACK
        textSize = 30f
        isAntiAlias = true
    }

    private var tipoPrenda = "Polo / Camiseta"
    private var pecho = 92f
    private var largo = 70f
    private var largoManga = 21f
    private val escala = 3.5f // 1 cm = 3.5 pixeles

    fun configurarPrenda(tipo: String, pecho: Float, largo: Float, manga: Float) {
        this.tipoPrenda = tipo
        this.pecho = pecho
        this.largo = largo
        this.largoManga = manga
        invalidate() // Redibuja la pantalla
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE) // Fondo del lienzo

        if (tipoPrenda == "Polo / Camiseta") {
            dibujarTorso(canvas, esDelantero = true, offsetX = 50f, offsetY = 50f)
            dibujarTorso(canvas, esDelantero = false, offsetX = 400f, offsetY = 50f)
            dibujarManga(canvas, offsetX = 50f, offsetY = 450f)
        } else {
            // Aquí iría el dibujo de pantalón/short (Próximo paso)
            canvas.drawText("Dibujo de pantalón en desarrollo...", 50f, 100f, paintTexto)
        }
    }

    private fun dibujarTorso(canvas: Canvas, esDelantero: Boolean, offsetX: Float, offsetY: Float) {
        canvas.save()
        canvas.translate(offsetX, offsetY)

        val bw = (pecho / 4f) * escala // Ancho de pecho
        val L = largo * escala // Largo total
        val nw = (pecho / 12f) * escala // Ancho de cuello
        val sl = (pecho / 18f) * escala // Caída de hombro
        val ad = (pecho / 4.5f) * escala // Profundidad de sisa (axila)
        
        // La espalda tiene el cuello más alto, el delantero más bajo
        val cuelloY = if (esDelantero) 18f * escala else 5f * escala

        val path = Path()

        path.moveTo(0f, cuelloY) // Centro del cuello
        path.quadTo(0f, 0f, nw, 0f) // Curva de escote
        path.lineTo(bw * 0.65f, sl) // Hombro
        path.quadTo(bw, sl + 20f, bw, ad) // Curva de sisa (axila)
        path.lineTo(bw, L) // Costado
        path.lineTo(0f, L) // Bajo
        path.close()

        canvas.drawPath(path, paintRelleno)
        canvas.drawPath(path, paintBorde)

        // Texto identificador
        val nombre = if (esDelantero) "Delantero" else "Espalda"
        canvas.drawText(nombre, bw / 4f, L / 2f, paintTexto)

        canvas.restore()
    }

    private fun dibujarManga(canvas: Canvas, offsetX: Float, offsetY: Float) {
        canvas.save()
        canvas.translate(offsetX, offsetY)

        val sw = (pecho / 6f) * escala // Ancho de manga
        val copa = (pecho / 7f) * escala // Altura de copa
        val L = largoManga * escala // Largo de manga

        val path = Path()

        path.moveTo(0f, copa)
        path.quadTo(sw * 0.3f, 0f, sw, copa) // Curva de copa
        path.lineTo(sw * 0.8f, L) // Bajada
        path.lineTo(sw * 0.2f, L) // Bajo
        path.close()

        canvas.drawPath(path, paintRelleno)
        canvas.drawPath(path, paintBorde)
        
        canvas.drawText("Manga", sw / 3f, L / 2f, paintTexto)

        canvas.restore()
    }
}
