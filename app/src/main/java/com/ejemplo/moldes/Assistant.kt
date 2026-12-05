package com.ejemplo.moldes

import android.graphics.Rect
import kotlin.math.max
import kotlin.math.min

data class Spec(val role: String, val nombre: String, val qty: Int, val fold: Boolean, val req: Boolean = true)
data class GType(val id: String, val nombre: String, val specs: List<Spec>, val generable: Boolean)
class Guess(val typeId: String?, val conf: Int, val why: String)

object Catalog {
    private val polo = listOf(
        Spec("frente", "Delantero", 1, true), Spec("espalda", "Espalda", 1, true),
        Spec("manga", "Manga", 2, false), Spec("cuello", "Cuello (rib)", 1, false)
    )
    private val poloMl = polo + Spec("puno", "Puño (rib)", 2, false, false)
    private val canguro = listOf(
        Spec("frente", "Delantero", 1, true), Spec("espalda", "Espalda", 1, true),
        Spec("manga", "Manga", 2, false), Spec("capucha", "Capucha", 2, false),
        Spec("canguro", "Bolsillo canguro", 1, false), Spec("puno", "Puño (rib)", 2, false),
        Spec("faja", "Faja (rib)", 1, false)
    )
    private val casaca = listOf(
        Spec("frente", "Delantero (con cierre)", 2, false), Spec("espalda", "Espalda", 1, true),
        Spec("manga", "Manga", 2, false), Spec("capucha", "Capucha", 2, false),
        Spec("canguro", "Bolsillo canguro (mitad)", 2, false), Spec("puno", "Puño (rib)", 2, false),
        Spec("faja", "Faja (rib)", 1, false)
    )
    private val camisaMc = listOf(
        Spec("frente", "Delantero", 2, false), Spec("espalda", "Espalda", 1, true),
        Spec("manga", "Manga", 2, false), Spec("cuello_camisa", "Cuello (tapa)", 2, false),
        Spec("pie_cuello", "Pie de cuello", 2, false), Spec("tapeta", "Tapeta", 2, false),
        Spec("bolsillo", "Bolsillo", 1, false, false)
    )
    private val camisa = camisaMc + Spec("puno", "Puño", 2, false)
    private val pantsBase = listOf(
        Spec("pant_del", "Pantalón delantero", 2, false), Spec("pant_tras", "Pantalón trasero", 2, false),
        Spec("pretina", "Pretina", 1, false), Spec("bolsillo_nat", "Bolsillo natural (bolsa)", 4, false, false)
    )
    private val jogger = pantsBase + Spec("puno_pierna", "Puño de tobillo (rib)", 2, false)
    private val cargoSpecs = pantsBase + listOf(
        Spec("bolsillo_cargo", "Bolsillo cargo", 2, false), Spec("tapa_cargo", "Tapa de bolsillo cargo", 2, false)
    )

    val types = listOf(
        GType("polera", "Polo / polera manga corta (jersey, pima)", polo, true),
        GType("polo_v", "Polo cuello V", polo, true),
        GType("polera_ml", "Polo / polera manga larga", poloMl, true),
        GType("canguro", "Polera con canguro y capucha", canguro, true),
        GType("casaca", "Casaca con canguro y cierre", casaca, true),
        GType("camisa", "Camisa manga larga", camisa, true),
        GType("camisa_mc", "Camisa manga corta", camisaMc, true),
        GType("pantalon", "Pantalón con basta y bolsillos naturales", pantsBase, true),
        GType("pantalon_puno", "Pantalón jogger con puño", jogger, true),
        GType("pantalon_cargo", "Pantalón cargo", cargoSpecs, true),
        GType("short", "Short (pima, jersey, french terry)", pantsBase, true),
        GType("buzo", "Buzo (polera manga larga + jogger)", poloMl + jogger.filter { it.role != "bolsillo_nat" } +
            Spec("bolsillo_nat", "Bolsillo natural (bolsa)", 4, false, false), true),
        GType("pijama", "Pijama (polo V + pantalón)", polo + Spec("bolsillo", "Bolsillo", 2, false, false) + pantsBase, true),
        GType("falda", "Falda A", listOf(
            Spec("falda_del", "Falda delantera", 1, true), Spec("falda_tras", "Falda trasera", 1, true),
            Spec("pretina", "Pretina", 1, false)), true),
        GType("vestido", "Vestido (solo guía de piezas)", listOf(
            Spec("frente", "Corpiño delantero", 1, true), Spec("espalda", "Corpiño espalda", 1, true),
            Spec("falda_del", "Falda delantera", 1, true), Spec("falda_tras", "Falda trasera", 1, true),
            Spec("manga", "Manga", 2, false, false)), false)
    )

