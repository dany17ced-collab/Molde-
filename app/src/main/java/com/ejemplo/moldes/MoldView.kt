package com.ejemplo.moldes

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min

class MoldView(context: Context) : View(context) {
    private val paintBorde = Paint().apply { color = Color.parseColor("#0f766e"); style = Paint.Style.STROKE; strokeWidth = 4f; isAntiAlias = true }
    private val paintRelleno = Paint().apply { color = Color.parseColor("#2dd4bf"); style = Paint.Style.FILL; alpha = 80; isAntiAlias = true }
    private val paintTexto = Paint().apply { color = Color.BLACK; textSize = 35f; isAntiAlias = true; typeface = Typeface.DEFAULT_BOLD }
    private val paintTela = Paint().apply { color = Color.parseColor("#888888"); style = Paint.Style.STROKE; strokeWidth = 4f; pathEffect = DashPathEffect(floatArrayOf(15f, 15f), 0f) }
    private val paintTrazo = Paint().apply { color = Color.RED; style = Paint.Style.STROKE; strokeWidth = 6f; isAntiAlias = true }
    
    private val colores = intArrayOf(Color.parseColor("#80FF0000"), Color.parseColor("#8000FF00"), Color.parseColor("#800000FF"))
    private val escalaBase = 3.0f 

    // Estados del lienzo
    private var modoActual = "MATEMATICO" // MATEMATICO, ESCANER, NESTING
    
    // Lista de piezas para Nesting
    private var piezas = mutableListOf<Pieza>()
    data class Pieza(val nombre: String, var path: Path, var ancho: Float, var alto: Float, val color: Int)

    // Variables para el Escáner
    private var fotoFondo: Bitmap? = null
    private var pathTrazoCrudo = Path()
    private var puntosCrudos = mutableListOf<PointF>()
    private var pathTrazoCalibrado: Path? = null
    
    // --- INICIALIZADORES DE MODO ---

    fun cargarImagenParaTrazar(bitmap: Bitmap) {
        fotoFondo = bitmap
        pathTrazoCrudo.reset()
        puntosCrudos.clear()
        pathTrazoCalibrado = null
        modoActual = "ESCANER"
        invalidate()
    }

