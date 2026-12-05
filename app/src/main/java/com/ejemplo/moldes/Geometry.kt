package com.ejemplo.moldes

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Punto en centímetros (x derecha, y hacia abajo). */
data class Pt(val x: Float, val y: Float)

object Geo {
    const val PIF = 3.14159265f

    fun bounds(p: List<Pt>): FloatArray {
        if (p.isEmpty()) return floatArrayOf(0f, 0f, 0f, 0f)
        var x0 = Float.MAX_VALUE
        var y0 = Float.MAX_VALUE
        var x1 = -Float.MAX_VALUE
        var y1 = -Float.MAX_VALUE
        for (q in p) {
            if (q.x < x0) x0 = q.x
            if (q.y < y0) y0 = q.y
            if (q.x > x1) x1 = q.x
            if (q.y > y1) y1 = q.y
        }
        return floatArrayOf(x0, y0, x1, y1)
    }

    fun signedArea(p: List<Pt>): Float {
        var s = 0f
        for (i in p.indices) {
            val a = p[i]
            val b = p[(i + 1) % p.size]
            s += a.x * b.y - b.x * a.y
        }
        return s / 2f
    }

    fun area(p: List<Pt>): Float = abs(signedArea(p))

    fun dist(a: Pt, b: Pt): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return sqrt(dx * dx + dy * dy)
    }

    fun length(p: List<Pt>, closed: Boolean): Float {
        var s = 0f
        val n = p.size
        val last = if (closed) n else n - 1
        for (i in 0 until last) s += dist(p[i], p[(i + 1) % n])
        return s
    }

    fun quad(p0: Pt, c: Pt, p1: Pt, n: Int): List<Pt> {
        val r = ArrayList<Pt>()
        for (i in 0..n) {
            val t = i.toFloat() / n
            val u = 1f - t
            r.add(Pt(u * u * p0.x + 2f * u * t * c.x + t * t * p1.x, u * u * p0.y + 2f * u * t * c.y + t * t * p1.y))
        }
        return r
    }

    fun cleaned(p: List<Pt>, eps: Float = 0.01f): List<Pt> {
        val r = ArrayList<Pt>()
        for (q in p) {
            if (r.isEmpty() || dist(r[r.size - 1], q) > eps) r.add(q)
        }
        while (r.size > 1 && dist(r[0], r[r.size - 1]) <= eps) r.removeAt(r.size - 1)
        return r
    }

    fun translate(p: List<Pt>, dx: Float, dy: Float): List<Pt> = p.map { Pt(it.x + dx, it.y + dy) }

    fun normalize(p: List<Pt>): List<Pt> {
        val b = bounds(p)
        return translate(p, -b[0], -b[1])
    }

    /** Voltea horizontalmente (pieza espejo) manteniendo el sentido del contorno. */
    fun flipH(p: List<Pt>): List<Pt> {
        val b = bounds(p)
        val s = b[0] + b[2]
        return p.map { Pt(s - it.x, it.y) }.reversed()
    }

    fun rot180(p: List<Pt>): List<Pt> {
        val b = bounds(p)
        val sx = b[0] + b[2]
        val sy = b[1] + b[3]
        return p.map { Pt(sx - it.x, sy - it.y) }
    }

    fun rot90(p: List<Pt>): List<Pt> = p.map { Pt(-it.y, it.x) }

    fun rot270(p: List<Pt>): List<Pt> = p.map { Pt(it.y, -it.x) }

    /** Margen de costura: positivo hacia fuera. */
    fun offset(p0: List<Pt>, d: Float): List<Pt> {
        val p = cleaned(p0)
        val n = p.size
        if (n < 3 || d == 0f) return p
        val sgn = if (signedArea(p) >= 0f) 1f else -1f
        val res = ArrayList<Pt>()
        for (i in 0 until n) {
            val a = p[(i + n - 1) % n]
            val b = p[i]
            val c = p[(i + 1) % n]
            var e1x = b.x - a.x
            var e1y = b.y - a.y
            var e2x = c.x - b.x
            var e2y = c.y - b.y
            val l1 = sqrt(e1x * e1x + e1y * e1y)
            val l2 = sqrt(e2x * e2x + e2y * e2y)
            if (l1 < 1e-6f || l2 < 1e-6f) {
                res.add(b)
                continue
            }
            e1x /= l1
            e1y /= l1
            e2x /= l2
            e2y /= l2
            val n1x = e1y * sgn
            val n1y = -e1x * sgn
            val n2x = e2y * sgn
            val n2y = -e2x * sgn
            val sx = n1x + n2x
            val sy = n1y + n2y
            val den = 1f + n1x * n2x + n1y * n2y
            if (den < 0.3f) {
                val sl = sqrt(sx * sx + sy * sy)
                if (sl < 1e-6f) res.add(Pt(b.x + n1x * d, b.y + n1y * d))
                else res.add(Pt(b.x + sx / sl * d, b.y + sy / sl * d))
            } else {
                res.add(Pt(b.x + sx / den * d, b.y + sy / den * d))
            }
        }
        return res
    }

    /** Recorta el polígono con una recta a->b y conserva un lado. */
    fun clipHalf(p: List<Pt>, a: Pt, b: Pt, keepLeft: Boolean): List<Pt> {
        fun side(q: Pt): Float {
            val s = (b.x - a.x) * (q.y - a.y) - (b.y - a.y) * (q.x - a.x)
            return if (keepLeft) s else -s
        }
        val out = ArrayList<Pt>()
        val n = p.size
        for (i in 0 until n) {
            val cur = p[i]
            val nxt = p[(i + 1) % n]
            val sc = side(cur)
            val sn = side(nxt)
            if (sc >= 0f) out.add(cur)
            if ((sc >= 0f && sn < 0f) || (sc < 0f && sn >= 0f)) {
                val t = sc / (sc - sn)
                out.add(Pt(cur.x + (nxt.x - cur.x) * t, cur.y + (nxt.y - cur.y) * t))
            }
        }
        return cleaned(out)
    }

    private fun dseg(p: Pt, a: Pt, b: Pt): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val l2 = dx * dx + dy * dy
        if (l2 < 1e-12f) return dist(p, a)
        var t = ((p.x - a.x) * dx + (p.y - a.y) * dy) / l2
        if (t < 0f) t = 0f
        if (t > 1f) t = 1f
        return dist(p, Pt(a.x + t * dx, a.y + t * dy))
    }

    fun simplifyOpen(p: List<Pt>, eps: Float): List<Pt> {
        if (p.size < 3) return p
        val keep = BooleanArray(p.size)
        keep[0] = true
        keep[p.size - 1] = true
        val stack = ArrayDeque<IntArray>()
        stack.addLast(intArrayOf(0, p.size - 1))
        while (stack.isNotEmpty()) {
            val r = stack.removeLast()
            val s = r[0]
            val e = r[1]
            var maxD = 0f
            var idx = -1
            for (i in s + 1 until e) {
                val d = dseg(p[i], p[s], p[e])
                if (d > maxD) {
                    maxD = d
                    idx = i
                }
            }
            if (idx >= 0 && maxD > eps) {
                keep[idx] = true
                stack.addLast(intArrayOf(s, idx))
                stack.addLast(intArrayOf(idx, e))
            }
        }
        val res = ArrayList<Pt>()
        for (i in p.indices) if (keep[i]) res.add(p[i])
        return res
    }

    fun simplifyClosed(p: List<Pt>, eps: Float): List<Pt> {
        if (p.size < 8) return p
        var far = 0
        var fd = 0f
        for (i in p.indices) {
            val d = dist(p[0], p[i])
            if (d > fd) {
                fd = d
                far = i
            }
        }
        val a = simplifyOpen(p.subList(0, far + 1), eps)
        val rest = ArrayList<Pt>(p.subList(far, p.size))
        rest.add(p[0])
        val b = simplifyOpen(rest, eps)
        val r = ArrayList<Pt>(a)
        for (i in 1 until b.size - 1) r.add(b[i])
        return r
    }

    /** Pieza al doblez (borde en x mínimo) -> pieza entera simétrica. */
    fun unfold(p0: List<Pt>): List<Pt> {
        val p = cleaned(p0)
        val n = p.size
        if (n < 3) return p
        val xf = bounds(p)[0]
        fun on(q: Pt): Boolean = abs(q.x - xf) < 0.05f
        var s = -1
        for (i in 0 until n) {
            if (on(p[i]) && !on(p[(i + n - 1) % n])) {
                s = i
                break
            }
        }
        if (s < 0) return p
        var k = 0
        while (k < n && on(p[(s + k) % n])) k++
        if (k < 2) return p
        val first = p[s]
        val lastF = p[(s + k - 1) % n]
        val chain = ArrayList<Pt>()
        for (i in k until n) chain.add(p[(s + i) % n])
        val res = ArrayList<Pt>()
        res.addAll(chain)
        res.add(first)
        for (i in chain.indices.reversed()) res.add(Pt(2f * xf - chain[i].x, chain[i].y))
        res.add(lastF)
        return cleaned(res)
    }

    fun inside(x: Float, y: Float, p: List<Pt>): Boolean {
        var c = false
        var j = p.size - 1
        for (i in p.indices) {
            val a = p[i]
            val b = p[j]
            if ((a.y > y) != (b.y > y) && x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x) c = !c
            j = i
        }
        return c
    }

    /** Extremos izquierdo/derecho del polígono en la altura y (o null). */
    fun rowSpan(p: List<Pt>, y: Float): FloatArray? {
        var mn = Float.MAX_VALUE
        var mx = -Float.MAX_VALUE
        val n = p.size
        for (i in 0 until n) {
            val a = p[i]
            val b = p[(i + 1) % n]
            if ((a.y <= y && b.y > y) || (b.y <= y && a.y > y)) {
                val x = a.x + (y - a.y) / (b.y - a.y) * (b.x - a.x)
                if (x < mn) mn = x
                if (x > mx) mx = x
            }
        }
        return if (mx >= mn) floatArrayOf(mn, mx) else null
    }

    /** Número de tramos (ej. 2 = dos piernas) a la altura y. */
    fun runsAt(p: List<Pt>, y: Float): Int {
        val xs = ArrayList<Float>()
        val n = p.size
        for (i in 0 until n) {
            val a = p[i]
            val b = p[(i + 1) % n]
            if ((a.y <= y && b.y > y) || (b.y <= y && a.y > y)) {
                xs.add(a.x + (y - a.y) / (b.y - a.y) * (b.x - a.x))
            }
        }
        return xs.size / 2
    }

    /** Acomoda cajas en filas. Devuelve el desplazamiento de cada polígono. */
    fun flow(polys: List<List<Pt>>, maxW: Float, gap: Float): List<Pt> {
        val res = ArrayList<Pt>()
        var x = 0f
        var y = 0f
        var rowH = 0f
        for (p in polys) {
            val b = bounds(p)
            val w = b[2] - b[0]
            val h = b[3] - b[1]
            if (x > 0f && x + w > maxW) {
                x = 0f
                y += rowH + gap
                rowH = 0f
            }
            res.add(Pt(x - b[0], y - b[1]))
            x += w + gap
            rowH = max(rowH, h)
        }
        return res
    }

    fun rect(w: Float, h: Float): List<Pt> = listOf(Pt(0f, 0f), Pt(w, 0f), Pt(w, h), Pt(0f, h))

    fun minOf3(a: Float, b: Float, c: Float): Float = min(a, min(b, c))
}