    fun get(id: String): GType? {
        for (t in types) if (t.id == id) return t
        return null
    }

    fun meta(role: String): Spec? {
        for (t in types) for (s in t.specs) if (s.role == role) return s
        return null
    }

    val keywords = listOf(
        "pie de cuello" to "pie_cuello", "piecuello" to "pie_cuello",
        "canguro" to "canguro", "cargo" to "bolsillo_cargo", "tapa" to "tapa_cargo", "tapeta" to "tapeta",
        "capucha" to "capucha", "hood" to "capucha", "faja" to "faja",
        "delant" to "frente", "frente" to "frente", "front" to "frente",
        "espald" to "espalda", "costas" to "espalda", "trasero" to "espalda", "back" to "espalda",
        "manga" to "manga", "sleeve" to "manga", "cuello" to "cuello", "collar" to "cuello", "rib" to "cuello",
        "bolsill" to "bolsillo", "pocket" to "bolsillo", "bolso" to "bolsillo",
        "pretina" to "pretina", "cintur" to "pretina",
        "puño" to "puno", "puno" to "puno"
    )
}

object Assistant {

    fun roleFromText(t: String): String? {
        val s = t.lowercase()
        for ((k, v) in Catalog.keywords) if (s.contains(k)) return v
        return null
    }

    /** Une el texto OCR que cae dentro de la caja (px) de cada pieza. */
    fun textInside(texts: List<Pair<String, Rect>>, box: FloatArray): String {
        val sb = StringBuilder()
        for ((s, r) in texts) {
            val cx = r.centerX().toFloat()
            val cy = r.centerY().toFloat()
            if (cx >= box[0] && cx <= box[2] && cy >= box[1] && cy <= box[3]) {
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(s)
            }
        }
        return sb.toString()
    }

    private fun symmetric(p: List<Pt>): Boolean {
        val b = Geo.bounds(p)
        val w = b[2] - b[0]
        val h = b[3] - b[1]
        if (w < 1f || h < 1f) return false
        val c = (b[0] + b[2]) / 2f
        var diff = 0f
        var n = 0
        for (k in 1..9) {
            val y = b[1] + h * k / 10f
            val sp = Geo.rowSpan(p, y) ?: continue
            diff += Math.abs((c - sp[0]) - (sp[1] - c))
            n++
        }
        return n > 0 && diff / n / w < 0.1f
    }

    fun shapeRole(pts: List<Pt>, maxArea: Float, base: Body, used: Set<String>): String {
        val b = Geo.bounds(pts)
        val w = b[2] - b[0]
        val h = b[3] - b[1]
        if (w < 1f || h < 1f) return "bolsillo"
        val a = Geo.area(pts)
        val rect = a / (w * h)
        val longS = max(w, h)
        val shortS = min(w, h)
        val asp = longS / shortS
        if (rect > 0.9f && asp > 3.5f) return if (longS > 0.7f * base.cadera) "pretina" else "cuello"
        if (rect > 0.88f && a < 0.12f * maxArea) return "bolsillo"
        if (h / w > 2.1f && h > 0.3f * base.alto) return if (!used.contains("pant_del")) "pant_del" else "pant_tras"
        if (a < 0.7f * maxArea && a > 0.15f * maxArea && symmetric(pts)) return "manga"
        return if (!used.contains("frente")) "frente" else "espalda"
    }

