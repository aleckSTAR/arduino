package com.example.simondicecontroller

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var txtEstado: TextView
    private lateinit var txtNivel: TextView
    private lateinit var txtSensor: TextView
    private val btManager = BluetoothManager()
    private lateinit var dbHelper: DatabaseHelper

    private val adaptador: BluetoothAdapter? by lazy { BluetoothAdapter.getDefaultAdapter() }

    // Direccion MAC del modulo HC-05 / HC-06.
    // Dejala vacia para que la app muestre la lista de dispositivos emparejados,
    // o fija aqui la MAC (ej. "00:11:22:33:44:55") para conectar directamente.
    private var dirArduino = ""

    // Clave del handshake (debe coincidir con CLAVE_SECRETA del Arduino)
    private val claveSecreta = "SIMON2026"

    private var nivelActual = 1
    private var conectado = false
    private var usuarioActual = "invitado"

    private val pedirPermisos =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dbHelper = DatabaseHelper(this)
        usuarioActual = intent.getStringExtra("usuario") ?: "invitado"

        txtEstado = findViewById(R.id.txtEstado)
        txtNivel = findViewById(R.id.txtNivel)
        txtSensor = findViewById(R.id.txtSensor)

        btManager.onConectado = {
            conectado = true
            txtEstado.text = getString(R.string.estado_conectado)
            // Tras conectar enviamos la clave (handshake de seguridad)
            btManager.enviar("AUTH:$claveSecreta")
        }
        btManager.onErrorConexion = {
            conectado = false
            txtEstado.text = getString(R.string.estado_error)
        }
        btManager.onDesconectado = {
            conectado = false
            txtEstado.text = getString(R.string.estado_desconectado)
        }
        btManager.onMensajeRecibido = { msg -> procesarRespuesta(msg) }

        findViewById<Button>(R.id.btnConectar).setOnClickListener { conectar() }
        findViewById<Button>(R.id.btnIniciar).setOnClickListener { enviar("G") }
        findViewById<Button>(R.id.btnReiniciar).setOnClickListener {
            nivelActual = 1
            actualizarNivel()
            enviar("R")
        }
        findViewById<Button>(R.id.btnMas).setOnClickListener {
            nivelActual++
            if (nivelActual > 100) nivelActual = 100
            actualizarNivel()
            enviar("L$nivelActual")
        }
        findViewById<Button>(R.id.btnMenos).setOnClickListener {
            nivelActual--
            if (nivelActual < 1) nivelActual = 1
            actualizarNivel()
            enviar("L$nivelActual")
        }
        findViewById<Button>(R.id.btnHistorial).setOnClickListener {
            startActivity(Intent(this, HistorialActivity::class.java).apply {
                putExtra("usuario", usuarioActual)
            })
        }

        solicitarPermisosBluetooth()
    }

    private fun solicitarPermisosBluetooth() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            pedirPermisos.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            )
        }
    }

    private fun conectar() {
        val adaptadorLocal = adaptador
        if (adaptadorLocal == null) {
            Toast.makeText(this, R.string.sin_bluetooth, Toast.LENGTH_SHORT).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            solicitarPermisosBluetooth()
            Toast.makeText(this, R.string.pide_permiso, Toast.LENGTH_SHORT).show()
            return
        }
        if (dirArduino.isBlank()) {
            seleccionarDispositivo(adaptadorLocal)
        } else {
            txtEstado.text = getString(R.string.estado_conectando)
            btManager.conectar(dirArduino, adaptadorLocal)
        }
    }

    @SuppressLint("MissingPermission")
    private fun seleccionarDispositivo(adaptador: BluetoothAdapter) {
        val emparejados = adaptador.bondedDevices.toList()
        if (emparejados.isEmpty()) {
            Toast.makeText(this, R.string.sin_emparejados, Toast.LENGTH_LONG).show()
            return
        }
        val etiquetas = emparejados
            .map { "${it.name ?: "Sin nombre"}  (${it.address})" }
            .toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.selecciona_bluetooth)
            .setItems(etiquetas) { _, indice ->
                dirArduino = emparejados[indice].address
                txtEstado.text = getString(R.string.estado_conectando)
                btManager.conectar(dirArduino, adaptador)
            }
            .show()
    }

    private fun enviar(cmd: String) {
        if (!conectado) {
            Toast.makeText(this, R.string.no_conectado, Toast.LENGTH_SHORT).show()
            return
        }
        btManager.enviar(cmd)
    }

    private fun actualizarNivel() {
        txtNivel.text = getString(R.string.nivel, nivelActual)
    }

    private fun procesarRespuesta(msg: String) {
        when {
            msg == "AUTH:OK" -> txtEstado.text = getString(R.string.estado_autenticado)
            msg == "AUTH:FAIL" -> txtEstado.text = getString(R.string.estado_auth_error)
            msg.startsWith("SENSOR:") -> {
                val valor = msg.substringAfter("SENSOR:")
                txtSensor.text = getString(R.string.sensor, valor)
            }
            msg.startsWith("NIVEL:") -> {
                nivelActual = msg.substringAfter("NIVEL:").toIntOrNull() ?: nivelActual
                actualizarNivel()
            }
            msg.startsWith("PERDISTE:") -> {
                val nivelAlcanzado = msg.substringAfter("PERDISTE:").toIntOrNull() ?: nivelActual
                dbHelper.guardarPartida(usuarioActual, nivelAlcanzado)
                Toast.makeText(
                    this,
                    getString(R.string.partida_guardada, nivelAlcanzado),
                    Toast.LENGTH_SHORT
                ).show()
            }
            msg == "START" -> txtEstado.text = getString(R.string.estado_jugando)
            msg == "RESET" -> {
                nivelActual = 1
                actualizarNivel()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        btManager.cerrar()
    }
}
