package com.ejemplo.moldes

import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class MoldView(context: Context) : View(context) {
    private val paintBorde = Paint().apply { color = Color.parseColor("#333333"); style = Paint.Style.STROKE; strokeWidth = 3f; isAntiAlias = true }
    private val paintRelleno = Paint().apply { style = Paint.Style.FILL; alpha = 50; isAntiAlias = true }
    private val paintTexto = Paint().apply { color = Color.BLACK; textSize = 40f; isAntiAlias = true; typeface = Typeface.DEFAULT_BOLD }
    private val paintTela = Paint().apply { color = Color.parseColor("#888888"); style = Paint.Style.STROKE; strokeWidth = 4f; pathEffect = DashPathEffect(floatArrayOf(15f, 15f), 0f) }
    
    private val paintTrazo = Paint().apply { color = Color.RED; style = Paint.Style.STROKE; strokeWidth = 5f; isAntiAlias = true; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val paintLupaFondo = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
    private val paintLupaBorde = Paint().apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 8f; isAntiAlias = true }
    private val paintGuia = Paint().apply { color = Color.parseColor("#FF0000"); style = Paint.Style.STROKE; strokeWidth = 4f; isAntiAlias = true }
    
    private val escalaBase = 3.0f 
    private var modo = "MENU" 
    
    private var piezasGrading = mutableListOf<PiezaDibujo>()
    private var piezasNesting = mutableListOf<PiezaDibujo>()
    private var anchoTelaGlobal = 150f
    private val todasLasTallas = arrayOf("2", "4", "6", "8", "10", "12", "14", "16", "S", "M", "L", "XL")

    private var fotoFondo: Bitmap? = null
    private var fotoProcesada: Bitmap? = null // Aquí se guarda la imagen con los bordes negros
    private var pathTrazoCrudo = Path()
    private var puntosCrudos = mutableListOf<PointF>()
    private var piezaEscaneada: PiezaDibujo? = null
    
    private var lastX = 0f; private var lastY = 0f; private var isDrawing = false

    data class PiezaDibujo(val path: Path, val talla: String, val tipo: String, val color: Int)

    fun mostrarMenuPrincipal() { modo = "MENU"; invalidate() }

    fun configurarY_DibujarGrading(tipo: String, tallaBase: String, pecho: Float, largo: Float, manga: Float, tallas: List<String>) {
        modo = "GRADING"; piezasGrading.clear(); piezasNesting.clear()
        val indexBase = todasLasTallas.indexOf(tallaBase)
        val coloresTallas = arrayOf(Color.BLUE, Color.GREEN, Color.RED, Color.MAGENTA, Color.CYAN, Color.YELLOW)

        tallas.forEachIndexed { index, talla ->
            val diff = todasLasTallas.indexOf(talla) - indexBase
            val pPecho = pecho + (diff * 4f); val pLargo = largo + (diff * 2f); val pManga = manga + (diff * 1f)
            val color = coloresTallas[index % coloresTallas.size]
            piezasGrading.add(PiezaDibujo(generarPiezaMatematica(tipo, pPecho, pLargo, true), talla, "Frente", color))
            piezasGrading.add(PiezaDibujo(generarPiezaMatematica(tipo, pPecho, pLargo, false), talla, "Espalda", color))
            piezasGrading.add(PiezaDibujo(generarMangaMatematica(pPecho, pManga), talla, "Manga", color))
        }
        invalidate()
    }

    fun cargarImagenParaTrazar(bitmap: Bitmap) {
        val maxDimension = 1500f
        val scale = min(maxDimension / bitmap.width, maxDimension / bitmap.height)
        fotoFondo = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true) else bitmap
        fotoProcesada = null
        pathTrazoCrudo.reset(); puntosCrudos.clear(); piezaEscaneada = null; isDrawing = false
        modo = "ESCANER"; invalidate()
    }

    // --- AQUÍ ESTÁ EL AUTO-DETECTOR DE CONTORNOS (FILTRO SOBEL) ---
    fun detectarContornosAutomaticamente() {
        val original = fotoFondo ?: return
        Toast.makeText(context, "Analizando imagen...", Toast.LENGTH_SHORT).show()

        // Lo hacemos en un hilo secundario para no congelar la pantalla
        Thread {
            val width = original.width
            val height = original.height
            val pixels = IntArray(width * height)
            original.getPixels(pixels, 0, width, 0, 0, width, height)
            
            val gray = IntArray(width * height)
            for (i in pixels.indices) {
                val r = (pixels[i] shr 16) and 0xff
                val g = (pixels[i] shr 8) and 0xff
                val b = pixels[i] and 0xff
                gray[i] = (r + g + b) / 3
            }
            
            val edges = IntArray(width * height)
            val threshold = 80 // Sensibilidad del detector

            for (y in 1 until height - 1) {
                for (x in 1 until width - 1) {
                    val gx = -1 * gray[(y - 1) * width + (x - 1)] + 1 * gray[(y - 1) * width + (x + 1)] +
                             -2 * gray[y * width + (x - 1)] + 2 * gray[y * width + (x + 1)] +
                             -1 * gray[(y + 1) * width + (x - 1)] + 1 * gray[(y + 1) * width + (x + 1)]
                    
                    val gy = -1 * gray[(y - 1) * width + (x - 1)] - 2 * gray[(y - 1) * width + x] - 1 * gray[(y - 1) * width + (x + 1)] +
                              1 * gray[(y + 1) * width + (x - 1)] + 2 * gray[(y + 1) * width + x] + 1 * gray[(y + 1) * width + (x + 1)]
                              
                    val mag = sqrt((gx * gx + gy * gy).toDouble()).toInt()
                    // Pintamos de negro si detecta línea, o blanco si es fondo
                    edges[y * width + x] = if (mag > threshold) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
                }
            }
            val bitmapBordes = Bitmap.createBitmap(edges, width, height, Bitmap.Config.ARGB_8888)
            
            // Volvemos al hilo principal para actualizar la pantalla
            Handler(Looper.getMainLooper()).post {
                fotoProcesada = bitmapBordes
                invalidate()
                Toast.makeText(context, "¡Contornos detectados! Ahora traza encima.", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    fun calibrarEscalaEscaneo(anchoReal: Float, largoReal: Float) {
        if (puntosCrudos.size < 5) return
        var minX = Float.MAX_VALUE; var maxX = Float.MIN_VALUE
        var minY = Float.MAX_VALUE; var maxY = Float.MIN_VALUE
        for (p in puntosCrudos) {
            if (p.x < minX) minX = p.x; if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y; if (p.y > maxY) maxY = p.y
        }
        val anchoPx = maxX - minX; val altoPx = maxY - minY
        if (anchoPx <= 0 || altoPx <= 0) return
        val scaleX = (anchoReal * escalaBase) / anchoPx; val scaleY = (largoReal * escalaBase) / altoPx
        val matrix = Matrix()
        matrix.postTranslate(-minX, -minY); matrix.postScale(scaleX, scaleY)
        val nuevoPath = Path(); nuevoPath.set(pathTrazoCrudo); nuevoPath.transform(matrix)
        piezaEscaneada = PiezaDibujo(suavizarPath(nuevoPath), "Escaneada", "Molde Real", Color.parseColor("#ff5722"))
        modo = "ESCANER_RESULTADO"; invalidate()
    }

    private fun suavizarPath(pathOriginal: Path): Path {
        val pathSuave = Path()
        val pm = PathMeasure(pathOriginal, false)
        val length = pm.length
        if (length <= 0f) return pathOriginal
        val numPuntos = (length / 10f).toInt().coerceAtLeast(20)
        val pos = FloatArray(2); val tan = FloatArray(2)
        var prevX = 0f; var prevY = 0f
        for (i in 0..numPuntos) {
            pm.getPosTan(length * i / numPuntos, pos, tan)
            if (i == 0) { pathSuave.moveTo(pos[0], pos[1]); prevX = pos[0]; prevY = pos[1] }
            else {
                val midX = (prevX + pos[0]) / 2f; val midY = (prevY + pos[1]) / 2f
                pathSuave.quadTo(prevX, prevY, midX, midY)
                prevX = pos[0]; prevY = pos[1]
            }
        }
        pathSuave.lineTo(prevX, prevY); return pathSuave
    }

    fun dibujarNesting(anchoTela: Float) {
        modo = "NESTING"; anchoTelaGlobal = anchoTela; piezasNesting.clear()
        val listaParaAcomodar = mutableListOf<PiezaDibujo>()
        listaParaAcomodar.addAll(piezasGrading); piezaEscaneada?.let { listaParaAcomodar.add(it) }
        if (listaParaAcomodar.isEmpty()) { invalidate(); return }

        val anchoTelaPx = anchoTela * escalaBase
        var currX = 10f; var currY = 100f; var maxRowHeight = 0f

        for (pieza in listaParaAcomodar) {
            val bounds = RectF(); pieza.path.computeBounds(bounds, true)
            var anchoPieza = bounds.width(); var altoPieza = bounds.height()

            if (currX + anchoPieza > anchoTelaPx) {
                val matrix = Matrix(); matrix.postRotate(90f)
                val pathRotado = Path(); pathRotado.set(pieza.path); pathRotado.transform(matrix)
                val boundsRot = RectF(); pathRotado.computeBounds(boundsRot, true)
                
                if (currX + boundsRot.width() <= anchoTelaPx) {
                    pieza.path.set(pathRotado); anchoPieza = boundsRot.width(); altoPieza = boundsRot.height()
                } else {
                    currX = 10f; currY += maxRowHeight + 20f; maxRowHeight = 0f
                }
            }
            val finalBounds = RectF(); pieza.path.computeBounds(finalBounds, true)
            val matFinal = Matrix(); matFinal.postTranslate(currX - finalBounds.left, currY - finalBounds.top)
            pieza.path.transform(matFinal)
            
            piezasNesting.add(pieza)
            currX += anchoPieza + 15f
            maxRowHeight = max(maxRowHeight, altoPieza)
        }
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (modo != "ESCANER") return false
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true); isDrawing = true
                lastX = event.x; lastY = event.y
                pathTrazoCrudo.moveTo(event.x, event.y); puntosCrudos.add(PointF(event.x, event.y))
                invalidate(); return true
            }
            MotionEvent.ACTION_MOVE -> {
                val x = event.x; val y = event.y
                val midX = (lastX + x) / 2f; val midY = (lastY + y) / 2f
                pathTrazoCrudo.quadTo(lastX, lastY, midX, midY)
                puntosCrudos.add(PointF(x, y)); lastX = x; lastY = y
                invalidate(); return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent.requestDisallowInterceptTouchEvent(false); isDrawing = false
                pathTrazoCrudo.lineTo(event.x, event.y)
                invalidate(); return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)

        when (modo) {
            "MENU" -> canvas.drawText("Selecciona una opción", 50f, 100f, paintTexto)
            "GRADING" -> {
                var offsetX = 50f; val offsetY = 150f
                val agrupadas = piezasGrading.groupBy { it.talla }
                agrupadas.forEach { (talla, piezas) ->
                    piezas.forEach { p ->
                        canvas.save(); canvas.translate(offsetX, offsetY)
                        paintRelleno.color = p.color; canvas.drawPath(p.path, paintRelleno)
                        paintBorde.color = p.color; canvas.drawPath(p.path, paintBorde)
                        canvas.restore()
                    }
                    canvas.drawText("Talla $talla", offsetX, offsetY - 20f, paintTexto)
                    offsetX += 200f 
                }
            }
            "ESCANER" -> {
                val imgScale = fotoFondo?.let { min(width.toFloat() / it.width, height.toFloat() / it.height) } ?: 1f
                
                // 1. Dibujamos la foto original (o la procesada si ya se detectaron bordes)
                val imagenAMostrar = fotoProcesada ?: fotoFondo
                imagenAMostrar?.let {
                    val matrix = Matrix(); matrix.postScale(imgScale, imgScale)
                    canvas.drawBitmap(it, matrix, null)
                }
                
                // 2. Dibujamos el trazo que llevamos
                canvas.drawPath(pathTrazoCrudo, paintTrazo)
                canvas.drawText("Toca y desliza para trazar", 20f, 50f, paintTexto)

                // 3. La lupa (Guía)
                if (isDrawing) {
                    val radius = 160f
                    val lupaX = lastX; val lupaY = lastY - 250f 
                    canvas.drawCircle(lupaX, lupaY, radius, paintLupaFondo)
                    canvas.save()
                    canvas.clipPath(Path().apply { addCircle(lupaX, lupaY, radius, Path.Direction.CW) })
                    val zoom = 2.5f
                    canvas.save(); canvas.translate(lupaX - lastX * zoom, lupaY - lastY * zoom); canvas.scale(zoom, zoom)
                    
                    imagenAMostrar?.let {
                        val matrix = Matrix(); matrix.postScale(imgScale, imgScale)
                        canvas.drawBitmap(it, matrix, null)
                    }
                    canvas.drawPath(pathTrazoCrudo, paintTrazo)
                    canvas.restore()
                    canvas.drawLine(lupaX - 20f, lupaY, lupaX + 20f, lupaY, paintGuia)
                    canvas.drawLine(lupaX, lupaY - 20f, lupaX, lupaY + 20f, paintGuia)
                    canvas.restore() 
                    canvas.drawCircle(lupaX, lupaY, radius, paintLupaBorde)
                }
            }
            "ESCANER_RESULTADO" -> {
                canvas.drawText("Molde Escaneado", 20f, 50f, paintTexto)
                piezaEscaneada?.let {
                    paintRelleno.color = it.color; paintBorde.color = it.color
                    canvas.save(); canvas.translate(50f, 100f)
                    canvas.drawPath(it.path, paintRelleno); canvas.drawPath(it.path, paintBorde)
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

    private fun generarPiezaMatematica(tipo: String, pecho: Float, largo: Float, esFrente: Boolean): Path {
        val bw = (pecho / 4f) * escalaBase; val L = largo * escalaBase
        val nw = (pecho / 12f) * escalaBase; val sl = (pecho / 18f) * escalaBase; val ad = (pecho / 4.5f) * escalaBase
        val path = Path(); path.moveTo(0f, 0f)
        if (esFrente) path.lineTo(nw, 15f * escalaBase) else path.quadTo(0f, 5f * escalaBase, nw, 0f)
        path.lineTo(bw * 0.65f, sl); path.quadTo(bw, sl + 20f, bw, ad); path.lineTo(bw, L); path.lineTo(0f, L); path.close()
        return path
    }

    private fun generarMangaMatematica(pecho: Float, largoManga: Float): Path {
        val sw = (pecho / 6f) * escalaBase; val copa = (pecho / 7f) * escalaBase; val L = largoManga * escalaBase
        val path = Path(); path.moveTo(0f, copa); path.quadTo(sw * 0.3f, 0f, sw, copa); path.lineTo(sw * 0.8f, L); path.lineTo(sw * 0.2f, L); path.close()
        return path
    }
}
