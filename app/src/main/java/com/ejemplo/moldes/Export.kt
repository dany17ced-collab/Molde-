package com.ejemplo.moldes

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import kotlin.math.ceil
import kotlin.math.max

/** Exporta lo que se ve en pantalla (cualquier pestaña) a PDF a escala real o a DXF. */
object Export {
    private const val K = 72f / 2.54f

    private fun sceneBounds(items: List<Item>, texts: List<Txt>): FloatArray {
        var x0 = Float.MAX_VALUE
        var y0 = Float.MAX_VALUE
        var x1 = -Float.MAX_VALUE
        var y1 = -Float.MAX_VALUE
        for (it0 in items) {
            for (p in it0.poly) {
                val x = p.x + it0.ox
                val y = p.y + it0.oy
                if (x < x0) x0 = x
                if (y < y0) y0 = y
                if (x > x1) x1 = x
                if (y > y1) y1 = y
            }
        }
        for (t in texts) {
            if (t.x < x0) x0 = t.x
            if (t.y - 1f < y0) y0 = t.y - 1f
            if (t.x + 12f > x1) x1 = t.x + 12f
            if (t.y + 1f > y1) y1 = t.y + 1f
        }
        if (x0 > x1) return floatArrayOf(0f, 0f, 10f, 10f)
        return floatArrayOf(x0, y0, x1, y1)
    }

