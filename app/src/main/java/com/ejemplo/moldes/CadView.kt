package com.ejemplo.moldes

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

enum class Tool { PAN, EDIT, MEASURE, SPLIT }

/** Polígono en cm (coordenadas locales + desplazamiento ox/oy). tag >= 0 permite tocarlo. */
class Item(
    val poly: List<Pt>,
    val color: Int,
    val label: String? = null,
    val dashed: Boolean = false,
    val fill: Boolean = false,
    val tag: Int = -1,
    val grain: Boolean = false,
    val closed: Boolean = true,
    val ox: Float = 0f,
    val oy: Float = 0f,
    val thick: Boolean = false
)

class Txt(val x: Float, val y: Float, val s: String, val color: Int)

/** Lienzo CAD: zoom con dos dedos, mover con un dedo, editar puntos, medir y dividir. */
class CadView(ctx: Context) : View(ctx) {
    var items: List<Item> = emptyList()
    var texts: List<Txt> = emptyList()
    var legend: List<Pair<String, Int>> = emptyList()
    var tool: Tool = Tool.PAN
        set(v) {
            field = v
            mA = null
            mB = null
            invalidate()
        }
    var selectedTag = -1
    var onTap: ((Int) -> Unit)? = null
    var onVertex: ((Int, Int, Pt, Boolean) -> Unit)? = null
    var onMeasure: ((Float) -> Unit)? = null
    var onSplit: ((Int, Pt, Pt) -> Unit)? = null

    var scale = 4f
    var offX = 20f
    var offY = 20f
    private var pendingFit = true
    private val dens = resources.displayMetrics.density

