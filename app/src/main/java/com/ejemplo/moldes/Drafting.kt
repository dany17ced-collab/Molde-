package com.ejemplo.moldes

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Tela: define holgura, margen de costura y encogimiento del patrón. */
class Tela(
    val id: String, val nombre: String, val punto: Boolean,
    val easeTop: Float, val easePants: Float, val margen: Float, val encoge: Float, val nota: String
)

object Telas {
    val all = listOf(
        Tela("jersey", "Jersey (punto)", true, 6f, 6f, 1f, 3f, "Punto liviano: overlock; puños y cuellos en rib."),
        Tela("pima", "Algodón pima (punto)", true, 6f, 6f, 1f, 3f, "Punto fino de mucha caída; poca holgura."),
        Tela("french_terry", "French Terry (punto)", true, 10f, 8f, 1f, 4f, "Rizo por dentro: más holgura; puños y fajas en rib."),
        Tela("waffle", "Waffle (punto)", true, 10f, 8f, 1f, 4f, "Relieve en cuadros; encoge: prelava antes de cortar."),
        Tela("franela", "Franela (tejido plano)", false, 14f, 10f, 1.5f, 3f, "No estira: más holgura y margen de 1.5 cm."),
        Tela("lino", "Lino (tejido plano)", false, 16f, 12f, 1.5f, 4f, "Se arruga y encoge: prelava; margen 1.5 cm y basta amplia.")
    )

    fun get(id: String): Tela {
        for (t in all) if (t.id == id) return t
        return all[0]
    }
}

