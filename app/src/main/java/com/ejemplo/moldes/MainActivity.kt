package com.ejemplo.moldes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File
import java.io.OutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private class Grp(val idx: Int, val aligned: List<List<Pt>>, val x0: Float, val y0: Float, val y1: Float, val x1: Float)

class MainActivity : AppCompatActivity() {
    private val TEAL = Color.parseColor("#0F766E")
    private val ORANGE = Color.parseColor("#EA580C")
    private val GRAY = Color.parseColor("#9AA5AB")
    private val PAL = intArrayOf(
        Color.parseColor("#D32F2F"), Color.parseColor("#1976D2"), Color.parseColor("#388E3C"),
        Color.parseColor("#F57C00"), Color.parseColor("#7B1FA2"), Color.parseColor("#0097A7"),
        Color.parseColor("#5D4037"), Color.parseColor("#C2185B"), Color.parseColor("#455A64"),
        Color.parseColor("#689F38"), Color.parseColor("#512DA8"), Color.parseColor("#FBC02D"),
        Color.parseColor("#00796B"), Color.parseColor("#8D6E63"), Color.parseColor("#303F9F")
    )

    private lateinit var project: Project
    private var curSize = "8"
    private var tab = 0
    private var selPiece = -1
    private var showAll = true
    private var detail = true
    private var view3d = false
    private var step = 0
    private var pickType = ""
    private var manGarment = true
    private var manWire = false
    private var needFit = true
    private val scaleSel = LinkedHashSet<String>()
    private var marker: NResult? = null
    private var mkWidth = 150f
    private var mkGap = 1f
    private var mkFolded = false
    private var mkRot180 = true
    private var mkRot90 = false
    private val mkQty = HashMap<String, Int>()
    private val mkOff = HashSet<Piece>()
    private var mkBands = false
    private var photoKind = 0
    private var photoUri: Uri? = null
    private var pendingWrite: ((OutputStream) -> Unit)? = null

    private lateinit var cad: CadView
    private lateinit var man: ManView
    private lateinit var titleView: TextView
    private lateinit var tabViews: List<TextView>
    private lateinit var sizeRow: LinearLayout
    private lateinit var sizeScroll: HorizontalScrollView
    private lateinit var toolRow: LinearLayout
    private lateinit var toolScroll: HorizontalScrollView
    private lateinit var info: TextView
    private lateinit var panelScroll: ScrollView
    private lateinit var panel: LinearLayout
    private lateinit var cotaScroll: ScrollView
    private lateinit var stepBar: LinearLayout
    private lateinit var stepLabel: TextView
    private lateinit var cotaText: TextView

