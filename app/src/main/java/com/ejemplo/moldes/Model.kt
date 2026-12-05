package com.ejemplo.moldes

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Medidas de cuerpo en cm. [ex] guarda medidas personalizadas (hombro, largo, etc.). */
data class Body(
    val label: String,
    val alto: Float,
    val pecho: Float,
    val cintura: Float,
    val cadera: Float,
    val adulto: Boolean,
    val ex: Map<String, Float> = emptyMap()
) {
    fun m(k: String, d: Float): Float = ex[k] ?: d
}

object Sizes {
    const val CUSTOM = "Medida"

    val kids = listOf(
        Body("2", 92f, 54f, 52f, 56f, false),
        Body("4", 104f, 58f, 54f, 60f, false),
        Body("6", 116f, 62f, 56f, 66f, false),
        Body("8", 128f, 66f, 58f, 70f, false),
        Body("10", 140f, 70f, 61f, 76f, false),
        Body("12", 152f, 76f, 64f, 82f, false),
        Body("14", 164f, 84f, 68f, 90f, false),
        Body("16", 170f, 88f, 70f, 94f, false)
    )
    val adults = listOf(
        Body("XS", 168f, 82f, 64f, 88f, true),
        Body("S", 170f, 88f, 70f, 94f, true),
        Body("M", 172f, 94f, 76f, 100f, true),
        Body("L", 174f, 100f, 82f, 106f, true),
        Body("XL", 176f, 106f, 88f, 112f, true),
        Body("XXL", 178f, 112f, 94f, 118f, true)
    )
    val all: List<Body> = kids + adults
    val labels: List<String> = all.map { it.label }

    /** Medida personalizada del proyecto actual (formulario de medidas). */
    var custom: Body? = null

    fun get(label: String): Body {
        if (label == CUSTOM) {
            val c = custom
            if (c != null) return c
        }
        for (b in all) if (b.label == label) return b
        return kids[3]
    }
}

class Piece(
    var name: String,
    var role: String,
    var qty: Int = 2,
    var fold: Boolean = false,
    var incluyeMargen: Boolean = false
) {
    var baseSize: String = "8"
    var base: List<Pt> = emptyList()
    val sizes: MutableMap<String, List<Pt>> = mutableMapOf()

    /** Edita la geometría en la talla [label]; las demás tallas se recalculan por reglas. */
    fun setBase(pts: List<Pt>, label: String) {
        base = pts
        baseSize = label
        sizes.clear()
        sizes[label] = pts
    }
}

class PhotoRef(val file: String, val kind: Int, val pieces: List<String>, val time: Long)

class Project(var name: String) {
    var baseSize = "8"
    var garment = ""
    var tela = "jersey"
    var margen = 1f
    val sizeSet = mutableListOf<String>()
    val pieces = mutableListOf<Piece>()
    val photos = mutableListOf<PhotoRef>()

    init {
        sizeSet.addAll(Sizes.kids.map { it.label })
    }

    fun pts(p: Piece, label: String): List<Pt> {
        val c = p.sizes[label]
        if (c != null) return c
        val r = if (label == p.baseSize) p.base else Grading.auto(p, Sizes.get(p.baseSize), Sizes.get(label))
        p.sizes[label] = r
        return r
    }
}

object Store {
    private fun arr(p: List<Pt>): JSONArray {
        val a = JSONArray()
        for (q in p) {
            a.put(q.x.toDouble())
            a.put(q.y.toDouble())
        }
        return a
    }

    private fun pts(a: JSONArray): List<Pt> {
        val r = ArrayList<Pt>()
        var i = 0
        while (i + 1 < a.length()) {
            r.add(Pt(a.getDouble(i).toFloat(), a.getDouble(i + 1).toFloat()))
            i += 2
        }
        return r
    }

    fun toJson(pr: Project): String {
        val o = JSONObject()
        o.put("name", pr.name)
        o.put("baseSize", pr.baseSize)
        o.put("garment", pr.garment)
        o.put("tela", pr.tela)
        o.put("margen", pr.margen.toDouble())
        val ss = JSONArray()
        for (s in pr.sizeSet) ss.put(s)
        o.put("sizeSet", ss)
        val c = Sizes.custom
        if (c != null) {
            val co = JSONObject()
            co.put("alto", c.alto.toDouble())
            co.put("pecho", c.pecho.toDouble())
            co.put("cintura", c.cintura.toDouble())
            co.put("cadera", c.cadera.toDouble())
            val ex = JSONObject()
            for ((k, v) in c.ex) ex.put(k, v.toDouble())
            co.put("ex", ex)
            o.put("custom", co)
        }
        val pa = JSONArray()
        for (p in pr.pieces) {
            val po = JSONObject()
            po.put("name", p.name)
            po.put("role", p.role)
            po.put("qty", p.qty)
            po.put("fold", p.fold)
            po.put("inc", p.incluyeMargen)
            po.put("baseSize", p.baseSize)
            po.put("base", arr(p.base))
            val so = JSONObject()
            for ((k, v) in p.sizes) so.put(k, arr(v))
            po.put("sizes", so)
            pa.put(po)
        }
        o.put("pieces", pa)
        val ph = JSONArray()
        for (f in pr.photos) {
            val fo = JSONObject()
            fo.put("file", f.file)
            fo.put("kind", f.kind)
            fo.put("time", f.time)
            val names = JSONArray()
            for (n in f.pieces) names.put(n)
            fo.put("pieces", names)
            ph.put(fo)
        }
        o.put("photos", ph)
        return o.toString()
    }

