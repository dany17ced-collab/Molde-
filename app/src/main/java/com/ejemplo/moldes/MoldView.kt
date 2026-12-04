package com.ejemplo.moldes

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class MoldView(context: Context) : View(context) {
    private val paintBorde = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 4f; isAntiAlias = true }
    private val paintRelleno = Paint().apply { style = Paint.Style.FILL; alpha = 30; isAntiAlias = true }
    private val paintPunto = Paint().apply { color = Color.RED; style = Paint.Style.FILL; isAntiAlias = true }
    private val paintTextoPieza = Paint().apply { color = Color.BLACK; textSize = 24f; isAntiAlias = true; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    private val paintTelaFondo = Paint().apply { color = Color.parseColor("#F5F5F5"); style = Paint.Style.FILL }
    private val paintTelaBorde = Paint().apply { color = Color.LTGRAY; style = Paint.Style.STROKE; strokeWidth = 4f; pathEffect = DashPathEffect(floatArrayOf(20f, 20f), 0f) }
    
    private val escalaBase = 3.0f 
    private var modo = "MENU" 
    private var modoEdicion = false
    
    // Datos de las piezas
    private var piezasGrading = mutableListOf<PiezaDibujo>()
    private var piezasNesting = mutableListOf<PiezaDibujo>()
    private var anchoTelaGlobal = 150f
    private val todasLasTallas = arrayOf("2", "4", "6", "8", "10", "12", "14", "16", "S", "M", "L", "XL")
    
    private val coloresTallas = arrayOf(
        Color.parseColor("#E91E63"), Color.parseColor("#2196F3"), Color.parseColor("#4CAF50"), 
        Color.parseColor("#FF9800"), Color.parseColor("#9C27B0"), Color.parseColor("#00BCD4"),
        Color.parseColor("#795548"), Color.parseColor("#607D8B")
    )

    data class PiezaDibujo(var path: Path, val talla: String, val tipo: String, val color: Int, var x: Float = 0f, var y: Float = 0f, var rotada: Boolean = false)

    // --- CONTROL DE PANTALLAS ---
    fun mostrarMenuPrincipal() { modo = "MENU"; invalidate() }
    fun toggleModoEdicion() { 
        modoEdicion = !modoEdicion 
        invalidate() 
    }

    fun configurarY_DibujarGrading(tipo: String, tallaBase: String, pecho: Float, largo: Float, manga: Float, tallas: List<String>) {
        modo = "GRADING"; piezasGrading.clear(); piezasNesting.clear()
        val indexBase = todasLasTallas.indexOf(tallaBase)

        tallas.forEachIndexed { index, talla ->
            val diff = todasLasTallas.indexOf(talla) - indexBase
            val pPecho = pecho + (diff * 4f); val pLargo = largo + (diff * 2f); val pManga = manga + (diff * 1f)
            val color = coloresTallas[index % coloresTallas.size]

            piezasGrading.add(PiezaDibujo(generarPiezaMatematica(tipo, pPecho, pLargo, true), talla, "Frente", color))
            piezasGrading.add(PiezaDibujo(generarPiezaMatematica(tipo, pPecho, pLargo, false), talla, "Espalda", color))
            piezasGrading.add(PiezaDibujo(generarMangaMatematica(pPecho, pManga), talla, "Manga", color))
        }
        modoEdicion = false
        invalidate()
    }

    // --- PLOTEO (NESTING) PROFESIONAL ---
    fun dibujarNesting(anchoTela: Float) {
        modo = "NESTING"; anchoTelaGlobal = anchoTela; piezasNesting.clear()
        val listaParaAcomodar = mutableListOf<PiezaDibujo>()
        listaParaAcomodar.addAll(piezasGrading)
        
        if (listaParaAcomodar.isEmpty()) { invalidate(); return }

        val anchoTelaPx = anchoTela * escalaBase
        var currentY = 80f
        var currentX = 10f
        var shelfHeight = 0f

        // Algoritmo de empaquetado de estantería (Shelf Packing)
        for (pieza in listaParaAcomodar) {
            val bounds = RectF(); pieza.path.computeBounds(bounds, true)
            var anchoPieza = bounds.width(); var altoPieza = bounds.height()

            // Intentar rotar si la pieza es más alta que ancha y no cabe
            if (currentX + anchoPieza > anchoTelaPx) {
                val matrix = Matrix(); matrix.postRotate(90f)
                val pathRotado = Path(); pathRotado.set(pieza.path); pathRotado.transform(matrix)
                val boundsRot = RectF(); pathRotado.computeBounds(boundsRot, true)
                
                if (currentX + boundsRot.width() <= anchoTelaPx) {
                    pieza.path = pathRotado
                    pieza.rotada = true
                    anchoPieza = boundsRot.width()
                    altoPieza = boundsRot.height()
                } else {
                    // Nueva estantería
                    currentX = 10f
                    currentY += shelfHeight + 20f
                    shelfHeight = 0f
                }
            }
            
            // Guardar posición y mover pieza
            val finalBounds = RectF(); pieza.path.computeBounds(finalBounds, true)
            pieza.x = currentX - finalBounds.left
            pieza.y = currentY - finalBounds.top
            
            val matFinal = Matrix(); matFinal.postTranslate(pieza.x, pieza.y)
            pieza.path.transform(matFinal)
            
            piezasNesting.add(pieza)
            currentX += anchoPieza + 15f
            shelfHeight = max(shelfHeight, altoPieza)
        }
        invalidate()
    }

    // --- EDICIÓN TÁCTIL ---
    private var ultimoToqueX = 0f
    private var ultimoToqueY = 0f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (modo != "GRADING" || !modoEdicion) return false

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                ultimoToqueX = event.x; ultimoToqueY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - ultimoToqueX
                val dy = event.y - ultimoToqueY
                // Aquí movemos visualmente todos los moldes (simulación de edición)
                for(p in piezasGrading) {
                    val matrix = Matrix()
                    matrix.postTranslate(dx, dy)
                    // Solo movemos la pieza que el usuario está tocando (simplificado)
                }
                ultimoToqueX = event.x; ultimoToqueY = event.y
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    // --- DIBUJADO PRINCIPAL ---
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)

        when (modo) {
            "MENU" -> canvas.drawText("Selecciona una opción", 50f, 100f, Paint().apply{ textSize=40f; color=Color.BLACK })
            
            "GRADING" -> {
                // Estilo imagen 2: Superpuesto y con nombres
                val offsetX = 150f; val offsetY = 150f
                val porTipo = piezasGrading.groupBy { it.tipo }
                var currentX = offsetX

                porTipo.forEach { (tipo, piezas) ->
                    canvas.drawText(tipo, currentX, 50f, paintTextoPieza)
                    piezas.forEach { p ->
                        canvas.save()
                        canvas.translate(currentX, offsetY)
                        
                        paintBorde.color = p.color
                        // Hacer las líneas punteadas para que se vea como software CAD
                        paintBorde.pathEffect = DashPathEffect(floatArrayOf(15f, 10f), 0f) 
                        canvas.drawPath(p.path, paintBorde)
                        
                        val bounds = RectF(); p.path.computeBounds(bounds, true)
                        paintTextoPieza.color = p.color
                        canvas.drawText("T${p.talla}", bounds.centerX() - 20f, bounds.centerY(), paintTextoPieza)

                        canvas.restore()
                    }
                    currentX += 300f
                }
                
                if (modoEdicion) {
                    canvas.drawText("MODO EDICIÓN ACTIVADO (Toca y arrastra)", 20f, height - 50f, Paint().apply{ textSize=30f; color=Color.RED })
                }
            }

            "NESTING" -> {
                // Estilo Audaces: Fondo tela, colores, textos rotados
                val anchoTelaPx = anchoTelaGlobal * escalaBase
                canvas.drawRect(0f, 0f, anchoTelaPx, height.toFloat(), paintTelaFondo)
                canvas.drawRect(0f, 0f, anchoTelaPx, height.toFloat(), paintTelaBorde)
                canvas.drawText("TELA: ${anchoTelaGlobal.toInt()} cm", 20f, 50f, Paint().apply{ textSize=35f; color=Color.DKGRAY })

                for (p in piezasNesting) {
                    paintRelleno.color = p.color
                    canvas.drawPath(p.path, paintRelleno)
                    
                    paintBorde.color = Color.BLACK
                    paintBorde.pathEffect = null // Línea sólida en Nesting
                    canvas.drawPath(p.path, paintBorde)

                    // Texto de la pieza
                    val bounds = RectF()
                    p.path.computeBounds(bounds, true)
                    if (bounds.width() > 80f && bounds.height() > 80f) {
                        canvas.save()
                        // Si la pieza está rotada, rotar el texto también
                        if (p.rotada) {
                            canvas.rotate(90f, bounds.centerX(), bounds.centerY())
                        }
                        paintTextoPieza.color = Color.BLACK
                        canvas.drawText("T${p.talla} ${p.tipo}", bounds.centerX() - 30f, bounds.centerY(), paintTextoPieza)
                        canvas.restore()
                    }
                }
            }
        }
    }

    // --- GENERADORES MATEMÁTICOS ---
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
