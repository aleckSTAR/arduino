package com.example.simondicecontroller

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Muestra el historial de partidas (gestion de datos) del usuario que inicio sesion.
 */
class HistorialActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_historial)

        val usuario = intent.getStringExtra("usuario") ?: "invitado"
        val dbHelper = DatabaseHelper(this)

        val partidas = dbHelper.obtenerPartidas(usuario)

        val txtVacio = findViewById<TextView>(R.id.txtHistorialVacio)
        val lista = findViewById<ListView>(R.id.listaHistorial)

        if (partidas.isEmpty()) {
            txtVacio.visibility = TextView.VISIBLE
        } else {
            txtVacio.visibility = TextView.GONE
            lista.adapter = ArrayAdapter(
                this,
                android.R.layout.simple_list_item_1,
                partidas
            )
        }
    }
}
