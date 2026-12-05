package com.ejemplo.moldes

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Trazo paramétrico por medidas (polera, polo V, pantalón, short, falda, pijama). */
object Drafting {

    /** Medidas que muestra el formulario "Medidas" (clave -> valor por defecto de la talla). */
    fun defaults(b: Body): LinkedHashMap<String, Float> {
        val m = LinkedHashMap<String, Float>()
        m["alto"] = b.alto
        m["pecho"] = b.pecho
        m["cintura"] = b.cintura
        m["cadera"] = b.cadera
        m["hombro"] = b.m("hombro", 0.325f * b.pecho + 9.5f)
        m["largo"] = b.m("largo", 0.40f * b.alto)
        m["mangaC"] = b.m("mangaC", 0.14f * b.alto)
        m["mangaL"] = b.m("mangaL", 0.34f * b.alto)
        m["tiro"] = b.m("tiro", 0.15f * b.alto)
        m["pantalon"] = b.m("pantalon", 0.58f * b.alto)
        return m
    }

    val medidaNombres = linkedMapOf(
        "alto" to "Altura total",
        "pecho" to "Contorno de pecho",
        "cintura" to "Contorno de cintura",
        "cadera" to "Contorno de cadera",
        "hombro" to "Ancho de hombro (de punta a punta)",
        "largo" to "Largo de polera (hombro a bajo)",
        "mangaC" to "Largo manga corta",
        "mangaL" to "Largo manga larga",
        "tiro" to "Tiro (alto de entrepierna)",
        "pantalon" to "Largo de pantalón"
    )

    private fun rect(w: Float, h: Float): List<Pt> = Geo.rect(w, h)

    private fun cap(w: Float, h: Float, n: Int): List<Pt> {
        val r = ArrayList<Pt>()
        for (i in 0..n) {
            val t = i.toFloat() / n
            val s = Math.pow(sin(Geo.PIF * t).toDouble(), 0.7).toFloat()
            r.add(Pt(w * t, h * (1f - s)))
        }
        return r
    }

    private fun neckRound(nw: Float, nd: Float): List<Pt> {
        val r = ArrayList<Pt>()
        for (i in 0..12) {
            val t = i / 12f * Geo.PIF / 2f
            r.add(Pt(nw * sin(t), nd * kotlin.math.cos(t)))
        }
        return r
    }

    /** manga: 0 sin, 1 corta, 2 larga */
    private fun top(b: Body, v: Boolean, manga: Int, out: LinkedHashMap<String, List<Pt>>) {
        val ease = if (b.alto < 150f) 4f else 6f
        val cuelloC = 0.37f * b.pecho + 2f
        val hombro = b.m("hombro", 0.325f * b.pecho + 9.5f)
        val nw = cuelloC / 6f + 0.5f
        val ndF = if (v) nw + 7f else nw + 1.5f
        val ndB = 2f
        val bw = (b.pecho + ease) / 4f
        val hx = hombro / 2f
        val drop = (hx - nw) * 0.3f
        val ah = b.pecho / 4f + 0.5f
        val len = b.m("largo", 0.40f * b.alto)
        val arm = Geo.quad(Pt(hx, drop), Pt(hx - 0.08f * bw, ah - 0.12f * (ah - drop)), Pt(bw, ah), 12)
        val neckF: List<Pt> = if (v) listOf(Pt(0f, ndF), Pt(nw, 0f)) else neckRound(nw, ndF)
        val neckB = neckRound(nw, ndB)

        fun body(neck: List<Pt>): List<Pt> {
            val r = ArrayList<Pt>(neck)
            r.add(Pt(hx, drop))
            for (i in 1 until arm.size) r.add(arm[i])
            r.add(Pt(bw, len))
            r.add(Pt(0f, len))
            return r
        }
        out["frente"] = body(neckF)
        out["espalda"] = body(neckB)
        if (manga > 0) {
            val larm = 2f * Geo.length(arm, false)
            val w = b.pecho * 0.32f + 4f
            var lo = 0.5f
            var hi = 40f
            for (k in 0 until 40) {
                val mid = (lo + hi) / 2f
                if (Geo.length(cap(w, mid, 40), false) < larm + 0.5f) lo = mid else hi = mid
            }
            val capH = (lo + hi) / 2f
            val sl0 = if (manga == 1) b.m("mangaC", 0.14f * b.alto) else b.m("mangaL", 0.34f * b.alto)
            val sl = max(sl0, capH + 4f)
            var wf = if (manga == 1) w * 0.92f else 0.10f * b.pecho + 3f
            wf = min(wf, w * 0.92f)
            val pts = ArrayList<Pt>(cap(w, capH, 40))
            pts.add(Pt((w + wf) / 2f, sl))
            pts.add(Pt((w - wf) / 2f, sl))
            out["manga"] = pts
        }
        val neckLen = 2f * (Geo.length(neckF, false) + Geo.length(neckB, false))
        out["cuello"] = rect(0.85f * neckLen, if (b.adulto) 5f else 4f)
    }

