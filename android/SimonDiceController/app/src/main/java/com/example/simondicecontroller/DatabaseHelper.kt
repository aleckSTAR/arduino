package com.example.simondicecontroller

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Base de datos local (SQLite) con dos tablas:
 *  - usuarios : autenticacion (usuario + salt + hash SHA-256)
 *  - partidas : gestion de datos (nivel alcanzado y fecha por usuario)
 */
class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, NOMBRE_BD, null, VERSION_BD) {

    companion object {
        private const val NOMBRE_BD = "simon_dice.db"
        private const val VERSION_BD = 2
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE usuarios (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "usuario TEXT UNIQUE NOT NULL, " +
                "salt TEXT NOT NULL, " +
                "hash TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE partidas (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "usuario TEXT NOT NULL, " +
                "jugador TEXT NOT NULL DEFAULT '', " +
                "nivel INTEGER NOT NULL, " +
                "rondas INTEGER NOT NULL DEFAULT 0, " +
                "puntos INTEGER NOT NULL DEFAULT 0, " +
                "dificultad TEXT NOT NULL DEFAULT 'Normal', " +
                "fecha TEXT NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE partidas ADD COLUMN jugador TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE partidas ADD COLUMN rondas INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE partidas ADD COLUMN puntos INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE partidas ADD COLUMN dificultad TEXT NOT NULL DEFAULT 'Normal'")
        }
    }

    // -------- Autenticacion --------

    /** Devuelve true si se creo el usuario, false si ya existia. */
    fun registrarUsuario(usuario: String, password: String): Boolean {
        val salt = generarSalt()
        val hash = hashear(password, salt)
        val valores = ContentValues().apply {
            put("usuario", usuario)
            put("salt", salt)
            put("hash", hash)
        }
        return try {
            writableDatabase.insertOrThrow("usuarios", null, valores)
            true
        } catch (e: SQLiteConstraintException) {
            false
        }
    }

    /** Devuelve true si las credenciales son correctas. */
    fun validarUsuario(usuario: String, password: String): Boolean {
        readableDatabase.query(
            "usuarios", arrayOf("salt", "hash"),
            "usuario = ?", arrayOf(usuario), null, null, null
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val salt = cursor.getString(0)
                val hashGuardado = cursor.getString(1)
                return hashear(password, salt) == hashGuardado
            }
        }
        return false
    }

    // -------- Gestion de datos --------

    fun guardarPartida(
        usuario: String,
        nivel: Int,
        rondas: Int = 0,
        puntos: Int = 0,
        dificultad: String = "Normal",
        jugador: String = usuario
    ) {
        val valores = ContentValues().apply {
            put("usuario", usuario)
            put("jugador", jugador)
            put("nivel", nivel)
            put("rondas", rondas)
            put("puntos", puntos)
            put("dificultad", dificultad)
            put("fecha", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date()))
        }
        writableDatabase.insert("partidas", null, valores)
    }

    fun obtenerPartidas(usuario: String): List<String> {
        val lista = mutableListOf<String>()
        readableDatabase.query(
            "partidas",
            arrayOf("jugador", "nivel", "rondas", "puntos", "dificultad", "fecha"),
            "usuario = ?", arrayOf(usuario), null, null, "id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val jugador = cursor.getString(0).ifBlank { usuario }
                val nivel = cursor.getInt(1)
                val rondas = cursor.getInt(2)
                val puntos = cursor.getInt(3)
                val dificultad = cursor.getString(4)
                val fecha = cursor.getString(5)
                lista.add("$jugador  |  $puntos pts  |  $rondas rondas (Nivel $nivel, $dificultad)  -  $fecha")
            }
        }
        return lista
    }

    // -------- Seguridad (hash de credenciales) --------

    private fun generarSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun hashear(password: String, salt: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt.toByteArray())
        val digest = md.digest(password.toByteArray())
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }
}
