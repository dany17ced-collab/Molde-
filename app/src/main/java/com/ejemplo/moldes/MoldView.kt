package com.ejemplo.moldes

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min

class MoldView(context: Context) : View(context) {
    private val paintBorde = Paint().apply { color = Color.parseColor("#333333"); style = Paint.Style.STROKE; strokeWidth = 3f; isAntiAlias = true }
    private val paintRelleno = Paint().apply { style = Paint.Style.FILL; alpha = 50; isAntiAlias = true }
    private val paintTexto = Paint().apply { color = Color.BLACK; textSize = 40f; isAntiAlias = true; typeface = Typeface.DEFAULT_BOLD }
    private val paintTela = Paint().apply { color = Color.parseColor("#888888"); style = Paint.Style.STROKE; strokeWidth = 4f; pathEffect = DashPathEffect(floatArrayOf(15f, 15f), 0f) }
    
    private val paintTrazo = Paint().apply { 
        color = Color.RED; style = Paint.Style.STROKE; strokeWidth = 6f; isAntiAlias = true; 
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND 
    }
    
    private val escalaBase = 3.0f 
    private var modo = "MENU" 
    
    private var piezasGrading = mutableListOf<PiezaDibujo>()
    private var piezasNesting = mutableListOf<PiezaDibujo>()
    private var anchoTelaGlobal = 150f

    private val todasLasTallas = arrayOf("2", "4", "6", "8", "10", "12", "14", "16", "S", "M", "L", "XL")

    // Variables para el Escáner RÁPIDO
    private var fotoFondo: Bitmap? = null
    private var bitmapTrazo: Bitmap? = null // Capa transparente para dibujo rápido
    private var canvasTrazo: Canvas? = null  // Lienzo de la capa transparente
    private var pathTrazoCrudo = Path()
    private var puntosCrudos = mutableListOf<PointF>()
    private var piezaEscaneada: PiezaDibujo? = null
    
    private var lastX = 0f
    private var lastY = 0f

