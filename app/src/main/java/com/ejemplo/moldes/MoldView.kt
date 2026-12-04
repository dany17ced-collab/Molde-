package com.ejemplo.moldes

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.hypot

class MoldView(context: Context) : View(context) {
    private val paintBorde = Paint().apply { color = Color.parseColor("#0f766e"); style = Paint.Style.STROKE; strokeWidth = 4f; isAntiAlias = true }
    private val paintRelleno = Paint().apply { color = Color.parseColor("#2dd4bf"); style = Paint.Style.FILL; alpha = 80; isAntiAlias = true }
    private val paintTexto = Paint().apply { color = Color.BLACK; textSize = 40f; isAntiAlias = true }
    private val paintTela = Paint().apply { color = Color.parseColor("#888888"); style = Paint.Style.STROKE; strokeWidth = 6f }
    private val paintTrazo = Paint().apply { color = Color.RED; style = Paint.Style.STROKE; strokeWidth = 6f; isAntiAlias = true }
    
    private val escalaBase = 3.0f 
    private var piezas = mutableListOf<Pieza>()
    private var mostrarTela = false
    private var anchoTelaCm = 80f

    // Variables para el modo Escáner
    private var fotoFondo: Bitmap? = null
    private var puntosTrazo = mutableListOf<PointF>()
    private var pathTrazo = Path()
    private var esModoTrazado = false
    private var escalaRealCalculada = 1f // Pixeles por cada cm real

    data class Pieza(val nombre: String, val path: Path, var ancho: Float, var alto: Float, val color: Int, var rotada: Boolean = false)

    fun cargarImagenParaTrazar(bitmap: Bitmap) {
        fotoFondo = bitmap
        puntosTrazo.clear()
        pathTrazo.reset()
        esModoTrazado = true
        piezas.clear()
        invalidate()
    }

