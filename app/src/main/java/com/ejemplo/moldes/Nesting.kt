package com.ejemplo.moldes

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

class NPiece(val label: String, val size: String, val poly: List<Pt>, val foldLeft: Boolean)
class Placed(val label: String, val size: String, val poly: List<Pt>)
class NResult(
    val placed: List<Placed>, val length: Float, val width: Float,
    val efficiency: Float, val failed: List<String>
)

/** Ploteo / trazo: acomoda las piezas en el ancho de tela usando el perfil de cada pieza (encaje tipo "tetris"). */
object Nesting {
    private const val CELL = 0.5f

    private class Orient(
        val poly: List<Pt>, val rows: Int, val l: IntArray, val r: IntArray,
        val ox: Float, val oy: Float, val maxR: Int
    )

    private fun orient(poly: List<Pt>, gap: Float): Orient {
        val infl = Geo.offset(poly, gap / 2f)
        val b = Geo.bounds(infl)
        val h = b[3] - b[1]
        val rows = max(1, ceil(h / CELL).toInt())
        val l = IntArray(rows) { Int.MAX_VALUE }
        val r = IntArray(rows) { -1 }
        val n = infl.size
        for (row in 0 until rows) {
            val yc = b[1] + (row + 0.5f) * CELL
            var mn = Float.MAX_VALUE
            var mx = -Float.MAX_VALUE
            for (i in 0 until n) {
                val p = infl[i]
                val q = infl[(i + 1) % n]
                if ((p.y <= yc && q.y > yc) || (q.y <= yc && p.y > yc)) {
                    val x = p.x + (yc - p.y) / (q.y - p.y) * (q.x - p.x)
                    if (x < mn) mn = x
                    if (x > mx) mx = x
                }
            }
            if (mx >= mn) {
                l[row] = floor((mn - b[0]) / CELL).toInt()
                var rr = ceil((mx - b[0]) / CELL).toInt() - 1
                if (rr < l[row]) rr = l[row]
                r[row] = rr
            }
        }
        var maxR = 0
        for (v in r) if (v > maxR) maxR = v
        return Orient(poly, rows, l, r, b[0], b[1], maxR)
    }

    private fun fitX(occ: ArrayList<ArrayList<IntArray>>, o: Orient, y: Int, wCells: Int, force0: Boolean): Int {
        var x = 0
        var changed = true
        var guard = 0
        while (changed) {
            changed = false
            guard++
            if (guard > 500) return -1
            for (row in 0 until o.rows) {
                val rr = o.r[row]
                if (rr < 0) continue
                val yy = y + row
                if (yy >= occ.size) continue
                for (iv in occ[yy]) {
                    if (x + o.l[row] <= iv[1] && x + rr >= iv[0]) {
                        x = iv[1] - o.l[row] + 1
                        changed = true
                    }
                }
            }
            if (x + o.maxR >= wCells) return -1
        }
        if (force0 && x != 0) return -1
        return x
    }

    fun run(items: List<NPiece>, widthCm: Float, gap: Float, rot180: Boolean, rot90: Boolean, folded: Boolean,
            order: List<String>? = null): NResult {
        val wCells = floor(widthCm / CELL).toInt()
        val occ = ArrayList<ArrayList<IntArray>>()
        val failed = ArrayList<String>()
        val placed = ArrayList<Placed>()
        val sorted = if (order == null) items.sortedByDescending { Geo.area(it.poly) }
        else items.sortedWith(compareBy<NPiece>({ order.indexOf(it.size) }, { -Geo.area(it.poly) }))
        var used = 0f
        var length = 0f
        for (item in sorted) {
            val variants = ArrayList<List<Pt>>()
            variants.add(item.poly)
            val noRot = folded && item.foldLeft
            if (rot180 && !noRot) variants.add(Geo.rot180(item.poly))
            if (rot90 && !noRot) {
                variants.add(Geo.rot90(item.poly))
                variants.add(Geo.rot270(item.poly))
            }
            var bestBottom = Int.MAX_VALUE
            var bestX = 0
            var bestY = 0
            var bestO: Orient? = null
            for (v in variants) {
                val o = orient(v, gap)
                if (o.maxR + 1 > wCells) continue
                var y = 0
                while (y + o.rows < bestBottom) {
                    val x = fitX(occ, o, y, wCells, folded && item.foldLeft)
                    if (x >= 0) {
                        val bottom = y + o.rows
                        if (bottom < bestBottom || (bottom == bestBottom && x < bestX)) {
                            bestBottom = bottom
                            bestX = x
                            bestY = y
                            bestO = o
                        }
                        break
                    }
                    y++
                    if (y > occ.size + 2) break
                }
            }
            val o = bestO
            if (o == null) {
                failed.add(item.label)
                continue
            }
            while (occ.size < bestY + o.rows) occ.add(ArrayList())
            for (row in 0 until o.rows) {
                if (o.r[row] >= 0) occ[bestY + row].add(intArrayOf(bestX + o.l[row], bestX + o.r[row]))
            }
            val moved = Geo.translate(o.poly, bestX * CELL - o.ox, bestY * CELL - o.oy)
            placed.add(Placed(item.label, item.size, moved))
            used += Geo.area(moved)
            val bb = Geo.bounds(moved)
            if (bb[3] > length) length = bb[3]
        }
        val eff = if (length > 0f) used / (widthCm * length) else 0f
        return NResult(placed, length, widthCm, eff, failed)
    }
}
