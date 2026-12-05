package com.ejemplo.moldes

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** IA del teléfono (ML Kit, sin internet): lee los textos del molde ("Delantero", "Manga", "Talla M"...). */
object Ai {
    fun ocr(bmp: Bitmap, done: (List<Pair<String, Rect>>) -> Unit) {
        try {
            val rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            rec.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { vt ->
                    val out = ArrayList<Pair<String, Rect>>()
                    for (b in vt.textBlocks) {
                        for (l in b.lines) {
                            val r = l.boundingBox
                            if (r != null) out.add(Pair(l.text, r))
                        }
                    }
                    done(out)
                }
                .addOnFailureListener { done(emptyList()) }
        } catch (e: Throwable) {
            done(emptyList())
        }
    }
}
