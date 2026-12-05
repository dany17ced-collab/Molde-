package com.ejemplo.moldes

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class Mesh {
    val verts = ArrayList<FloatArray>()
    val faces = ArrayList<IntArray>()
    val colors = ArrayList<Int>()
}

/** Maniquí paramétrico + prenda armada con las medidas reales de las piezas del patrón. */
object Man {
    private const val SEG = 24
    var note = ""

    private val SKIN = Color.parseColor("#E3D5C5")
    private val TOP = Color.parseColor("#1E88E5")
    private val PANTS = Color.parseColor("#546E7A")
    private val SKIRT = Color.parseColor("#D81B60")

    private class RS(val cx: Float, val y: Float, val a: Float, val b: Float)
    private class Lv(
        val shoulder: Float, val chest: Float, val waist: Float, val hip: Float,
        val crotch: Float, val neckBase: Float, val chin: Float, val headH: Float
    )

    private fun ab(circ: Float, ratio: Float): FloatArray {
        val a = circ / (2f * Geo.PIF * sqrt((1f + ratio * ratio) / 2f))
        return floatArrayOf(a, a * ratio)
    }

    private fun ring(cx: Float, y: Float, circ: Float, ratio: Float): RS {
        val r = ab(circ, ratio)
        return RS(cx, y, r[0], r[1])
    }

    private fun levels(b: Body): Lv {
        val h = b.alto
        val kid = if (b.adulto) 0f else 1f
        val headH = h * (0.135f + 0.035f * kid)
        val chin = h - headH
        val neckBase = chin - 0.035f * h
        val shoulder = neckBase - 0.02f * h
        val chest = shoulder - (0.12f - 0.01f * kid) * h
        val waist = chest - 0.09f * h
        val hip = waist - 0.10f * h
        val crotch = hip - (0.05f - 0.005f * kid) * h
        return Lv(shoulder, chest, waist, hip, crotch, neckBase, chin, headH)
    }

    private fun tube(m: Mesh, rings: List<RS>, color: Int, capBottom: Boolean, capTop: Boolean) {
        val base = m.verts.size
        for (r in rings) {
            for (k in 0 until SEG) {
                val t = 2f * Geo.PIF * k / SEG
                m.verts.add(floatArrayOf(r.cx + r.a * cos(t), r.y, r.b * sin(t)))
            }
        }
        for (j in 0 until rings.size - 1) {
            for (k in 0 until SEG) {
                val k2 = (k + 1) % SEG
                m.faces.add(intArrayOf(base + j * SEG + k, base + j * SEG + k2, base + (j + 1) * SEG + k2, base + (j + 1) * SEG + k))
                m.colors.add(color)
            }
        }
        if (capBottom) {
            m.faces.add(IntArray(SEG) { base + it })
            m.colors.add(color)
        }
        if (capTop) {
            m.faces.add(IntArray(SEG) { base + (rings.size - 1) * SEG + it })
            m.colors.add(color)
        }
    }

