package com.example.simondicecontroller

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private data class JugadorEstado(
        var nombre: String,
        var puntos: Int = 0,
        var rondas: Int = 0
    )

    private lateinit var txtEstado: TextView
    private lateinit var txtNivel: TextView
    private lateinit var txtSensor: TextView
    private lateinit var txtTurno: TextView

    private lateinit var cardJ1: LinearLayout
    private lateinit var txtNombreJ1: TextView
    private lateinit var txtPuntosJ1: TextView
    private lateinit var txtRondasJ1: TextView

    private lateinit var cardJ2: LinearLayout
    private lateinit var txtNombreJ2: TextView
    private lateinit var txtPuntosJ2: TextView
    private lateinit var txtRondasJ2: TextView

    private lateinit var btnJugador2: Button
    private lateinit var rgDificultad: RadioGroup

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
    private var dificultadNivel = 2 // 1 = Normal, 2 = Dificil, 3 = Extremo
    private var conectado = false
    private var usuarioActual = "invitado"

    private lateinit var jugador1: JugadorEstado
    private var jugador2: JugadorEstado? = null
    private var turnoActual = 1

    private val pedirPermisos =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dbHelper = DatabaseHelper(this)
        usuarioActual = intent.getStringExtra("usuario") ?: "invitado"
        jugador1 = JugadorEstado(usuarioActual)

        enlazarVistas()
        configurarBluetooth()
        configurarBotones()
        actualizarMarcador()
        solicitarPermisosBluetooth()
    }

    private fun enlazarVistas() {
        txtEstado = findViewById(R.id.txtEstado)
        txtNivel = findViewById(R.id.txtNivel)
        txtSensor = findViewById(R.id.txtSensor)
        txtTurno = findViewById(R.id.txtTurno)

        cardJ1 = findViewById(R.id.cardJ1)
        txtNombreJ1 = findViewById(R.id.txtNombreJ1)
        txtPuntosJ1 = findViewById(R.id.txtPuntosJ1)
        txtRondasJ1 = findViewById(R.id.txtRondasJ1)

        cardJ2 = findViewById(R.id.cardJ2)
        txtNombreJ2 = findViewById(R.id.txtNombreJ2)
        txtPuntosJ2 = findViewById(R.id.txtPuntosJ2)
        txtRondasJ2 = findViewById(R.id.txtRondasJ2)

        btnJugador2 = findViewById(R.id.btnJugador2)
        rgDificultad = findViewById(R.id.rgDificultad)
    }

    private fun configurarBluetooth() {
        btManager.onConectado = {
            conectado = true
            txtEstado.text = getString(R.string.estado_conectado)
            // Tras conectar enviamos la clave (handshake de seguridad)
            btManager.enviar("AUTH:$claveSecreta")
        }
        btManager.onErrorConexion = { detalle ->
            conectado = false
            dirArduino = ""
            txtEstado.text = "${getString(R.string.estado_error)} ($detalle)"
        }
        btManager.onDesconectado = {
            conectado = false
            txtEstado.text = getString(R.string.estado_desconectado)
        }
        btManager.onMensajeRecibido = { msg -> procesarRespuesta(msg) }
    }

    private fun configurarBotones() {
        findViewById<Button>(R.id.btnConectar).setOnClickListener { conectar() }

        findViewById<Button>(R.id.btnIniciar).setOnClickListener {
            if (!conectado) {
                Toast.makeText(this, R.string.no_conectado, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (turnoActual == 1 && jugador2 == null) {
                jugador1.puntos = 0
                jugador1.rondas = 0
                actualizarMarcador()
            }
            btManager.enviar("D$dificultadNivel")
            btManager.enviar("G")
        }

        findViewById<Button>(R.id.btnReiniciar).setOnClickListener {
            nivelActual = 1
            actualizarNivel()
            reiniciarMarcadores()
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

        btnJugador2.setOnClickListener { gestionarJugador2() }

        rgDificultad.setOnCheckedChangeListener { _, checkedId ->
            dificultadNivel = when (checkedId) {
                R.id.rbNormal -> 1
                R.id.rbExtremo -> 3
                else -> 2
            }
            if (conectado) {
                btManager.enviar("D$dificultadNivel")
            }
        }

        findViewById<Button>(R.id.btnHistorial).setOnClickListener {
            startActivity(Intent(this, HistorialActivity::class.java).apply {
                putExtra("usuario", usuarioActual)
            })
        }
    }

    private fun gestionarJugador2() {
        if (jugador2 != null) {
            jugador2 = null
            turnoActual = 1
            cardJ2.visibility = View.GONE
            btnJugador2.setText(R.string.agregar_jugador_2)
            reiniciarMarcadores()
            return
        }

        val input = EditText(this).apply {
            hint = getString(R.string.dialogo_j2_hint)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.dialogo_j2_titulo)
            .setView(input)
            .setPositiveButton(R.string.aceptar) { _, _ ->
                val nombre = input.text.toString().trim().ifEmpty { getString(R.string.jugador_2) }
                jugador2 = JugadorEstado(nombre)
                turnoActual = 1
                cardJ2.visibility = View.VISIBLE
                btnJugador2.setText(R.string.quitar_jugador_2)
                reiniciarMarcadores()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun jugadorActivo(): JugadorEstado {
        return if (turnoActual == 2 && jugador2 != null) jugador2!! else jugador1
    }

    private fun reiniciarMarcadores() {
        jugador1.puntos = 0
        jugador1.rondas = 0
        jugador2?.puntos = 0
        jugador2?.rondas = 0
        turnoActual = 1
        actualizarMarcador()
    }

    private fun actualizarMarcador() {
        txtNombreJ1.text = jugador1.nombre
        txtPuntosJ1.text = getString(R.string.puntos_formato, jugador1.puntos)
        txtRondasJ1.text = getString(R.string.rondas_formato, jugador1.rondas)

        val j2 = jugador2
        if (j2 != null) {
            txtNombreJ2.text = j2.nombre
            txtPuntosJ2.text = getString(R.string.puntos_formato, j2.puntos)
            txtRondasJ2.text = getString(R.string.rondas_formato, j2.rondas)
            txtTurno.text = getString(R.string.turno_activo, jugadorActivo().nombre)

            cardJ1.setBackgroundColor(Color.parseColor(if (turnoActual == 1) "#BBDEFB" else "#F5F5F5"))
            cardJ2.setBackgroundColor(Color.parseColor(if (turnoActual == 2) "#E1BEE7" else "#F5F5F5"))
        } else {
            txtTurno.text = getString(R.string.turno_unico, jugador1.nombre)
            cardJ1.setBackgroundColor(Color.parseColor("#E3F2FD"))
        }
    }

    private fun nombreDificultad(d: Int): String = when (d) {
        1 -> getString(R.string.dificultad_normal)
        3 -> getString(R.string.dificultad_extremo)
        else -> getString(R.string.dificultad_dificil)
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
            msg == "AUTH:OK" -> {
                txtEstado.text = getString(R.string.estado_autenticado)
                btManager.enviar("D$dificultadNivel")
            }
            msg == "AUTH:FAIL" -> txtEstado.text = getString(R.string.estado_auth_error)
            msg.startsWith("SENSOR:") -> {
                val valor = msg.substringAfter("SENSOR:")
                txtSensor.text = getString(R.string.sensor, valor)
            }
            msg.startsWith("NIVEL:") -> {
                nivelActual = msg.substringAfter("NIVEL:").toIntOrNull() ?: nivelActual
                actualizarNivel()
            }
            msg.startsWith("RONDA_OK:") || msg.startsWith("NIVEL COMPLETADO:") -> {
                val textoNivel = if (msg.startsWith("RONDA_OK:")) {
                    msg.substringAfter("RONDA_OK:")
                } else {
                    msg.substringAfter("NIVEL COMPLETADO:")
                }.trim()
                val nivelSuperado = textoNivel.toIntOrNull() ?: nivelActual
                val activo = jugadorActivo()
                activo.rondas++
                activo.puntos += nivelSuperado * 10 * dificultadNivel
                nivelActual = nivelSuperado + 1
                actualizarNivel()
                actualizarMarcador()
            }
            msg == "TIMEOUT" -> {
                txtEstado.text = getString(R.string.estado_timeout)
            }
            msg.startsWith("PERDISTE:") || msg.startsWith("GAME OVER") -> {
                val nivelAlcanzado = if (msg.startsWith("PERDISTE:")) {
                    msg.substringAfter("PERDISTE:").trim().toIntOrNull() ?: nivelActual
                } else {
                    nivelActual
                }
                manejarFinTurno(nivelAlcanzado)
            }
            msg == "START" -> txtEstado.text = getString(R.string.estado_jugando)
            msg == "RESET" -> {
                nivelActual = 1
                actualizarNivel()
            }
        }
    }

    private fun manejarFinTurno(nivelAlcanzado: Int) {
        val activo = jugadorActivo()
        val difNombre = nombreDificultad(dificultadNivel)
        dbHelper.guardarPartida(
            usuario = usuarioActual,
            nivel = nivelAlcanzado,
            rondas = activo.rondas,
            puntos = activo.puntos,
            dificultad = difNombre,
            jugador = activo.nombre
        )
        Toast.makeText(
            this,
            getString(R.string.partida_guardada, activo.nombre, activo.puntos, activo.rondas),
            Toast.LENGTH_SHORT
        ).show()

        val j2 = jugador2
        if (j2 == null) {
            AlertDialog.Builder(this)
                .setTitle(R.string.resumen_1j_titulo)
                .setMessage(
                    getString(
                        R.string.resumen_1j_mensaje,
                        jugador1.nombre,
                        jugador1.puntos,
                        jugador1.rondas,
                        nivelAlcanzado
                    )
                )
                .setPositiveButton(R.string.aceptar, null)
                .show()
            return
        }

        if (turnoActual == 1) {
            turnoActual = 2
            actualizarMarcador()
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.fin_turno_titulo, jugador1.nombre))
                .setMessage(
                    getString(
                        R.string.fin_turno_mensaje,
                        jugador1.puntos,
                        jugador1.rondas,
                        nivelAlcanzado,
                        j2.nombre
                    )
                )
                .setPositiveButton(R.string.aceptar, null)
                .show()
        } else {
            val resultadoGanador = when {
                jugador1.puntos > j2.puntos -> getString(R.string.ganador_texto, jugador1.nombre)
                j2.puntos > jugador1.puntos -> getString(R.string.ganador_texto, j2.nombre)
                jugador1.rondas > j2.rondas -> getString(R.string.ganador_texto, jugador1.nombre)
                j2.rondas > jugador1.rondas -> getString(R.string.ganador_texto, j2.nombre)
                else -> getString(R.string.empate_texto)
            }
            val resumen = "${jugador1.nombre}: ${jugador1.puntos} pts (${jugador1.rondas} rondas)\n" +
                "${j2.nombre}: ${j2.puntos} pts (${j2.rondas} rondas)\n\n" +
                resultadoGanador

            AlertDialog.Builder(this)
                .setTitle(R.string.resumen_2j_titulo)
                .setMessage(resumen)
                .setPositiveButton(R.string.aceptar) { _, _ ->
                    reiniciarMarcadores()
                }
                .setCancelable(false)
                .show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        btManager.cerrar()
    }
}
