package com.ejemplo.moldes

import android.os.Bundle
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
            text = "Moldes CAD Pro"
            textSize = 24f
            setPadding(0, 0, 0, 30)
        }

        // Selector de Prenda
        val spinPrenda = Spinner(this)
        val prendas = arrayOf("Polo / Camiseta", "Pantalón", "Short")
        spinPrenda.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, prendas)

        // Medidas
        val inputPecho = EditText(this).apply { hint = "Contorno Pecho/Cadera (cm)"; setText("92") }
        val inputLargo = EditText(this).apply { hint = "Largo total (cm)"; setText("70") }
        val inputManga = EditText(this).apply { hint = "Largo Manga (cm)"; setText("21") }
        
        // Tela
        val lblTela = TextView(this).apply { text = "--- Opciones de Tela ---"; setPadding(0, 20, 0, 0) }
        val inputAnchoTela = EditText(this).apply { hint = "Ancho de la tela (cm)"; setText("150") }

        // Botones
        val btnGenerar = Button(this).apply {
            text = "1. Ver Piezas Sueltas"
            setPadding(0, 30, 0, 30)
            setOnClickListener {
                moldView.dibujarPiezas(
                    tipo = spinPrenda.selectedItem.toString(),
                    pecho = inputPecho.text.toString().toFloatOrNull() ?: 92f,
                    largo = inputLargo.text.toString().toFloatOrNull() ?: 70f,
                    manga = inputManga.text.toString().toFloatOrNull() ?: 21f,
                    modoTela = false
                )
            }
        }

        val btnTrazo = Button(this).apply {
            text = "2. Hacer Trazo en Tela (Nesting)"
            setPadding(0, 30, 0, 30)
            setOnClickListener {
                moldView.dibujarPiezas(
                    tipo = spinPrenda.selectedItem.toString(),
                    pecho = inputPecho.text.toString().toFloatOrNull() ?: 92f,
                    largo = inputLargo.text.toString().toFloatOrNull() ?: 70f,
                    manga = inputManga.text.toString().toFloatOrNull() ?: 21f,
                    modoTela = true,
                    anchoTela = inputAnchoTela.text.toString().toFloatOrNull() ?: 150f
                )
            }
        }

        moldView = MoldView(this)
        
        layout.addView(titulo)
        layout.addView(spinPrenda)
        layout.addView(inputPecho)
        layout.addView(inputLargo)
        layout.addView(inputManga)
        layout.addView(btnGenerar)
        layout.addView(lblTela)
        layout.addView(inputAnchoTela)
        layout.addView(btnTrazo)
        
        // Tamaño del lienzo donde se dibuja
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2000)
        layout.addView(moldView, params)

        scroll.addView(layout)
        setContentView(scroll)
    }
}
