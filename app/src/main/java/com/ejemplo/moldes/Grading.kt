package com.ejemplo.moldes

import kotlin.math.sqrt

/** Escalado automático de piezas importadas: reglas por rol, proporcionales a las tablas de medidas. */
object Grading {
    fun auto(p: Piece, base: Body, t: Body): List<Pt> {
        val pts = p.base
        if (pts.isEmpty()) return pts
        val rp = t.pecho / base.pecho
        val rc = t.cadera / base.cadera
        val ra = t.alto / base.alto
        val b = Geo.bounds(pts)
        val w = b[2] - b[0]
        val h = b[3] - b[1]
        var sx = rp
        var sy = ra
        when (p.role) {
            "pant_del", "pant_tras", "falda_del", "falda_tras" -> {
                sx = rc
                sy = ra
            }
            "pretina" -> {
                if (w >= h) { sx = rc; sy = 1f } else { sx = 1f; sy = rc }
            }
            "cuello", "puno", "faja", "pie_cuello", "cuello_camisa" -> {
                if (w >= h) { sx = rp; sy = 1f } else { sx = 1f; sy = rp }
            }
            "puno_pierna" -> {
                if (w >= h) { sx = rc; sy = 1f } else { sx = 1f; sy = rc }
            }
            "tapeta" -> {
                sx = 1f
                sy = ra
            }
            "capucha", "canguro" -> {
                sx = rp
                sy = rp
            }
            "bolsillo", "bolsillo_nat", "bolsillo_cargo", "tapa_cargo" -> {
                val g = 1f + (rp - 1f) * 0.6f
                sx = g
                sy = g
            }
        }
        val ahBase = base.pecho / 4f + 0.5f
        val ahT = t.pecho / 4f + 0.5f
        val body = p.role == "frente" || p.role == "espalda"
        val piecewise = body && h > ahBase * 1.1f
        val sAh = ahT / ahBase
        val rest = if (piecewise) (h * sy - ahT) / (h - ahBase) else sy
        val out = ArrayList<Pt>()
        for (q in pts) {
            val nx = b[0] + (q.x - b[0]) * sx
            val yy = q.y - b[1]
            val ny = if (piecewise) {
                if (yy <= ahBase) b[1] + yy * sAh else b[1] + ahT + (yy - ahBase) * rest
            } else {
                b[1] + yy * sy
            }
            out.add(Pt(nx, ny))
        }
        return out
    }

    fun g(a: Float, b: Float): Float = sqrt(a * b)
}
