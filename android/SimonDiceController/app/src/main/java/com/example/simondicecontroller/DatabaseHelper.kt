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
        private const val VERSION_BD = 1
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
                "nivel INTEGER NOT NULL, " +
                "fecha TEXT NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS partidas")
        db.execSQL("DROP TABLE IF EXISTS usuarios")
        onCreate(db)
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

    fun guardarPartida(usuario: String, nivel: Int) {
        val valores = ContentValues().apply {
            put("usuario", usuario)
            put("nivel", nivel)
            put("fecha", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date()))
        }
        writableDatabase.insert("partidas", null, valores)
    }

    fun obtenerPartidas(usuario: String): List<String> {
        val lista = mutableListOf<String>()
        readableDatabase.query(
            "partidas", arrayOf("nivel", "fecha"),
            "usuario = ?", arrayOf(usuario), null, null, "id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val nivel = cursor.getInt(0)
                val fecha = cursor.getString(1)
                lista.add("Nivel $nivel  -  $fecha")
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