    private fun pants(b: Body, short: Boolean, elastic: Boolean, out: LinkedHashMap<String, List<Pt>>) {
        val tiro = b.m("tiro", 0.15f * b.alto)
        val largo = if (short) 0.27f * b.alto else b.m("pantalon", 0.58f * b.alto)
        val q = (b.cadera + 4f) / 4f
        for (back in listOf(false, true)) {
            val hipw = if (back) q + 1f else q - 1f
            val ext = if (back) b.cadera / 13f else b.cadera / 22f
            var wW = (b.cintura + 4f) / 4f + (if (back) 1f else 0f)
            if (elastic) wW = hipw
            val hy = 0.75f * tiro
            val ow = max(0f, hipw - wW)
            val xm = (hipw + ext) / 2f
            val hem = (hipw + ext) * (if (short) 0.97f else 0.78f)
            val pts = ArrayList<Pt>()
            if (back) {
                pts.add(Pt(ow, 0f))
                pts.add(Pt(hipw + 2.5f, -2.5f))
                val yc = tiro * 0.55f
                pts.add(Pt(hipw, yc))
                val cr = Geo.quad(Pt(hipw, yc), Pt(hipw, tiro + 1f), Pt(hipw + ext, tiro + 1f), 10)
                for (i in 1 until cr.size) pts.add(cr[i])
            } else {
                pts.add(Pt(ow, 0f))
                pts.add(Pt(hipw, 0f))
                val yc = tiro * 0.65f
                pts.add(Pt(hipw, yc))
                val cr = Geo.quad(Pt(hipw, yc), Pt(hipw, tiro), Pt(hipw + ext, tiro), 10)
                for (i in 1 until cr.size) pts.add(cr[i])
            }
            pts.add(Pt(xm + hem / 2f, largo))
            pts.add(Pt(xm - hem / 2f, largo))
            pts.add(Pt(0f, hy))
            out[if (back) "pant_tras" else "pant_del"] = pts
        }
        val plen = if (elastic) b.cadera + 4f else b.cintura + 6f
        out["pretina"] = rect(plen, if (elastic) 7f else 8f)
    }

    private fun skirt(b: Body, out: LinkedHashMap<String, List<Pt>>) {
        val hw = (b.cadera + 4f) / 4f
        val hipY = 0.115f * b.alto
        val len = 0.28f * b.alto
        val hemW = hw + 0.08f * len
        val pts = listOf(Pt(0f, 0f), Pt(hw, 0f), Pt(hw, hipY), Pt(hemW, len), Pt(0f, len))
        out["falda_del"] = pts
        out["falda_tras"] = pts
        out["pretina"] = rect(b.cadera + 4f, 7f)
    }

    private fun pocket(b: Body): List<Pt> {
        val w = 0.17f * b.pecho
        return rect(w, w * 1.1f)
    }

    fun geom(typeId: String, b: Body): LinkedHashMap<String, List<Pt>> {
        val out = LinkedHashMap<String, List<Pt>>()
        when (typeId) {
            "polera" -> top(b, false, 1, out)
            "polo_v" -> top(b, true, 1, out)
            "polera_ml" -> top(b, false, 2, out)
            "pijama" -> {
                top(b, true, 1, out)
                out["bolsillo"] = pocket(b)
                pants(b, false, true, out)
            }
            "pantalon" -> pants(b, false, false, out)
            "short" -> pants(b, true, true, out)
            "falda" -> skirt(b, out)
        }
        return out
    }

    fun canGenerate(typeId: String, role: String): Boolean {
        val b = Sizes.get(Sizes.kids[3].label)
        return geom(typeId, b).containsKey(role)
    }

    private fun makePiece(role: String, name: String, qty: Int, fold: Boolean, sizes: List<String>,
                          maps: Map<String, LinkedHashMap<String, List<Pt>>>, baseSize: String): Piece? {
        val p = Piece(name, role, qty, fold, false)
        p.baseSize = baseSize
        for (s in sizes) {
            val g = maps[s]?.get(role) ?: return null
            p.sizes[s] = g
        }
        p.base = p.sizes[baseSize] ?: return null
        return p
    }

    private fun maps(typeId: String, sizes: List<String>): Map<String, LinkedHashMap<String, List<Pt>>> {
        val m = HashMap<String, LinkedHashMap<String, List<Pt>>>()
        for (s in sizes) m[s] = geom(typeId, Sizes.get(s))
        return m
    }

    /** Genera todas las piezas del tipo de prenda para todas las tallas. */
    fun build(typeId: String, sizes: List<String>, baseSize: String): List<Piece> {
        val mp = maps(typeId, sizes)
        val g = mp[baseSize] ?: return emptyList()
        val res = ArrayList<Piece>()
        for (role in g.keys) {
            val meta = Catalog.meta(role) ?: Spec(role, role, 1, false)
            val p = makePiece(role, meta.nombre, meta.qty, meta.fold, sizes, mp, baseSize)
            if (p != null) res.add(p)
        }
        return res
    }

    /** Genera una sola pieza (la que falta) para todas las tallas. */
    fun single(typeId: String, role: String, sizes: List<String>, baseSize: String): Piece? {
        val mp = maps(typeId, sizes)
        val meta = Catalog.meta(role) ?: Spec(role, role, 1, false)
        return makePiece(role, meta.nombre, meta.qty, meta.fold, sizes, mp, baseSize)
    }

    /** Tabla de cotas (a, b, c...) de una pieza: ancho, alto y cada lado recto relevante. */
    fun cotas(pts: List<Pt>): List<Pair<String, Float>> {
        val r = ArrayList<Pair<String, Float>>()
        if (pts.size < 3) return r
        val b = Geo.bounds(pts)
        r.add(Pair("Ancho total", b[2] - b[0]))
        r.add(Pair("Alto total", b[3] - b[1]))
        r.add(Pair("Perímetro", Geo.length(pts, true)))
        r.add(Pair("Área (cm²)", Geo.area(pts)))
        var letter = 'a'
        for (i in pts.indices) {
            val d = Geo.dist(pts[i], pts[(i + 1) % pts.size])
            if (d >= 3f && letter <= 'z') {
                r.add(Pair(letter.toString(), d))
                letter++
            }
        }
        return r
    }
}
