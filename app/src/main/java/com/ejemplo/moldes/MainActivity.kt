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

    // Cargador de fotos optimizado para evitar lag y falta de memoria
    private val getContent = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            try {
                val options = BitmapFactory.Options()
                options.inJustDecodeBounds = true
                contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, options)
                }
                
                // Calculamos una escala para que la foto no supere los 1200px (suficiente para pantalla)
                var inSampleSize = 1
                val reqWidth = 1200
                val reqHeight = 1200
                if (options.outHeight > reqHeight || options.outWidth > reqWidth) {
                    val halfHeight = options.outHeight / 2
                    val halfWidth = options.outWidth / 2
                    while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                        inSampleSize *= 2
                    }
                }
                
                options.inJustDecodeBounds = false
                options.inSampleSize = inSampleSize
                
                val inputStream = contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(inputStream, null, options)
                
                if (bitmap != null) {
                    moldView.cargarImagenParaTrazar(bitmap)
                    Toast.makeText(this, "Foto lista. Dibuja el contorno.", Toast.LENGTH_SHORT).show()
                }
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
            textSize = 26f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.parseColor("#0f766e"))
            setPadding(0, 0, 0, 30)
        }

        val btnIrConfig = Button(this).apply {
            text = "1. Generador Matemático (Tallas)"
            setPadding(0, 30, 0, 30)
            setOnClickListener { mostrarPantallaConfiguracion() }
        }

        val btnIrEscaner = Button(this).apply {
            text = "2. Escáner de Moldes (Foto)"
            setPadding(0, 30, 0, 30)
            setOnClickListener { mostrarPantallaEscaner() }
        }

        val btnIrTela = Button(this).apply {
            text = "3. Trazo en Tela y PDF"
            setPadding(0, 30, 0, 30)
            setOnClickListener { mostrarPantallaMoldes() }
        }

        moldView = MoldView(this)

        containerPrincipal.addView(titulo)
        containerPrincipal.addView(btnIrConfig)
        containerPrincipal.addView(btnIrEscaner)
        containerPrincipal.addView(btnIrTela)
        
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1500)
        containerPrincipal.addView(moldView, params)
        
        moldView.mostrarMenuPrincipal()
    }

    private fun mostrarPantallaConfiguracion() {
        containerPrincipal.removeAllViews()

        val titulo = TextView(this).apply { text = "1. Generador Matemático"; textSize = 22f; setTypeface(typeface, android.graphics.Typeface.BOLD) }
        val btnVolver = Button(this).apply { text = "< Volver al Menú"; setOnClickListener { mostrarPantallaMenu() } }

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
            val cb = CheckBox(this).apply {
                text = talla
                isChecked = (talla == "8" || talla == "10" || talla == "12")
            }
            checkboxesTallas[talla] = cb
            gridTallas.addView(cb)
        }

        val btnVerMoldes = Button(this).apply {
            text = "Generar y Guardar Moldes"
            setBackgroundColor(android.graphics.Color.parseColor("#0f766e"))
            setTextColor(android.graphics.Color.WHITE)
            setOnClickListener {
                val tallas = mutableListOf<String>()
                for ((t, cb) in checkboxesTallas) if (cb.isChecked) tallas.add(t)
                if (tallas.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Selecciona al menos una talla", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                moldView.configurarY_DibujarGrading(
                    tipo = spinnerPrenda.selectedItem.toString(),
                    tallaBase = spinnerTallaBase.selectedItem.toString(),
                    pecho = inputPecho.text.toString().toFloatOrNull() ?: 66f,
                    largo = inputLargo.text.toString().toFloatOrNull() ?: 50f,
                    manga = inputManga.text.toString().toFloatOrNull() ?: 14f,
                    tallas = tallas
                )
                Toast.makeText(this@MainActivity, "Moldes generados. Ve a la opción 3.", Toast.LENGTH_LONG).show()
            }
        }

        containerPrincipal.addView(titulo)
        containerPrincipal.addView(btnVolver)
        containerPrincipal.addView(TextView(this).apply { text = "\nPrenda:" })
        containerPrincipal.addView(spinnerPrenda)
        containerPrincipal.addView(TextView(this).apply { text = "\nTalla Base:" })
        containerPrincipal.addView(spinnerTallaBase)
        containerPrincipal.addView(TextView(this).apply { text = "\nMedidas Base (cm):" })
        containerPrincipal.addView(layoutMedidas)
        containerPrincipal.addView(TextView(this).apply { text = "\nTallas a escalar:" })
        containerPrincipal.addView(gridTallas)
        containerPrincipal.addView(btnVerMoldes)
    }

    private fun mostrarPantallaEscaner() {
        containerPrincipal.removeAllViews()

        val titulo = TextView(this).apply { text = "2. Escáner de Fotos"; textSize = 22f; setTypeface(typeface, android.graphics.Typeface.BOLD) }
        val btnVolver = Button(this).apply { text = "< Volver al Menú"; setOnClickListener { mostrarPantallaMenu() } }

        val btnCargarFoto = Button(this).apply {
            text = "📷 Cargar Foto de Molde"
            setOnClickListener { getContent.launch("image/*") }
        }

        val inputAnchoReal = EditText(this).apply { hint = "Ancho real (cm)"; setText("50") }
        val inputLargoReal = EditText(this).apply { hint = "Largo real (cm)"; setText("70") }
        
        val btnCalibrar = Button(this).apply {
            text = "📏 Calibrar y Suavizar"
            setBackgroundColor(android.graphics.Color.parseColor("#c0392b"))
            setTextColor(android.graphics.Color.WHITE)
            setOnClickListener {
                moldView.calibrarEscalaEscaneo(
                    anchoReal = inputAnchoReal.text.toString().toFloatOrNull() ?: 50f,
                    largoReal = inputLargoReal.text.toString().toFloatOrNull() ?: 70f
                )
            }
        }

        moldView = MoldView(this)

        containerPrincipal.addView(titulo)
        containerPrincipal.addView(btnVolver)
        containerPrincipal.addView(btnCargarFoto)
        containerPrincipal.addView(inputAnchoReal)
        containerPrincipal.addView(inputLargoReal)
        containerPrincipal.addView(btnCalibrar)
        
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1800)
        containerPrincipal.addView(moldView, params)
    }

    private fun mostrarPantallaMoldes() {
        containerPrincipal.removeAllViews()

        val titulo = TextView(this).apply { text = "3. Trazo en Tela"; textSize = 22f; setTypeface(typeface, android.graphics.Typeface.BOLD) }
        val btnVolver = Button(this).apply { text = "< Volver al Menú"; setOnClickListener { mostrarPantallaMenu() } }

        val inputAnchoTela = EditText(this).apply { hint = "Ancho tela cm"; setText("150") }
        
        val btnTrazo = Button(this).apply {
            text = "🧩 Acomodar en Tela"
            setBackgroundColor(android.graphics.Color.parseColor("#0f766e"))
            setTextColor(android.graphics.Color.WHITE)
            setOnClickListener {
                moldView.dibujarNesting(inputAnchoTela.text.toString().toFloatOrNull() ?: 150f)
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

        containerPrincipal.addView(titulo)
        containerPrincipal.addView(btnVolver)
        containerPrincipal.addView(TextView(this).apply { text = "\nAncho de Tela (cm):" })
        containerPrincipal.addView(inputAnchoTela)
        containerPrincipal.addView(btnTrazo)
        containerPrincipal.addView(btnPdf)
        
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2000)
        containerPrincipal.addView(moldView, params)
    }
}
