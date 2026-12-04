package com.ejemplo.moldes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.print.PrintHelper

class MainActivity : AppCompatActivity() {
    private lateinit var moldView: MoldView
    private lateinit var containerPrincipal: LinearLayout
    
    // Lista completa de tallas
    private val todasLasTallas = arrayOf("2", "4", "6", "8", "10", "12", "14", "16", "S", "M", "L", "XL")
    private var checkboxesTallas = mutableMapOf<String, CheckBox>()
    private lateinit var spinnerTallaBase: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val scroll = ScrollView(this)
        containerPrincipal = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        scroll.addView(containerPrincipal)
        setContentView(scroll)

        mostrarPantallaConfiguracion()
    }

    private fun mostrarPantallaConfiguracion() {
        containerPrincipal.removeAllViews()

        val titulo = TextView(this).apply {
            text = "CAD Textil: Configuración"
            textSize = 24f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.parseColor("#0f766e"))
            setPadding(0, 0, 0, 30)
        }

        val lblPrenda = TextView(this).apply { text = "1. Tipo de Prenda:" }
        val spinPrenda = Spinner(this)
        spinPrenda.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, arrayOf("Pijama (Polo V)", "Polo Redondo", "Pantalón"))

        // --- NUEVO: Selección de Talla Base ---
        val lblTallaBase = TextView(this).apply { text = "\n2. Talla de las medidas que vas a ingresar:" }
        spinnerTallaBase = Spinner(this)
        spinnerTallaBase.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, todasLasTallas)
        spinnerTallaBase.setSelection(3) // Por defecto en talla 8

        val lblMedidas = TextView(this).apply { text = "\n3. Medidas Base (cm):"; setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(0,20,0,10) }
        
        val layoutMedidas = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val inputPecho = EditText(this).apply { hint = "Pecho"; setText("66") }
        val inputLargo = EditText(this).apply { hint = "Largo"; setText("50") }
        val inputManga = EditText(this).apply { hint = "Manga"; setText("14") }
        
        layoutMedidas.addView(inputPecho, LinearLayout.LayoutParams(0, -2, 1f))
        layoutMedidas.addView(inputLargo, LinearLayout.LayoutParams(0, -2, 1f))
        layoutMedidas.addView(inputManga, LinearLayout.LayoutParams(0, -2, 1f))

        // --- NUEVO: Grid de Tallas para Escalar ---
        val lblTallas = TextView(this).apply { text = "\n4. Selecciona las tallas a generar:"; setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(0,20,0,10) }
        
        val gridTallas = GridLayout(this).apply { columnCount = 4 } // 4 columnas
        checkboxesTallas.clear()

        for (talla in todasLasTallas) {
            val cb = CheckBox(this).apply {
                text = talla
                isChecked = (talla == "8" || talla == "10" || talla == "12") // Por defecto marcamos algunas de niño
            }
            checkboxesTallas[talla] = cb
            gridTallas.addView(cb)
        }

        val btnVerMoldes = Button(this).apply {
            text = "Ir a Moldes Escalados"
            setBackgroundColor(android.graphics.Color.parseColor("#0f766e"))
            setTextColor(android.graphics.Color.WHITE)
            setPadding(0, 30, 0, 30)
            setOnClickListener {
                val tallasSeleccionadas = mutableListOf<String>()
                for ((talla, cb) in checkboxesTallas) {
                    if (cb.isChecked) tallasSeleccionadas.add(talla)
                }

                if (tallasSeleccionadas.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Selecciona al menos una talla", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                mostrarPantallaMoldes(
                    tipo = spinPrenda.selectedItem.toString(),
                    tallaBase = spinnerTallaBase.selectedItem.toString(),
                    pechoBase = inputPecho.text.toString().toFloatOrNull() ?: 66f,
                    largoBase = inputLargo.text.toString().toFloatOrNull() ?: 50f,
                    mangaBase = inputManga.text.toString().toFloatOrNull() ?: 14f,
                    tallasA_Generar = tallasSeleccionadas
                )
            }
        }

        containerPrincipal.addView(titulo)
        containerPrincipal.addView(lblPrenda)
        containerPrincipal.addView(spinPrenda)
        containerPrincipal.addView(lblTallaBase)
        containerPrincipal.addView(spinnerTallaBase)
        containerPrincipal.addView(lblMedidas)
        containerPrincipal.addView(layoutMedidas)
        containerPrincipal.addView(lblTallas)
        containerPrincipal.addView(gridTallas)
        containerPrincipal.addView(btnVerMoldes)
    }

    private fun mostrarPantallaMoldes(tipo: String, tallaBase: String, pechoBase: Float, largoBase: Float, mangaBase: Float, tallasA_Generar: List<String>) {
        containerPrincipal.removeAllViews()

        val titulo = TextView(this).apply {
            text = "Moldes: $tipo (Base: Talla $tallaBase)"
            textSize = 20f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        val btnVolver = Button(this).apply {
            text = "< Volver a Configuración"
            setOnClickListener { mostrarPantallaConfiguracion() }
        }

        val btnVerGrading = Button(this).apply {
            text = "Ver Moldes Escalados (Superpuestos)"
            setOnClickListener {
                moldView.dibujarGrading(tipo, tallaBase, pechoBase, largoBase, mangaBase, tallasA_Generar)
            }
        }

        val lblTela = TextView(this).apply { text = "\nTrazo en Tela (Nesting):"; setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(0,30,0,10) }
        
        val layoutTela = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val inputAnchoTela = EditText(this).apply { hint = "Ancho tela cm"; setText("150") }
        
        val btnTrazo = Button(this).apply {
            text = "Acomodar Todo"
            setBackgroundColor(android.graphics.Color.parseColor("#c0392b"))
            setTextColor(android.graphics.Color.WHITE)
            setOnClickListener {
                val ancho = inputAnchoTela.text.toString().toFloatOrNull() ?: 150f
                moldView.dibujarNesting(tipo, tallaBase, pechoBase, largoBase, mangaBase, tallasA_Generar, ancho)
            }
        }
        
        layoutTela.addView(inputAnchoTela, LinearLayout.LayoutParams(0, -2, 1f))
        layoutTela.addView(btnTrazo, LinearLayout.LayoutParams(0, -2, 1f))

        val btnPdf = Button(this).apply {
            text = "Exportar a PDF / Imprimir"
            setOnClickListener {
                if (moldView.width > 0 && moldView.height > 0) {
                    val bitmap = Bitmap.createBitmap(moldView.width, moldView.height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    moldView.draw(canvas)
                    val printHelper = PrintHelper(this@MainActivity)
                    printHelper.scaleMode = PrintHelper.SCALE_MODE_FIT
                    printHelper.printBitmap("Molde_Profesional", bitmap)
                }
            }
        }

        moldView = MoldView(this)

        containerPrincipal.addView(titulo)
        containerPrincipal.addView(btnVolver)
        containerPrincipal.addView(btnVerGrading)
        containerPrincipal.addView(lblTela)
        containerPrincipal.addView(layoutTela)
        containerPrincipal.addView(btnPdf)
        
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2200)
        containerPrincipal.addView(moldView, params)
        
        moldView.dibujarGrading(tipo, tallaBase, pechoBase, largoBase, mangaBase, tallasA_Generar)
    }
}
