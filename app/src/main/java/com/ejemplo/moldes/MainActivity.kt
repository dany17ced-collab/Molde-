package com.ejemplo.moldes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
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

    private val getContent = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            try {
                val options = BitmapFactory.Options()
                options.inJustDecodeBounds = true
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                
                var inSampleSize = 1
                if (options.outHeight > 1200 || options.outWidth > 1200) {
                    val halfHeight = options.outHeight / 2
                    val halfWidth = options.outWidth / 2
                    while ((halfHeight / inSampleSize) >= 1200 && (halfWidth / inSampleSize) >= 1200) {
                        inSampleSize *= 2
                    }
                }
                
                options.inJustDecodeBounds = false
                options.inSampleSize = inSampleSize
                
                val bitmap = BitmapFactory.decodeStream(contentResolver.openInputStream(uri), null, options)
                bitmap?.let { moldView.cargarImagenParaTrazar(it) }
            } catch (e: Exception) {
                Toast.makeText(this, "Error al cargar imagen", Toast.LENGTH_SHORT).show()
            }
        }
    }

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
            text = "CAD Textil Profesional"
            textSize = 26f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.parseColor("#0f766e")); setPadding(0, 0, 0, 30)
        }
        val btnIrConfig = Button(this).apply { text = "1. Generador Matemático (Tallas)"; setPadding(0, 30, 0, 30); setOnClickListener { mostrarPantallaConfiguracion() } }
        val btnIrEscaner = Button(this).apply { text = "2. Escáner de Moldes (Foto)"; setPadding(0, 30, 0, 30); setOnClickListener { mostrarPantallaEscaner() } }
        val btnIrTela = Button(this).apply { text = "3. Trazo en Tela y PDF"; setPadding(0, 30, 0, 30); setOnClickListener { mostrarPantallaMoldes() } }

        moldView = MoldView(this)
        containerPrincipal.addView(titulo)
        containerPrincipal.addView(btnIrConfig)
        containerPrincipal.addView(btnIrEscaner)
        containerPrincipal.addView(btnIrTela)
        containerPrincipal.addView(moldView, LinearLayout.LayoutParams(-1, 1500))
        moldView.mostrarMenuPrincipal()
    }

    private fun mostrarPantallaConfiguracion() {
        containerPrincipal.removeAllViews()
        val titulo = TextView(this).apply { text = "1. Generador Matemático"; textSize = 22f; setTypeface(typeface, android.graphics.Typeface.BOLD) }
        val btnVolver = Button(this).apply { text = "< Volver"; setOnClickListener { mostrarPantallaMenu() } }

        spinnerPrenda = Spinner(this)
        spinnerPrenda.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, arrayOf("Pijama (Polo V)", "Polo Redondo", "Pantalón"))

        spinnerTallaBase = Spinner(this)
        spinnerTallaBase.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, todasLasTallas)
        spinnerTallaBase.setSelection(3)

        val layoutMedidas = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        inputPecho = EditText(this).apply { hint = "Pecho"; setText("66") }
        inputLargo = EditText(this).apply { hint = "Largo"; setText("50") }
        inputManga = EditText(this).apply { hint = "Manga"; setText("14") }
        layoutMedidas.addView(inputPecho, LinearLayout.LayoutParams(0, -2, 1f))
        layoutMedidas.addView(inputLargo, LinearLayout.LayoutParams(0, -2, 1f))
        layoutMedidas.addView(inputManga, LinearLayout.LayoutParams(0, -2, 1f))

        val gridTallas = GridLayout(this).apply { columnCount = 4 }
        checkboxesTallas.clear()
        for (talla in todasLasTallas) {
            val cb = CheckBox(this).apply { text = talla; isChecked = (talla == "8" || talla == "10" || talla == "12") }
            checkboxesTallas[talla] = cb
            gridTallas.addView(cb)
        }

        val btnVerMoldes = Button(this).apply {
            text = "Generar y Guardar Moldes"
            setBackgroundColor(android.graphics.Color.parseColor("#0f766e")); setTextColor(android.graphics.Color.WHITE)
            setOnClickListener {
                val tallas = mutableListOf<String>()
                for ((t, cb) in checkboxesTallas) if (cb.isChecked) tallas.add(t)
                if (tallas.isEmpty()) return@setOnClickListener
                moldView.configurarY_DibujarGrading(spinnerPrenda.selectedItem.toString(), spinnerTallaBase.selectedItem.toString(), inputPecho.text.toString().toFloatOrNull() ?: 66f, inputLargo.text.toString().toFloatOrNull() ?: 50f, inputManga.text.toString().toFloatOrNull() ?: 14f, tallas)
                Toast.makeText(this@MainActivity, "Moldes generados. Ve a la opción 3.", Toast.LENGTH_SHORT).show()
            }
        }
        containerPrincipal.addView(titulo); containerPrincipal.addView(btnVolver); containerPrincipal.addView(spinnerPrenda); containerPrincipal.addView(spinnerTallaBase); containerPrincipal.addView(layoutMedidas); containerPrincipal.addView(gridTallas); containerPrincipal.addView(btnVerMoldes)
    }

    private fun mostrarPantallaEscaner() {
        containerPrincipal.removeAllViews()
        val titulo = TextView(this).apply { text = "2. Escáner de Fotos"; textSize = 22f; setTypeface(typeface, android.graphics.Typeface.BOLD) }
        val btnVolver = Button(this).apply { text = "< Volver"; setOnClickListener { mostrarPantallaMenu() } }
        val btnCargarFoto = Button(this).apply { text = "📷 Cargar Foto de Molde"; setOnClickListener { getContent.launch("image/*") } }
        
        val btnAutoDetectar = Button(this).apply {
            text = "✨ Auto-Detectar Contornos"
            setBackgroundColor(android.graphics.Color.parseColor("#2196F3")); setTextColor(android.graphics.Color.WHITE)
            setOnClickListener { moldView.detectarContornosAutomaticamente() }
        }

        val inputAnchoReal = EditText(this).apply { hint = "Ancho real (cm)"; setText("50") }
        val inputLargoReal = EditText(this).apply { hint = "Largo real (cm)"; setText("70") }
        val btnCalibrar = Button(this).apply {
            text = "📏 Calibrar y Suavizar"
            setBackgroundColor(android.graphics.Color.parseColor("#c0392b")); setTextColor(android.graphics.Color.WHITE)
            setOnClickListener { moldView.calibrarEscalaEscaneo(inputAnchoReal.text.toString().toFloatOrNull() ?: 50f, inputLargoReal.text.toString().toFloatOrNull() ?: 70f) }
        }

        moldView = MoldView(this)
        containerPrincipal.addView(titulo)
        containerPrincipal.addView(btnVolver)
        containerPrincipal.addView(btnCargarFoto)
        containerPrincipal.addView(btnAutoDetectar) // Nuevo botón
        containerPrincipal.addView(inputAnchoReal)
        containerPrincipal.addView(inputLargoReal)
        containerPrincipal.addView(btnCalibrar)
        containerPrincipal.addView(moldView, LinearLayout.LayoutParams(-1, 1800))
    }

    private fun mostrarPantallaMoldes() {
        containerPrincipal.removeAllViews()
        val titulo = TextView(this).apply { text = "3. Trazo en Tela"; textSize = 22f; setTypeface(typeface, android.graphics.Typeface.BOLD) }
        val btnVolver = Button(this).apply { text = "< Volver"; setOnClickListener { mostrarPantallaMenu() } }
        val inputAnchoTela = EditText(this).apply { hint = "Ancho tela cm"; setText("150") }
        val btnTrazo = Button(this).apply {
            text = "🧩 Acomodar en Tela"
            setBackgroundColor(android.graphics.Color.parseColor("#0f766e")); setTextColor(android.graphics.Color.WHITE)
            setOnClickListener { moldView.dibujarNesting(inputAnchoTela.text.toString().toFloatOrNull() ?: 150f) }
        }
        val btnPdf = Button(this).apply {
            text = "🖨️ Exportar a PDF"
            setOnClickListener {
                if (moldView.width > 0 && moldView.height > 0) {
                    val bitmap = Bitmap.createBitmap(moldView.width, moldView.height, Bitmap.Config.ARGB_8888)
                    moldView.draw(Canvas(bitmap))
                    PrintHelper(this@MainActivity).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }.printBitmap("Molde", bitmap)
                }
            }
        }
        moldView = MoldView(this)
        containerPrincipal.addView(titulo); containerPrincipal.addView(btnVolver); containerPrincipal.addView(inputAnchoTela); containerPrincipal.addView(btnTrazo); containerPrincipal.addView(btnPdf)
        containerPrincipal.addView(moldView, LinearLayout.LayoutParams(-1, 2000))
    }
}
