package com.ejemplo.moldes

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlin.math.max
import kotlin.math.min

/** Foto -> contornos de piezas, 100% en el teléfono (sin internet). */
object Vision {

    fun decode(cr: ContentResolver, uri: Uri, maxDim: Int): Bitmap? {
        try {
            val o = BitmapFactory.Options()
            o.inJustDecodeBounds = true
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var s = 1
            while (max(o.outWidth, o.outHeight) / s > maxDim * 2) s *= 2
            val o2 = BitmapFactory.Options()
            o2.inSampleSize = s
            val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) } ?: return null
            var rot = 0
            try {
                cr.openInputStream(uri)?.use {
                    val ex = ExifInterface(it)
                    when (ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                        6 -> rot = 90
                        3 -> rot = 180
                        8 -> rot = 270
                    }
                }
            } catch (e: Exception) {
            }
            val k = maxDim.toFloat() / max(bmp.width, bmp.height)
            val m = Matrix()
            if (k < 1f) m.postScale(k, k)
            if (rot != 0) m.postRotate(rot.toFloat())
            return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        } catch (e: Throwable) {
            return null
        }
    }

    private fun otsu(g: IntArray): Int {
        val hist = IntArray(256)
        for (v in g) hist[v]++
        val total = g.size
        var sum = 0L
        for (i in 0 until 256) sum += i.toLong() * hist[i]
        var sumB = 0L
        var wB = 0
        var best = 0.0
        var thr = 127
        for (t in 0 until 256) {
            wB += hist[t]
            if (wB == 0) continue
            val wF = total - wB
            if (wF == 0) break
            sumB += t.toLong() * hist[t]
            val mB = sumB.toDouble() / wB
            val mF = (sum - sumB).toDouble() / wF
            val between = wB.toDouble() * wF.toDouble() * (mB - mF) * (mB - mF)
            if (between > best) {
                best = between
                thr = t
            }
        }
        return thr
    }

    private fun dilate(src: BooleanArray, w: Int, h: Int, r: Int): BooleanArray {
        if (r <= 0) return src
        val tmp = BooleanArray(w * h)
        val out = BooleanArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var v = false
                var k = -r
                while (k <= r) {
                    val xx = x + k
                    if (xx in 0 until w && src[y * w + xx]) {
                        v = true
                        break
                    }
                    k++
                }
                tmp[y * w + x] = v
            }
        }
        for (y in 0 until h) {
            for (x in 0 until w) {
                var v = false
                var k = -r
                while (k <= r) {
                    val yy = y + k
                    if (yy in 0 until h && tmp[yy * w + x]) {
                        v = true
                        break
                    }
                    k++
                }
                out[y * w + x] = v
            }
        }
        return out
    }

    private val DX = intArrayOf(1, 1, 0, -1, -1, -1, 0, 1)
    private val DY = intArrayOf(0, 1, 1, 1, 0, -1, -1, -1)

    private fun dirIndex(dx: Int, dy: Int): Int {
        for (i in 0 until 8) if (DX[i] == dx && DY[i] == dy) return i
        return 4
    }

    private fun trace(lab: IntArray, w: Int, h: Int, id: Int, sx: Int, sy: Int): List<Pt> {
        val res = ArrayList<Pt>()
        var cx = sx
        var cy = sy
        var bx = sx - 1
        var by = sy
        res.add(Pt(cx.toFloat(), cy.toFloat()))
        var guard = 0
        val limit = w * h * 2
        while (guard < limit) {
            guard++
            val start = dirIndex(bx - cx, by - cy)
            var found = false
            for (i in 1..8) {
                val d = (start + i) % 8
                val nx = cx + DX[d]
                val ny = cy + DY[d]
                if (nx in 0 until w && ny in 0 until h && lab[ny * w + nx] == id) {
                    val pd = (start + i - 1) % 8
                    bx = cx + DX[pd]
                    by = cy + DY[pd]
                    cx = nx
                    cy = ny
                    found = true
                    break
                }
            }
            if (!found) break
            if (cx == sx && cy == sy) break
            res.add(Pt(cx.toFloat(), cy.toFloat()))
        }
        return res
    }

    /**
     * Devuelve contornos (en píxeles, y hacia abajo) ordenados por área, de mayor a menor.
     * Detecta fondo claro u oscuro. Las líneas de un dibujo cerrado se rellenan solas.
     */
    fun contours(bmp: Bitmap, garment: Boolean): List<List<Pt>> {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val g = IntArray(w * h)
        for (i in g.indices) {
            val c = px[i]
            g[i] = (((c shr 16) and 255) * 77 + ((c shr 8) and 255) * 151 + (c and 255) * 28) shr 8
        }
        val t = otsu(g)
        var sum = 0L
        var cnt = 0
        val bm = max(2, min(w, h) / 40)
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (x < bm || y < bm || x >= w - bm || y >= h - bm) {
                    sum += g[y * w + x]
                    cnt++
                }
            }
        }
        val bgBright = (sum / max(cnt, 1)) > t
        val ink0 = BooleanArray(w * h)
        for (i in ink0.indices) ink0[i] = if (bgBright) g[i] < t else g[i] > t
        val ink = dilate(ink0, w, h, if (garment) 1 else 2)

        val bg = BooleanArray(w * h)
        val stack = IntArray(w * h)
        var sp = 0
        for (x in 0 until w) {
            for (y in intArrayOf(0, h - 1)) {
                val i = y * w + x
                if (!ink[i] && !bg[i]) {
                    bg[i] = true
                    stack[sp++] = i
                }
            }
        }
        for (y in 0 until h) {
            for (x in intArrayOf(0, w - 1)) {
                val i = y * w + x
                if (!ink[i] && !bg[i]) {
                    bg[i] = true
                    stack[sp++] = i
                }
            }
        }
        while (sp > 0) {
            val i = stack[--sp]
            val x = i % w
            val y = i / w
            if (x > 0 && !ink[i - 1] && !bg[i - 1]) { bg[i - 1] = true; stack[sp++] = i - 1 }
            if (x < w - 1 && !ink[i + 1] && !bg[i + 1]) { bg[i + 1] = true; stack[sp++] = i + 1 }
            if (y > 0 && !ink[i - w] && !bg[i - w]) { bg[i - w] = true; stack[sp++] = i - w }
            if (y < h - 1 && !ink[i + w] && !bg[i + w]) { bg[i + w] = true; stack[sp++] = i + w }
        }

        val lab = IntArray(w * h)
        val areas = ArrayList<Int>()
        val starts = ArrayList<Int>()
        var next = 1
        for (i in 0 until w * h) {
            if (bg[i] || lab[i] != 0) continue
            var area = 0
            sp = 0
            lab[i] = next
            stack[sp++] = i
            while (sp > 0) {
                val j = stack[--sp]
                area++
                val x = j % w
                val y = j / w
                if (x > 0 && !bg[j - 1] && lab[j - 1] == 0) { lab[j - 1] = next; stack[sp++] = j - 1 }
                if (x < w - 1 && !bg[j + 1] && lab[j + 1] == 0) { lab[j + 1] = next; stack[sp++] = j + 1 }
                if (y > 0 && !bg[j - w] && lab[j - w] == 0) { lab[j - w] = next; stack[sp++] = j - w }
                if (y < h - 1 && !bg[j + w] && lab[j + w] == 0) { lab[j + w] = next; stack[sp++] = j + w }
            }
            areas.add(area)
            starts.add(i)
            next++
        }
        val minArea = (w * h * 0.004f).toInt()
        val ids = ArrayList<Int>()
        for (k in areas.indices) {
            if (areas[k] >= minArea && areas[k] < (w * h * 0.95f).toInt()) ids.add(k)
        }
        ids.sortByDescending { areas[it] }
        val limit = if (garment) 1 else 15
        val eps = max(1.2f, max(w, h) * 0.002f)
        val res = ArrayList<List<Pt>>()
        for (k in ids) {
            if (res.size >= limit) break
            val s = starts[k]
            val raw = trace(lab, w, h, k + 1, s % w, s / w)
            if (raw.size < 12) continue
            res.add(Geo.simplifyClosed(raw, eps))
        }
        return res
    }
}
