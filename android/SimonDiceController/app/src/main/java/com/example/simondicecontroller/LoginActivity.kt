package com.example.simondicecontroller

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Pantalla de autenticacion.
 * Permite registrar un usuario nuevo o iniciar sesion con uno existente.
 * Las credenciales se guardan de forma segura (SHA-256 + salt) en SQLite.
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var dbHelper: DatabaseHelper
    private lateinit var editUsuario: EditText
    private lateinit var editPassword: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        dbHelper = DatabaseHelper(this)
        editUsuario = findViewById(R.id.editUsuario)
        editPassword = findViewById(R.id.editPassword)

        findViewById<Button>(R.id.btnLogin).setOnClickListener { iniciarSesion() }
        findViewById<Button>(R.id.btnRegistrar).setOnClickListener { registrar() }
    }

    private fun iniciarSesion() {
        val usuario = editUsuario.text.toString().trim()
        val password = editPassword.text.toString()

        if (usuario.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, R.string.login_campos_vacios, Toast.LENGTH_SHORT).show()
            return
        }

        if (dbHelper.validarUsuario(usuario, password)) {
            entrarAlJuego(usuario)
        } else {
            Toast.makeText(this, R.string.login_incorrecto, Toast.LENGTH_SHORT).show()
        }
    }

    private fun registrar() {
        val usuario = editUsuario.text.toString().trim()
        val password = editPassword.text.toString()

        if (usuario.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, R.string.login_campos_vacios, Toast.LENGTH_SHORT).show()
            return
        }

        if (dbHelper.registrarUsuario(usuario, password)) {
            Toast.makeText(this, R.string.registro_ok, Toast.LENGTH_SHORT).show()
            entrarAlJuego(usuario)
        } else {
            Toast.makeText(this, R.string.registro_existe, Toast.LENGTH_SHORT).show()
        }
    }

    private fun entrarAlJuego(usuario: String) {
        startActivity(Intent(this, MainActivity::class.java).apply {
            putExtra("usuario", usuario)
        })
        finish()
    }
}
