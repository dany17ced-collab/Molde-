package com.ejemplo.moldes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.print.PrintHelper
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var moldView: MoldView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }

        val titulo = TextView(this).apply {
            text = "Moldes CAD Pro (v3.0)"
            textSize = 24f
            setPadding(0, 0, 0, 30)
        }

        val spinPrenda = Spinner(this)
        spinPrenda.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, arrayOf("Polo / Camiseta", "Pantalón", "Short"))

        val lblTalla = TextView(this).apply { text = "Talla (Autocompleta medidas):"; setPadding(0, 20, 0, 0) }
        val spinTalla = Spinner(this)
        val tallasDisponibles = arrayOf("2 (Niño)", "4 (Niño)", "6 (Niño)", "8 (Niño)", "10 (Niño)", "12 (Niño)", "S (Adulto)", "M (Adulto)", "L (Adulto)", "XL (Adulto)")
        spinTalla.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, tallasDisponibles)

        val inputPecho = EditText(this).apply { hint = "Contorno Pecho/Cadera (cm)"; setText("54") }
        val inputLargo = EditText(this).apply { hint = "Largo total (cm)"; setText("38") }
        val inputManga = EditText(this).apply { hint = "Largo Manga (cm)"; setText("11") }
        val inputMargen = EditText(this).apply { hint = "Margen de costura (cm)"; setText("1.0") }
        
        val lblTela = TextView(this).apply { text = "--- Opciones de Tela ---"; setPadding(0, 20, 0, 0) }
        val inputAnchoTela = EditText(this).apply { hint = "Ancho de tela (cm)"; setText("150") }

        spinTalla.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                when (spinTalla.selectedItem.toString()) {
                    "2 (Niño)"  -> { inputPecho.setText("54");  inputLargo.setText("38"); inputManga.setText("11") }
                    "4 (Niño)"  -> { inputPecho.setText("58");  inputLargo.setText("42"); inputManga.setText("12") }
                    "6 (Niño)"  -> { inputPecho.setText("62");  inputLargo.setText("46"); inputManga.setText("13") }
                    "8 (Niño)"  -> { inputPecho.setText("66");  inputLargo.setText("50"); inputManga.setText("14") }
                    "10 (Niño)" -> { inputPecho.setText("70");  inputLargo.setText("54"); inputManga.setText("15") }
                    "12 (Niño)" -> { inputPecho.setText("74");  inputLargo.setText("58"); inputManga.setText("16") }
                    "S (Adulto)"  -> { inputPecho.setText("92");  inputLargo.setText("68"); inputManga.setText("20") }
                    "M (Adulto)"  -> { inputPecho.setText("100"); inputLargo.setText("70"); inputManga.setText("22") }
                    "L (Adulto)"  -> { inputPecho.setText("108"); inputLargo.setText("72"); inputManga.setText("23") }
                    "XL (Adulto)" -> { inputPecho.setText("116"); inputLargo.setText("74"); inputManga.setText("24") }
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val btnGenerar = Button(this).apply {
            text = "1. Generar Piezas Sueltas"
            setPadding(0, 30, 0, 30)
            setOnClickListener {
                moldView.dibujarPiezas(
                    tipo = spinPrenda.selectedItem.toString(),
                    pecho = inputPecho.text.toString().toFloatOrNull() ?: 92f,
                    largo = inputLargo.text.toString().toFloatOrNull() ?: 70f,
                    manga = inputManga.text.toString().toFloatOrNull() ?: 21f,
                    margen = inputMargen.text.toString().toFloatOrNull() ?: 1f,
                    modoTela = false
                )
            }
        }

        val btnTrazo = Button(this).apply {
            text = "2. Trazo en Tela Inteligente (Nesting)"
            setPadding(0, 30, 0, 30)
            setOnClickListener {
                moldView.dibujarPiezas(
                    tipo = spinPrenda.selectedItem.toString(),
                    pecho = inputPecho.text.toString().toFloatOrNull() ?: 92f,
                    largo = inputLargo.text.toString().toFloatOrNull() ?: 70f,
                    manga = inputManga.text.toString().toFloatOrNull() ?: 21f,
                    margen = inputMargen.text.toString().toFloatOrNull() ?: 1f,
                    modoTela = true,
                    anchoTela = inputAnchoTela.text.toString().toFloatOrNull() ?: 150f
                )
            }
        }

        // --- BOTÓN DE EXPORTAR PDF CORREGIDO ---
        val btnPdf = Button(this).apply {
            text = "3. Exportar a PDF / Imprimir"
            setPadding(0, 30, 0, 30)
            setOnClickListener {
                if (moldView.width > 0 && moldView.height > 0) {
                    // Tomamos una "foto" de alta resolución del lienzo
                    val bitmap = Bitmap.createBitmap(moldView.width, moldView.height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    moldView.draw(canvas)
                    
                    // Enviamos la foto al servicio de impresión de Android
                    val printHelper = PrintHelper(this@MainActivity)
                    printHelper.scaleMode = PrintHelper.SCALE_MODE_FIT
                    printHelper.printBitmap("Molde_CAD", bitmap)
                } else {
                    Toast.makeText(this@MainActivity, "Primero genera el molde para poder imprimir", Toast.LENGTH_SHORT).show()
                }
            }
        }

        moldView = MoldView(this)
        
        layout.addView(titulo)
        layout.addView(spinPrenda)
        layout.addView(lblTalla)
        layout.addView(spinTalla)
        layout.addView(inputPecho)
        layout.addView(inputLargo)
        layout.addView(inputManga)
        layout.addView(inputMargen)
        layout.addView(btnGenerar)
        layout.addView(lblTela)
        layout.addView(inputAnchoTela)
        layout.addView(btnTrazo)
        layout.addView(btnPdf)
        
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2500)
        layout.addView(moldView, params)

        scroll.addView(layout)
        setContentView(scroll)
    }
}