    private val savePdf = registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { u -> writeTo(u) }
    private val saveDxf = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { u -> writeTo(u) }
    private val saveJson = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> writeTo(u) }
    private val openJson = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) importJson(u) }
    private val pickImg = registerForActivityResult(ActivityResultContracts.GetContent()) { u -> if (u != null) onPhoto(u) }
    private val takePic = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = photoUri
        if (ok && u != null) onPhoto(u)
    }

    // ---------------------------------------------------------------- utilidades
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    private fun f1(v: Float): String = String.format(Locale.US, "%.1f", v)
    private fun num(e: EditText, d: Float): Float = e.text.toString().replace(',', '.').toFloatOrNull() ?: d
    private fun colorOfSize(s: String): Int {
        val i = project.sizeSet.indexOf(s)
        return PAL[(if (i < 0) 0 else i) % PAL.size]
    }

    private fun field(text: String, decimal: Boolean): EditText {
        val e = EditText(this)
        e.setText(text)
        e.inputType = if (decimal) InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL else InputType.TYPE_CLASS_TEXT
        e.setSingleLine()
        return e
    }

    private fun spinner(opts: List<String>, sel: Int): Spinner {
        val s = Spinner(this)
        s.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, opts)
        if (sel in opts.indices) s.setSelection(sel)
        return s
    }

    private fun label(t: String): TextView {
        val v = TextView(this)
        v.text = t
        v.setTextColor(Color.parseColor("#37474F"))
        v.setPadding(0, dp(8), 0, 0)
        return v
    }

    private fun column(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(dp(20), dp(8), dp(20), dp(8))
        return l
    }

    private fun scrolled(l: View): ScrollView {
        val s = ScrollView(this)
        s.addView(l)
        return s
    }

    private fun save() {
        try {
            Store.save(this, project)
        } catch (e: Exception) {
            toast("No se pudo guardar: " + e.message)
        }
    }

    private fun writeTo(uri: Uri?) {
        if (uri == null) return
        try {
            contentResolver.openOutputStream(uri)?.use { os -> pendingWrite?.invoke(os) }
            toast("Guardado ✔")
        } catch (e: Exception) {
            toast("Error al guardar: " + e.message)
        }
    }

    // ---------------------------------------------------------------- ciclo de vida
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        var p = Store.last(this)
        if (p == null) {
            p = Project("Mi prenda")
            Sizes.custom = null
        }
        setProject(p)
        buildUi()
        refresh()
    }

    private fun setProject(p: Project) {
        project = p
        if (!project.sizeSet.contains(project.baseSize)) project.baseSize = project.sizeSet[min(3, project.sizeSet.size - 1)]
        curSize = project.baseSize
        selPiece = -1
        marker = null
        scaleSel.clear()
        val ss = project.sizeSet
        if (ss.size <= 4) scaleSel.addAll(ss) else {
            scaleSel.add(ss[0])
            scaleSel.add(project.baseSize)
            scaleSel.add(ss[ss.size / 2])
            scaleSel.add(ss[ss.size - 1])
        }
        mkQty.clear()
        needFit = true
    }

    private fun buildUi() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.WHITE)

        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setBackgroundColor(TEAL)
        top.setPadding(dp(14), dp(10), dp(6), dp(10))
        titleView = TextView(this)
        titleView.setTextColor(Color.WHITE)
        titleView.textSize = 17f
        titleView.setTypeface(titleView.typeface, Typeface.BOLD)
        titleView.setOnClickListener { projectsDialog() }
        top.addView(titleView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val menu = TextView(this)
        menu.text = "⋮"
        menu.textSize = 24f
        menu.setTextColor(Color.WHITE)
        menu.setPadding(dp(16), 0, dp(16), 0)
        menu.setOnClickListener { showMenu(it) }
        top.addView(menu)
        root.addView(top)

        val tabs = LinearLayout(this)
        tabs.orientation = LinearLayout.HORIZONTAL
        tabs.setBackgroundColor(Color.parseColor("#0B5A54"))
        val names = listOf("Patrón", "Escalado", "Trazo", "Asistente")
        val tv = ArrayList<TextView>()
        for (i in names.indices) {
            val t = TextView(this)
            t.text = names[i]
            t.gravity = Gravity.CENTER
            t.textSize = 14f
            t.setPadding(0, dp(11), 0, dp(11))
            t.setOnClickListener {
                tab = i
                cad.tool = Tool.PAN
                needFit = true
                refresh()
                if (i == 2 && marker == null && project.pieces.isNotEmpty()) markerDialog()
            }
            tabs.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            tv.add(t)
        }
        tabViews = tv
        root.addView(tabs)

        sizeScroll = HorizontalScrollView(this)
        sizeScroll.setBackgroundColor(Color.parseColor("#ECEFF1"))
        sizeRow = LinearLayout(this)
        sizeRow.orientation = LinearLayout.HORIZONTAL
        sizeRow.setPadding(dp(6), dp(4), dp(6), dp(4))
        sizeScroll.addView(sizeRow)
        root.addView(sizeScroll)

        val content = FrameLayout(this)
        cad = CadView(this)
        content.addView(cad, FrameLayout.LayoutParams(-1, -1))
        man = ManView(this)
        man.visibility = View.GONE
        content.addView(man, FrameLayout.LayoutParams(-1, -1))
        panel = column()
        panelScroll = scrolled(panel)
        panelScroll.setBackgroundColor(Color.WHITE)
        content.addView(panelScroll, FrameLayout.LayoutParams(-1, -1))
        info = TextView(this)
        info.setBackgroundColor(Color.parseColor("#CC263238"))
        info.setTextColor(Color.WHITE)
        info.textSize = 12f
        info.setPadding(dp(10), dp(5), dp(10), dp(5))
        val ilp = FrameLayout.LayoutParams(-2, -2)
        ilp.gravity = Gravity.BOTTOM or Gravity.START
        content.addView(info, ilp)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))

        stepBar = LinearLayout(this)
        stepBar.orientation = LinearLayout.HORIZONTAL
        stepBar.gravity = Gravity.CENTER_VERTICAL
        stepBar.setBackgroundColor(Color.parseColor("#E3F2FD"))
        stepBar.visibility = View.GONE
        val prev = Button(this)
        prev.text = "◀"
        prev.setOnClickListener {
            if (step > 0) {
                step--
                needFit = true
                refresh()
            }
        }
        stepLabel = TextView(this)
        stepLabel.gravity = Gravity.CENTER
        stepLabel.textSize = 14f
        stepLabel.setTypeface(stepLabel.typeface, Typeface.BOLD)
        stepLabel.setTextColor(Color.parseColor("#0D47A1"))
        val nxt = Button(this)
        nxt.text = "▶"
        nxt.setOnClickListener {
            if (step < 6) {
                step++
                needFit = true
                refresh()
            }
        }
        stepBar.addView(prev, LinearLayout.LayoutParams(dp(60), dp(44)))
        stepBar.addView(stepLabel, LinearLayout.LayoutParams(0, -2, 1f))
        stepBar.addView(nxt, LinearLayout.LayoutParams(dp(60), dp(44)))
        root.addView(stepBar)

        cotaText = TextView(this)
        cotaText.textSize = 14f
        cotaText.typeface = Typeface.MONOSPACE
        cotaText.setTextColor(Color.parseColor("#263238"))
        cotaText.setPadding(dp(14), dp(8), dp(14), dp(8))
        cotaScroll = scrolled(cotaText)
        cotaScroll.setBackgroundColor(Color.parseColor("#F5F7F8"))
        cotaScroll.visibility = View.GONE
        root.addView(cotaScroll, LinearLayout.LayoutParams(-1, dp(150)))

        toolScroll = HorizontalScrollView(this)
        toolScroll.setBackgroundColor(Color.parseColor("#ECEFF1"))
        toolRow = LinearLayout(this)
        toolRow.orientation = LinearLayout.HORIZONTAL
        toolRow.setPadding(dp(4), dp(2), dp(4), dp(2))
        toolScroll.addView(toolRow)
        root.addView(toolScroll)
        setContentView(root)

        cad.onTap = { tag ->
            if ((tab == 0 && !detail) || tab == 1) {
                selPiece = tag
                refresh()
            }
        }
        cad.onVertex = { tag, idx, pt, done -> moveVertex(tag, idx, pt, done) }
        cad.onMeasure = { d -> toast("Distancia: " + f1(d) + " cm") }
        cad.onSplit = { tag, a, b -> splitPiece(tag, a, b) }
    }

    // ---------------------------------------------------------------- refresco de pantalla
    private fun refresh() {
        titleView.text = "📐 " + project.name + " ▾  · v5"
        for (i in tabViews.indices) {
            val t = tabViews[i]
            t.setTextColor(if (i == tab) Color.WHITE else Color.parseColor("#9FD3CD"))
            t.setBackgroundColor(if (i == tab) TEAL else Color.parseColor("#0B5A54"))
            t.setTypeface(null, if (i == tab) Typeface.BOLD else Typeface.NORMAL)
        }
        val showPanel = tab == 3 || (tab == 0 && project.pieces.isEmpty())
        val canvasTab = !showPanel
        val show3d = tab == 0 && view3d && project.pieces.isNotEmpty()
        val showFicha = tab == 0 && detail && !view3d && project.pieces.isNotEmpty()
        cotaScroll.visibility = if (showFicha) View.VISIBLE else View.GONE
        stepBar.visibility = if (showFicha) View.VISIBLE else View.GONE
        cad.visibility = if (canvasTab && !show3d) View.VISIBLE else View.GONE
        man.visibility = if (show3d) View.VISIBLE else View.GONE
        panelScroll.visibility = if (canvasTab) View.GONE else View.VISIBLE
        info.visibility = if (canvasTab) View.VISIBLE else View.GONE
        sizeScroll.visibility = if (tab == 0 || tab == 1) View.VISIBLE else View.GONE
        toolScroll.visibility = if (tab == 3) View.GONE else View.VISIBLE
        cad.legend = emptyList()
        updateSizeBar()
        updateToolbar()
        when (tab) {
            0 -> {
                if (project.pieces.isEmpty()) {
                    buildMeasuresPanel()
                } else if (view3d) {
                    scene3d()
                } else if (detail) {
                    sceneFicha()
                } else {
                    sceneMoldes()
                }
            }
            1 -> sceneEscalado()
            2 -> sceneTrazo()
            else -> buildAssistant()
        }
        if (canvasTab && needFit) {
            cad.fit()
            needFit = false
        }
        cad.invalidate()
    }

    private fun chip(text: String, on: Boolean, color: Int, click: () -> Unit): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = 14f
        t.gravity = Gravity.CENTER
        t.setPadding(dp(14), dp(7), dp(14), dp(7))
        t.setTextColor(if (on) Color.WHITE else Color.parseColor("#37474F"))
        t.setBackgroundColor(if (on) color else Color.parseColor("#CFD8DC"))
        val lp = LinearLayout.LayoutParams(-2, -2)
        lp.setMargins(dp(3), 0, dp(3), 0)
        t.layoutParams = lp
        t.setOnClickListener { click() }
        return t
    }

    private fun updateSizeBar() {
        sizeRow.removeAllViews()
        if (tab == 0) {
            for (s in project.sizeSet) {
                sizeRow.addView(chip(if (s == project.baseSize) "$s ★" else s, s == curSize, TEAL) {
                    curSize = s
                    needFit = true
                    refresh()
                })
            }
        } else if (tab == 1) {
            for (s in project.sizeSet) {
                val on = scaleSel.contains(s)
                sizeRow.addView(chip(if (s == project.baseSize) "$s ★" else s, on, colorOfSize(s)) {
                    if (on) scaleSel.remove(s) else scaleSel.add(s)
                    needFit = true
                    refresh()
                })
            }
        }
    }

    private fun tb(text: String, active: Boolean = false, action: () -> Unit) {
        val b = Button(this)
        b.text = text
        b.isAllCaps = false
        b.textSize = 13f
        b.setTextColor(if (active) Color.WHITE else Color.parseColor("#263238"))
        b.setBackgroundColor(if (active) ORANGE else Color.parseColor("#ECEFF1"))
        b.setPadding(dp(10), 0, dp(10), 0)
        b.minWidth = 0
        b.minimumWidth = 0
        b.setOnClickListener { action() }
        toolRow.addView(b, LinearLayout.LayoutParams(-2, dp(46)))
    }

    private fun updateToolbar() {
        toolRow.removeAllViews()
        when (tab) {
            0 -> {
                if (view3d && project.pieces.isNotEmpty()) {
                    tb("← Patrón") {
                        view3d = false
                        needFit = true
                        refresh()
                    }
                    tb(if (manGarment) "👕 Prenda: sí" else "👕 Prenda: no") {
                        manGarment = !manGarment
                        refresh()
                    }
                    tb(if (manWire) "🕸 Alambre" else "🕸 Sólido") {
                        manWire = !manWire
                        refresh()
                    }
                    tb("📏 Cuerpo (estatura)") { bodyDialog() }
                    tb("↺ Vista") { man.resetView() }
                } else if (detail && project.pieces.isNotEmpty()) {
                    tb("📏 Medidas") { measuresDialog(project.garment) }
                    tb("🧍 Maniquí 3D") {
                        view3d = true
                        refresh()
                    }
                    for (i in project.pieces.indices) {
                        tb(project.pieces[i].name, i == selPiece) {
                            selPiece = i
                            needFit = true
                            refresh()
                        }
                    }
                    tb("⊞ Todas / editar") {
                        detail = false
                        needFit = true
                        refresh()
                    }
                } else {
                tb("📄 Ficha con cotas") {
                    detail = true
                    cad.tool = Tool.PAN
                    needFit = true
                    refresh()
                }
                tb("📏 Medidas") { measuresDialog(project.garment) }
                tb("🧍 Maniquí 3D") {
                    view3d = true
                    refresh()
                }
                tb("➕ Prenda") { newGarmentDialog() }
                tb("📷 Foto") { importPhoto() }
                tb("✏️ Editar", cad.tool == Tool.EDIT) { setTool(Tool.EDIT) }
                tb("📐 Medir", cad.tool == Tool.MEASURE) { setTool(Tool.MEASURE) }
                tb("✂️ Dividir", cad.tool == Tool.SPLIT) { setTool(Tool.SPLIT) }
                tb("⚙️ Pieza") { pieceDialog() }
                tb("📋 Cotas") { cotasDialog() }
                tb("⇋ Voltear") { flipPiece() }
                tb("⧉ Duplicar") { duplicatePiece() }
                tb("🗑 Borrar") { deletePiece() }
                tb("⤢ Ver todo") { cad.fit() }
                }
            }
            1 -> {
                tb(if (showAll) "☑ Todas las piezas" else "☐ Solo la elegida") {
                    showAll = !showAll
                    needFit = true
                    refresh()
                }
                tb("⤢ Ver todo") { cad.fit() }
                tb("⬇ Exportar") { exportDialog() }
            }
            2 -> {
                tb("⚙️ Moldes y ancho") { markerDialog() }
                tb("▶ Calcular") { computeMarker() }
                tb("⬇ Exportar") { exportDialog() }
                tb("⤢ Ver todo") { cad.fit() }
            }
        }
    }

    private fun setTool(t: Tool) {
        if (cad.tool == t) {
            cad.tool = Tool.PAN
        } else {
            if ((t == Tool.EDIT || t == Tool.SPLIT) && selPiece !in project.pieces.indices) {
                toast("Primero toca una pieza para elegirla")
                return
            }
            cad.tool = t
            if (t == Tool.EDIT) toast("Arrastra los puntos naranjas. La talla " + curSize + " pasa a ser la talla base de esta pieza.")
            if (t == Tool.SPLIT) toast("Dibuja con el dedo una línea sobre la pieza para cortarla en dos")
            if (t == Tool.MEASURE) toast("Toca dos puntos para medir (se pegan a los vértices)")
        }
        needFit = t == Tool.EDIT || cad.tool == Tool.PAN
        refresh()
    }

    // ---------------------------------------------------------------- escenas
    private fun cutPoly(p: Piece, pts: List<Pt>, unfoldIt: Boolean): List<Pt> {
        val xf = Geo.bounds(pts)[0]
        var poly = pts
        if (p.fold) poly = Geo.unfold(pts)
        if (!p.incluyeMargen && project.margen > 0f) poly = Geo.offset(poly, project.margen)
        if (p.fold && !unfoldIt) poly = Geo.clipHalf(poly, Pt(xf, 0f), Pt(xf, 1f), false)
        return poly
    }

    private fun scene3d() {
        val b = Sizes.get(curSize)
        val bm = Man.body(b)
        val gm = Man.garment(project, curSize, b)
        man.showGarment = manGarment
        man.wire = manWire
        man.setScene(bm, gm, b.alto)
        info.text = "Maniquí talla " + curSize + " · estatura " + f1(b.alto) + " · pecho " + f1(b.pecho) +
            " · cintura " + f1(b.cintura) + " · cadera " + f1(b.cadera) + " cm" +
            (if (Man.note.isNotEmpty()) "\nPrenda: " + Man.note else "")
    }

    /** Cambia estatura y contornos del cuerpo; si la prenda es generable, rehace el patrón con esas medidas. */
    private fun bodyDialog() {
        val b = Sizes.get(curSize)
        val col = column()
        val keys = listOf("alto", "pecho", "cintura", "cadera")
        val names = listOf("Estatura (cm)", "Contorno de pecho (cm)", "Contorno de cintura (cm)", "Contorno de cadera (cm)")
        val vals = listOf(b.alto, b.pecho, b.cintura, b.cadera)
        val fs = ArrayList<EditText>()
        for (i in keys.indices) {
            col.addView(label(names[i]))
            val e = field(f1(vals[i]), true)
            fs.add(e)
            col.addView(e)
        }
        val tip = TextView(this)
        tip.text = "Se crea la talla “Medida” con estos números. Si la prenda fue creada por medidas, el patrón se rehace y el maniquí cambia."
        tip.setPadding(0, dp(10), 0, 0)
        col.addView(tip)
        AlertDialog.Builder(this).setTitle("Cuerpo del maniquí").setView(scrolled(col))
            .setPositiveButton("Aplicar") { _, _ ->
                val alto = max(40f, num(fs[0], b.alto))
                Sizes.custom = Body(Sizes.CUSTOM, alto, num(fs[1], b.pecho), num(fs[2], b.cintura), num(fs[3], b.cadera), alto >= 150f)
                if (!project.sizeSet.contains(Sizes.CUSTOM)) project.sizeSet.add(0, Sizes.CUSTOM)
                val gt = Catalog.get(project.garment)
                if (gt != null && gt.generable) {
                    project.baseSize = Sizes.CUSTOM
                    project.pieces.clear()
                    project.pieces.addAll(Drafting.build(gt.id, project.sizeSet, Sizes.CUSTOM, Telas.get(project.tela)))
                    selPiece = 0
                }
                curSize = Sizes.CUSTOM
                scaleSel.add(Sizes.CUSTOM)
                marker = null
                save()
                refresh()
            }.setNegativeButton("Cancelar", null).show()
    }

    private val stepNames = listOf(
        "Todas las medidas", "Paso 1 · rectángulo base", "Paso 2 · líneas guía",
        "Paso 3 · puntos clave", "Paso 4 · líneas rectas", "Paso 5 · curvas", "PATRÓN TERMINADO"
    )

    private fun dot(p: Pt): List<Pt> {
        val r = ArrayList<Pt>()
        for (i in 0 until 8) {
            val a = 2.0 * Math.PI * i / 8.0
            r.add(Pt(p.x + 0.35f * Math.cos(a).toFloat(), p.y + 0.35f * Math.sin(a).toFloat()))
        }
        return r
    }

    /** Niveles distintos para las líneas guía (máx. 4), lejos de los bordes y entre sí. */
    private fun guideLevels(vals: List<Float>, lo: Float, hi: Float): List<Float> {
        val out = ArrayList<Float>()
        for (v in vals.sorted()) {
            if (v - lo < 1f || hi - v < 1f) continue
            if (out.isNotEmpty() && v - out[out.size - 1] < 1.5f) continue
            if (out.size < 4) out.add(v)
        }
        return out
    }

    /** Ficha estilo Patrondis: medidas, 5 pasos de trazo y patrón terminado. */
    private fun sceneFicha() {
        val list = project.pieces
        if (selPiece !in list.indices) selPiece = 0
        val p = list[selPiece]
        val pts = project.pts(p, curSize)
        val n = pts.size
        val b = Geo.bounds(pts)
        val w = b[2] - b[0]
        val h = b[3] - b[1]
        val red = Color.parseColor("#C62828")
        val blue = Color.parseColor("#1565C0")
        val orangeC = Color.parseColor("#EF6C00")
        val items = ArrayList<Item>()
        val texts = ArrayList<Txt>()
        val isLong = BooleanArray(n)
        for (i in 0 until n) isLong[i] = Geo.dist(pts[i], pts[(i + 1) % n]) >= 3f
        val keys = ArrayList<Int>()
        for (i in 0 until n) if (isLong[i] || isLong[(i + n - 1) % n]) keys.add(i)
        val rectPts = Geo.translate(Geo.rect(w, h), b[0], b[1])
        val cx = (b[0] + b[2]) / 2f
        val cy = (b[1] + b[3]) / 2f
        val st = if (step in 0..6) step else 0
        val sb = StringBuilder()
        sb.append(stepNames[st].uppercase()).append(" · ").append(p.name.uppercase()).append(" · talla ").append(curSize).append("\n")

        fun addLetters() {
            var letter = 'a'
            for (i in 0 until n) {
                if (isLong[i] && letter <= 'z') {
                    val a = pts[i]
                    val c2 = pts[(i + 1) % n]
                    val mx = (a.x + c2.x) / 2f
                    val my = (a.y + c2.y) / 2f
                    var dx = mx - cx
                    var dy = my - cy
                    val l = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                    if (l > 0.01f) {
                        dx /= l
                        dy /= l
                    }
                    texts.add(Txt(mx + dx * 1.6f - 0.7f, my + dy * 1.6f + 0.7f, letter.toString(), red))
                    letter++
                }
            }
        }

        fun tableLetters() {
            var k2 = 0
            for ((k, v) in Drafting.cotas(pts)) {
                if (k.length == 1) {
                    sb.append(k).append(" = ").append(f1(v)).append(" cm")
                    k2++
                    sb.append(if (k2 % 3 == 0) "\n" else "   ")
                }
            }
        }

        val ys = guideLevels(keys.map { pts[it].y }, b[1], b[3])
        val xs = guideLevels(keys.map { pts[it].x }, b[0], b[2])

        when (st) {
            1 -> {
                items.add(Item(rectPts, blue, dashed = true))
                texts.add(Txt(cx - 0.7f, b[1] - 1.8f, "a", red))
                texts.add(Txt(b[2] + 1.5f, cy + 0.7f, "b", red))
                sb.append("a = ").append(f1(w)).append(" cm (ancho)\n")
                sb.append("b = ").append(f1(h)).append(" cm (alto)\n")
                sb.append("Dibuja un rectángulo de a × b: es la base de todo el molde.")
            }
            2, 3 -> {
                items.add(Item(rectPts, blue, dashed = true))
                var letter = 'c'
                for (y in ys) {
                    items.add(Item(listOf(Pt(b[0] - 1.5f, y), Pt(b[2] + 1.5f, y)), blue, dashed = true, closed = false))
                    if (st == 2) {
                        texts.add(Txt(b[0] - 3.5f, y + 0.7f, letter.toString(), red))
                        sb.append(letter).append(" = ").append(f1(y - b[1])).append(" cm medido desde arriba\n")
                        letter++
                    }
                }
                for (x in xs) {
                    items.add(Item(listOf(Pt(x, b[1] - 1.5f), Pt(x, b[3] + 1.5f)), blue, dashed = true, closed = false))
                    if (st == 2) {
                        texts.add(Txt(x - 0.4f, b[1] - 2.4f, letter.toString(), red))
                        sb.append(letter).append(" = ").append(f1(x - b[0])).append(" cm medido desde la izquierda\n")
                        letter++
                    }
                }
                if (st == 2 && ys.isEmpty() && xs.isEmpty()) sb.append("Esta pieza no necesita líneas guía.")
                if (st == 3) {
                    for (idx in keys.indices) {
                        val q = pts[keys[idx]]
                        items.add(Item(dot(q), red, fill = true))
                        texts.add(Txt(q.x + 0.6f, q.y - 0.6f, (idx + 1).toString(), blue))
                        if (idx < 10) {
                            sb.append(idx + 1).append(": ").append(f1(q.x - b[0])).append(" cm desde la izquierda, ")
                                .append(f1(q.y - b[1])).append(" cm desde arriba\n")
                        }
                    }
                    if (keys.size > 10) sb.append("… y ").append(keys.size - 10).append(" puntos más.")
                }
            }
            4, 5 -> {
                for (i in 0 until n) {
                    if (isLong[i]) items.add(Item(listOf(pts[i], pts[(i + 1) % n]), TEAL, closed = false, thick = true))
                }
                if (st == 4) {
                    addLetters()
                    tableLetters()
                } else {
                    var start = -1
                    for (i in 0 until n) if (isLong[i]) {
                        start = i
                        break
                    }
                    var cn = 0
                    fun flush(r: List<Pt>) {
                        cn++
                        items.add(Item(r, orangeC, closed = false, thick = true))
                        val m = r[r.size / 2]
                        texts.add(Txt(m.x + 0.8f, m.y, "c" + cn, orangeC))
                        sb.append("curva ").append(cn).append(" = ").append(f1(Geo.length(r, false))).append(" cm\n")
                    }
                    if (start < 0) {
                        flush(pts + pts[0])
                    } else {
                        var run = ArrayList<Pt>()
                        for (k in 1..n) {
                            val j = (start + k) % n
                            if (!isLong[j]) {
                                if (run.isEmpty()) run.add(pts[j])
                                run.add(pts[(j + 1) % n])
                            } else if (run.isNotEmpty()) {
                                flush(run)
                                run = ArrayList()
                            }
                        }
                    }
                    if (cn == 0) sb.append("Esta pieza no tiene curvas: solo líneas rectas.")
                    else sb.append("Traza cada curva con suavidad uniendo los puntos.")
                }
            }
            6 -> {
                val cutOn = !p.incluyeMargen && project.margen > 0f
                if (cutOn) items.add(Item(cutPoly(p, pts, false), GRAY, dashed = true))
                items.add(Item(pts, TEAL, fill = true, tag = selPiece, grain = true, thick = true))
                sb.append("1) Corta por la línea exterior")
                sb.append(if (cutOn) " (la punteada: incluye " + f1(project.margen) + " cm de margen).\n" else ".\n")
                sb.append("2) Corta ×").append(p.qty)
                sb.append(if (p.fold) ", con el borde izquierdo en el doblez de la tela.\n" else ".\n")
                sb.append("3) La flecha es el hilo: va paralela al orillo de la tela.\n")
                sb.append("4) Tela: ").append(Telas.get(project.tela).nombre).append(".")
            }
            else -> {
                if (!p.incluyeMargen && project.margen > 0f) items.add(Item(cutPoly(p, pts, false), GRAY, dashed = true))
                items.add(Item(pts, TEAL, fill = true, tag = selPiece, grain = true, thick = true))
                addLetters()
                for ((k, v) in Drafting.cotas(pts)) {
                    if (k.length > 1) sb.append(k).append(": ").append(f1(v)).append("\n")
                }
                tableLetters()
            }
        }
        if (cad.tool != Tool.PAN) cad.tool = Tool.PAN
        cad.selectedTag = selPiece
        cad.items = items
        cad.texts = texts
        stepLabel.text = stepNames[st] + (if (st in 1..5) "  (" + st + "/6)" else "")
        info.text = p.name + " · talla " + curSize + " · cortar ×" + p.qty + (if (p.fold) " · al doblez" else "")
        cotaText.text = sb.toString()
        cotaScroll.scrollTo(0, 0)
    }

    private fun emoji(id: String): String {
        return when (id) {
            "polera", "polo_v", "polera_ml" -> "👕"
            "canguro", "casaca" -> "🧥"
            "camisa", "camisa_mc" -> "👔"
            "pantalon", "pantalon_puno", "pantalon_cargo" -> "👖"
            "short" -> "🩳"
            "falda" -> "👗"
            "buzo" -> "🏃"
            "pijama" -> "😴"
            else -> "🧵"
        }
    }

    /** Medidas que se piden según la prenda (como en Patrondis). */
    private fun medidasPara(typeId: String): List<String> {
        return when (typeId) {
            "polera", "polo_v", "camisa_mc" -> listOf("alto", "pecho", "hombro", "largo", "mangaC")
            "polera_ml", "canguro", "casaca", "camisa" -> listOf("alto", "pecho", "hombro", "largo", "mangaL")
            "pantalon", "pantalon_puno", "pantalon_cargo" -> listOf("alto", "cintura", "cadera", "tiro", "pantalon")
            "short" -> listOf("alto", "cintura", "cadera", "tiro")
            "falda" -> listOf("alto", "cintura", "cadera")
            else -> Drafting.medidaNombres.keys.toList()
        }
    }

    /** Inicio como Patrondis: 1) elegir prenda, 2) medidas, 3) CREAR PATRÓN. */
    private fun buildMeasuresPanel() {
        panel.removeAllViews()
        if (pickType.isEmpty()) {
            addText("Patrones", 24f, true)
            addText("Elige la prenda que vas a trazar", 14f)
            val groups = listOf(
                Pair("Superiores", listOf("polera", "polo_v", "polera_ml", "camisa", "camisa_mc", "canguro", "casaca")),
                Pair("Inferiores", listOf("pantalon", "pantalon_puno", "pantalon_cargo", "short", "falda")),
                Pair("Conjuntos", listOf("buzo", "pijama"))
            )
            for ((gname, ids) in groups) {
                addText(gname, 18f, true, TEAL)
                var row = LinearLayout(this)
                for (i in ids.indices) {
                    if (i % 2 == 0) {
                        row = LinearLayout(this)
                        row.orientation = LinearLayout.HORIZONTAL
                        panel.addView(row)
                    }
                    val t = Catalog.get(ids[i]) ?: continue
                    val bt = Button(this)
                    bt.text = emoji(ids[i]) + "\n" + t.nombre
                    bt.isAllCaps = false
                    val id = ids[i]
                    bt.setOnClickListener {
                        pickType = id
                        refresh()
                    }
                    row.addView(bt, LinearLayout.LayoutParams(0, dp(100), 1f))
                }
            }
            addButton("📷 Ya tengo el molde: importar desde foto") { importPhoto() }
            return
        }
        val tipo = Catalog.get(pickType)
        if (tipo == null) {
            pickType = ""
            return
        }
        val shown = medidasPara(pickType)
        val def = Drafting.defaults(Sizes.get(if (Sizes.custom != null) Sizes.CUSTOM else project.baseSize))
        val tsp = spinner(Telas.all.map { it.nombre }, max(0, Telas.all.indexOfFirst { it.id == project.tela }))
        val fields = LinkedHashMap<String, EditText>()
        val create: () -> Unit = {
            val v = HashMap<String, Float>()
            for ((k, e) in fields) v[k] = num(e, def[k] ?: 0f)
            val alto = v["alto"] ?: 128f
            var nb = Sizes.kids[3]
            for (bd in Sizes.all) if (Math.abs(bd.alto - alto) < Math.abs(nb.alto - alto)) nb = bd
            val dd = Drafting.defaults(nb)
            val ex = HashMap<String, Float>()
            for (k in listOf("hombro", "largo", "mangaC", "mangaL", "tiro", "pantalon")) {
                val given = v[k]
                if (given != null) ex[k] = given
            }
            Sizes.custom = Body(Sizes.CUSTOM, alto, v["pecho"] ?: (dd["pecho"] ?: 66f),
                v["cintura"] ?: (dd["cintura"] ?: 58f), v["cadera"] ?: (dd["cadera"] ?: 70f), alto >= 150f, ex)
            if (!project.sizeSet.contains(Sizes.CUSTOM)) project.sizeSet.add(0, Sizes.CUSTOM)
            project.baseSize = Sizes.CUSTOM
            project.garment = tipo.id
            project.tela = Telas.all[tsp.selectedItemPosition].id
            project.margen = Telas.get(project.tela).margen
            project.pieces.clear()
            project.pieces.addAll(Drafting.build(tipo.id, project.sizeSet, Sizes.CUSTOM, Telas.get(project.tela)))
            curSize = Sizes.CUSTOM
            scaleSel.add(Sizes.CUSTOM)
            selPiece = 0
            detail = true
            step = 0
            pickType = ""
            marker = null
            tab = 0
            needFit = true
            save()
            refresh()
        }
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val title = TextView(this)
        title.text = "Medidas"
        title.textSize = 24f
        title.setTypeface(title.typeface, Typeface.BOLD)
        title.setTextColor(Color.parseColor("#263238"))
        head.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        val go = Button(this)
        go.text = "CREAR PATRÓN"
        go.setOnClickListener { create() }
        head.addView(go)
        panel.addView(head)
        addText(emoji(tipo.id) + " " + tipo.nombre, 16f, true, TEAL)
        addButton("← Cambiar de prenda") {
            pickType = ""
            refresh()
        }
        addText("Ingresa las medidas en cm.", 14f)
        panel.addView(label("Tela")); panel.addView(tsp)
        var n = 1
        for (k in shown) {
            panel.addView(label(n.toString() + ". " + (Drafting.medidaNombres[k] ?: k)))
            val e = field(f1(def[k] ?: 0f), true)
            fields[k] = e
            panel.addView(e)
            n++
        }
        val go2 = Button(this)
        go2.text = "CREAR PATRÓN"
        go2.setOnClickListener { create() }
        panel.addView(go2, LinearLayout.LayoutParams(-1, -2))
        addText("Después verás el patrón con todas las medidas y el paso a paso del trazo.", 13f)
    }

    private fun sceneMoldes() {
        val items = ArrayList<Item>()
        val list = project.pieces
        if (cad.tool == Tool.EDIT && selPiece in list.indices) {
            val pts = project.pts(list[selPiece], curSize)
            items.add(Item(pts, ORANGE, fill = true, tag = selPiece, grain = true))
        } else {
            val polys = list.map { project.pts(it, curSize) }
            val offs = Geo.flow(polys, 160f, 8f)
            for (i in list.indices) {
                val p = list[i]
                val o = offs[i]
                val sel = i == selPiece
                if (!p.incluyeMargen && project.margen > 0f) {
                    items.add(Item(cutPoly(p, polys[i], false), GRAY, dashed = true, ox = o.x, oy = o.y))
                }
                val lab = p.name + " ×" + p.qty + (if (p.fold) " ⇔" else "")
                items.add(Item(polys[i], if (sel) ORANGE else TEAL, label = lab, fill = sel, tag = i, grain = true, ox = o.x, oy = o.y))
            }
        }
        cad.selectedTag = selPiece
        cad.items = items
        cad.texts = emptyList()
        info.text = if (list.isEmpty()) "Sin piezas: usa ➕ Prenda, 📏 Medidas o 📷 Foto"
        else "Talla " + curSize + " · " + list.size + " piezas · margen " + f1(project.margen) + " cm" +
            (if (selPiece in list.indices) " · " + list[selPiece].name else "")
    }

    private fun sceneEscalado() {
        val items = ArrayList<Item>()
        val texts = ArrayList<Txt>()
        val sizes = project.sizeSet.filter { scaleSel.contains(it) }
        val idxs = if (showAll || selPiece !in project.pieces.indices) project.pieces.indices.toList() else listOf(selPiece)
        val groups = ArrayList<Grp>()
        for (i in idxs) {
            val p = project.pieces[i]
            val al = ArrayList<List<Pt>>()
            var x0 = Float.MAX_VALUE
            var y0 = Float.MAX_VALUE
            var x1 = -Float.MAX_VALUE
            var y1 = -Float.MAX_VALUE
            for (s in sizes) {
                val pts = project.pts(p, s)
                val b = Geo.bounds(pts)
                val ax = if (p.fold) b[0] else (b[0] + b[2]) / 2f
                val a = Geo.translate(pts, -ax, -b[1])
                al.add(a)
                val bb = Geo.bounds(a)
                x0 = min(x0, bb[0])
                y0 = min(y0, bb[1])
                x1 = max(x1, bb[2])
                y1 = max(y1, bb[3])
            }
            if (al.isEmpty()) continue
            groups.add(Grp(i, al, x0, y0, y1, x1))
        }
        val boxes = groups.map {
            val legend = 3f * sizes.size + 4f
            listOf(Pt(it.x0, it.y0 - 3f), Pt(it.x1, it.y0 - 3f), Pt(it.x1, it.y1 + legend), Pt(it.x0, it.y1 + legend))
        }
        val offs = Geo.flow(boxes, 170f, 10f)
        for (gi in groups.indices) {
            val g = groups[gi]
            val o = offs[gi]
            val p = project.pieces[g.idx]
            for (si in g.aligned.indices) {
                val s = sizes[si]
                items.add(Item(g.aligned[si], colorOfSize(s), tag = g.idx, ox = o.x, oy = o.y, thick = (s == project.baseSize)))
            }
            texts.add(Txt(g.x0 + o.x, g.y0 + o.y - 1f, p.name + (if (g.idx == selPiece) "  ◀" else ""), Color.parseColor("#263238")))
            for (si in sizes.indices) {
                texts.add(Txt(g.x0 + o.x, g.y1 + o.y + 3f * (si + 1), "Talla " + sizes[si], colorOfSize(sizes[si])))
            }
        }
        cad.selectedTag = selPiece
        cad.items = items
        cad.texts = texts
        info.text = if (sizes.isEmpty()) "Elige tallas arriba para ver el escalado"
        else "Escalado de " + sizes.size + " tallas · ★ = talla base · línea gruesa = talla base"
    }

    private fun sceneTrazo() {
        val items = ArrayList<Item>()
        val texts = ArrayList<Txt>()
        val m = marker
        if (m != null) {
            items.add(Item(Geo.rect(m.width, m.length), GRAY, dashed = true))
            for (pl in m.placed) {
                items.add(Item(pl.poly, colorOfSize(pl.size), label = pl.label, fill = true))
            }
            val lg = ArrayList<Pair<String, Int>>()
            for (sz in project.sizeSet) {
                val q = mkQty[sz] ?: 0
                if (q > 0) lg.add(Pair("T" + sz + " ×" + q, colorOfSize(sz)))
            }
            cad.legend = lg
            val total = totalGarments()
            info.text = "Ancho " + f1(m.width) + " cm · Largo " + f1(m.length / 100f) + " m · Rendimiento " +
                (m.efficiency * 100f).toInt() + "% · Área " + f1(m.width * m.length / 10000f) + " m² · " +
                m.placed.size + " piezas" +
                (if (total > 0) " · " + f1(m.length / 100f / total) + " m por prenda" else "") +
                (if (m.failed.isNotEmpty()) " · NO CABEN: " + m.failed.size else "")
        } else {
            info.text = "Trazo: toca ⚙️ Moldes y ancho para elegir los moldes y el ancho de tela"
        }
        cad.selectedTag = -1
        cad.items = items
        cad.texts = texts
    }

    private fun totalGarments(): Int {
        var t = 0
        for (s in project.sizeSet) t += mkQty[s] ?: 0
        return t
    }

    // ---------------------------------------------------------------- edición de piezas
    private fun moveVertex(tag: Int, idx: Int, pt: Pt, done: Boolean) {
        if (tag !in project.pieces.indices) return
        val p = project.pieces[tag]
        val pts = ArrayList<Pt>(project.pts(p, curSize))
        if (idx !in pts.indices) return
        pts[idx] = pt
        p.setBase(pts, curSize)
        if (p.role.isEmpty()) p.role = ""
        sceneMoldes()
        cad.invalidate()
        if (done) save()
    }

    private fun splitPiece(tag: Int, a: Pt, b: Pt) {
        if (tag !in project.pieces.indices) return
        val p = project.pieces[tag]
        val pts = project.pts(p, curSize)
        val l = Geo.clipHalf(pts, a, b, true)
        val r = Geo.clipHalf(pts, a, b, false)
        if (l.size < 3 || r.size < 3 || Geo.area(l) < 1f || Geo.area(r) < 1f) {
            toast("La línea no divide la pieza en dos partes")
            return
        }
        val q = Piece(p.name + " B", "", p.qty, false, p.incluyeMargen)
        q.setBase(Geo.normalize(r), curSize)
        p.name = p.name + " A"
        p.fold = false
        p.setBase(Geo.normalize(l), curSize)
        project.pieces.add(q)
        Assistant.assignRoles(project)
        cad.tool = Tool.PAN
        needFit = true
        save()
        toast("Pieza dividida. Revisa el rol y la cantidad en ⚙️ Pieza")
        refresh()
    }

    private fun flipPiece() {
        if (selPiece !in project.pieces.indices) {
            toast("Toca una pieza primero")
            return
        }
        val p = project.pieces[selPiece]
        p.setBase(Geo.flipH(project.pts(p, curSize)), curSize)
        save()
        refresh()
    }

    private fun duplicatePiece() {
        if (selPiece !in project.pieces.indices) {
            toast("Toca una pieza primero")
            return
        }
        val p = project.pieces[selPiece]
        val q = Piece(p.name + " (copia)", p.role, p.qty, p.fold, p.incluyeMargen)
        q.setBase(project.pts(p, curSize), curSize)
        project.pieces.add(q)
        selPiece = project.pieces.size - 1
        needFit = true
        save()
        refresh()
    }

    private fun deletePiece() {
        if (selPiece !in project.pieces.indices) {
            toast("Toca una pieza primero")
            return
        }
        val p = project.pieces[selPiece]
        AlertDialog.Builder(this).setTitle("Borrar " + p.name + "?")
            .setPositiveButton("Borrar") { _, _ ->
                project.pieces.removeAt(selPiece)
                selPiece = -1
                needFit = true
                save()
                refresh()
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun pieceDialog() {
        if (selPiece !in project.pieces.indices) {
            toast("Toca una pieza primero")
            return
        }
        val p = project.pieces[selPiece]
        val col = column()
        val name = field(p.name, false)
        val roleIds = ArrayList<String>()
        val roleNames = ArrayList<String>()
        roleIds.add("")
        roleNames.add("(sin rol)")
        val seen = HashSet<String>()
        for (t in Catalog.types) for (s in t.specs) if (seen.add(s.role)) {
            roleIds.add(s.role)
            roleNames.add(s.nombre + " [" + s.role + "]")
        }
        val sp = spinner(roleNames, max(0, roleIds.indexOf(p.role)))
        val qty = field(p.qty.toString(), false)
        qty.inputType = InputType.TYPE_CLASS_NUMBER
        val fold = CheckBox(this)
        fold.text = "Al doblez (el borde izquierdo es el doblez)"
        fold.isChecked = p.fold
        val inc = CheckBox(this)
        inc.text = "Este molde YA incluye margen de costura"
        inc.isChecked = p.incluyeMargen
        col.addView(label("Nombre")); col.addView(name)
        col.addView(label("Qué pieza es")); col.addView(sp)
        col.addView(label("Cantidad a cortar")); col.addView(qty)
        col.addView(fold); col.addView(inc)
        AlertDialog.Builder(this).setTitle("Pieza").setView(scrolled(col))
            .setPositiveButton("Guardar") { _, _ ->
                p.name = name.text.toString().ifBlank { p.name }
                p.role = roleIds[sp.selectedItemPosition]
                p.qty = max(1, qty.text.toString().toIntOrNull() ?: p.qty)
                p.fold = fold.isChecked
                p.incluyeMargen = inc.isChecked
                save()
                refresh()
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun cotasDialog() {
        if (selPiece !in project.pieces.indices) {
            toast("Toca una pieza primero")
            return
        }
        val p = project.pieces[selPiece]
        val rows = Drafting.cotas(project.pts(p, curSize))
        val sb = StringBuilder()
        for ((k, v) in rows) sb.append(k).append(" = ").append(f1(v)).append(if (k.length == 1) " cm" else "").append("\n")
        val t = TextView(this)
        t.text = sb.toString()
        t.textSize = 16f
        t.setPadding(dp(22), dp(12), dp(22), dp(12))
        AlertDialog.Builder(this).setTitle("Cotas · " + p.name + " · talla " + curSize)
            .setView(scrolled(t)).setPositiveButton("Cerrar", null).show()
    }

    // ---------------------------------------------------------------- crear patrones por medidas
    private fun generableTypes(): List<GType> = Catalog.types.filter { it.generable }

    private fun newGarmentDialog() {
        val gt = generableTypes()
        val col = column()
        val sp = spinner(gt.map { it.nombre }, max(0, gt.indexOfFirst { it.id == project.garment }))
        val base = spinner(project.sizeSet, max(0, project.sizeSet.indexOf(curSize)))
        val tsp = spinner(Telas.all.map { it.nombre }, max(0, Telas.all.indexOfFirst { it.id == project.tela }))
        col.addView(label("Prenda")); col.addView(sp)
        col.addView(label("Tela (define holgura, margen y encogimiento)")); col.addView(tsp)
        col.addView(label("Talla base (se escalan todas las demás tallas del proyecto)")); col.addView(base)
        val note = TextView(this)
        note.text = "Se reemplazan las piezas actuales. Las tallas se calculan con las tablas de medidas 2–16 y XS–XXL."
        note.setPadding(0, dp(10), 0, 0)
        col.addView(note)
        AlertDialog.Builder(this).setTitle("Nueva prenda").setView(scrolled(col))
            .setPositiveButton("Crear patrón") { _, _ ->
                val t = gt[sp.selectedItemPosition]
                val b = project.sizeSet[base.selectedItemPosition]
                project.baseSize = b
                project.garment = t.id
                project.tela = Telas.all[tsp.selectedItemPosition].id
                project.margen = Telas.get(project.tela).margen
                project.pieces.clear()
                project.pieces.addAll(Drafting.build(t.id, project.sizeSet, b, Telas.get(project.tela)))
                curSize = b
                selPiece = 0
                detail = true
                marker = null
                needFit = true
                save()
                refresh()
            }
            .setNeutralButton("Con mis medidas…") { _, _ -> measuresDialog(gt[sp.selectedItemPosition].id) }
            .setNegativeButton("Cancelar", null).show()
    }

    /** Formulario de medidas numeradas (como Patrondis) -> CREAR PATRÓN. */
    private fun measuresDialog(typeId0: String) {
        val gt = generableTypes()
        val def = Drafting.defaults(Sizes.get(if (Sizes.custom != null) Sizes.CUSTOM else project.baseSize))
        val col = column()
        val sp = spinner(gt.map { it.nombre }, max(0, gt.indexOfFirst { it.id == typeId0 }))
        val tsp = spinner(Telas.all.map { it.nombre }, max(0, Telas.all.indexOfFirst { it.id == project.tela }))
        col.addView(label("Prenda")); col.addView(sp)
        col.addView(label("Tela")); col.addView(tsp)
        val fields = LinkedHashMap<String, EditText>()
        var n = 1
        for ((k, nombre) in Drafting.medidaNombres) {
            col.addView(label(n.toString() + ". " + nombre + " (cm)"))
            val e = field(f1(def[k] ?: 0f), true)
            fields[k] = e
            col.addView(e)
            n++
        }
        val tip = TextView(this)
        tip.text = "Los valores vienen de la talla base. Cambia los que quieras: se crea la talla “Medida” con tus números y las demás tallas se escalan a partir de ella."
        tip.setPadding(0, dp(10), 0, 0)
        col.addView(tip)
        AlertDialog.Builder(this).setTitle("Medidas").setView(scrolled(col))
            .setPositiveButton("CREAR PATRÓN") { _, _ ->
                val v = HashMap<String, Float>()
                for ((k, e) in fields) v[k] = num(e, def[k] ?: 0f)
                val alto = v["alto"] ?: 128f
                val ex = HashMap<String, Float>()
                for (k in listOf("hombro", "largo", "mangaC", "mangaL", "tiro", "pantalon")) ex[k] = v[k] ?: 0f
                Sizes.custom = Body(Sizes.CUSTOM, alto, v["pecho"] ?: 66f, v["cintura"] ?: 58f, v["cadera"] ?: 70f, alto >= 150f, ex)
                if (!project.sizeSet.contains(Sizes.CUSTOM)) project.sizeSet.add(0, Sizes.CUSTOM)
                val t = gt[sp.selectedItemPosition]
                project.baseSize = Sizes.CUSTOM
                project.garment = t.id
                project.tela = Telas.all[tsp.selectedItemPosition].id
                project.margen = Telas.get(project.tela).margen
                project.pieces.clear()
                project.pieces.addAll(Drafting.build(t.id, project.sizeSet, Sizes.CUSTOM, Telas.get(project.tela)))
                curSize = Sizes.CUSTOM
                scaleSel.add(Sizes.CUSTOM)
                selPiece = 0
                detail = true
                marker = null
                tab = 0
                needFit = true
                save()
                refresh()
            }.setNegativeButton("Cancelar", null).show()
    }

    // ---------------------------------------------------------------- foto -> molde
    private fun importPhoto() {
        AlertDialog.Builder(this).setTitle("¿Qué vas a fotografiar?")
            .setItems(arrayOf(
                "Molde en papel o imagen de molde (varias piezas)",
                "Prenda extendida sobre fondo liso (silueta)"
            )) { _, w ->
                photoKind = w
                AlertDialog.Builder(this).setTitle("Origen de la imagen")
                    .setItems(arrayOf("📷 Tomar foto ahora", "🖼 Elegir de la galería / capturas")) { _, s ->
                        if (s == 0) {
                            val f = File(cacheDir, "foto.jpg")
                            val u = FileProvider.getUriForFile(this, "com.ejemplo.moldes.fp", f)
                            photoUri = u
                            takePic.launch(u)
                        } else {
                            pickImg.launch("image/*")
                        }
                    }.show()
            }.show()
    }

    private fun onPhoto(uri: Uri) {
        val col = column()
        val tip = TextView(this)
        tip.text = if (photoKind == 0)
            "Consejo: foto desde arriba, pieza plana, fondo liso que contraste (papel claro sobre mesa oscura). Para imágenes con líneas, deben ser cerradas."
        else
            "Consejo: prenda plana, estirada y de frente, sobre fondo liso que contraste, foto desde arriba."
        col.addView(tip)
        col.addView(label(if (photoKind == 0) "Medida REAL de la pieza más alta (cm)" else "Largo REAL de la prenda de arriba a abajo (cm)"))
        val real = field("", true)
        real.hint = "ej. 50"
        col.addView(real)
        col.addView(label("Talla a la que corresponde"))
        val sp = spinner(project.sizeSet, max(0, project.sizeSet.indexOf(curSize)))
        col.addView(sp)
        AlertDialog.Builder(this).setTitle("Importar foto").setView(scrolled(col))
            .setPositiveButton("Detectar") { _, _ ->
                val cm = num(real, 0f)
                if (cm < 5f) {
                    toast("Escribe la medida real en cm")
                } else {
                    processPhoto(uri, cm, project.sizeSet[sp.selectedItemPosition])
                }
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun processPhoto(uri: Uri, realCm: Float, baseLabel: String) {
        toast("Analizando la imagen…")
        val kind = photoKind
        Thread {
            val bmp = Vision.decode(contentResolver, uri, 900)
            if (bmp == null) {
                runOnUiThread { toast("No pude leer la imagen") }
            } else {
                val cont = Vision.contours(bmp, kind == 1)
                if (cont.isEmpty()) {
                    runOnUiThread { toast("No detecté ninguna pieza. Usa un fondo liso que contraste y buena luz.") }
                } else {
                    Ai.ocr(bmp) { texts -> runOnUiThread { finishImport(bmp, cont, texts, realCm, baseLabel, kind) } }
                }
            }
        }.start()
    }

    private fun finishImport(bmp: Bitmap, cont: List<List<Pt>>, texts: List<Pair<String, Rect>>,
                             realCm: Float, baseLabel: String, kind: Int) {
        var maxH = 0f
        for (c in cont) {
            val b = Geo.bounds(c)
            maxH = max(maxH, b[3] - b[1])
        }
        if (maxH < 1f) {
            toast("No pude medir la imagen")
            return
        }
        val k = realCm / maxH
        val newNames = ArrayList<String>()
        val first = project.pieces.size
        if (kind == 1) {
            val full = Geo.normalize(cont[0].map { Pt(it.x * k, it.y * k) })
            val type = Assistant.classifySilhouette(full, Sizes.get(baseLabel))
            val b = Geo.bounds(full)
            val axis = (b[0] + b[2]) / 2f
            val half = Geo.clipHalf(full, Pt(axis, 0f), Pt(axis, 1f), false)
            val pants = type == "pantalon" || type == "short"
            val p = Piece(if (pants) "Pantalón delantero" else "Delantero (mitad)",
                if (pants) "pant_del" else "frente", if (pants) 2 else 1, !pants, false)
            p.setBase(Geo.normalize(half), baseLabel)
            project.pieces.add(p)
            newNames.add(p.name)
            if (project.garment.isEmpty()) project.garment = type
        } else {
            for (i in cont.indices) {
                val px = cont[i]
                val box = Geo.bounds(px)
                val txt = Assistant.textInside(texts, box)
                val role = Assistant.roleFromText(txt) ?: ""
                val meta = Catalog.meta(role)
                val nm = if (meta != null) meta.nombre else if (txt.isNotBlank()) txt.take(24) else "Pieza " + (i + 1)
                val p = Piece(nm, role, meta?.qty ?: 1, false, false)
                p.setBase(Geo.normalize(px.map { Pt(it.x * k, it.y * k) }), baseLabel)
                project.pieces.add(p)
            }
            Assistant.assignRoles(project)
            for (i in first until project.pieces.size) newNames.add(project.pieces[i].name)
        }
        try {
            val dir = File(filesDir, "img")
            dir.mkdirs()
            val f = File(dir, Store.safe(project.name) + "_" + System.currentTimeMillis() + ".jpg")
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            project.photos.add(PhotoRef(f.absolutePath, kind, newNames, System.currentTimeMillis()))
        } catch (e: Exception) {
        }
        val g = Assistant.guess(project)
        if (project.garment.isEmpty() && g.typeId != null) project.garment = g.typeId
        selPiece = first
        marker = null
        tab = 3
        needFit = true
        save()
        toast("Detecté " + (project.pieces.size - first) + " pieza(s)")
        refresh()
    }

    // ---------------------------------------------------------------- biblioteca de imágenes
    private fun libraryDialog() {
        val col = column()
        if (project.photos.isEmpty()) {
            val t = TextView(this)
            t.text = "Aún no hay imágenes. Usa 📷 Foto para importar un molde o una prenda."
            col.addView(t)
        }
        for (ph in project.photos.reversed()) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.setPadding(0, dp(8), 0, dp(8))
            val iv = ImageView(this)
            val o = BitmapFactory.Options()
            o.inSampleSize = 4
            val bm = try { BitmapFactory.decodeFile(ph.file, o) } catch (e: Throwable) { null }
            if (bm != null) iv.setImageBitmap(bm)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            row.addView(iv, LinearLayout.LayoutParams(dp(90), dp(90)))
            val info = TextView(this)
            val fecha = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(java.util.Date(ph.time))
            info.text = (if (ph.kind == 0) "Molde" else "Prenda extendida") + " · " + fecha + "\n" +
                ph.pieces.size + " pieza(s): " + ph.pieces.joinToString(", ")
            info.setPadding(dp(10), 0, dp(6), 0)
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            val view = Button(this)
            view.text = "Ver"
            view.setOnClickListener { showImage(ph.file) }
            row.addView(view)
            val del = Button(this)
            del.text = "🗑"
            del.setOnClickListener {
                File(ph.file).delete()
                project.photos.remove(ph)
                save()
                toast("Imagen quitada de la biblioteca (las piezas siguen en el proyecto)")
            }
            row.addView(del)
            col.addView(row)
        }
        AlertDialog.Builder(this).setTitle("🖼 Biblioteca de imágenes").setView(scrolled(col))
            .setPositiveButton("📷 Agregar") { _, _ -> importPhoto() }
            .setNegativeButton("Cerrar", null).show()
    }

    private fun showImage(path: String) {
        val iv = ImageView(this)
        iv.setImageBitmap(try { BitmapFactory.decodeFile(path) } catch (e: Throwable) { null })
        iv.adjustViewBounds = true
        AlertDialog.Builder(this).setView(iv).setPositiveButton("Cerrar", null).show()
    }

    // ---------------------------------------------------------------- trazo / ploteo
    private fun markerDialog() {
        if (project.pieces.isEmpty()) {
            toast("Primero crea o importa moldes")
            return
        }
        val col = column()
        col.addView(label("1) Ancho de la tela (cm)"))
        val w = field(f1(mkWidth), true)
        col.addView(w)
        val quick = LinearLayout(this)
        quick.orientation = LinearLayout.HORIZONTAL
        for (q in listOf(90, 110, 140, 150, 160, 180)) {
            val b = Button(this)
            b.text = q.toString()
            b.minWidth = 0
            b.minimumWidth = 0
            b.setPadding(dp(4), 0, dp(4), 0)
            b.setOnClickListener { w.setText(q.toString()) }
            quick.addView(b, LinearLayout.LayoutParams(0, dp(44), 1f))
        }
        col.addView(quick)

        col.addView(label("2) Moldes que entran en el trazo"))
        val checks = ArrayList<CheckBox>()
        for (p in project.pieces) {
            val c = CheckBox(this)
            c.text = p.name + "  (corta ×" + p.qty + ")"
            c.isChecked = !mkOff.contains(p)
            checks.add(c)
            col.addView(c)
        }
        val ab = LinearLayout(this)
        ab.orientation = LinearLayout.HORIZONTAL
        val allBtn = Button(this)
        allBtn.text = "Marcar todos"
        allBtn.setOnClickListener { for (c in checks) c.isChecked = true }
        val noneBtn = Button(this)
        noneBtn.text = "Quitar todos"
        noneBtn.setOnClickListener { for (c in checks) c.isChecked = false }
        ab.addView(allBtn, LinearLayout.LayoutParams(0, -2, 1f))
        ab.addView(noneBtn, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(ab)

        col.addView(label("3) Cuántas prendas por talla"))
        val qf = LinkedHashMap<String, EditText>()
        for (s in project.sizeSet) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            val t = TextView(this)
            t.text = "Talla " + s
            t.setTextColor(colorOfSize(s))
            t.setTypeface(t.typeface, Typeface.BOLD)
            row.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
            val e = field((mkQty[s] ?: (if (s == project.baseSize && totalGarments() == 0) 1 else 0)).toString(), false)
            e.inputType = InputType.TYPE_CLASS_NUMBER
            e.minWidth = dp(70)
            qf[s] = e
            row.addView(e)
            col.addView(row)
        }

        col.addView(label("4) Opciones"))
        val g = field(f1(mkGap), true)
        col.addView(label("Separación entre piezas (cm)"))
        col.addView(g)
        val mode = spinner(listOf("Tela abierta (1 capa, piezas enteras)", "Tela doblada (2 capas, piezas al doblez)"), if (mkFolded) 1 else 0)
        col.addView(mode)
        val bands = CheckBox(this)
        bands.text = "Una talla tras otra, por colores (como en el ploteo)"
        bands.isChecked = mkBands
        val r180 = CheckBox(this)
        r180.text = "Permitir giro 180° (tela sin dirección/pelo)"
        r180.isChecked = mkRot180
        val r90 = CheckBox(this)
        r90.text = "Permitir giros de 90° (rompe el hilo; solo tiras y tela lisa)"
        r90.isChecked = mkRot90
        col.addView(label("Hilo: las piezas siempre van con el hilo en el largo de la tela. El giro de 180° solo si la tela no tiene dirección ni pelo."))
        col.addView(bands)
        col.addView(r180)
        col.addView(r90)
        AlertDialog.Builder(this).setTitle("Trazo / ploteo").setView(scrolled(col))
            .setPositiveButton("▶ Calcular") { _, _ ->
                mkWidth = max(20f, num(w, mkWidth))
                mkGap = max(0f, num(g, mkGap))
                mkFolded = mode.selectedItemPosition == 1
                mkBands = bands.isChecked
                mkRot180 = r180.isChecked
                mkRot90 = r90.isChecked
                mkOff.clear()
                for (i in project.pieces.indices) if (!checks[i].isChecked) mkOff.add(project.pieces[i])
                for ((s, e) in qf) mkQty[s] = e.text.toString().toIntOrNull() ?: 0
                computeMarker()
            }.setNegativeButton("Cancelar", null).show()
    }

    /** Una tira más ancha que la tela se corta en partes iguales (con margen en el corte) en vez de girarla contra el hilo. */
    private fun splitIfWide(p: Piece, pts: List<Pt>, maxW: Float): List<List<Pt>> {
        val b = Geo.bounds(pts)
        val w = b[2] - b[0]
        val usable = maxW - 2f * project.margen - 0.6f
        val role = p.role
        val strip = role == "pretina" || role == "faja" || role == "puno" || role == "puno_pierna" ||
            role == "cuello" || role == "pie_cuello"
        if (!strip || p.fold || w <= usable || usable < 5f) return listOf(pts)
        val k = Math.ceil((w / usable).toDouble()).toInt()
        val res = ArrayList<List<Pt>>()
        for (i in 0 until k) {
            val xa = b[0] + w * i / k
            val xb = b[0] + w * (i + 1) / k
            var q = pts
            if (i > 0) q = Geo.clipHalf(q, Pt(xa, 0f), Pt(xa, 1f), false)
            if (i < k - 1) q = Geo.clipHalf(q, Pt(xb, 0f), Pt(xb, 1f), true)
            if (q.size >= 3) res.add(q)
        }
        return if (res.isEmpty()) listOf(pts) else res
    }

    private fun computeMarker() {
        val chosen = project.pieces.filter { !mkOff.contains(it) }
        if (chosen.isEmpty()) {
            toast("Elige al menos un molde")
            return
        }
        if (totalGarments() == 0) mkQty[project.baseSize] = 1
        val list = ArrayList<NPiece>()
        val effW = if (mkFolded) mkWidth / 2f else mkWidth
        var splits = 0
        for (s in project.sizeSet) {
            val q = mkQty[s] ?: 0
            for (gi in 0 until q) {
                for (p in chosen) {
                    val parts = splitIfWide(p, project.pts(p, s), effW)
                    if (parts.size > 1) splits++
                    val copies = if (!mkFolded) p.qty else if (p.fold) p.qty else (p.qty + 1) / 2
                    for (pi in parts.indices) {
                        val poly = cutPoly(p, parts[pi], !mkFolded)
                        val suffix = if (parts.size > 1) " (" + (pi + 1) + "/" + parts.size + ")" else ""
                        for (c in 0 until copies) {
                            val pp = if (!mkFolded && !p.fold && c % 2 == 1) Geo.flipH(poly) else poly
                            list.add(NPiece(p.name + suffix + " T" + s, s, pp, p.fold && mkFolded))
                        }
                    }
                }
            }
        }
        if (splits > 0) toast("Pretinas, fajas y puños más largos que la tela se cortan en partes (llevan costura) para no ir contra el hilo")
        toast("Calculando el trazo…")
        val width = effW
        val order: List<String>? = if (mkBands) project.sizeSet.toList() else null
        Thread {
            val r = Nesting.run(list, width, mkGap, mkRot180, mkRot90, mkFolded, order)
            runOnUiThread {
                marker = r
                tab = 2
                needFit = true
                if (r.failed.isNotEmpty()) toast("No caben en ese ancho (usa una tela más ancha): " + r.failed.take(3).joinToString(", "))
                refresh()
            }
        }.start()
    }

    // ---------------------------------------------------------------- exportar
    private fun exportDialog() {
        val items = cad.items
        if (items.isEmpty()) {
            toast("No hay nada que exportar")
            return
        }
        val suffix = when (tab) {
            0 -> "moldes_T" + curSize
            1 -> "escalado"
            else -> "trazo"
        }
        val name = Store.safe(project.name) + "_" + suffix
        AlertDialog.Builder(this).setTitle("Exportar lo que ves (escala 1:1)")
            .setItems(arrayOf(
                "PDF en una sola hoja grande (plotter)",
                "PDF en hojas A4 para imprimir y pegar",
                "DXF (otros programas de patronaje, mm)"
            )) { _, w ->
                val its = cad.items
                val txs = cad.texts
                when (w) {
                    0 -> {
                        pendingWrite = { os -> Export.scenePdf(os, its, txs) }
                        savePdf.launch(name + ".pdf")
                    }
                    1 -> {
                        pendingWrite = { os -> Export.tiledPdf(os, its, txs) }
                        savePdf.launch(name + "_A4.pdf")
                    }
                    else -> {
                        pendingWrite = { os -> Export.dxf(os, its) }
                        saveDxf.launch(name + ".dxf")
                    }
                }
            }.show()
    }

    // ---------------------------------------------------------------- proyectos y menú
    private fun showMenu(anchor: View) {
        val m = PopupMenu(this, anchor)
        m.menu.add(0, 1, 0, "📁 Proyectos")
        m.menu.add(0, 2, 1, "🖼 Biblioteca de imágenes")
        m.menu.add(0, 3, 2, "🔢 Tallas del proyecto")
        m.menu.add(0, 4, 3, "✂️ Margen de costura")
        m.menu.add(0, 5, 4, "💾 Guardar copia (.json)")
        m.menu.add(0, 6, 5, "📂 Abrir copia (.json)")
        m.menu.add(0, 7, 6, "ℹ️ Acerca de")
        m.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> projectsDialog()
                2 -> libraryDialog()
                3 -> sizesDialog()
                4 -> marginDialog()
                5 -> {
                    pendingWrite = { os -> os.write(Store.toJson(project).toByteArray(Charsets.UTF_8)) }
                    saveJson.launch(Store.safe(project.name) + ".json")
                }
                6 -> openJson.launch(arrayOf("application/json", "*/*"))
                7 -> toast("Moldes CAD v5 · patrón paso a paso, escalado, trazo y maniquí 3D")
            }
            true
        }
        m.show()
    }

    private fun importJson(uri: Uri) {
        try {
            val s = contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: return
            val p = Store.fromJson(s)
            setProject(p)
            save()
            refresh()
            toast("Proyecto abierto: " + p.name)
        } catch (e: Exception) {
            toast("Archivo no válido")
        }
    }

    private fun projectsDialog() {
        val names = Store.names(this)
        val opts = ArrayList<String>()
        opts.add("➕ Proyecto nuevo")
        opts.add("✏️ Renombrar este proyecto")
        for (n in names) opts.add((if (n == project.name) "● " else "") + n)
        AlertDialog.Builder(this).setTitle("Proyectos")
            .setItems(opts.toTypedArray()) { _, w ->
                when (w) {
                    0 -> {
                        val e = field("Prenda " + (names.size + 1), false)
                        AlertDialog.Builder(this).setTitle("Nombre del proyecto").setView(e)
                            .setPositiveButton("Crear") { _, _ ->
                                save()
                                Sizes.custom = null
                                setProject(Project(e.text.toString().ifBlank { "Prenda" }))
                                save()
                                tab = 0
                                refresh()
                            }.setNegativeButton("Cancelar", null).show()
                    }
                    1 -> {
                        val e = field(project.name, false)
                        AlertDialog.Builder(this).setTitle("Renombrar").setView(e)
                            .setPositiveButton("OK") { _, _ ->
                                Store.delete(this, project.name)
                                project.name = e.text.toString().ifBlank { project.name }
                                save()
                                refresh()
                            }.setNegativeButton("Cancelar", null).show()
                    }
                    else -> {
                        val n = names[w - 2]
                        val p = Store.load(this, n)
                        if (p != null) {
                            save()
                            setProject(p)
                            save()
                            tab = 0
                            refresh()
                        }
                    }
                }
            }
            .setNegativeButton("Cerrar", null)
            .setNeutralButton("🗑 Borrar proyecto") { _, _ ->
                AlertDialog.Builder(this).setTitle("¿Borrar “" + project.name + "”?")
                    .setPositiveButton("Borrar") { _, _ ->
                        Store.delete(this, project.name)
                        Sizes.custom = null
                        setProject(Project("Mi prenda"))
                        save()
                        refresh()
                    }.setNegativeButton("Cancelar", null).show()
            }.show()
    }

    private fun sizesDialog() {
        val all = ArrayList<String>(Sizes.labels)
        if (Sizes.custom != null) all.add(0, Sizes.CUSTOM)
        val checked = BooleanArray(all.size) { project.sizeSet.contains(all[it]) }
        AlertDialog.Builder(this).setTitle("Tallas del proyecto")
            .setMultiChoiceItems(all.toTypedArray(), checked) { _, i, c -> checked[i] = c }
            .setPositiveButton("Aplicar") { _, _ ->
                val ns = ArrayList<String>()
                for (i in all.indices) if (checked[i]) ns.add(all[i])
                if (ns.isEmpty()) {
                    toast("Deja al menos una talla")
                } else {
                    project.sizeSet.clear()
                    project.sizeSet.addAll(ns)
                    if (!ns.contains(project.baseSize)) project.baseSize = ns[0]
                    if (!ns.contains(curSize)) curSize = project.baseSize
                    scaleSel.retainAll(ns.toSet())
                    if (scaleSel.isEmpty()) scaleSel.add(project.baseSize)
                    needFit = true
                    save()
                    refresh()
                }
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun marginDialog() {
        val e = field(f1(project.margen), true)
        AlertDialog.Builder(this).setTitle("Margen de costura (cm)").setView(e)
            .setMessage("Se dibuja como línea punteada y se usa en el trazo y la exportación (piezas que no lo incluyen).")
            .setPositiveButton("OK") { _, _ ->
                project.margen = max(0f, num(e, project.margen))
                save()
                refresh()
            }.setNegativeButton("Cancelar", null).show()
    }

    // ---------------------------------------------------------------- asistente
    private fun addText(t: String, size: Float = 15f, bold: Boolean = false, color: Int = Color.parseColor("#263238")): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = size
        v.setTextColor(color)
        if (bold) v.setTypeface(v.typeface, Typeface.BOLD)
        v.setPadding(0, dp(6), 0, dp(2))
        panel.addView(v)
        return v
    }

    private fun addButton(t: String, click: () -> Unit) {
        val b = Button(this)
        b.text = t
        b.isAllCaps = false
        b.setOnClickListener { click() }
        panel.addView(b, LinearLayout.LayoutParams(-1, -2))
    }

    private fun buildAssistant() {
        panel.removeAllViews()
        addText("🧠 Asistente de moldes", 20f, true, TEAL)
        if (project.pieces.isEmpty()) {
            addText("Todavía no hay piezas. Puedo crearlas por medidas o leerlas desde una foto.")
            addButton("📏 Crear por medidas") { measuresDialog(project.garment) }
            addButton("➕ Prenda estándar (tallas 2–16 / adulto)") { newGarmentDialog() }
            addButton("📷 Importar desde foto") { importPhoto() }
            addButton("🖼 Biblioteca de imágenes") { libraryDialog() }
            return
        }
        val tl = Telas.get(project.tela)
        addText("Tela: " + tl.nombre + " · margen " + f1(project.margen) + " cm", 14f, true)
        addText(tl.nota + " Los moldes generados ya incluyen " + tl.encoge.toInt() + "% de encogimiento.", 13f)
        val g = Assistant.guess(project)
        val chosen = Catalog.get(project.garment)
        val typeId = chosen?.id ?: g.typeId
        if (chosen != null) {
            addText("Prenda: " + chosen.nombre, 17f, true)
        } else if (g.typeId != null) {
            addText("Prenda probable: " + (Catalog.get(g.typeId)?.nombre ?: "") + " (" + g.conf + "%)", 17f, true)
            addText(g.why)
        } else {
            addText("No pude reconocer la prenda. ¿Qué prenda es?", 17f, true)
        }
        addButton(if (chosen == null) "✔ Elegir / confirmar tipo de prenda" else "↻ Cambiar tipo de prenda") { garmentTypeDialog() }

        if (typeId != null) {
            val t = Catalog.get(typeId)!!
            addText("Piezas de " + t.nombre, 16f, true)
            val have = HashSet<String>()
            for (p in project.pieces) have.add(p.role)
            for (s in t.specs) {
                val ok = have.contains(s.role)
                val line = (if (ok) "✅ " else if (s.req) "❌ " else "➖ ") + s.nombre + " ×" + s.qty +
                    (if (s.fold) " (al doblez)" else "") + (if (!s.req) "  · opcional" else "")
                addText(line)
                if (!ok && Drafting.canGenerate(typeId, s.role)) {
                    addButton("   Generar “" + s.nombre + "” con las medidas") { generateMissing(typeId, s.role) }
                }
            }
            val miss = Assistant.missing(typeId, project).filter { it.req }
            if (miss.isEmpty()) {
                addText("✔ Tienes todas las piezas necesarias.", 15f, false, Color.parseColor("#2E7D32"))
            } else {
                addText("Faltan: " + miss.joinToString(", ") { it.nombre } +
                    (if (!t.generable) ". Para este tipo solo puedo darte la guía de piezas; agrégalas con 📷 Foto o ✏️." else ""),
                    15f, false, Color.parseColor("#C62828"))
            }
        }

        addText("Sugerencias", 16f, true)
        val noRole = project.pieces.filter { it.role.isEmpty() }
        if (noRole.isNotEmpty()) addText("• Dime qué son: " + noRole.joinToString(", ") { it.name } + " (toca la pieza y ⚙️ Pieza).")
        if (project.pieces.any { !it.incluyeMargen } && project.margen > 0f) {
            addText("• Los moldes no incluyen margen: se añaden " + f1(project.margen) + " cm al trazo y la exportación.")
        }
        if (project.pieces.any { it.name.contains("mitad") || it.name.contains("Silueta") }) {
            addText("• Venía de una prenda extendida: es solo la mitad. Si tiene mangas pegadas, sepáralas con ✂️ Dividir.")
        }
        addText("• Revisa las medidas con 📐 Medir y 📋 Cotas; ajusta con ✏️ Editar.")
        addText("• Luego mira 🧵 Escalado (tallas superpuestas) y Trazo (consumo de tela).")
        addButton("📷 Agregar pieza desde foto") { importPhoto() }
        addButton("🖼 Biblioteca de imágenes (" + project.photos.size + ")") { libraryDialog() }
    }

    private fun garmentTypeDialog() {
        val types = Catalog.types
        AlertDialog.Builder(this).setTitle("¿Qué prenda es?")
            .setItems(types.map { it.nombre }.toTypedArray()) { _, w ->
                project.garment = types[w].id
                Assistant.assignRoles(project)
                save()
                refresh()
            }.show()
    }

    private fun generateMissing(typeId: String, role: String) {
        val p = Drafting.single(typeId, role, project.sizeSet, project.baseSize, Telas.get(project.tela))
        if (p == null) {
            toast("No pude generar esa pieza")
            return
        }
        project.pieces.add(p)
        selPiece = project.pieces.size - 1
        needFit = true
        save()
        toast("Pieza agregada: " + p.name)
        refresh()
    }
}
