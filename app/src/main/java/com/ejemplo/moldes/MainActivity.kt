package com.ejemplo.moldes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.print.PrintHelper

class MainActivity : AppCompatActivity() {
    private lateinit var moldView: MoldView
    private var imagenCargada: Bitmap? = null

    private val getContent = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val inputStream = contentResolver.openInputStream(uri)
            val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
            if (bitmap != null) {
                imagenCargada = bitmap
                moldView.cargarImagenParaTrazar(bitmap)
                Toast.makeText(this, "Foto cargada. Dibuja el contorno con el dedo.", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        val titulo = TextView(this).apply {
            text = "CAD Textil Profesional"
            textSize = 26f
            setPadding(0, 0, 0, 30)
            setTextColor(android.graphics.Color.parseColor("#0f766e"))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        // --- SECCIÓN 1: MOLDES MATEMÁTICOS ---
        val tituloMath = TextView(this).apply { text = "1. Generador de Moldes por Medidas"; textSize = 18f; setPadding(0,0,0,10); setTypeface(typeface, android.graphics.Typeface.BOLD) }
        
        val spinPrenda = Spinner(this)
        spinPrenda.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, arrayOf("Polo / Camiseta", "Pantalón", "Short"))

        val spinTalla = Spinner(this)
        val tallasDisponibles = arrayOf("2 (Niño)", "4 (Niño)", "6 (Niño)", "8 (Niño)", "10 (Niño)", "12 (Niño)", "S (Adulto)", "M (Adulto)", "L (Adulto)", "XL (Adulto)")
        spinTalla.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, tallasDisponibles)

        val lblPecho = TextView(this).apply { text = "Contorno Pecho (cm):" }
        val inputPecho = EditText(this).apply { setText("54") }
        
        val lblLargo = TextView(this).apply { text = "Largo Total (cm):" }
        val inputLargo = EditText(this).apply { setText("38") }
        
        val lblManga = TextView(this).apply { text = "Largo Manga (cm):" }
        val inputManga = EditText(this).apply { setText("11") }
        
        val lblMargen = TextView(this).apply { text = "Margen de costura (cm):" }
        val inputMargen = EditText(this).apply { setText("1.0") }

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

        val btnGenerarMath = Button(this).apply {
            text = "Generar Moldes Matemáticos"
            setBackgroundColor(android.graphics.Color.parseColor("#0f766e"))
            setTextColor(android.graphics.Color.WHITE)
            setOnClickListener {
                moldView.dibujarPiezasMatematicas(
                    tipo = spinPrenda.selectedItem.toString(),
                    pecho = inputPecho.text.toString().toFloatOrNull() ?: 92f,
                    largo = inputLargo.text.toString().toFloatOrNull() ?: 70f,
                    manga = inputManga.text.toString().toFloatOrNull() ?: 21f,
                    margen = inputMargen.text.toString().toFloatOrNull() ?: 1f
                )
            }
        }

        // --- SECCIÓN 2: ESCÁNER DE MOLDES ---
        val tituloEscaner = TextView(this).apply { text = "\n2. Escáner de Moldes (Foto + Trazo)"; textSize = 18f; setPadding(0,30,0,10); setTypeface(typeface, android.graphics.Typeface.BOLD) }
        
        val btnCargarFoto = Button(this).apply {
            text = "📷 Cargar Foto de Molde"
            setOnClickListener { getContent.launch("image/*") }
        }

        val lblAnchoReal = TextView(this).apply { text = "Ancho del molde real (cm):" }
        val inputAnchoReal = EditText(this).apply { setText("50") }
        
        val lblLargoReal = TextView(this).apply { text = "Largo del molde real (cm):" }
        val inputLargoReal = EditText(this).apply { setText("70") }
        
        val btnCalibrar = Button(this).apply {
            text = "📏 Calibrar y Suavizar Trazo"
            setBackgroundColor(android.graphics.Color.parseColor("#c0392b"))
            setTextColor(android.graphics.Color.WHITE)
            setOnClickListener {
                val anchoReal = inputAnchoReal.text.toString().toFloatOrNull() ?: 50f
                val largoReal = inputLargoReal.text.toString().toFloatOrNull() ?: 70f
                moldView.calibrarEscala2D(anchoReal, largoReal)
            }
        }

        // --- SECCIÓN 3: TELA Y EXPORTACIÓN ---
        val tituloTela = TextView(this).apply { text = "\n3. Trazo y Exportación"; textSize = 18f; setPadding(0,30,0,10); setTypeface(typeface, android.graphics.Typeface.BOLD) }
        
        val lblAnchoTela = TextView(this).apply { text = "Ancho de tela (cm):" }
        val inputAnchoTela = EditText(this).apply { setText("150") }

        val btnTrazo = Button(this).apply {
            text = "🧩 Acomodar Piezas en Tela (Nesting)"
            setBackgroundColor(android.graphics.Color.parseColor("#0f766e"))
            setTextColor(android.graphics.Color.WHITE)
            setOnClickListener {
                moldView.acomodarEnTela(inputAnchoTela.text.toString().toFloatOrNull() ?: 150f)
            }
        }

        val btnPdf = Button(this).apply {
            text = "🖨️ Exportar a PDF / Imprimir"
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
        
        layout.addView(titulo)
        
        layout.addView(tituloMath)
        layout.addView(spinPrenda)
        layout.addView(spinTalla)
        layout.addView(lblPecho)
        layout.addView(inputPecho)
        layout.addView(lblLargo)
        layout.addView(inputLargo)
        layout.addView(lblManga)
        layout.addView(inputManga)
        layout.addView(lblMargen)
        layout.addView(inputMargen)
        layout.addView(btnGenerarMath)
        
        layout.addView(tituloEscaner)
        layout.addView(btnCargarFoto)
        layout.addView(lblAnchoReal)
        layout.addView(inputAnchoReal)
        layout.addView(lblLargoReal)
        layout.addView(inputLargoReal)
        layout.addView(btnCalibrar)
        
        layout.addView(tituloTela)
        layout.addView(lblAnchoTela)
        layout.addView(inputAnchoTela)
        layout.addView(btnTrazo)
        layout.addView(btnPdf)
        
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2000)
        layout.addView(moldView, params)

        scroll.addView(layout)
        setContentView(scroll)
    }
}
