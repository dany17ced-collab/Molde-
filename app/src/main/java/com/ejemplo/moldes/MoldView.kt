package com.ejemplo.moldes

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.max

class MoldView(context: Context) : View(context) {
    private val paintBorde = Paint().apply { color = Color.parseColor("#333333"); style = Paint.Style.STROKE; strokeWidth = 3f; isAntiAlias = true }
    private val paintRelleno = Paint().apply { style = Paint.Style.FILL; alpha = 50; isAntiAlias = true }
    private val paintTexto = Paint().apply { color = Color.BLACK; textSize = 40f; isAntiAlias = true; typeface = Typeface.DEFAULT_BOLD }
    private val paintTela = Paint().apply { color = Color.parseColor("#888888"); style = Paint.Style.STROKE; strokeWidth = 4f; pathEffect = DashPathEffect(floatArrayOf(15f, 15f), 0f) }
    
    private val escalaBase = 3.0f 
    private var modo = "GRADING" 
    private var piezasGrading = mutableListOf<PiezaDibujo>()
    private var piezasNesting = mutableListOf<PiezaDibujo>()
    private var anchoTelaGlobal = 150f

    // Mapa de todas las tallas en orden
    private val todasLasTallas = arrayOf("2", "4", "6", "8", "10", "12", "14", "16", "S", "M", "L", "XL")

    data class PiezaDibujo(val path: Path, val talla: String, val tipo: String, val color: Int)

    fun dibujarGrading(tipo: String, tallaBase: String, pecho: Float, largo: Float, manga: Float, tallas: List<String>) {
        modo = "GRADING"
        piezasGrading.clear()
        
        val coloresTallas = arrayOf(
            Color.parseColor("#2196F3"), Color.parseColor("#4CAF50"), 
            Color.parseColor("#F44336"), Color.parseColor("#9C27B0"),
            Color.parseColor("#FF9800"), Color.parseColor("#009688")
        )

        // Calcular el índice de la talla base
        val indexBase = todasLasTallas.indexOf(tallaBase)

        tallas.forEachIndexed { index, talla ->
            val indexActual = todasLasTallas.indexOf(talla)
            val diff = indexActual - indexBase // Cuántas tallas de diferencia hay

            // Lógica de escalado: Por cada talla de diferencia, el pecho crece 4cm, el largo 2cm, la manga 1cm
            val pPecho = pecho + (diff * 4f)
            val pLargo = largo + (diff * 2f)
            val pManga = manga + (diff * 1f)
            
            val color = coloresTallas[index % coloresTallas.size]

            val path = generarPiezaPijama(pPecho, pLargo, true)
            piezasGrading.add(PiezaDibujo(path, talla, "Frente", color))
        }
        invalidate()
    }

    fun dibujarNesting(tipo: String, tallaBase: String, pecho: Float, largo: Float, manga: Float, tallas: List<String>, anchoTela: Float) {
        modo = "NESTING"
        piezasNesting.clear()
        anchoTelaGlobal = anchoTela
        
        val indexBase = todasLasTallas.indexOf(tallaBase)
        val listaParaAcomodar = mutableListOf<PiezaDibujo>()

        for (talla in tallas) {
            val indexActual = todasLasTallas.indexOf(talla)
            val diff = indexActual - indexBase

            val pPecho = pecho + (diff * 4f)
            val pLargo = largo + (diff * 2f)
            val pManga = manga + (diff * 1f)
            
            // Generamos Frente, Espalda y Manga por cada talla
            listaParaAcomodar.add(PiezaDibujo(generarPiezaPijama(pPecho, pLargo, true), talla, "Frente", Color.parseColor("#8034A853")))
            listaParaAcomodar.add(PiezaDibujo(generarPiezaPijama(pPecho, pLargo, false), talla, "Espalda", Color.parseColor("#8034A853")))
            listaParaAcomodar.add(PiezaDibujo(generarManga(pPecho, pManga), talla, "Manga", Color.parseColor("#8034A853")))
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

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)

        if (modo == "GRADING") {
            var offsetX = 100f
            val offsetY = 150f
            for (p in piezasGrading) {
                canvas.save()
                canvas.translate(offsetX, offsetY)
                paintRelleno.color = p.color
                canvas.drawPath(p.path, paintRelleno)
                paintBorde.color = p.color
                canvas.drawPath(p.path, paintBorde)
                canvas.drawText("T${p.talla}", 20f, 50f, paintTexto)
                canvas.restore()
                offsetX += 180f 
            }
        } else {
            val anchoTelaPx = anchoTelaGlobal * escalaBase
            canvas.drawRect(0f, 0f, anchoTelaPx, height.toFloat(), paintTela)
            canvas.drawText("Tela: ${anchoTelaGlobal.toInt()} cm", 20f, 50f, paintTexto)

            for (p in piezasNesting) {
                paintRelleno.color = p.color
                canvas.drawPath(p.path, paintRelleno)
                paintBorde.color = Color.parseColor("#333333")
                canvas.drawPath(p.path, paintBorde)
            }
        }
    }

    private fun generarPiezaPijama(pecho: Float, largo: Float, esFrente: Boolean): Path {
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

    private fun generarManga(pecho: Float, largoManga: Float): Path {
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
