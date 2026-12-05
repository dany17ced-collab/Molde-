package com.ejemplo.moldes

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

class NPiece(val label: String, val size: String, val poly: List<Pt>, val foldLeft: Boolean)
class Placed(val label: String, val size: String, val poly: List<Pt>)
class NResult(
    val placed: List<Placed>, val length: Float, val width: Float, val efficiency: Float,
    val failed: List<String>, val rotated: List<String> = emptyList()
)

/**
 * Ploteo: acomoda las piezas en el ancho de tela. El hilo siempre queda en el largo de la tela
 * (eje vertical). Prueba muchos órdenes distintos y se queda con el trazo más corto.
 */
object Nesting {
    private const val CELL = 0.5f

    private class Orient(
        val poly: List<Pt>, val rows: Int, val l: IntArray, val r: IntArray,
        val ox: Float, val oy: Float, val maxR: Int
    )

    private class Cand(
        val item: NPiece, val ors: List<Orient>, val rot: List<Boolean>,
        val area: Float, val group: Int, val lock: Boolean
    )

    private class Att(val placed: ArrayList<IntArray>, val failed: Int, val length: Int)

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

    private fun attempt(cands: List<Cand>, order: List<Int>, wCells: Int): Att {
        val occ = ArrayList<ArrayList<IntArray>>()
        val placed = ArrayList<IntArray>()
        var failed = 0
        var length = 0
        for (ci in order) {
            val cd = cands[ci]
            var bestBottom = Int.MAX_VALUE
            var bestX = 0
            var bestY = 0
            var bestK = -1
            for (k in cd.ors.indices) {
                val o = cd.ors[k]
                if (o.maxR + 1 > wCells) continue
                var y = 0
                while (y + o.rows < bestBottom) {
                    val x = fitX(occ, o, y, wCells, cd.lock)
                    if (x >= 0) {
                        val bottom = y + o.rows
                        if (bottom < bestBottom || (bottom == bestBottom && x < bestX)) {
                            bestBottom = bottom
                            bestX = x
                            bestY = y
                            bestK = k
                        }
                        break
                    }
                    y++
                    if (y > occ.size + 2) break
                }
            }
            if (bestK < 0) {
                failed++
                continue
            }
            val o = cd.ors[bestK]
            while (occ.size < bestY + o.rows) occ.add(ArrayList())
            for (row in 0 until o.rows) {
                if (o.r[row] >= 0) occ[bestY + row].add(intArrayOf(bestX + o.l[row], bestX + o.r[row]))
            }
            placed.add(intArrayOf(ci, bestK, bestX, bestY))
            if (bestY + o.rows > length) length = bestY + o.rows
        }
        return Att(placed, failed, length)
    }

    fun run(items: List<NPiece>, widthCm: Float, gap: Float, rot180: Boolean, rot90: Boolean, folded: Boolean,
            order: List<String>? = null): NResult {
        val wCells = floor(widthCm / CELL).toInt()
        val cands = ArrayList<Cand>()
        for (item in items) {
            val lock = folded && item.foldLeft
            val polys = ArrayList<List<Pt>>()
            val flags = ArrayList<Boolean>()
            polys.add(item.poly)
            flags.add(false)
            if (rot180 && !lock) {
                polys.add(Geo.rot180(item.poly))
                flags.add(false)
            }
            if (rot90 && !lock) {
                polys.add(Geo.rot90(item.poly))
                flags.add(true)
                polys.add(Geo.rot270(item.poly))
                flags.add(true)
            }
            val ors = ArrayList<Orient>()
            for (p in polys) ors.add(orient(p, gap))
            var fits = false
            for (o in ors) if (o.maxR + 1 <= wCells) fits = true
            if (!fits && !lock) {
                // no cabe a lo ancho: se permite girar 90° solo esta pieza (se avisa al usuario)
                ors.add(orient(Geo.rot90(item.poly), gap))
                flags.add(true)
                ors.add(orient(Geo.rot270(item.poly), gap))
                flags.add(true)
            }
            val grp = if (order != null) max(0, order.indexOf(item.size)) else 0
            cands.add(Cand(item, ors, flags, Geo.area(item.poly), grp, lock))
        }
        if (cands.isEmpty()) return NResult(emptyList(), 0f, widthCm, 0f, emptyList())

        var best: Att? = null
        val t0 = System.nanoTime()
        val rnd = java.util.Random(12345L)
        var tries = 0
        while (tries < 40) {
            val keys = DoubleArray(cands.size)
            for (i in cands.indices) {
                val c = cands[i]
                val f = if (tries < 3) 1.0 else 0.7 + 0.6 * rnd.nextDouble()
                val metric = when (tries) {
                    1 -> c.ors[0].rows.toDouble()
                    2 -> c.ors[0].maxR.toDouble()
                    else -> c.area.toDouble()
                }
                keys[i] = (if (order != null) c.group * 1.0e9 else 0.0) - metric * f
            }
            val idxs = cands.indices.sortedBy { keys[it] }
            val a = attempt(cands, idxs, wCells)
            val b = best
            if (b == null || a.failed < b.failed || (a.failed == b.failed && a.length < b.length)) best = a
            tries++
            if ((System.nanoTime() - t0) / 1000000L > 2500L) break
        }
        val fin = best ?: return NResult(emptyList(), 0f, widthCm, 0f, emptyList())
        val placedList = ArrayList<Placed>()
        val rotated = ArrayList<String>()
        val done = HashSet<Int>()
        var used = 0f
        var length = 0f
        for (e in fin.placed) {
            val cd = cands[e[0]]
            val o = cd.ors[e[1]]
            val moved = Geo.translate(o.poly, e[2] * CELL - o.ox, e[3] * CELL - o.oy)
            placedList.add(Placed(cd.item.label, cd.item.size, moved))
            if (cd.rot[e[1]]) rotated.add(cd.item.label)
            done.add(e[0])
            used += Geo.area(moved)
            val bb = Geo.bounds(moved)
            if (bb[3] > length) length = bb[3]
        }
        val failed = ArrayList<String>()
        for (i in cands.indices) if (!done.contains(i)) failed.add(cands[i].item.label)
        val eff = if (length > 0f) used / (widthCm * length) else 0f
        return NResult(placedList, length, widthCm, eff, failed, rotated)
    }
}
