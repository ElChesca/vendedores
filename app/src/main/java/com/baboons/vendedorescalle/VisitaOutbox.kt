package com.baboons.vendedorescalle

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Cola local de visitas. Misma idea que el GPS: SQLite, sin Room ni WorkManager.
 * La idempotency_key es la clave primaria y no se regenera en los reintentos.
 */
class VisitaOutbox(context: Context) : SQLiteOpenHelper(context.applicationContext, "visitas_outbox.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE visitas_outbox (
                idempotency_key TEXT PRIMARY KEY,
                negocio_id INTEGER NOT NULL,
                fecha TEXT NOT NULL,
                proyectado_id INTEGER,
                cliente_id INTEGER NOT NULL,
                cliente_nombre TEXT,
                resultado TEXT NOT NULL,
                observaciones TEXT,
                latitud REAL,
                longitud REAL,
                precision_m REAL,
                visitado_en TEXT NOT NULL,
                sync_status TEXT NOT NULL,
                error_msg TEXT,
                reintentos INTEGER NOT NULL DEFAULT 0,
                distancia_m INTEGER,
                en_rango_gps INTEGER,
                created_at_ms INTEGER NOT NULL,
                next_attempt_ms INTEGER NOT NULL DEFAULT 0
            )"""
        )
        db.execSQL("CREATE INDEX visitas_outbox_fecha ON visitas_outbox(fecha, sync_status)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    @Synchronized
    fun enqueue(item: VisitaPendiente) {
        writableDatabase.insertWithOnConflict(
            "visitas_outbox",
            null,
            item.toValues(),
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    @Synchronized
    fun get(key: String): VisitaPendiente? = read("WHERE idempotency_key = ?", arrayOf(key)).firstOrNull()

    @Synchronized
    fun forDate(fecha: String): List<VisitaPendiente> =
        read("WHERE fecha = ? ORDER BY created_at_ms", arrayOf(fecha))

    @Synchronized
    fun pending(): List<VisitaPendiente> =
        read(
            "WHERE sync_status = ? ORDER BY created_at_ms",
            arrayOf(VisitaSyncStatus.PENDING.name)
        )

    @Synchronized
    fun pendingCount(fecha: String): Int = readableDatabase.rawQuery(
        "SELECT COUNT(*) FROM visitas_outbox WHERE fecha = ? AND sync_status = ?",
        arrayOf(fecha, VisitaSyncStatus.PENDING.name)
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }

    @Synchronized
    fun latest(fecha: String, clienteId: Long): VisitaPendiente? =
        forDate(fecha).filter { it.clienteId == clienteId }.maxByOrNull { it.createdAtMs }

    @Synchronized
    fun markSynced(key: String, distanciaM: Int?, enRangoGps: Boolean?) {
        val values = ContentValues().apply {
            put("sync_status", VisitaSyncStatus.SYNCED.name)
            putNull("error_msg")
            if (distanciaM == null) putNull("distancia_m") else put("distancia_m", distanciaM)
            if (enRangoGps == null) putNull("en_rango_gps") else put("en_rango_gps", if (enRangoGps) 1 else 0)
        }
        writableDatabase.update("visitas_outbox", values, "idempotency_key = ?", arrayOf(key))
    }

    @Synchronized
    fun markFailed(key: String, errorMsg: String) {
        val values = ContentValues().apply {
            put("sync_status", VisitaSyncStatus.FAILED.name)
            put("error_msg", errorMsg.take(500))
        }
        writableDatabase.update("visitas_outbox", values, "idempotency_key = ?", arrayOf(key))
    }

    @Synchronized
    fun markPending(key: String) {
        val values = ContentValues().apply {
            put("sync_status", VisitaSyncStatus.PENDING.name)
            putNull("error_msg")
            put("next_attempt_ms", 0)
        }
        writableDatabase.update("visitas_outbox", values, "idempotency_key = ?", arrayOf(key))
    }

    @Synchronized
    fun bumpRetry(key: String, nowMs: Long = System.currentTimeMillis()) {
        val current = get(key) ?: return
        val retries = current.reintentos + 1
        val values = ContentValues().apply {
            put("reintentos", retries)
            put("next_attempt_ms", proximoIntentoMs(nowMs, retries))
        }
        writableDatabase.update("visitas_outbox", values, "idempotency_key = ?", arrayOf(key))
    }

    private fun read(selection: String, args: Array<String>): List<VisitaPendiente> =
        readableDatabase.rawQuery("$SELECT $selection", args).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.toVisita())
            }
        }

    private fun Cursor.toVisita() = VisitaPendiente(
        idempotencyKey = getString(0).orEmpty(),
        negocioId = getLong(1),
        fecha = getString(2).orEmpty(),
        proyectadoId = if (isNull(3)) null else getLong(3),
        clienteId = getLong(4),
        clienteNombre = if (isNull(5)) "" else getString(5).orEmpty(),
        resultado = getString(6).orEmpty(),
        observaciones = if (isNull(7)) "" else getString(7).orEmpty(),
        latitud = if (isNull(8)) null else getDouble(8),
        longitud = if (isNull(9)) null else getDouble(9),
        precisionM = if (isNull(10)) null else getDouble(10),
        visitadoEn = getString(11).orEmpty(),
        syncStatus = VisitaSyncStatus.from(getString(12)),
        errorMsg = if (isNull(13)) null else getString(13),
        reintentos = getInt(14),
        distanciaM = if (isNull(15)) null else getInt(15),
        enRangoGps = if (isNull(16)) null else getInt(16) != 0,
        createdAtMs = getLong(17),
        nextAttemptMs = getLong(18)
    )

    private companion object {
        const val SELECT = """
            SELECT idempotency_key, negocio_id, fecha, proyectado_id, cliente_id, cliente_nombre,
                   resultado, observaciones, latitud, longitud, precision_m, visitado_en, sync_status,
                   error_msg, reintentos, distancia_m, en_rango_gps, created_at_ms, next_attempt_ms
            FROM visitas_outbox
        """
    }
}

private fun VisitaPendiente.toValues() = ContentValues().apply {
    put("idempotency_key", idempotencyKey)
    put("negocio_id", negocioId)
    put("fecha", fecha)
    if (proyectadoId == null || proyectadoId <= 0) putNull("proyectado_id") else put("proyectado_id", proyectadoId)
    put("cliente_id", clienteId)
    put("cliente_nombre", clienteNombre)
    put("resultado", resultado)
    put("observaciones", observaciones)
    if (latitud == null) putNull("latitud") else put("latitud", latitud)
    if (longitud == null) putNull("longitud") else put("longitud", longitud)
    if (precisionM == null) putNull("precision_m") else put("precision_m", precisionM)
    put("visitado_en", visitadoEn)
    put("sync_status", syncStatus.name)
    if (errorMsg == null) putNull("error_msg") else put("error_msg", errorMsg)
    put("reintentos", reintentos)
    if (distanciaM == null) putNull("distancia_m") else put("distancia_m", distanciaM)
    if (enRangoGps == null) putNull("en_rango_gps") else put("en_rango_gps", if (enRangoGps) 1 else 0)
    put("created_at_ms", createdAtMs)
    put("next_attempt_ms", nextAttemptMs)
}