    fun body(b: Body): Mesh {
        val m = Mesh()
        val lv = levels(b)
        val hombro = b.m("hombro", 0.325f * b.pecho + 9.5f)
        val cuelloC = 0.37f * b.pecho + 2f
        val torso = ArrayList<RS>()
        torso.add(ring(0f, lv.crotch, b.cadera * 0.9f, 0.78f))
        torso.add(ring(0f, lv.hip, b.cadera, 0.78f))
        torso.add(ring(0f, lv.waist, b.cintura, 0.76f))
        torso.add(ring(0f, lv.chest, b.pecho, 0.72f))
        torso.add(ring(0f, (lv.chest + lv.shoulder) / 2f, b.pecho * 0.96f, 0.70f))
        val cb = ab(b.pecho, 0.72f)
        val nk = ab(cuelloC, 1f)
        torso.add(RS(0f, lv.shoulder - 0.012f * b.alto, hombro / 2f * 0.93f, cb[1] * 0.82f))
        torso.add(RS(0f, lv.shoulder + 0.5f * (lv.neckBase - lv.shoulder), hombro / 2f * 0.55f + nk[0] * 0.45f, cb[1] * 0.55f))
        torso.add(RS(0f, lv.neckBase, nk[0], nk[1]))
        tube(m, torso, SKIN, true, true)
        tube(m, listOf(RS(0f, lv.neckBase, nk[0], nk[1]), RS(0f, lv.chin, nk[0] * 0.95f, nk[1] * 0.95f)), SKIN, false, false)
        val head = ArrayList<RS>()
        val cy = lv.chin + lv.headH / 2f
        for (i in 0..10) {
            val t = -1f + 2f * i / 10f
            val r = sqrt(max(0f, 1f - t * t))
            head.add(RS(0f, cy + t * lv.headH / 2f, max(0.3f, r * lv.headH * 0.36f), max(0.3f, r * lv.headH * 0.42f)))
        }
        tube(m, head, SKIN, true, true)
        val thigh = b.cadera * 0.58f
        val legX = ab(b.cadera, 0.78f)[0] * 0.52f
        val h = b.alto
        for (s in floatArrayOf(-1f, 1f)) {
            val legs = ArrayList<RS>()
            legs.add(ring(s * legX, lv.hip - 0.01f * h, thigh * 0.98f, 1f))
            legs.add(ring(s * legX, lv.crotch, thigh, 1f))
            legs.add(ring(s * legX, 0.27f * h, thigh * 0.70f, 1f))
            legs.add(ring(s * legX, 0.17f * h, thigh * 0.62f, 1f))
            legs.add(ring(s * legX, 0.045f * h, thigh * 0.46f, 1f))
            legs.add(ring(s * legX, 0f, thigh * 0.48f, 1f))
            tube(m, legs, SKIN, true, false)
        }
        val ang = 8f * Geo.PIF / 180f
        val armL = 0.33f * h
        for (s in floatArrayOf(-1f, 1f)) {
            val x0 = armX(b, s)
            val y0 = lv.shoulder - 1.5f
            val dx = s * sin(ang)
            val dy = -cos(ang)
            val arms = ArrayList<RS>()
            val ts = floatArrayOf(0f, 0.12f, 0.45f, 0.5f, 0.9f, 1f)
            val cs = floatArrayOf(0.36f, 0.36f, 0.29f, 0.28f, 0.19f, 0.18f)
            for (i in ts.indices) {
                arms.add(ring(x0 + dx * ts[i] * armL, y0 + dy * ts[i] * armL, b.pecho * cs[i], 1f))
            }
            tube(m, arms, SKIN, false, true)
        }
        return m
    }

    private fun armX(b: Body, s: Float): Float {
        val hombro = b.m("hombro", 0.325f * b.pecho + 9.5f)
        return s * (hombro / 2f - b.pecho * 0.36f / 6.28f * 0.9f)
    }

    /** Circunferencia aproximada del cuerpo (tronco) a la altura y. */
    private fun torsoC(b: Body, lv: Lv, y: Float): Float {
        if (y >= lv.chest) return b.pecho
        if (y >= lv.waist) return b.cintura + (b.pecho - b.cintura) * (y - lv.waist) / (lv.chest - lv.waist)
        if (y >= lv.hip) return b.cadera + (b.cintura - b.cadera) * (y - lv.hip) / (lv.waist - lv.hip)
        val t = max(0f, (y - lv.crotch) / (lv.hip - lv.crotch))
        return b.cadera * 0.9f + b.cadera * 0.1f * t
    }

    /** Circunferencia de una pierna del cuerpo a la altura y. */
    private fun legC(b: Body, y: Float): Float {
        val h = b.alto
        val thigh = b.cadera * 0.58f
        val ys = floatArrayOf(levels(b).crotch, 0.27f * h, 0.17f * h, 0.045f * h, 0f)
        val cs = floatArrayOf(1f, 0.70f, 0.62f, 0.46f, 0.48f)
        if (y >= ys[0]) return thigh
        for (i in 0 until ys.size - 1) {
            if (y <= ys[i] && y >= ys[i + 1]) {
                val t = (ys[i] - y) / max(0.01f, ys[i] - ys[i + 1])
                return thigh * (cs[i] + (cs[i + 1] - cs[i]) * t)
            }
        }
        return thigh * 0.48f
    }

    private fun span(p: List<Pt>, f: Float): Float {
        val bb = Geo.bounds(p)
        val sp = Geo.rowSpan(p, bb[1] + f * (bb[3] - bb[1])) ?: return 0f
        return sp[1] - sp[0]
    }

    private fun n0(v: Float): String = String.format(java.util.Locale.US, "%.0f", v)

