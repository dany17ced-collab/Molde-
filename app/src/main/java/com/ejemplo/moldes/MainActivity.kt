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
    
    private val todasLasTallas = arrayOf("2", "4", "6", "8", "10", "12", "14", "16", "S", "M", "L", "XL")
    private var checkboxesTallas = mutableMapOf<String, CheckBox>()
    private lateinit var spinnerTallaBase: Spinner
    private lateinit var spinnerPrenda: Spinner
    private lateinit var inputPecho: EditText
    private lateinit var inputLargo: EditText
    private lateinit var inputManga: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        containerPrincipal = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        scroll.addView(containerPrincipal)
        setContentView(scroll)
        mostrarPantallaMenu()
    }

    private fun mostrarPantallaMenu() {
        containerPrincipal.removeAllViews()
        val titulo = TextView(this).apply {
            text = "CAD Textil Avanzado"
            textSize = 26f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.parseColor("#0f766e")); setPadding(0, 0, 0, 30)
        }
        
        val btnConfig = Button(this).apply { 
            text = "1. Crear y Escalar Moldes"; setPadding(0, 30, 0, 30); 
            setOnClickListener { mostrarPantallaConfiguracion() } 
        }
        
        val btnPloteo = Button(this).apply { 
            text = "2. Ploteo en Tela (Nesting)"; setPadding(0, 30, 0, 30); 
            setOnClickListener { mostrarPantallaMoldes() } 
        }

        moldView = MoldView(this)
        containerPrincipal.addView(titulo)
        containerPrincipal.addView(btnConfig)
        containerPrincipal.addView(btnPloteo)
        containerPrincipal.addView(moldView, LinearLayout.LayoutParams(-1, 1600))
        moldView.mostrarMenuPrincipal()
    }

    private fun mostrarPantallaConfiguracion() {
        containerPrincipal.removeAllViews()
        val titulo = TextView(this).apply { text = "1. Crear y Escalar"; textSize = 22f; setTypeface(typeface, android.graphics.Typeface.BOLD) }
        val btnVolver = Button(this).apply { text = "< Volver"; setOnClickListener { mostrarPantallaMenu() } }

        spinnerPrenda = Spinner(this)
        spinnerPrenda.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, arrayOf("Pijama (Polo V)", "Polo Redondo", "Pantalón"))

        spinnerTallaBase = Spinner(this)
        spinnerTallaBase.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, todasLasTallas)
        spinnerTallaBase.setSelection(3)

        val layoutLabels = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        layoutLabels.addView(TextView(this).apply { text = "Pecho (cm)"; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        layoutLabels.addView(TextView(this).apply { text = "Largo (cm)"; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        layoutLabels.addView(TextView(this).apply { text = "Manga (cm)"; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })

        val layoutInputs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        inputPecho = EditText(this).apply { setText("66") }
        inputLargo = EditText(this).apply { setText("50") }
        inputManga = EditText(this).apply { setText("14") }
        layoutInputs.addView(inputPecho, LinearLayout.LayoutParams(0, -2, 1f))
        layoutInputs.addView(inputLargo, LinearLayout.LayoutParams(0, -2, 1f))
        layoutInputs.addView(inputManga, LinearLayout.LayoutParams(0, -2, 1f))

        val gridTallas = GridLayout(this).apply { columnCount = 4 }
        checkboxesTallas.clear()
        for (talla in todasLasTallas) {
            val cb = CheckBox(this).apply { text = talla; isChecked = (talla == "8" || talla == "10" || talla == "12") }
            checkboxesTallas[talla] = cb
            gridTallas.addView(cb)
        }

        val btnVerMoldes = Button(this).apply {
            text = "Generar y Ver Escalado"
            setBackgroundColor(android.graphics.Color.parseColor("#0f766e")); setTextColor(android.graphics.Color.WHITE)
            setOnClickListener {
                val tallas = mutableListOf<String>()
                for ((t, cb) in checkboxesTallas) if (cb.isChecked) tallas.add(t)
                if (tallas.isEmpty()) return@setOnClickListener
                moldView.configurarY_DibujarGrading(spinnerPrenda.selectedItem.toString(), spinnerTallaBase.selectedItem.toString(), inputPecho.text.toString().toFloatOrNull() ?: 66f, inputLargo.text.toString().toFloatOrNull() ?: 50f, inputManga.text.toString().toFloatOrNull() ?: 14f, tallas)
            }
        }
        
        val btnEditar = Button(this).apply {
            text = "✏️ Modo Edición (Arrastrar puntos)"
            setBackgroundColor(android.graphics.Color.parseColor("#FF9800"))
            setOnClickListener { moldView.toggleModoEdicion() }
        }

        containerPrincipal.addView(titulo); containerPrincipal.addView(btnVolver); containerPrincipal.addView(spinnerPrenda); containerPrincipal.addView(spinnerTallaBase)
        containerPrincipal.addView(layoutLabels); containerPrincipal.addView(layoutInputs); containerPrincipal.addView(gridTallas); containerPrincipal.addView(btnVerMoldes); containerPrincipal.addView(btnEditar)
        containerPrincipal.addView(moldView, LinearLayout.LayoutParams(-1, 1200))
    }

    private fun mostrarPantallaMoldes() {
        containerPrincipal.removeAllViews()
        val titulo = TextView(this).apply { text = "2. Ploteo en Tela"; textSize = 22f; setTypeface(typeface, android.graphics.Typeface.BOLD) }
        val btnVolver = Button(this).apply { text = "< Volver"; setOnClickListener { mostrarPantallaMenu() } }
        
        val labelTela = TextView(this).apply { text = "Ancho de la tela (cm):"; setPadding(0, 20, 0, 0) }
        val inputAnchoTela = EditText(this).apply { setText("150") }
        
        val btnTrazo = Button(this).apply {
            text = "🧩 Calcular Ploteo"
            setBackgroundColor(android.graphics.Color.parseColor("#0f766e")); setTextColor(android.graphics.Color.WHITE)
            setOnClickListener { moldView.dibujarNesting(inputAnchoTela.text.toString().toFloatOrNull() ?: 150f) }
        }
        val btnPdf = Button(this).apply {
            text = "🖨️ Exportar a PDF"
            setOnClickListener {
                if (moldView.width > 0 && moldView.height > 0) {
                    val bitmap = Bitmap.createBitmap(moldView.width, moldView.height, Bitmap.Config.ARGB_8888)
                    moldView.draw(Canvas(bitmap))
                    PrintHelper(this@MainActivity).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }.printBitmap("Ploteo", bitmap)
                }
            }
        }
        moldView = MoldView(this)
        containerPrincipal.addView(titulo); containerPrincipal.addView(btnVolver); containerPrincipal.addView(labelTela); containerPrincipal.addView(inputAnchoTela); containerPrincipal.addView(btnTrazo); containerPrincipal.addView(btnPdf)
        containerPrincipal.addView(moldView, LinearLayout.LayoutParams(-1, 2000))
    }
}
