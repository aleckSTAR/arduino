package com.example.simondicecontroller

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import android.os.Handler
import android.os.Looper
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Gestiona la conexion Bluetooth clasico (SPP) con el modulo HC-05 / HC-06.
 * La conexion y la escucha se hacen en hilos aparte para no bloquear la UI.
 * Los comandos se envian terminados en '\n' (protocolo por lineas del Arduino).
 */
class BluetoothManager {

    companion object {
        // UUID estandar del perfil SPP (Serial Port Profile)
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    private var socket: BluetoothSocket? = null
    private var salida: OutputStream? = null
    private var entrada: InputStream? = null
    private var hiloConexion: Thread? = null
    private var hiloEscucha: Thread? = null

    private val handler = Handler(Looper.getMainLooper())

    // Callbacks (se ejecutan siempre en el hilo principal)
    var onConectado: (() -> Unit)? = null
    var onErrorConexion: ((String) -> Unit)? = null
    var onMensajeRecibido: ((String) -> Unit)? = null
    var onDesconectado: (() -> Unit)? = null

    @SuppressLint("MissingPermission")
    fun conectar(direccionMac: String, adaptador: BluetoothAdapter) {
        cerrar()
        hiloConexion = Thread {
            try {
                val dispositivo = adaptador.getRemoteDevice(direccionMac)
                adaptador.cancelDiscovery()

                val s = abrirSocketConFallback(dispositivo)
                socket = s
                salida = s.outputStream
                entrada = s.inputStream
                handler.post { onConectado?.invoke() }
                iniciarEscucha()
            } catch (e: Exception) {
                cerrar()
                val detalle = e.message ?: "No se pudo conectar"
                handler.post { onErrorConexion?.invoke(detalle) }
            }
        }
        hiloConexion?.start()
    }

    @SuppressLint("MissingPermission")
    private fun abrirSocketConFallback(dispositivo: android.bluetooth.BluetoothDevice): BluetoothSocket {
        // 1. Intento estandar SPP
        var s1: BluetoothSocket? = null
        try {
            s1 = dispositivo.createRfcommSocketToServiceRecord(SPP_UUID)
            s1.connect()
            return s1
        } catch (_: Exception) {
            try { s1?.close() } catch (_: Exception) {}
        }

        // 2. Intento inseguro (algunos HC-05/HC-06 clones lo requieren)
        var s2: BluetoothSocket? = null
        try {
            s2 = dispositivo.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
            s2.connect()
            return s2
        } catch (_: Exception) {
            try { s2?.close() } catch (_: Exception) {}
        }

        // 3. Fallback clasico por canal RFCOMM 1
        val metodo = dispositivo.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
        val s3 = metodo.invoke(dispositivo, 1) as BluetoothSocket
        s3.connect()
        return s3
    }

    fun enviar(comando: String) {
        val out = salida ?: return
        Thread {
            try {
                // El Arduino lee lineas completas: terminamos con salto de linea
                out.write((comando + "\n").toByteArray())
                out.flush()
            } catch (e: IOException) {
                cerrar()
                handler.post { onDesconectado?.invoke() }
            }
        }.start()
    }

    private fun iniciarEscucha() {
        hiloEscucha = Thread {
            val buffer = ByteArray(1024)
            val acumulado = StringBuilder()
            while (true) {
                try {
                    val leidos = entrada?.read(buffer) ?: -1
                    if (leidos > 0) {
                        acumulado.append(String(buffer, 0, leidos))
                        // El Arduino envia lineas terminadas en \n
                        var fin = acumulado.indexOf("\n")
                        while (fin >= 0) {
                            val linea = acumulado.substring(0, fin).trim()
                            acumulado.delete(0, fin + 1)
                            if (linea.isNotEmpty()) {
                                handler.post { onMensajeRecibido?.invoke(linea) }
                            }
                            fin = acumulado.indexOf("\n")
                        }
                    }
                } catch (e: Exception) {
                    handler.post { onDesconectado?.invoke() }
                    break
                }
            }
        }
        hiloEscucha?.start()
    }

    fun cerrar() {
        try {
            socket?.close()
        } catch (e: IOException) {
            // ignorar
        }
        socket = null
        salida = null
        entrada = null
    }
}