    fun dibujarPiezasMatematicas(tipo: String, pecho: Float, largo: Float, manga: Float, margen: Float) {
        piezas.clear()
        modoActual = "MATEMATICO"
        val m = margen * escalaBase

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

    // --- LÓGICA DE CALIBRACIÓN 2D (ANCHO Y LARGO) ---
    fun calibrarEscala2D(anchoRealCm: Float, largoRealCm: Float) {
        if (puntosCrudos.size < 5) return
        
        // 1. Calcular el Bounding Box de los puntos que dibujaste
        var minX = Float.MAX_VALUE; var maxX = Float.MIN_VALUE
        var minY = Float.MAX_VALUE; var maxY = Float.MIN_VALUE
        for (p in puntosCrudos) {
            if (p.x < minX) minX = p.x; if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y; if (p.y > maxY) maxY = p.y
        }
        
        val anchoPx = maxX - minX
        val altoPx = maxY - minY
        
        if (anchoPx <= 0 || altoPx <= 0) return

        // 2. Calcular factores de escala
        val scaleX = (anchoRealCm * escalaBase) / anchoPx
        val scaleY = (largoRealCm * escalaBase) / altoPx

        // 3. Aplicar matriz de transformación al path original
        val matrix = Matrix()
        matrix.postTranslate(-minX, -minY) // Mover al origen
        matrix.postScale(scaleX, scaleY)   // Escalar a las medidas reales
        
        val nuevoPath = Path()
        nuevoPath.set(pathTrazoCrudo)
        nuevoPath.transform(matrix)
        
        // 4. Suavizar el trazo (Bezier Quadrática)
        pathTrazoCalibrado = suavizarPath(nuevoPath)
        
        // 5. Empaquetar como una pieza válida para el Nesting
        piezas.clear()
        piezas.add(Pieza("Molde Escaneado", pathTrazoCalibrado!!, anchoRealCm * escalaBase, largoRealCm * escalaBase, colores[2]))
        
        modoActual = "MATEMATICO" // Salir del modo escáner para ver el resultado limpio
        invalidate()
    }

    // Algoritmo matemático para suavizar líneas
    private fun suavizarPath(pathOriginal: Path): Path {
        val pathSuave = Path()
        val pm = PathMeasure(pathOriginal, false)
        val length = pm.length
        val numPuntos = (length / 20).toInt().coerceAtLeast(10)
        val pos = FloatArray(2)
        val tan = FloatArray(2)
        
        var prevX = 0f; var prevY = 0f
        for (i in 0..numPuntos) {
            pm.getPosTan(length * i / numPuntos, pos, tan)
            if (i == 0) {
                pathSuave.moveTo(pos[0], pos[1])
                prevX = pos[0]; prevY = pos[1]
            } else {
                val midX = (prevX + pos[0]) / 2
                val midY = (prevY + pos[1]) / 2
                pathSuave.quadTo(prevX, prevY, midX, midY)
                prevX = pos[0]; prevY = pos[1]
            }
        }
        pathSuave.lineTo(prevX, prevY)
        return pathSuave
    }

    // --- LÓGICA DE ACOMODO EN TELA (NESTING) ---
    fun acomodarEnTela(anchoTelaCm: Float) {
        if (piezas.isEmpty()) return
        modoActual = "NESTING"
        val anchoTelaPx = anchoTelaCm * escalaBase
        
        // Algoritmo de empaquetado simple (Bottom-Left + Rotación 90)
        var currX = 10f
        var currY = 100f
        var maxRowHeight = 0f

        for (p in piezas) {
            // Recalcular Bounding Box de la pieza real
            val bounds = RectF()
            p.path.computeBounds(bounds, true)
            p.ancho = bounds.width()
            p.alto = bounds.height()

            // ¿Cabe a lo ancho?
            if (currX + p.ancho > anchoTelaPx) {
                // Intentar rotarla
                val matrix = Matrix()
                matrix.postRotate(90f)
                val pathRotado = Path()
                pathRotado.set(p.path)
                pathRotado.transform(matrix)
                
                val boundsRot = RectF()
                pathRotado.computeBounds(boundsRot, true)
                
                if (currX + boundsRot.width() <= anchoTelaPx) {
                    // Sí cabe rotada, aplicar cambios
                    p.path = pathRotado
                    p.ancho = boundsRot.width()
                    p.alto = boundsRot.height()
                } else {
                    // No cabe, saltar de fila
                    currX = 10f
                    currY += maxRowHeight + 20f
                    maxRowHeight = 0f
                }
            }
            
            // Guardar la posición de dibujo en un tag (usando Matrix local)
            val mat = Matrix()
            mat.postTranslate(currX - bounds.left, currY - bounds.top)
            p.path.transform(mat)

            currX += p.ancho + 15f
            maxRowHeight = max(maxRowHeight, p.alto)
        }
        invalidate()
    }

    // --- DIBUJADO EN PANTALLA ---
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (modoActual != "ESCANER") return false

        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val x = event.x; val y = event.y
                if (puntosCrudos.isEmpty()) {
                    pathTrazoCrudo.moveTo(x, y)
                } else {
                    pathTrazoCrudo.lineTo(x, y)
                }
                puntosCrudos.add(PointF(x, y))
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)

        when (modoActual) {
            "ESCANER" -> {
                fotoFondo?.let {
                    val scale = min(width.toFloat() / it.width, height.toFloat() / it.height)
                    val matrix = Matrix()
                    matrix.postScale(scale, scale)
                    canvas.drawBitmap(it, matrix, null)
                }
                canvas.drawPath(pathTrazoCrudo, paintTrazo)
                canvas.drawText("Dibuja el contorno de la pieza", 20f, 50f, paintTexto)
            }
            "MATEMATICO" -> {
                if (piezas.isEmpty()) return
                // Dibuja todas las piezas lado a lado
                var offsetX = 50f
                var offsetY = 100f
                for (p in piezas) {
                    val bounds = RectF()
                    p.path.computeBounds(bounds, true)
                    
                    canvas.save()
                    canvas.translate(offsetX, offsetY)
                    val fillPaint = Paint(paintRelleno).apply { color = p.color }
                    canvas.drawPath(p.path, fillPaint)
                    canvas.drawPath(p.path, paintBorde)
                    canvas.drawText(p.nombre, 20f, 40f, paintTexto)
                    canvas.restore()
                    
                    offsetX += bounds.width() + 50f
                }
            }
            "NESTING" -> {
                val anchoTelaPx = anchoTelaCm * escalaBase
                canvas.drawRect(0f, 0f, anchoTelaPx, height.toFloat(), paintTela)
                canvas.drawText("Tela: ${anchoTelaCm.toInt()} cm", 20f, 50f, paintTexto)

                for (p in piezas) {
                    val fillPaint = Paint(paintRelleno).apply { color = p.color }
                    canvas.drawPath(p.path, fillPaint)
                    canvas.drawPath(p.path, paintBorde)
                    canvas.drawText(p.nombre, 20f, 40f, paintTexto) // Nota: ajustar posición de texto si se mueve
                }
            }
        }
    }

    // --- MATEMÁTICAS DE MOLDES (FÓRMULAS CAD) ---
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
