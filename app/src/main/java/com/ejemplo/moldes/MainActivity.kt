package com.ejemplo.moldes

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var moldView: MoldView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        val titulo = TextView(this).apply {
            text = "Generador de Moldes (Kotlin)"
            textSize = 20f
        }

        val inputPecho = EditText(this).apply {
            hint = "Contorno de Pecho (cm)"
            setText("92")
        }

        val inputLargo = EditText(this).apply {
            hint = "Largo total (cm)"
            setText("70")
        }

        val btnGenerar = Button(this).apply {
            text = "Generar Molde"
            setOnClickListener {
                val pecho = inputPecho.text.toString().toFloatOrNull() ?: 92f
                val largo = inputLargo.text.toString().toFloatOrNull() ?: 70f
                moldView.dibujarMolde(pecho, largo)
            }
        }

        moldView = MoldView(this)

        layout.addView(titulo)
        layout.addView(inputPecho)
        layout.addView(inputLargo)
        layout.addView(btnGenerar)
        layout.addView(moldView, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(layout)
    }
}