    /** Asigna rol a las piezas sin rol (por forma) y devuelve la mejor hipótesis de prenda. */
    fun guess(project: Project): Guess {
        val ps = project.pieces
        if (ps.isEmpty()) return Guess(null, 0, "Todavía no hay piezas.")
        val base = Sizes.get(project.baseSize)
        val roles = HashSet<String>()
        for (p in ps) if (p.role.isNotEmpty()) roles.add(p.role)
        val pants = roles.any { it.startsWith("pant") }
        val top = roles.contains("frente") || roles.contains("espalda") || roles.contains("manga")
        val skirt = roles.any { it.startsWith("falda") }
        var maxH = 0f
        var sleeveH = 0f
        for (p in ps) {
            val bb = Geo.bounds(p.base)
            val hh = bb[3] - bb[1]
            if (p.role.startsWith("pant")) maxH = max(maxH, hh)
            if (p.role == "manga") sleeveH = max(sleeveH, hh)
        }
        val hood = roles.contains("capucha")
        val shirt = roles.contains("tapeta") || roles.contains("pie_cuello") || roles.contains("cuello_camisa")
        val cuffLeg = roles.contains("puno_pierna")
        val cargo = roles.contains("bolsillo_cargo")
        val id: String? = when {
            shirt -> if (sleeveH > 0.22f * base.alto) "camisa" else "camisa_mc"
            hood -> {
                var two = false
                for (p in ps) if (p.role == "frente" && p.qty >= 2) two = true
                if (two) "casaca" else "canguro"
            }
            pants && top -> if (cuffLeg) "buzo" else "pijama"
            pants -> if (cargo) "pantalon_cargo" else if (cuffLeg) "pantalon_puno" else if (maxH < 0.4f * base.alto) "short" else "pantalon"
            skirt -> "falda"
            top -> if (sleeveH > 0.22f * base.alto) "polera_ml" else "polera"
            else -> null
        }
        if (id == null) return Guess(null, 0, "No pude reconocer la prenda con estas piezas.")
        val t = Catalog.get(id)!!
        var req = 0
        var ok = 0
        for (s in t.specs) if (s.req) {
            req++
            if (roles.contains(s.role)) ok++
        }
        val conf = if (req == 0) 50 else 40 + 60 * ok / req
        return Guess(id, conf, "Por las piezas detectadas parece: " + t.nombre)
    }

    /** Roles por forma + ajuste de roles según prenda. Modifica las piezas. */
    fun assignRoles(project: Project) {
        val ps = project.pieces
        if (ps.isEmpty()) return
        val base = Sizes.get(project.baseSize)
        val used = HashSet<String>()
        for (p in ps) if (p.role.isNotEmpty()) used.add(p.role)
        var maxArea = 0f
        for (p in ps) maxArea = max(maxArea, Geo.area(p.base))
        val order = ps.sortedByDescending { Geo.area(it.base) }
        for (p in order) {
            if (p.role.isEmpty()) {
                val r = shapeRole(p.base, maxArea, base, used)
                p.role = r
                used.add(r)
                val m = Catalog.meta(r)
                if (m != null) {
                    p.name = m.nombre
                    p.qty = m.qty
                    p.fold = m.fold && p.fold
                }
            }
        }
        val g = guess(project)
        val id = g.typeId
        if (id == "pantalon" || id == "short" || id == "pantalon_puno" || id == "pantalon_cargo") {
            for (p in ps) {
                if (p.role == "frente") p.role = "pant_del"
                if (p.role == "espalda") p.role = "pant_tras"
            }
        }
        if (id == "falda") {
            for (p in ps) {
                if (p.role == "frente") p.role = "falda_del"
                if (p.role == "espalda") p.role = "falda_tras"
            }
        }
    }

    fun missing(typeId: String, project: Project): List<Spec> {
        val t = Catalog.get(typeId) ?: return emptyList()
        val have = HashSet<String>()
        for (p in project.pieces) have.add(p.role)
        val r = ArrayList<Spec>()
        for (s in t.specs) if (!have.contains(s.role)) r.add(s)
        return r
    }

    /** Clasifica la silueta de una prenda extendida (polígono en cm). */
    fun classifySilhouette(poly: List<Pt>, body: Body): String {
        val b = Geo.bounds(poly)
        val w = b[2] - b[0]
        val h = b[3] - b[1]
        if (w < 1f || h < 1f) return "polera"
        if (Geo.runsAt(poly, b[1] + h * 0.92f) >= 2) return if (h < 0.4f * body.alto) "short" else "pantalon"
        fun wid(f: Float): Float {
            val sp = Geo.rowSpan(poly, b[1] + h * f) ?: return 0f
            return sp[1] - sp[0]
        }
        val wTop = wid(0.15f)
        val wMid = wid(0.6f)
        val wBot = wid(0.92f)
        if (wTop > wMid * 1.15f) return "polera"
        if (wBot > wTop * 1.1f && h / w < 1.6f) return "falda"
        return "polera"
    }
}