    /** Dibuja la escena en un canvas ya escalado a cm. */
    private fun drawScene(c: Canvas, items: List<Item>, texts: List<Txt>) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG)
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 0.04f
        val txt = Paint(Paint.ANTI_ALIAS_FLAG)
        txt.textSize = 0.7f
        txt.textAlign = Paint.Align.CENTER
        val path = Path()
        for (it0 in items) {
            if (it0.poly.size < 2) continue
            path.reset()
            for (i in it0.poly.indices) {
                val x = it0.poly[i].x + it0.ox
                val y = it0.poly[i].y + it0.oy
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            if (it0.closed) path.close()
            stroke.color = it0.color
            stroke.pathEffect = if (it0.dashed) DashPathEffect(floatArrayOf(0.5f, 0.3f), 0f) else null
            c.drawPath(path, stroke)
            val label = it0.label
            if (label != null) {
                val b = Geo.bounds(it0.poly)
                txt.color = it0.color
                c.drawText(label, (b[0] + b[2]) / 2f + it0.ox, (b[1] + b[3]) / 2f + it0.oy, txt)
            }
        }
        txt.textAlign = Paint.Align.LEFT
        for (t in texts) {
            txt.color = t.color
            c.drawText(t.s, t.x, t.y, txt)
        }
    }

    /** PDF 1:1 en una sola hoja grande (plotter). */
    fun scenePdf(os: OutputStream, items: List<Item>, texts: List<Txt>) {
        val b = sceneBounds(items, texts)
        val m = 2f
        val wPt = max(100, ((b[2] - b[0] + 2 * m) * K).toInt())
        val hPt = max(100, ((b[3] - b[1] + 2 * m) * K).toInt())
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(wPt, hPt, 1).create())
        val c = page.canvas
        c.scale(K, K)
        c.translate(m - b[0], m - b[1])
        drawScene(c, items, texts)
        doc.finishPage(page)
        doc.writeTo(os)
        doc.close()
    }

    /** PDF 1:1 repartido en hojas A4 (con 1 cm de solape y página de prueba de escala). */
    fun tiledPdf(os: OutputStream, items: List<Item>, texts: List<Txt>) {
        val b = sceneBounds(items, texts)
        val pw = 595
        val ph = 842
        val mg = 1f
        val areaW = 19f
        val areaH = 27.7f
        val stepX = areaW - 1f
        val stepY = areaH - 1f
        val totW = b[2] - b[0] + 1f
        val totH = b[3] - b[1] + 1f
        val cols = max(1, ceil(((totW - 1f) / stepX).toDouble()).toInt())
        val rows = max(1, ceil(((totH - 1f) / stepY).toDouble()).toInt())
        val doc = PdfDocument()
        var pageNo = 1
        // Página 1: prueba de escala
        val p0 = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, pageNo++).create())
        val c0 = p0.canvas
        c0.scale(K, K)
        val sp = Paint(Paint.ANTI_ALIAS_FLAG)
        sp.style = Paint.Style.STROKE
        sp.strokeWidth = 0.05f
        c0.drawRect(3f, 3f, 13f, 13f, sp)
        sp.style = Paint.Style.FILL
        sp.textSize = 0.9f
        c0.drawText("Prueba de escala: este cuadrado debe medir 10 x 10 cm", 3f, 2f, sp)
        c0.drawText("Imprime al 100% (sin ajustar a la página).", 3f, 15f, sp)
        c0.drawText("Hojas: " + cols + " columnas x " + rows + " filas. Une con el solape de 1 cm.", 3f, 16.5f, sp)
        doc.finishPage(p0)
        for (r in 0 until rows) {
            for (cc in 0 until cols) {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, pageNo++).create())
                val c = page.canvas
                c.scale(K, K)
                c.save()
                c.clipRect(mg, mg, mg + areaW, mg + areaH)
                c.translate(mg - cc * stepX - b[0], mg - r * stepY - b[1])
                drawScene(c, items, texts)
                c.restore()
                val mk = Paint(Paint.ANTI_ALIAS_FLAG)
                mk.color = 0xFF000000.toInt()
                mk.strokeWidth = 0.03f
                mk.textSize = 0.7f
                for (cx in floatArrayOf(mg, mg + areaW)) {
                    for (cy in floatArrayOf(mg, mg + areaH)) {
                        c.drawLine(cx - 0.5f, cy, cx + 0.5f, cy, mk)
                        c.drawLine(cx, cy - 0.5f, cx, cy + 0.5f, mk)
                    }
                }
                c.drawText("Hoja " + ('A' + cc) + (r + 1) + "  (col " + (cc + 1) + "/" + cols + ", fila " + (r + 1) + "/" + rows + ")", 1.5f, 0.8f, mk)
                doc.finishPage(page)
            }
        }
        doc.writeTo(os)
        doc.close()
    }

    /** DXF (R12, polilíneas cerradas, unidades mm) para abrir en otros programas de patronaje. */
    fun dxf(os: OutputStream, items: List<Item>) {
        val sb = StringBuilder()
        sb.append("0\nSECTION\n2\nENTITIES\n")
        for (it0 in items) {
            if (it0.poly.size < 2) continue
            val layer = "C" + Integer.toHexString(it0.color and 0xFFFFFF)
            sb.append("0\nPOLYLINE\n8\n").append(layer).append("\n66\n1\n70\n").append(if (it0.closed) 1 else 0).append("\n")
            for (p in it0.poly) {
                val x = (p.x + it0.ox) * 10f
                val y = -(p.y + it0.oy) * 10f
                sb.append("0\nVERTEX\n8\n").append(layer).append("\n10\n").append(x).append("\n20\n").append(y).append("\n")
            }
            sb.append("0\nSEQEND\n8\n").append(layer).append("\n")
            val label = it0.label
            if (label != null) {
                val b = Geo.bounds(it0.poly)
                val x = ((b[0] + b[2]) / 2f + it0.ox) * 10f
                val y = -((b[1] + b[3]) / 2f + it0.oy) * 10f
                sb.append("0\nTEXT\n8\n").append(layer).append("\n10\n").append(x).append("\n20\n").append(y)
                    .append("\n40\n8\n1\n").append(label).append("\n")
            }
        }
        sb.append("0\nENDSEC\n0\nEOF\n")
        os.write(sb.toString().toByteArray(Charsets.US_ASCII))
    }
}
