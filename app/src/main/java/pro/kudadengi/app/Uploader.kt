package pro.kudadengi.app

import android.content.Context
import android.provider.Settings
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Отправка на бэкенд. Два канала, оба обезличенные:
 *  - event() — события воронки (open/perm_granted/...).
 *  - sendAgg() — агрегат операции для гибрид-модели: категория + сумма + день + направление.
 *    НЕ отправляются: мерчант, текст уведомления, точное время, номер счёта. Сырьё остаётся на телефоне.
 */
object Uploader {

    fun event(ctx: Context, name: String, extra: JSONObject = JSONObject()) {
        val base = BuildConfig.COLLECTOR_URL
        if (base.isBlank()) return
        val uid = anonId(ctx)
        Thread {
            try {
                val body = JSONObject().put("event", name).put("uid", uid).put("ts", System.currentTimeMillis())
                extra.keys().forEach { body.put(it, extra.get(it)) }
                post("$base/e", body)
            } catch (e: Exception) {
                Log.w("Uploader", "event fail: ${e.message}")
            }
        }.start()
    }

    /** Обезличенный агрегат операции. opaque = стабильный хеш (не раскрывает данные), для дедупа на сервере. */
    fun sendAgg(ctx: Context, op: Op, category: String) {
        val base = BuildConfig.COLLECTOR_URL
        if (base.isBlank()) return
        val device = anonId(ctx)
        Thread {
            try {
                val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(op.ts))
                val opaque = sha256("$device|${op.bank}|${op.amountKopecks}|${op.ts}")
                val body = JSONObject()
                    .put("device", device)
                    .put("opaque", opaque)
                    .put("category", category)
                    .put("amount", op.amountKopecks)
                    .put("day", day)
                    .put("dir", op.direction)
                post("$base/agg", body)
            } catch (e: Exception) {
                Log.w("Uploader", "agg fail: ${e.message}")
            }
        }.start()
    }

    private fun post(url: String, body: JSONObject) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 8000; c.readTimeout = 8000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        c.responseCode
        c.disconnect()
    }

    private fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun anonId(ctx: Context): String =
        try {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        } catch (e: Exception) { "unknown" }
}