    fun fromJson(s: String): Project {
        val o = JSONObject(s)
        val pr = Project(o.optString("name", "Proyecto"))
        pr.baseSize = o.optString("baseSize", "8")
        pr.garment = o.optString("garment", "")
        pr.tela = o.optString("tela", "jersey")
        pr.margen = o.optDouble("margen", 1.0).toFloat()
        val ss = o.optJSONArray("sizeSet")
        if (ss != null && ss.length() > 0) {
            pr.sizeSet.clear()
            for (i in 0 until ss.length()) pr.sizeSet.add(ss.getString(i))
        }
        val co = o.optJSONObject("custom")
        if (co != null) {
            val ex = HashMap<String, Float>()
            val eo = co.optJSONObject("ex")
            if (eo != null) {
                val it = eo.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    ex[k] = eo.getDouble(k).toFloat()
                }
            }
            val alto = co.optDouble("alto", 128.0).toFloat()
            Sizes.custom = Body(Sizes.CUSTOM, alto, co.optDouble("pecho", 66.0).toFloat(),
                co.optDouble("cintura", 58.0).toFloat(), co.optDouble("cadera", 70.0).toFloat(), alto >= 150f, ex)
        } else {
            Sizes.custom = null
        }
        val pa = o.optJSONArray("pieces")
        if (pa != null) {
            for (i in 0 until pa.length()) {
                val po = pa.getJSONObject(i)
                val p = Piece(po.optString("name", "Pieza"), po.optString("role", ""), po.optInt("qty", 2),
                    po.optBoolean("fold", false), po.optBoolean("inc", false))
                p.baseSize = po.optString("baseSize", pr.baseSize)
                p.base = pts(po.getJSONArray("base"))
                val so = po.optJSONObject("sizes")
                if (so != null) {
                    val it = so.keys()
                    while (it.hasNext()) {
                        val k = it.next()
                        p.sizes[k] = pts(so.getJSONArray(k))
                    }
                }
                pr.pieces.add(p)
            }
        }
        val ph = o.optJSONArray("photos")
        if (ph != null) {
            for (i in 0 until ph.length()) {
                val fo = ph.getJSONObject(i)
                val names = ArrayList<String>()
                val na = fo.optJSONArray("pieces")
                if (na != null) for (j in 0 until na.length()) names.add(na.getString(j))
                pr.photos.add(PhotoRef(fo.optString("file"), fo.optInt("kind"), names, fo.optLong("time")))
            }
        }
        return pr
    }

    fun safe(name: String): String = name.replace(Regex("[^A-Za-z0-9_-]"), "_")

    fun file(ctx: Context, name: String): File = File(ctx.filesDir, "proj_" + safe(name) + ".json")

    fun save(ctx: Context, pr: Project) {
        file(ctx, pr.name).writeText(toJson(pr))
        ctx.getSharedPreferences("moldes", Context.MODE_PRIVATE).edit().putString("last", pr.name).apply()
    }

    fun load(ctx: Context, name: String): Project? {
        return try {
            val f = file(ctx, name)
            if (f.exists()) fromJson(f.readText()) else null
        } catch (e: Exception) {
            null
        }
    }

    fun last(ctx: Context): Project? {
        val n = ctx.getSharedPreferences("moldes", Context.MODE_PRIVATE).getString("last", null) ?: return null
        return load(ctx, n)
    }

    fun names(ctx: Context): List<String> {
        val r = ArrayList<String>()
        val fs = ctx.filesDir.listFiles() ?: return r
        for (f in fs) {
            if (f.name.startsWith("proj_") && f.name.endsWith(".json")) {
                try {
                    r.add(JSONObject(f.readText()).optString("name", f.name))
                } catch (e: Exception) {
                }
            }
        }
        r.sort()
        return r
    }

    fun delete(ctx: Context, name: String) {
        file(ctx, name).delete()
    }
}