/** Trazo paramétrico por medidas y tela. */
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
    private fun cuffW(b: Body): Float = if (b.adulto) 14f else 10f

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

    private class TB(
        val frente: List<Pt>, val espalda: List<Pt>, val manga: List<Pt>?,
        val neckF: List<Pt>, val neckB: List<Pt>,
        val wf: Float, val bw: Float, val len: Float, val cuelloC: Float
    )

    /** manga: 0 sin, 1 corta, 2 larga. wristMode 1 = puño abotonado (camisa). */
    private fun topBase(b: Body, t: Tela, v: Boolean, manga: Int, wristMode: Int, lenAdj: Float, backExtra: Float): TB {
        val k = if (b.adulto) 1f else 0.67f
        val ease = t.easeTop * k
        val cuelloC = 0.37f * b.pecho + 2f
        val hombro = b.m("hombro", 0.325f * b.pecho + 9.5f)
        val nw = cuelloC / 6f + 0.5f
        val ndF = if (v) nw + 7f else nw + 1.5f
        val ndB = 2f
        val bw = (b.pecho + ease) / 4f
        val hx = hombro / 2f
        val drop = (hx - nw) * 0.3f
        val ah = b.pecho / 4f + 0.5f
        val len = b.m("largo", 0.40f * b.alto) + lenAdj
        val arm = Geo.quad(Pt(hx, drop), Pt(hx - 0.08f * bw, ah - 0.12f * (ah - drop)), Pt(bw, ah), 12)
        val neckF: List<Pt> = if (v) listOf(Pt(0f, ndF), Pt(nw, 0f)) else neckRound(nw, ndF)
        val neckB = neckRound(nw, ndB)

        fun body(neck: List<Pt>, l: Float): List<Pt> {
            val r = ArrayList<Pt>(neck)
            r.add(Pt(hx, drop))
            for (i in 1 until arm.size) r.add(arm[i])
            r.add(Pt(bw, l))
            r.add(Pt(0f, l))
            return r
        }

        var sleeve: List<Pt>? = null
        var wf = 0f
        if (manga > 0) {
            val larm = 2f * Geo.length(arm, false)
            val w = b.pecho * 0.32f + 4f + (t.easeTop - 6f) * k * 0.25f
            var lo = 0.5f
            var hi = 40f
            for (i in 0 until 40) {
                val mid = (lo + hi) / 2f
                if (Geo.length(cap(w, mid, 40), false) < larm + 0.5f) lo = mid else hi = mid
            }
            val capH = (lo + hi) / 2f
            val sl0 = if (manga == 1) b.m("mangaC", 0.14f * b.alto) else b.m("mangaL", 0.34f * b.alto)
            val sl = max(sl0, capH + 4f)
            wf = if (manga == 1) w * 0.92f else if (wristMode == 1) 0.12f * b.pecho + 6f else 0.10f * b.pecho + 3f
            wf = min(wf, w * 0.92f)
            val pts = ArrayList<Pt>(cap(w, capH, 40))
            pts.add(Pt((w + wf) / 2f, sl))
            pts.add(Pt((w - wf) / 2f, sl))
            sleeve = pts
        }
        return TB(body(neckF, len), body(neckB, len + backExtra), sleeve, neckF, neckB, wf, bw, len, cuelloC)
    }

    private fun polo(b: Body, t: Tela, v: Boolean, manga: Int, out: LinkedHashMap<String, List<Pt>>) {
        val tb = topBase(b, t, v, manga, 0, 0f, 0f)
        out["frente"] = tb.frente
        out["espalda"] = tb.espalda
        val m = tb.manga
        if (m != null) out["manga"] = m
        val neckLen = 2f * (Geo.length(tb.neckF, false) + Geo.length(tb.neckB, false))
        out["cuello"] = rect(0.85f * neckLen, if (b.adulto) 5f else 4f)
        if (manga == 2) out["puno"] = rect(0.85f * 2f * tb.wf, cuffW(b))
    }

    private fun hood(w: Float, h: Float): List<Pt> {
        val r = ArrayList<Pt>()
        r.add(Pt(0f, h))
        r.add(Pt(0f, 0.22f * h))
        val c1 = Geo.quad(Pt(0f, 0.22f * h), Pt(0f, 0f), Pt(0.55f * w, 0f), 10)
        for (i in 1 until c1.size) r.add(c1[i])
        val c2 = Geo.quad(Pt(0.55f * w, 0f), Pt(w, 0f), Pt(w, 0.6f * h), 10)
        for (i in 1 until c2.size) r.add(c2[i])
        r.add(Pt(w, h))
        return r
    }

    /** Polera (zip=false) o casaca (zip=true) con capucha y bolsillo canguro. */
    private fun hoodie(b: Body, t: Tela, zip: Boolean, out: LinkedHashMap<String, List<Pt>>) {
        val fajaFin = if (b.adulto) 6f else 4.5f
        val tb = topBase(b, t, false, 2, 0, -fajaFin, 0f)
        out["frente"] = tb.frente
        out["espalda"] = tb.espalda
        val m = tb.manga
        if (m != null) out["manga"] = m
        val neckLen = 2f * (Geo.length(tb.neckF, false) + Geo.length(tb.neckB, false))
        out["capucha"] = hood(neckLen / 2f * 1.25f, tb.cuelloC * 0.98f)
        val pw = 0.40f * b.pecho
        val ph = pw * 0.55f
        if (zip) {
            val hw = pw / 2f
            out["canguro"] = listOf(Pt(0.1f * hw, 0f), Pt(hw, 0f), Pt(hw, ph), Pt(0f, ph))
        } else {
            out["canguro"] = listOf(Pt(0.1f * pw, 0f), Pt(0.9f * pw, 0f), Pt(pw, ph), Pt(0f, ph))
        }
        out["puno"] = rect(0.85f * 2f * tb.wf, cuffW(b))
        out["faja"] = rect(0.85f * 4f * tb.bw, cuffW(b) * 0.85f)
    }

    private fun shirt(b: Body, t: Tela, long: Boolean, out: LinkedHashMap<String, List<Pt>>) {
        val tb = topBase(b, t, false, if (long) 2 else 1, if (long) 1 else 0, 0f, 4f)
        out["frente"] = tb.frente.map { if (it.x == 0f) Pt(-2f, it.y) else it }
        out["espalda"] = tb.espalda
        val m = tb.manga
        if (m != null) out["manga"] = m
        if (long) out["puno"] = rect(0.19f * b.pecho + 4f, if (b.adulto) 7f else 6f)
        val cc = tb.cuelloC
        out["cuello_camisa"] = listOf(Pt(0f, 0f), Pt(cc, 0f), Pt(cc - 1.5f, 6f), Pt(1.5f, 6f))
        out["pie_cuello"] = rect(cc + 3f, 3.5f)
        out["tapeta"] = rect(6f, tb.len)
        out["bolsillo"] = pocket(b)
    }

    private fun natPocket(b: Body): List<Pt> {
        val w = 0.19f * b.cadera
        val h = 0.16f * b.alto
        return listOf(Pt(0f, 0f), Pt(w, 0f), Pt(w, 0.75f * h), Pt(0.6f * w, h), Pt(0f, h))
    }

    private fun pants(b: Body, t: Tela, short: Boolean, elastic: Boolean, jogger: Boolean, hemExtra: Float,
                      out: LinkedHashMap<String, List<Pt>>) {
        val k = if (b.adulto) 1f else 0.67f
        val ease = t.easePants * k
        val tiro = b.m("tiro", 0.15f * b.alto)
        var largo = if (short) 0.27f * b.alto else b.m("pantalon", 0.58f * b.alto)
        if (jogger) largo -= if (b.adulto) 7f else 5f
        largo += hemExtra
        val q = (b.cadera + ease) / 4f
        var hemW = 0f
        for (back in listOf(false, true)) {
            val hipw = if (back) q + 1f else q - 1f
            val ext = if (back) b.cadera / 13f else b.cadera / 22f
            var wW = (b.cintura + 4f) / 4f + (if (back) 1f else 0f)
            if (elastic) wW = hipw
            val hy = 0.75f * tiro
            val ow = max(0f, hipw - wW)
            val xm = (hipw + ext) / 2f
            val hem = (hipw + ext) * (if (short) 0.97f else if (jogger) 0.46f else 0.78f)
            hemW = hem
            val pts = ArrayList<Pt>()
            if (back) {
                val rise = (if (b.adulto) 2.5f else 1.5f) * (if (elastic) 0.6f else 1f)
                pts.add(Pt(ow, 0f))
                pts.add(Pt(hipw + rise, -rise))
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
        val plen = if (elastic) b.cadera + ease else b.cintura + 6f
        out["pretina"] = rect(plen, if (elastic) 7f else 8f)
        if (jogger) out["puno_pierna"] = rect(0.85f * 2f * hemW, cuffW(b))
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

    private fun cargo(b: Body, out: LinkedHashMap<String, List<Pt>>) {
        val w = 0.19f * b.cadera
        val h = 0.145f * b.alto
        out["bolsillo_cargo"] = rect(w, h)
        out["tapa_cargo"] = listOf(Pt(0f, 0f), Pt(w, 0f), Pt(w, 5f), Pt(w / 2f, 7f), Pt(0f, 5f))
    }

    fun geom(typeId: String, b: Body, t: Tela = Telas.all[0]): LinkedHashMap<String, List<Pt>> {
        val out = LinkedHashMap<String, List<Pt>>()
        when (typeId) {
            "polera" -> polo(b, t, false, 1, out)
            "polo_v" -> polo(b, t, true, 1, out)
            "polera_ml" -> polo(b, t, false, 2, out)
            "canguro" -> hoodie(b, t, false, out)
            "casaca" -> hoodie(b, t, true, out)
            "camisa" -> shirt(b, t, true, out)
            "camisa_mc" -> shirt(b, t, false, out)
            "pijama" -> {
                polo(b, t, true, 1, out)
                out["bolsillo"] = pocket(b)
                pants(b, t, false, true, false, 0f, out)
            }
            "buzo" -> {
                polo(b, t, false, 2, out)
                pants(b, t, false, true, true, 0f, out)
                out["bolsillo_nat"] = natPocket(b)
            }
            "pantalon" -> {
                pants(b, t, false, false, false, 2f, out)
                out["bolsillo_nat"] = natPocket(b)
            }
            "pantalon_puno" -> {
                pants(b, t, false, true, true, 0f, out)
                out["bolsillo_nat"] = natPocket(b)
            }
            "pantalon_cargo" -> {
                pants(b, t, false, false, false, 2f, out)
                out["bolsillo_nat"] = natPocket(b)
                cargo(b, out)
            }
            "short" -> {
                pants(b, t, true, true, false, 1f, out)
                out["bolsillo_nat"] = natPocket(b)
            }
            "falda" -> skirt(b, out)
        }
        val f = 1f + t.encoge / 100f
        for (key in out.keys.toList()) {
            val src = out[key]
            if (src != null) out[key] = src.map { Pt(it.x * f, it.y * f) }
        }
        return out
    }

    fun canGenerate(typeId: String, role: String): Boolean {
        return geom(typeId, Sizes.get(Sizes.kids[3].label)).containsKey(role)
    }

    private fun specOf(typeId: String, role: String): Spec {
        val t = Catalog.get(typeId)
        if (t != null) for (s in t.specs) if (s.role == role) return s
        return Catalog.meta(role) ?: Spec(role, role, 1, false)
    }

    private fun makePiece(typeId: String, role: String, sizes: List<String>,
                          mp: Map<String, LinkedHashMap<String, List<Pt>>>, baseSize: String): Piece? {
        val meta = specOf(typeId, role)
        val p = Piece(meta.nombre, role, meta.qty, meta.fold, false)
        p.baseSize = baseSize
        for (s in sizes) {
            val g = mp[s]?.get(role) ?: return null
            p.sizes[s] = g
        }
        p.base = p.sizes[baseSize] ?: return null
        return p
    }

    private fun maps(typeId: String, sizes: List<String>, t: Tela): Map<String, LinkedHashMap<String, List<Pt>>> {
        val m = HashMap<String, LinkedHashMap<String, List<Pt>>>()
        for (s in sizes) m[s] = geom(typeId, Sizes.get(s), t)
        return m
    }

    /** Genera todas las piezas del tipo de prenda para todas las tallas. */
    fun build(typeId: String, sizes: List<String>, baseSize: String, tela: Tela = Telas.all[0]): List<Piece> {
        val mp = maps(typeId, sizes, tela)
        val g = mp[baseSize] ?: return emptyList()
        val res = ArrayList<Piece>()
        for (role in g.keys) {
            val p = makePiece(typeId, role, sizes, mp, baseSize)
            if (p != null) res.add(p)
        }
        return res
    }

    /** Genera una sola pieza (la que falta) para todas las tallas. */
    fun single(typeId: String, role: String, sizes: List<String>, baseSize: String, tela: Tela = Telas.all[0]): Piece? {
        return makePiece(typeId, role, sizes, maps(typeId, sizes, tela), baseSize)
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
