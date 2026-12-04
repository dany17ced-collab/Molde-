package com.ejemplo.moldes

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.max

class MoldView(context: Context) : View(context) {
    private val paintBorde = Paint().apply { color = Color.parseColor("#0f766e"); style = Paint.Style.STROKE; strokeWidth = 4f; isAntiAlias = true }
    private val paintRelleno = Paint().apply { color = Color.parseColor("#2dd4bf"); style = Paint.Style.FILL; alpha = 80; isAntiAlias = true }
    private val paintMargen = Paint().apply { color = Color.parseColor("#c0392b"); style = Paint.Style.STROKE; strokeWidth = 2f; pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f); isAntiAlias = true }
    private val paintTexto = Paint().apply { color = Color.BLACK; textSize = 35f; isAntiAlias = true }
    private val paintTela = Paint().apply { color = Color.parseColor("#888888"); style = Paint.Style.STROKE; strokeWidth = 6f }
    
    private val colores = intArrayOf(
        Color.parseColor("#80FF0000"), Color.parseColor("#8000FF00"),
        Color.parseColor("#800000FF"), Color.parseColor("#80FFFF00")
    )

    private val escala = 3.0f 
    private var piezas = mutableListOf<Pieza>()
    private var mostrarTela = false
    private var anchoTelaCm = 150f

    // Añadimos "rotada" a la clase Pieza para el Nesting inteligente
    data class Pieza(val nombre: String, val path: Path, var ancho: Float, var alto: Float, val color: Int, var rotada: Boolean = false)

    fun dibujarPiezas(tipo: String, pecho: Float, largo: Float, manga: Float, margen: Float, modoTela: Boolean, anchoTela: Float = 150f) {
        piezas.clear()
        mostrarTela = modoTela
        anchoTelaCm = anchoTela
        val m = margen * escala // Convertir margen a pixeles

        if (tipo == "Polo / Camiseta") {
            piezas.add(crearTorso(pecho, largo, m, true, colores[0]))
            piezas.add(crearTorso(pecho, largo, m, false, colores[1]))
            piezas.add(crearManga(pecho, manga, m, colores[2]))
        } else {
            val tipoPantalon = if (tipo == "Short") "Short" else "Pantalón"
            val largoReal = if (tipo == "Short") largo / 2 else largo
            piezas.add(crearPierna(pecho, largoReal, m, true, tipoPantalon, colores[0]))
            piezas.add(crearPierna(pecho, largoReal, m, false, tipoPantalon, colores[1]))
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)

        if (!mostrarTela) {
            // MODO PIEZAS SUELTAS
            var offsetX = 50f
            var offsetY = 50f
            var maxRowHeight = 0f
            
            for (p in piezas) {
                if (offsetX + p.ancho > width - 50f) {
                    offsetX = 50f
                    offsetY += maxRowHeight + 100f
                    maxRowHeight = 0f
                }
                canvas.save()
                canvas.translate(offsetX, offsetY)
                val fillPaint = Paint(paintRelleno).apply { color = p.color }
                
                // Dibujar línea de margen exterior (Simulada)
                canvas.drawPath(p.path, fillPaint)
                canvas.drawPath(p.path, paintBorde)
                canvas.drawPath(p.path, paintMargen) // Línea roja punteada representativa de costura
                
                canvas.drawText(p.nombre, 20f, 40f, paintTexto)
                canvas.restore()
                
                offsetX += p.ancho + 100f
                maxRowHeight = max(maxRowHeight, p.alto)
            }
        } else {
            // MODO TRAZO EN TELA INTELIGENTE (Gira piezas si ahorra espacio)
            val telaAnchoPx = anchoTelaCm * escala
            canvas.drawRect(0f, 0f, telaAnchoPx, height.toFloat(), paintTela)
            canvas.drawText("Ancho Tela: ${anchoTelaCm.toInt()} cm", 20f, 40f, paintTexto)

            var currX = 10f
            var currY = 100f
            var maxRowHeight = 0f

            for (p in piezas) {
                // ¿Cabe horizontalmente? Si no, probamos si cabe rotada 90 grados
                var anchoActual = p.ancho
                var altoActual = p.alto

                if (currX + anchoActual > telaAnchoPx) {
                    // Intentar rotar
                    val anchoRotado = p.alto
                    val altoRotado = p.ancho
                    
                    if (currX + anchoRotado <= telaAnchoPx) {
                        // Sí cabe rotada, la marcamos
                        p.rotada = true
                        anchoActual = anchoRotado
                        altoActual = altoRotado
                    } else {
                        // No cabe de ninguna forma, saltamos de fila
                        currX = 10f
                        currY += maxRowHeight + 20f
                        maxRowHeight = 0f
                    }
                }
                
                canvas.save()
                canvas.translate(currX, currY)
                
                if (p.rotada) {
                    canvas.rotate(90f) // Rotamos el lienzo
                    canvas.translate(0f, -p.ancho) // Ajustamos para que no se salga
                }

                val fillPaint = Paint(paintRelleno).apply { color = p.color }
                canvas.drawPath(p.path, fillPaint)
                canvas.drawPath(p.path, paintBorde)
                canvas.drawText(p.nombre, 20f, 40f, paintTexto)
                canvas.restore()

                currX += anchoActual + 15f
                maxRowHeight = max(maxRowHeight, altoActual)
            }
        }
    }

    // --- MATEMÁTICAS CON MARGEN DE COSTURA ---

    private fun crearTorso(pecho: Float, largo: Float, m: Float, esDelantero: Boolean, color: Int): Pieza {
        val bw = ((pecho / 4f) * escala) + m
        val L = (largo * escala) + m
        val nw = ((pecho / 12f) * escala)
        val sl = ((pecho / 18f) * escala)
        val ad = ((pecho / 4.5f) * escala) + m
        val cuelloY = if (esDelantero) 18f * escala else 5f * escala

        val path = Path()
        path.moveTo(0f, cuelloY)
        path.quadTo(0f, 0f, nw, 0f)
        path.lineTo(bw * 0.65f, sl)
        path.quadTo(bw, sl + 20f, bw, ad)
        path.lineTo(bw, L)
        path.lineTo(0f, L)
        path.close()

        return Pieza(if (esDelantero) "Frente" else "Espalda", path, bw, L, color)
    }

    private fun crearManga(pecho: Float, largoManga: Float, m: Float, color: Int): Pieza {
        val sw = ((pecho / 6f) * escala) + m
        val copa = ((pecho / 7f) * escala) + m
        val L = (largoManga * escala) + m

        val path = Path()
        path.moveTo(0f, copa)
        path.quadTo(sw * 0.3f, 0f, sw, copa)
        path.lineTo(sw * 0.8f, L)
        path.lineTo(sw * 0.2f, L)
        path.close()

        return Pieza("Manga", path, sw, L, color)
    }

    private fun crearPierna(cadera: Float, largo: Float, m: Float, esDelantero: Boolean, tipo: String, color: Int): Pieza {
        val hw = ((cadera / 4f) * escala) + m
        val tiro = ((cadera / 3.2f) * escala) + m
        val L = (largo * escala) + m
        val anchoBajo = ((cadera / 8f) * escala) + m
        
        val path = Path()
        path.moveTo(0f, 0f)
        path.lineTo(hw, 0f)
        path.lineTo(hw + (10f * escala), tiro * 0.4f)
        path.quadTo(hw + (20f * escala), tiro * 0.8f, hw + (15f * escala), tiro)
        path.lineTo(anchoBajo, L)
        path.lineTo(0f, L)
        path.close()

        val nombre = if(esDelantero) "$tipo Frente" else "$tipo Atrás"
        return Pieza(nombre, path, hw + (20f * escala), L, color)
    }
}