    data class PiezaDibujo(val path: Path, val talla: String, val tipo: String, val color: Int)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            // Creamos la capa transparente del tamaño de la pantalla
            if (bitmapTrazo == null || bitmapTrazo?.width != w || bitmapTrazo?.height != h) {
                bitmapTrazo = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                canvasTrazo = Canvas(bitmapTrazo!!)
            }
        }
    }

    fun mostrarMenuPrincipal() {
        modo = "MENU"
        invalidate()
    }

    // --- LÓGICA DEL GENERADOR MATEMÁTICO ---
    fun configurarY_DibujarGrading(tipo: String, tallaBase: String, pecho: Float, largo: Float, manga: Float, tallas: List<String>) {
        modo = "GRADING"
        piezasGrading.clear()
        piezasNesting.clear()
        
        val indexBase = todasLasTallas.indexOf(tallaBase)
        val coloresTallas = arrayOf(Color.BLUE, Color.GREEN, Color.RED, Color.MAGENTA, Color.CYAN, Color.YELLOW)

        tallas.forEachIndexed { index, talla ->
            val diff = todasLasTallas.indexOf(talla) - indexBase
            val pPecho = pecho + (diff * 4f)
            val pLargo = largo + (diff * 2f)
            val pManga = manga + (diff * 1f)
            val color = coloresTallas[index % coloresTallas.size]

            piezasGrading.add(PiezaDibujo(generarPiezaMatematica(tipo, pPecho, pLargo, true), talla, "Frente", color))
            piezasGrading.add(PiezaDibujo(generarPiezaMatematica(tipo, pPecho, pLargo, false), talla, "Espalda", color))
            piezasGrading.add(PiezaDibujo(generarMangaMatematica(pPecho, pManga), talla, "Manga", color))
        }
        invalidate()
    }

    // --- LÓGICA DEL ESCÁNER DE FOTOS ---
    fun cargarImagenParaTrazar(bitmap: Bitmap) {
        fotoFondo = bitmap
        pathTrazoCrudo.reset()
        puntosCrudos.clear()
        piezaEscaneada = null
        
        // Limpiamos el lienzo transparente
        bitmapTrazo?.eraseColor(Color.TRANSPARENT)
        
        modo = "ESCANER"
        invalidate()
    }

    fun calibrarEscalaEscaneo(anchoReal: Float, largoReal: Float) {
        if (puntosCrudos.size < 5) {
            // Si hay muy pocos puntos, no hace nada
            return
        }
        
        var minX = Float.MAX_VALUE; var maxX = Float.MIN_VALUE
        var minY = Float.MAX_VALUE; var maxY = Float.MIN_VALUE
        for (p in puntosCrudos) {
            if (p.x < minX) minX = p.x; if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y; if (p.y > maxY) maxY = p.y
        }
        
        val anchoPx = maxX - minX
        val altoPx = maxY - minY
        if (anchoPx <= 0 || altoPx <= 0) return

        val scaleX = (anchoReal * escalaBase) / anchoPx
        val scaleY = (largoReal * escalaBase) / altoPx

        val matrix = Matrix()
        matrix.postTranslate(-minX, -minY)
        matrix.postScale(scaleX, scaleY)
        
        val nuevoPath = Path()
        nuevoPath.set(pathTrazoCrudo)
        nuevoPath.transform(matrix)
        
        val pathSuave = suavizarPath(nuevoPath)
        
        piezaEscaneada = PiezaDibujo(pathSuave, "Escaneada", "Molde Real", Color.parseColor("#ff5722"))
        modo = "ESCANER_RESULTADO"
        invalidate()
    }

    private fun suavizarPath(pathOriginal: Path): Path {
        val pathSuave = Path()
        val pm = PathMeasure(pathOriginal, false)
        val length = pm.length
        if (length <= 0f) return pathOriginal
        val numPuntos = (length / 20f).toInt().coerceAtLeast(10)
        val pos = FloatArray(2)
        val tan = FloatArray(2)
        
        var prevX = 0f; var prevY = 0f
        for (i in 0..numPuntos) {
            pm.getPosTan(length * i / numPuntos, pos, tan)
            if (i == 0) {
                pathSuave.moveTo(pos[0], pos[1])
                prevX = pos[0]; prevY = pos[1]
            } else {
                val midX = (prevX + pos[0]) / 2f
                val midY = (prevY + pos[1]) / 2f
                pathSuave.quadTo(prevX, prevY, midX, midY)
                prevX = pos[0]; prevY = pos[1]
            }
        }
        pathSuave.lineTo(prevX, prevY)
        return pathSuave
    }

    // --- LÓGICA DE TRAZO EN TELA (NESTING) ---
    fun dibujarNesting(anchoTela: Float) {
        modo = "NESTING"
        anchoTelaGlobal = anchoTela
        piezasNesting.clear()
        
        val listaParaAcomodar = mutableListOf<PiezaDibujo>()
        listaParaAcomodar.addAll(piezasGrading)
        piezaEscaneada?.let { listaParaAcomodar.add(it) }

        if (listaParaAcomodar.isEmpty()) {
            invalidate()
            return
        }

        val anchoTelaPx = anchoTela * escalaBase
        var currX = 10f
        var currY = 100f
        var maxRowHeight = 0f

        for (pieza in listaParaAcomodar) {
            val bounds = RectF()
            pieza.path.computeBounds(bounds, true)
            var anchoPieza = bounds.width()
            var altoPieza = bounds.height()

            if (currX + anchoPieza > anchoTelaPx) {
                val matrix = Matrix()
                matrix.postRotate(90f)
                val pathRotado = Path()
                pathRotado.set(pieza.path)
                pathRotado.transform(matrix)
                
                val boundsRot = RectF()
                pathRotado.computeBounds(boundsRot, true)
                
                if (currX + boundsRot.width() <= anchoTelaPx) {
                    pieza.path.set(pathRotado)
                    anchoPieza = boundsRot.width()
                    altoPieza = boundsRot.height()
                } else {
                    currX = 10f
                    currY += maxRowHeight + 20f
                    maxRowHeight = 0f
                }
            }
            
            val finalBounds = RectF()
            pieza.path.computeBounds(finalBounds, true)
            val matFinal = Matrix()
            matFinal.postTranslate(currX - finalBounds.left, currY - finalBounds.top)
            pieza.path.transform(matFinal)
            
            piezasNesting.add(pieza)

            currX += anchoPieza + 15f
            maxRowHeight = max(maxRowHeight, altoPieza)
        }
        invalidate()
    }

    // --- DIBUJADO TÁCTIL (SÚPER RÁPIDO) ---
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (modo != "ESCANER") return false
        
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                pathTrazoCrudo.moveTo(event.x, event.y)
                puntosCrudos.add(PointF(event.x, event.y))
                // Pintamos un punto en la capa
                canvasTrazo?.drawPoint(event.x, event.y, paintTrazo)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val x = event.x
                val y = event.y
                // Pintamos la línea en la capa transparente (Sin recalcular el Path gigante en pantalla)
                canvasTrazo?.drawLine(lastX, lastY, x, y, paintTrazo)
                
                pathTrazoCrudo.lineTo(x, y)
                puntosCrudos.add(PointF(x, y))
                
                lastX = x
                lastY = y
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)

        when (modo) {
            "MENU" -> {
                canvas.drawText("Selecciona una opción", 50f, 100f, paintTexto)
            }
            "GRADING" -> {
                var offsetX = 50f
                val offsetY = 150f
                val agrupadas = piezasGrading.groupBy { it.talla }
                agrupadas.forEach { (talla, piezas) ->
                    piezas.forEach { p ->
                        canvas.save()
                        canvas.translate(offsetX, offsetY)
                        paintRelleno.color = p.color
                        canvas.drawPath(p.path, paintRelleno)
                        paintBorde.color = p.color
                        canvas.drawPath(p.path, paintBorde)
                        canvas.restore()
                    }
                    canvas.drawText("Talla $talla", offsetX, offsetY - 20f, paintTexto)
                    offsetX += 200f 
                }
            }
            "ESCANER" -> {
                // Dibujamos la foto
                fotoFondo?.let {
                    val scale = min(width.toFloat() / it.width, height.toFloat() / it.height)
                    val matrix = Matrix()
                    matrix.postScale(scale, scale)
                    canvas.drawBitmap(it, matrix, null)
                }
                // Dibujamos la CAPA TRANSPARENTE (donde está el trazo rojo)
                bitmapTrazo?.let {
                    canvas.drawBitmap(it, 0f, 0f, null)
                }
                canvas.drawText("Dibuja el contorno sobre la foto", 20f, 50f, paintTexto)
            }
            "ESCANER_RESULTADO" -> {
                canvas.drawText("Molde Escaneado", 20f, 50f, paintTexto)
                piezaEscaneada?.let {
                    paintRelleno.color = it.color
                    paintBorde.color = it.color
                    canvas.save()
                    canvas.translate(50f, 100f)
                    canvas.drawPath(it.path, paintRelleno)
                    canvas.drawPath(it.path, paintBorde)
                    canvas.restore()
                }
            }
            "NESTING" -> {
                val anchoTelaPx = anchoTelaGlobal * escalaBase
                canvas.drawRect(0f, 0f, anchoTelaPx, height.toFloat(), paintTela)
                canvas.drawText("Tela: ${anchoTelaGlobal.toInt()} cm", 20f, 50f, paintTexto)

                for (p in piezasNesting) {
                    paintRelleno.color = Color.parseColor("#4CAF50")
                    canvas.drawPath(p.path, paintRelleno)
                    paintBorde.color = Color.BLACK
                    canvas.drawPath(p.path, paintBorde)
                }
            }
        }
    }

    // --- MATEMÁTICAS DE PIEZAS ---
    private fun generarPiezaMatematica(tipo: String, pecho: Float, largo: Float, esFrente: Boolean): Path {
        val bw = (pecho / 4f) * escalaBase
        val L = largo * escalaBase
        val nw = (pecho / 12f) * escalaBase
        val sl = (pecho / 18f) * escalaBase
        val ad = (pecho / 4.5f) * escalaBase
        
        val path = Path()
        path.moveTo(0f, 0f)
        if (esFrente) {
            path.lineTo(nw, 15f * escalaBase) 
        } else {
            path.quadTo(0f, 5f * escalaBase, nw, 0f)
        }
        path.lineTo(bw * 0.65f, sl)
        path.quadTo(bw, sl + 20f, bw, ad)
        path.lineTo(bw, L)
        path.lineTo(0f, L)
        path.close()
        return path
    }

    private fun generarMangaMatematica(pecho: Float, largoManga: Float): Path {
        val sw = (pecho / 6f) * escalaBase
        val copa = (pecho / 7f) * escalaBase
        val L = largoManga * escalaBase

        val path = Path()
        path.moveTo(0f, copa)
        path.quadTo(sw * 0.3f, 0f, sw, copa)
        path.lineTo(sw * 0.8f, L)
        path.lineTo(sw * 0.2f, L)
        path.close()
        return path
    }
}