    /** Prenda armada con las dimensiones reales de las piezas en la talla indicada. */
    fun garment(pr: Project, size: String, b: Body): Mesh {
        val m = Mesh()
        val lv = levels(b)
        val hombro = b.m("hombro", 0.325f * b.pecho + 9.5f)
        val cuelloC = 0.37f * b.pecho + 2f
        val notes = ArrayList<String>()
        fun piece(role: String): Piece? {
            for (p in pr.pieces) if (p.role == role) return p
            return null
        }

        val fr = piece("frente")
        if (fr != null) {
            val pts = pr.pts(fr, size)
            val bb = Geo.bounds(pts)
            val w = bb[2] - bb[0]
            val len = bb[3] - bb[1]
            val circ = max(if (fr.fold || fr.qty >= 2) 4f * w else 2f * w, b.pecho + 3f)
            val hemY = max(0.15f * b.alto, lv.neckBase - len)
            val hemCirc = if (piece("faja") != null) circ * 0.88f else circ
            val rings = ArrayList<RS>()
            rings.add(ring(0f, hemY, max(hemCirc, torsoC(b, lv, hemY) + 3f), 0.74f))
            val lvls = floatArrayOf(lv.hip, lv.waist, lv.chest, (lv.chest + lv.shoulder) / 2f)
            for (y in lvls) if (y > hemY + 0.5f) rings.add(ring(0f, y, max(circ, torsoC(b, lv, y) + 3f), 0.74f))
            val sb = ab(circ * 0.95f, 0.74f)[1]
            rings.add(RS(0f, lv.shoulder + 0.3f, hombro / 2f + 0.9f, sb + 0.8f))
            val nr = ab(cuelloC * 1.08f, 1f)
            rings.add(RS(0f, lv.neckBase + 0.4f, nr[0], nr[1]))
            tube(m, rings, TOP, false, false)
            notes.add("pecho " + n0(circ) + " cm, largo " + n0(len) + " cm")

            val mg = piece("manga")
            if (mg != null) {
                val mp = pr.pts(mg, size)
                val mb = Geo.bounds(mp)
                val ls = max(1f, mb[3] - mb[1])
                val bic = 2f * (mb[2] - mb[0])
                val n = mp.size
                val wr = 2f * Geo.dist(mp[n - 1], mp[n - 2])
                val ang = 8f * Geo.PIF / 180f
                for (s in floatArrayOf(-1f, 1f)) {
                    val x0 = armX(b, s)
                    val y0 = lv.shoulder - 1.5f
                    val dx = s * sin(ang)
                    val dy = -cos(ang)
                    val sl = ArrayList<RS>()
                    val ds = floatArrayOf(-1.2f, 0f, 0.35f * ls, 0.7f * ls, ls)
                    for (d in ds) {
                        val t = max(0f, d) / ls
                        val cc = if (d < 0f) bic * 0.9f else bic + (wr - bic) * t
                        val r = ab(cc, 1f)
                        sl.add(RS(x0 + dx * d, y0 + dy * d, r[0], r[1]))
                    }
                    tube(m, sl, TOP, false, false)
                }
                notes.add("manga " + n0(ls) + " cm")
            }
        }

        val pd = piece("pant_del")
        val pt = piece("pant_tras")
        if (pd != null && pt != null) {
            val a = pr.pts(pd, size)
            val c = pr.pts(pt, size)
            val ba = Geo.bounds(a)
            val bc = Geo.bounds(c)
            val h = ba[3] - ba[1]
            val crotchC = (ba[2] - ba[0]) + (bc[2] - bc[0])
            val hemC = span(a, 0.985f) + span(c, 0.985f)
            val waistC = 2f * (span(a, 0.03f) + span(c, 0.06f))
            val hipC = 2f * (span(a, 0.2f) + span(c, 0.2f))
            val topY = lv.waist + 1.5f
            val hemY = max(0.5f, topY - h)
            val col = if (fr != null) PANTS else PANTS
            val up = ArrayList<RS>()
            up.add(ring(0f, lv.crotch + 0.5f, max(hipC * 0.97f, b.cadera * 0.9f + 3.5f), 0.78f))
            up.add(ring(0f, lv.hip, max(hipC, b.cadera + 3f), 0.78f))
            up.add(ring(0f, topY, max(waistC, torsoC(b, lv, topY) + 3f), 0.76f))
            tube(m, up, col, false, false)
            val legX = ab(b.cadera, 0.78f)[0] * 0.52f
            for (s in floatArrayOf(-1f, 1f)) {
                val lg = ArrayList<RS>()
                val midY = (hemY + lv.crotch) / 2f
                lg.add(ring(s * legX, hemY, max(hemC, legC(b, hemY) + 2.5f), 1f))
                lg.add(ring(s * legX, midY, max((hemC + crotchC) / 2f, legC(b, midY) + 3f), 1f))
                lg.add(ring(s * legX, lv.crotch, max(crotchC, legC(b, lv.crotch) + 3.5f), 1f))
                tube(m, lg, col, false, false)
            }
            notes.add("cadera " + n0(hipC) + " cm, largo pantalón " + n0(h) + " cm")
        } else {
            val fd = piece("falda_del")
            if (fd != null) {
                val p = pr.pts(fd, size)
                val bb = Geo.bounds(p)
                val h = bb[3] - bb[1]
                val topY = lv.waist + 1.5f
                val hemY = max(0.5f, topY - h)
                val sk = ArrayList<RS>()
                sk.add(ring(0f, hemY, max(4f * span(p, 0.985f), b.cadera + 3f), 0.78f))
                if (lv.hip > hemY + 0.5f) sk.add(ring(0f, lv.hip, max(4f * span(p, 0.41f), b.cadera + 3f), 0.78f))
                sk.add(ring(0f, topY, max(4f * span(p, 0.03f), torsoC(b, lv, topY) + 3f), 0.76f))
                tube(m, sk, SKIRT, false, false)
                notes.add("largo falda " + n0(h) + " cm")
            }
        }
        note = notes.joinToString(" · ")
        return m
    }
}