    fun calibrarEscala(anchoRealCm: Float) {
        if (puntosTrazo.size < 2) {
            return
        }
        // Calculamos el ancho en pixeles de lo que trazamos
        var minX = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        for (p in puntosTrazo) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
        }
        val anchoPixeles = maxX - minX
        if (anchoPixeles > 0) {
            escalaRealCalculada = anchoPixeles / anchoRealCm // Cuántos pixeles es 1 cm
            invalidate()
        }
    }

    fun dibujarPiezas(tipo: String, pecho: Float, largo: Float, manga: Float, margen: Float, modoTela: Boolean, anchoTela: Float = 80f) {
        piezas.clear()
        mostrarTela = modoTela
        anchoTelaCm = anchoTela
        esModoTrazado = false // Apagamos el modo escáner

        val m = margen * escalaBase
        if (tipo == "Polo / Camiseta") {
            piezas.add(crearTorso(pecho, largo, m, true, Color.GREEN))
            piezas.add(crearTorso(pecho, largo, m, false, Color.BLUE))
            piezas.add(crearManga(pecho, manga, m, Color.RED))
        } else {
            val tipoPantalon = if (tipo == "Short") "Short" else "Pantalón"
            val largoReal = if (tipo == "Short") largo / 2 else largo
            piezas.add(crearPierna(pecho, largoReal, m, true, tipoPantalon, Color.GREEN))
            piezas.add(crearPierna(pecho, largoReal, m, false, tipoPantalon, Color.BLUE))
        }
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!esModoTrazado) return false

        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val x = event.x
                val y = event.y
                puntosTrazo.add(PointF(x, y))
                
                if (puntosTrazo.size == 1) {
                    pathTrazo.moveTo(x, y)
                } else {
                    pathTrazo.lineTo(x, y)
                }
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)

        // MODO ESCÁNER: Dibujar foto y trazo del dedo
        if (esModoTrazado && fotoFondo != null) {
            // Ajustar la imagen para que quepa en la pantalla
            val scale = minOf(width.toFloat() / fotoFondo!!.width, height.toFloat() / fotoFondo!!.height)
            val matrix = Matrix()
            matrix.postScale(scale, scale)
            canvas.drawBitmap(fotoFondo!!, matrix, null)

            canvas.drawPath(pathTrazo, paintTrazo) // Dibuja la línea roja de tu dedo
            canvas.drawText("Traza el borde. Escala calculada: 1cm = ${"%.2f".format(escalaRealCalculada)}px", 20f, 40f, paintTexto)
            return
        }

        // MODO NESTING: Acomodar moldes
        if (mostrarTela) {
            val telaAnchoPx = anchoTelaCm * escalaBase
            canvas.drawRect(0f, 0f, telaAnchoPx, height.toFloat(), paintTela)
            canvas.drawText("Ancho Tela: ${anchoTelaCm.toInt()} cm", 20f, 40f, paintTexto)

            var currX = 10f
            var currY = 100f
            var maxRowHeight = 0f

            for (p in piezas) {
                var anchoActual = p.ancho
                var altoActual = p.alto

                if (currX + anchoActual > telaAnchoPx) {
                    val anchoRotado = p.alto
                    if (currX + anchoRotado <= telaAnchoPx) {
                        p.rotada = true
                        anchoActual = anchoRotado
                        altoActual = p.ancho
                    } else {
                        currX = 10f
                        currY += maxRowHeight + 20f
                        maxRowHeight = 0f
                    }
                }
                
                canvas.save()
                canvas.translate(currX, currY)
                if (p.rotada) {
                    canvas.rotate(90f)
                    canvas.translate(0f, -p.ancho)
                }
                val fillPaint = Paint(paintRelleno).apply { color = p.color }
                canvas.drawPath(p.path, fillPaint)
                canvas.drawPath(p.path, paintBorde)
                canvas.drawText(p.nombre, 20f, 40f, paintTexto)
                canvas.restore()

                currX += anchoActual + 15f
                maxRowHeight = max(maxRowHeight, altoActual)
            }
        } else {
            // MODO SUELTO
            var offsetX = 50f
            var offsetY = 100f
            for (p in piezas) {
                canvas.save()
                canvas.translate(offsetX, offsetY)
                val fillPaint = Paint(paintRelleno).apply { color = p.color }
                canvas.drawPath(p.path, fillPaint)
                canvas.drawPath(p.path, paintBorde)
                canvas.drawText(p.nombre, 20f, 40f, paintTexto)
                canvas.restore()
                offsetX += p.ancho + 50f
            }
        }
    }

    // --- MATEMÁTICAS DE MOLDES ---
    private fun crearTorso(pecho: Float, largo: Float, m: Float, esDelantero: Boolean, color: Int): Pieza {
        val bw = ((pecho / 4f) * escalaBase) + m; val L = (largo * escalaBase) + m
        val nw = ((pecho / 12f) * escalaBase); val sl = ((pecho / 18f) * escalaBase); val ad = ((pecho / 4.5f) * escalaBase) + m
        val cuelloY = if (esDelantero) 18f * escalaBase else 5f * escalaBase
        val path = Path()
        path.moveTo(0f, cuelloY); path.quadTo(0f, 0f, nw, 0f); path.lineTo(bw * 0.65f, sl)
        path.quadTo(bw, sl + 20f, bw, ad); path.lineTo(bw, L); path.lineTo(0f, L); path.close()
        return Pieza(if (esDelantero) "Frente" else "Espalda", path, bw, L, color)
    }

    private fun crearManga(pecho: Float, largoManga: Float, m: Float, color: Int): Pieza {
        val sw = ((pecho / 6f) * escalaBase) + m; val copa = ((pecho / 7f) * escalaBase) + m; val L = (largoManga * escalaBase) + m
        val path = Path()
        path.moveTo(0f, copa); path.quadTo(sw * 0.3f, 0f, sw, copa)
        path.lineTo(sw * 0.8f, L); path.lineTo(sw * 0.2f, L); path.close()
        return Pieza("Manga", path, sw, L, color)
    }

    private fun crearPierna(cadera: Float, largo: Float, m: Float, esDelantero: Boolean, tipo: String, color: Int): Pieza {
        val hw = ((cadera / 4f) * escalaBase) + m; val tiro = ((cadera / 3.2f) * escalaBase) + m
        val L = (largo * escalaBase) + m; val anchoBajo = ((cadera / 8f) * escalaBase) + m
        val path = Path()
        path.moveTo(0f, 0f); path.lineTo(hw, 0f); path.lineTo(hw + (10f * escalaBase), tiro * 0.4f)
        path.quadTo(hw + (20f * escalaBase), tiro * 0.8f, hw + (15f * escalaBase), tiro)
        path.lineTo(anchoBajo, L); path.lineTo(0f, L); path.close()
        return Pieza(if(esDelantero) "$tipo Frente" else "$tipo Atrás", path, hw + (20f * escalaBase), L, color)
    }
}