    private val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pText = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true }
    private val pGrid = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 1f }
    private val path = Path()

    private var lx = 0f
    private var ly = 0f
    private var lmx = 0f
    private var lmy = 0f
    private var downX = 0f
    private var downY = 0f
    private var downT = 0L
    private var moved = false
    private var multi = false
    private var dragTag = -1
    private var dragIdx = -1
    private var dragLocal: Pt = Pt(0f, 0f)
    private var splitA: Pt? = null
    private var splitB: Pt? = null
    private var mA: Pt? = null
    private var mB: Pt? = null

    private val scaleDetector = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val ns = (scale * d.scaleFactor).coerceIn(0.3f, 90f)
            val k = ns / scale
            offX = d.focusX - (d.focusX - offX) * k
            offY = d.focusY - (d.focusY - offY) * k
            scale = ns
            invalidate()
            return true
        }
    })

    private fun sx(x: Float): Float = x * scale + offX
    private fun sy(y: Float): Float = y * scale + offY
    private fun wx(px: Float): Float = (px - offX) / scale
    private fun wy(py: Float): Float = (py - offY) / scale

    fun fit() {
        if (width == 0 || height == 0) {
            pendingFit = true
            return
        }
        pendingFit = false
        var x0 = Float.MAX_VALUE
        var y0 = Float.MAX_VALUE
        var x1 = -Float.MAX_VALUE
        var y1 = -Float.MAX_VALUE
        for (it0 in items) for (p in it0.poly) {
            val x = p.x + it0.ox
            val y = p.y + it0.oy
            if (x < x0) x0 = x
            if (y < y0) y0 = y
            if (x > x1) x1 = x
            if (y > y1) y1 = y
        }
        for (t in texts) {
            if (t.x < x0) x0 = t.x
            if (t.y < y0) y0 = t.y
            if (t.x + 8f > x1) x1 = t.x + 8f
            if (t.y > y1) y1 = t.y
        }
        if (x0 > x1) {
            scale = 4f
            offX = 20f
            offY = 20f
        } else {
            val bw = max(x1 - x0, 1f)
            val bh = max(y1 - y0, 1f)
            scale = min((width - 40 * dens) / bw, (height - 40 * dens) / bh).coerceIn(0.3f, 60f)
            offX = (width - bw * scale) / 2f - x0 * scale
            offY = (height - bh * scale) / 2f - y0 * scale
        }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (pendingFit) fit()
    }

    fun resetMeasure() {
        mA = null
        mB = null
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.WHITE)
        drawGrid(c)
        for (it0 in items) drawItem(c, it0)
        pText.textSize = 12f * dens
        pText.textAlign = Paint.Align.LEFT
        for (t in texts) {
            pText.color = t.color
            c.drawText(t.s, sx(t.x), sy(t.y), pText)
        }
        val a = mA
        val b = mB
        pLine.pathEffect = null
        pLine.color = Color.parseColor("#D32F2F")
        pLine.strokeWidth = 2f * dens
        if (a != null) c.drawCircle(sx(a.x), sy(a.y), 5f * dens, pLine)
        if (a != null && b != null) {
            c.drawLine(sx(a.x), sy(a.y), sx(b.x), sy(b.y), pLine)
            c.drawCircle(sx(b.x), sy(b.y), 5f * dens, pLine)
            pText.color = Color.parseColor("#D32F2F")
            val d = Geo.dist(a, b)
            c.drawText(String.format("%.1f cm", d), (sx(a.x) + sx(b.x)) / 2f + 6f * dens, (sy(a.y) + sy(b.y)) / 2f, pText)
        }
        if (legend.isNotEmpty()) {
            pText.textSize = 12f * dens
            pText.textAlign = Paint.Align.LEFT
            var lx0 = 8f * dens
            var ly0 = 22f * dens
            for ((ls, lc) in legend) {
                val lw = pText.measureText(ls) + 20f * dens
                if (lx0 + lw > width) {
                    lx0 = 8f * dens
                    ly0 += 20f * dens
                }
                pFill.color = lc
                pFill.alpha = 255
                c.drawRect(lx0, ly0 - 10f * dens, lx0 + 10f * dens, ly0, pFill)
                pText.color = Color.parseColor("#263238")
                c.drawText(ls, lx0 + 14f * dens, ly0, pText)
                lx0 += lw + 6f * dens
            }
        }
        val sa = splitA
        val sb = splitB
        if (sa != null && sb != null) {
            pLine.pathEffect = DashPathEffect(floatArrayOf(12f * dens, 8f * dens), 0f)
            c.drawLine(sx(sa.x), sy(sa.y), sx(sb.x), sy(sb.y), pLine)
            pLine.pathEffect = null
        }
    }

    private fun drawGrid(c: Canvas) {
        var step = 10f
        while (step * scale < 14f * dens) step *= 5f
        val x0 = wx(0f)
        val x1 = wx(width.toFloat())
        val y0 = wy(0f)
        val y1 = wy(height.toFloat())
        var gx = floor(x0 / step) * step
        while (gx <= x1) {
            val major = abs(gx % (step * 5f)) < 0.01f
            pGrid.color = if (major) Color.parseColor("#D5DCE0") else Color.parseColor("#EEF1F3")
            val x = sx(gx)
            c.drawLine(x, 0f, x, height.toFloat(), pGrid)
            gx += step
        }
        var gy = floor(y0 / step) * step
        while (gy <= y1) {
            val major = abs(gy % (step * 5f)) < 0.01f
            pGrid.color = if (major) Color.parseColor("#D5DCE0") else Color.parseColor("#EEF1F3")
            val y = sy(gy)
            c.drawLine(0f, y, width.toFloat(), y, pGrid)
            gy += step
        }
    }

    private fun drawItem(c: Canvas, it0: Item) {
        val p = it0.poly
        if (p.size < 2) return
        path.reset()
        for (i in p.indices) {
            val x = sx(p[i].x + it0.ox)
            val y = sy(p[i].y + it0.oy)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        if (it0.closed) path.close()
        if (it0.fill) {
            pFill.color = it0.color
            pFill.alpha = 45
            c.drawPath(path, pFill)
        }
        val sel = it0.tag >= 0 && it0.tag == selectedTag
        pLine.color = it0.color
        pLine.strokeWidth = dens * (if (it0.thick || sel) 2.6f else 1.4f)
        pLine.pathEffect = if (it0.dashed) DashPathEffect(floatArrayOf(10f * dens, 6f * dens), 0f) else null
        c.drawPath(path, pLine)
        pLine.pathEffect = null
        val b = Geo.bounds(p)
        val wpx = (b[2] - b[0]) * scale
        val hpx = (b[3] - b[1]) * scale
        val cx = sx((b[0] + b[2]) / 2f + it0.ox)
        val cy = sy((b[1] + b[3]) / 2f + it0.oy)
        if (it0.grain && hpx > 70f * dens) {
            val y0 = cy - hpx * 0.28f
            val y1 = cy + hpx * 0.28f
            pLine.strokeWidth = dens
            c.drawLine(cx, y0, cx, y1, pLine)
            c.drawLine(cx, y0, cx - 4f * dens, y0 + 9f * dens, pLine)
            c.drawLine(cx, y0, cx + 4f * dens, y0 + 9f * dens, pLine)
            c.drawLine(cx, y1, cx - 4f * dens, y1 - 9f * dens, pLine)
            c.drawLine(cx, y1, cx + 4f * dens, y1 - 9f * dens, pLine)
        }
        val label = it0.label
        if (label != null && wpx > 50f * dens && hpx > 30f * dens) {
            pText.textSize = 11f * dens
            pText.color = it0.color
            pText.textAlign = Paint.Align.CENTER
            c.drawText(label, cx + 10f * dens, cy, pText)
            pText.textAlign = Paint.Align.LEFT
        }
        if (tool == Tool.EDIT && sel && !it0.dashed) {
            pFill.color = Color.parseColor("#EA580C")
            pFill.alpha = 255
            for (q in p) c.drawCircle(sx(q.x + it0.ox), sy(q.y + it0.oy), 5f * dens, pFill)
        }
    }

    private fun selItem(): Item? {
        for (it0 in items) if (it0.tag >= 0 && it0.tag == selectedTag && !it0.dashed) return it0
        return null
    }

    private fun hitVertex(px: Float, py: Float) {
        val it0 = selItem() ?: return
        var best = -1
        var bd = 40f * dens
        for (i in it0.poly.indices) {
            val dx = sx(it0.poly[i].x + it0.ox) - px
            val dy = sy(it0.poly[i].y + it0.oy) - py
            val d = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
            if (d < bd) {
                bd = d
                best = i
            }
        }
        if (best >= 0) {
            dragIdx = best
            dragTag = it0.tag
            dragLocal = it0.poly[best]
        }
    }

    private fun snap(px: Float, py: Float): Pt {
        var bx = wx(px)
        var by = wy(py)
        var bd = 22f * dens
        for (it0 in items) {
            if (it0.dashed) continue
            for (q in it0.poly) {
                val dx = sx(q.x + it0.ox) - px
                val dy = sy(q.y + it0.oy) - py
                val d = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                if (d < bd) {
                    bd = d
                    bx = q.x + it0.ox
                    by = q.y + it0.oy
                }
            }
        }
        return Pt(bx, by)
    }

    private fun handleTap(px: Float, py: Float) {
        if (tool == Tool.MEASURE) {
            val pt = snap(px, py)
            if (mA == null || mB != null) {
                mA = pt
                mB = null
            } else {
                mB = pt
                onMeasure?.invoke(Geo.dist(mA!!, pt))
            }
            invalidate()
            return
        }
        val x = wx(px)
        val y = wy(py)
        for (i in items.indices.reversed()) {
            val it0 = items[i]
            if (it0.tag < 0 || it0.dashed) continue
            if (Geo.inside(x - it0.ox, y - it0.oy, it0.poly)) {
                onTap?.invoke(it0.tag)
                return
            }
        }
        onTap?.invoke(-1)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lx = e.x
                ly = e.y
                downX = e.x
                downY = e.y
                downT = e.eventTime
                moved = false
                multi = false
                dragIdx = -1
                dragTag = -1
                if (tool == Tool.EDIT) hitVertex(e.x, e.y)
                if (tool == Tool.SPLIT) {
                    splitA = Pt(wx(e.x), wy(e.y))
                    splitB = splitA
                }
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                multi = true
                moved = true
                dragIdx = -1
                splitA = null
                splitB = null
                lmx = (e.getX(0) + e.getX(1)) / 2f
                lmy = (e.getY(0) + e.getY(1)) / 2f
            }
            MotionEvent.ACTION_MOVE -> {
                if (e.pointerCount >= 2) {
                    val mx = (e.getX(0) + e.getX(1)) / 2f
                    val my = (e.getY(0) + e.getY(1)) / 2f
                    offX += mx - lmx
                    offY += my - lmy
                    lmx = mx
                    lmy = my
                    invalidate()
                } else if (!multi || moved) {
                    if (abs(e.x - downX) > 12f * dens || abs(e.y - downY) > 12f * dens) moved = true
                    val it0 = selItem()
                    if (dragIdx >= 0 && it0 != null) {
                        dragLocal = Pt(wx(e.x) - it0.ox, wy(e.y) - it0.oy)
                        onVertex?.invoke(dragTag, dragIdx, dragLocal, false)
                    } else if (tool == Tool.SPLIT && splitA != null) {
                        splitB = Pt(wx(e.x), wy(e.y))
                        invalidate()
                    } else if (moved) {
                        offX += e.x - lx
                        offY += e.y - ly
                        invalidate()
                    }
                    lx = e.x
                    ly = e.y
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val idx = if (e.actionIndex == 0) 1 else 0
                if (idx < e.pointerCount) {
                    lx = e.getX(idx)
                    ly = e.getY(idx)
                }
                multi = false
                moved = true
            }
            MotionEvent.ACTION_UP -> {
                val it0 = selItem()
                val sa = splitA
                val sb = splitB
                if (dragIdx >= 0) {
                    onVertex?.invoke(dragTag, dragIdx, dragLocal, true)
                } else if (tool == Tool.SPLIT && sa != null && sb != null && it0 != null) {
                    if (Geo.dist(sa, sb) > 1f) {
                        onSplit?.invoke(it0.tag, Pt(sa.x - it0.ox, sa.y - it0.oy), Pt(sb.x - it0.ox, sb.y - it0.oy))
                    }
                } else if (!moved && e.eventTime - downT < 500) {
                    handleTap(e.x, e.y)
                }
                splitA = null
                splitB = null
                dragIdx = -1
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                splitA = null
                splitB = null
                dragIdx = -1
                invalidate()
            }
        }
        return true
    }
}
