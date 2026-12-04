package com.ejemplo.moldes

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var moldView: MoldView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Usamos un ScrollView para que quepa todo en pantallas pequeñas
        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }

        val titulo = TextView(this).apply {
            text = "Moldes CAD Pro"
            textSize = 22f
            setPadding(0, 0, 0, 30)
        }

        // Selector de Prenda
        val lblPrenda = TextView(this).apply { text = "Tipo de prenda:" }
        val spinPrenda = Spinner(this)
        val prendas = arrayOf("Polo / Camiseta", "Pantalón", "Short")
        spinPrenda.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, prendas)

        // Selector de Talla
        val lblTalla = TextView(this).apply { text = "Talla:" }
        val spinTalla = Spinner(this)
        val tallas = arrayOf("S", "M", "L", "XL")
        spinTalla.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, tallas)

        // Inputs de medidas
        val inputPecho = EditText(this).apply { hint = "Pecho (cm)"; setText("92") }
        val inputLargo = EditText(this).apply { hint = "Largo (cm)"; setText("70") }
        val inputManga = EditText(this).apply { hint = "Largo Manga (cm)"; setText("21") }

        val btnGenerar = Button(this).apply {
            text = "Generar Molde"
            setPadding(0, 30, 0, 30)
            setOnClickListener {
                val pecho = inputPecho.text.toString().toFloatOrNull() ?: 92f
                val largo = inputLargo.text.toString().toFloatOrNull() ?: 70f
                val manga = inputManga.text.toString().toFloatOrNull() ?: 21f
                
                // Enviamos los datos al lienzo
                moldView.configurarPrenda(
                    tipo = spinPrenda.selectedItem.toString(),
                    pecho = pecho,
                    largo = largo,
                    manga = manga
                )
            }
        }

        moldView = MoldView(this)
        
        // Añadir todo al layout
        layout.addView(titulo)
        layout.addView(lblPrenda)
        layout.addView(spinPrenda)
        layout.addView(lblTalla)
        layout.addView(spinTalla)
        layout.addView(inputPecho)
        layout.addView(inputLargo)
        layout.addView(inputManga)
        layout.addView(btnGenerar)
        
        // El lienzo tiene una altura fija para poder hacer scroll
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1200)
        layout.addView(moldView, params)

        scroll.addView(layout)
        setContentView(scroll)
    }
}