/** Vista 3D: arrastra para girar, pellizca para acercar. Dibujo por capas (sin librerías externas). */
class ManView(ctx: Context) : View(ctx) {
    var showGarment = true
    var wire = false
    private var yaw = 25f
    private var pitch = -8f
    private var zoom = 1f
    private var heightCm = 100f
    private var verts: Array<FloatArray> = emptyArray()
    private var faces: Array<IntArray> = emptyArray()
    private var fcol = IntArray(0)
    private var fgrp = IntArray(0)
    private var sx = FloatArray(0)
    private var sy = FloatArray(0)
    private var x3 = FloatArray(0)
    private var y3 = FloatArray(0)
    private var z3 = FloatArray(0)
    private val dens = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var lx = 0f
    private var ly = 0f

    private val sd = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            zoom = (zoom * d.scaleFactor).coerceIn(0.5f, 4f)
            invalidate()
            return true
        }
    })

    fun resetView() {
        yaw = 25f
        pitch = -8f
        zoom = 1f
        invalidate()
    }

    fun setScene(body: Mesh, garment: Mesh, h: Float) {
        val vs = ArrayList<FloatArray>()
        val fs = ArrayList<IntArray>()
        val cs = ArrayList<Int>()
        val gs = ArrayList<Int>()
        var off = 0
        val meshes = listOf(body, garment)
        for (gi in meshes.indices) {
            val m = meshes[gi]
            for (v in m.verts) vs.add(v)
            for (i in m.faces.indices) {
                val f = m.faces[i]
                val o = off
                fs.add(IntArray(f.size) { f[it] + o })
                cs.add(m.colors[i])
                gs.add(gi)
            }
            off += m.verts.size
        }
        verts = vs.toTypedArray()
        faces = fs.toTypedArray()
        fcol = cs.toIntArray()
        fgrp = gs.toIntArray()
        sx = FloatArray(verts.size)
        sy = FloatArray(verts.size)
        x3 = FloatArray(verts.size)
        y3 = FloatArray(verts.size)
        z3 = FloatArray(verts.size)
        heightCm = max(h, 10f)
        invalidate()
    }

    private fun project(x: Float, y: Float, z: Float, cyw: Float, syw: Float, cp: Float, sp: Float,
                        sc: Float, ox: Float, oy: Float): FloatArray {
        val yy = y - heightCm / 2f
        val x1 = x * cyw + z * syw
        val z1 = -x * syw + z * cyw
        val y2 = yy * cp - z1 * sp
        val z2 = yy * sp + z1 * cp
        val cam = heightCm * 3.5f
        val pf = cam / (cam - z2)
        return floatArrayOf(ox + x1 * sc * pf, oy - y2 * sc * pf, x1, y2, z2)
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.parseColor("#F4F6F8"))
        val n = verts.size
        if (n == 0) return
        val ry = yaw * Geo.PIF / 180f
        val rp = pitch * Geo.PIF / 180f
        val cyw = cos(ry)
        val syw = sin(ry)
        val cp = cos(rp)
        val sp = sin(rp)
        val sc = (height * 0.80f / heightCm) * zoom
        val ox = width / 2f
        val oy = height * 0.5f
        for (i in 0 until n) {
            val v = verts[i]
            val p = project(v[0], v[1], v[2], cyw, syw, cp, sp, sc, ox, oy)
            sx[i] = p[0]
            sy[i] = p[1]
            x3[i] = p[2]
            y3[i] = p[3]
            z3[i] = p[4]
        }
        val nf = faces.size
        val depth = FloatArray(nf)
        for (f in 0 until nf) {
            var s = 0f
            for (i in faces[f]) s += z3[i]
            depth[f] = s / faces[f].size
        }
        val order = (0 until nf).sortedBy { depth[it] }
        val sh0 = project(0f, 0f, 0f, cyw, syw, cp, sp, sc, ox, oy)
        fill.color = Color.argb(40, 0, 0, 0)
        c.drawOval(sh0[0] - heightCm * 0.22f * sc, sh0[1] - heightCm * 0.04f * sc, sh0[0] + heightCm * 0.22f * sc, sh0[1] + heightCm * 0.04f * sc, fill)
        line.strokeWidth = 0.6f * dens
        for (f in order) {
            if (fgrp[f] == 1 && !showGarment) continue
            val fi = faces[f]
            val a = fi[0]
            val b = fi[1]
            val d = fi[2]
            val ux = x3[b] - x3[a]
            val uy = y3[b] - y3[a]
            val uz = z3[b] - z3[a]
            val vx = x3[d] - x3[a]
            val vy = y3[d] - y3[a]
            val vz = z3[d] - z3[a]
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val nl = sqrt(nx * nx + ny * ny + nz * nz)
            if (nl > 1e-6f) {
                nx /= nl
                ny /= nl
                nz /= nl
            }
            val dot = abs(nx * 0.35f + ny * 0.55f + nz * 0.75f) / 1.0f
            val shade = 0.45f + 0.55f * min(1f, dot)
            val base = fcol[f]
            val r = (Color.red(base) * shade).toInt().coerceIn(0, 255)
            val g = (Color.green(base) * shade).toInt().coerceIn(0, 255)
            val bl = (Color.blue(base) * shade).toInt().coerceIn(0, 255)
            path.reset()
            for (k in fi.indices) {
                if (k == 0) path.moveTo(sx[fi[k]], sy[fi[k]]) else path.lineTo(sx[fi[k]], sy[fi[k]])
            }
            path.close()
            fill.color = if (wire) Color.parseColor("#F4F6F8") else Color.rgb(r, g, bl)
            c.drawPath(path, fill)
            line.color = if (wire) Color.rgb(Color.red(base), Color.green(base), Color.blue(base)) else Color.argb(45, 0, 0, 0)
            c.drawPath(path, line)
        }
        // regla de estatura
        val p0 = project(0f, 0f, 0f, cyw, syw, cp, sp, sc, ox, oy)
        val p1 = project(0f, heightCm, 0f, cyw, syw, cp, sp, sc, ox, oy)
        val rx = 28f * dens
        line.color = Color.parseColor("#455A64")
        line.strokeWidth = 1.5f * dens
        c.drawLine(rx, p0[1], rx, p1[1], line)
        txt.color = Color.parseColor("#455A64")
        txt.textSize = 10f * dens
        val step = if (heightCm > 140f) 20 else 10
        var v = 0
        while (v <= heightCm.toInt()) {
            val yy = p0[1] + (p1[1] - p0[1]) * v / heightCm
            c.drawLine(rx - 4f * dens, yy, rx + 4f * dens, yy, line)
            c.drawText(v.toString(), rx + 7f * dens, yy + 3f * dens, txt)
            v += step
        }
        txt.textSize = 12f * dens
        c.drawText(String.format("%.0f cm", heightCm), rx - 10f * dens, p1[1] - 8f * dens, txt)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        sd.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lx = e.x
                ly = e.y
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (e.pointerCount == 1 && !sd.isInProgress) {
                    yaw += (e.x - lx) * 0.5f
                    pitch = (pitch - (e.y - ly) * 0.3f).coerceIn(-35f, 60f)
                    invalidate()
                }
                lx = e.x
                ly = e.y
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val idx = if (e.actionIndex == 0) 1 else 0
                if (idx < e.pointerCount) {
                    lx = e.getX(idx)
                    ly = e.getY(idx)
                }
            }
        }
        return true
    }
}
