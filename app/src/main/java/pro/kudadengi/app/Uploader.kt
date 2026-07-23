package pro.kudadengi.app

import android.content.Context
import android.os.Handler
import android.os.Looper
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
 * Результат подтверждения кода (верификация почты или 2FA): выдана сессия.
 *  - ok=true → устройство привязано, сессия выдана (token). proUntil>0 если Pro активен.
 *  - deviceLimit=true → на аккаунте уже максимум устройств с Pro; сессия НЕ выдана.
 */
data class AuthResult(
    val ok: Boolean,
    val error: String?,
    val proUntil: Long,
    val status: String?,
    val token: String?,
    val deviceLimit: Boolean
)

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

    /**
     * Запрос AI-разбора трат. Шлёт на сервер обезличенную сводку (profile) и уровень приватности,
     * получает структурированный совет. Результат приходит в onResult на главном потоке (может быть null).
     */
    fun requestAdvice(ctx: Context, month: String, level: Int, profile: JSONObject, onResult: (JSONObject?) -> Unit) {
        val base = BuildConfig.COLLECTOR_URL
        val main = Handler(Looper.getMainLooper())
        if (base.isBlank()) { onResult(null); return }
        val device = anonId(ctx)
        Thread {
            var result: JSONObject? = null
            try {
                val body = JSONObject()
                    .put("device", device).put("month", month)
                    .put("level", level).put("profile", profile)
                val resp = postForResponse("$base/advice", body)
                if (resp != null) result = JSONObject(resp)
            } catch (e: Exception) {
                Log.w("Uploader", "advice fail: ${e.message}")
            }
            main.post { onResult(result) }
        }.start()
    }

    /** Создаёт оплату подписки. email нужен для чека 54-ФЗ. onResult(orderId, confirmationUrl) на главном потоке; url=null при ошибке. */
    fun checkout(ctx: Context, plan: String, email: String, onResult: (String?, String?) -> Unit) {
        val base = BuildConfig.COLLECTOR_URL
        val main = Handler(Looper.getMainLooper())
        if (base.isBlank()) { onResult(null, null); return }
        val device = anonId(ctx)
        Thread {
            var order: String? = null; var url: String? = null
            try {
                val resp = postForResponse("$base/billing/checkout",
                    JSONObject().put("device", device).put("plan", plan).put("email", email))
                if (resp != null) {
                    val o = JSONObject(resp)
                    order = o.optString("order_id").ifBlank { null }
                    url = o.optString("confirmation_url").ifBlank { null }
                }
            } catch (e: Exception) { Log.w("Uploader", "checkout fail: ${e.message}") }
            main.post { onResult(order, url) }
        }.start()
    }

    /** Статус подписки. onResult(proUntilMs, status) на главном потоке; until=0 если Pro неактивен. */
    fun subStatus(ctx: Context, onResult: (Long, String) -> Unit) {
        val base = BuildConfig.COLLECTOR_URL
        val main = Handler(Looper.getMainLooper())
        if (base.isBlank()) { onResult(0L, ""); return }
        val device = anonId(ctx)
        Thread {
            var until = 0L; var status = ""
            try {
                val c = URL("$base/sub/status?device=$device").openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                val code = c.responseCode
                val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }
                c.disconnect()
                if (text != null) {
                    val o = JSONObject(text)
                    status = o.optString("status", "")
                    if (o.optBoolean("pro", false)) until = o.optLong("expires_ms", 0L)
                }
            } catch (e: Exception) { Log.w("Uploader", "substatus fail: ${e.message}") }
            main.post { onResult(until, status) }
        }.start()
    }

    /** Проверяет оплаченный заказ напрямую (фолбэк, если webhook не дошёл) и возвращает статус подписки. */
    fun verifyPayment(ctx: Context, orderId: String, onResult: (Long, String) -> Unit) {
        val base = BuildConfig.COLLECTOR_URL
        val main = Handler(Looper.getMainLooper())
        if (base.isBlank()) { onResult(0L, ""); return }
        val device = anonId(ctx)
        Thread {
            var until = 0L; var status = ""
            try {
                val c = URL("$base/billing/verify?device=$device&order_id=$orderId").openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 15000
                val code = c.responseCode
                val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }
                c.disconnect()
                if (text != null) {
                    val o = JSONObject(text)
                    status = o.optString("status", "")
                    if (o.optBoolean("pro", false)) until = o.optLong("expires_ms", 0L)
                }
            } catch (e: Exception) { Log.w("Uploader", "verify fail: ${e.message}") }
            main.post { onResult(until, status) }
        }.start()
    }

    /**
     * Регистрация. onResult(ok, errorOrNull). При ok сервер отправил код верификации на почту
     * (сессия/токен НЕ выдаются, устройство НЕ привязано — нужно подтвердить код через verifyConfirm).
     * Ошибка 409 если почта занята подтверждённым аккаунтом.
     */
    fun register(ctx: Context, email: String, password: String, onResult: (Boolean, String?) -> Unit) {
        val base = BuildConfig.COLLECTOR_URL
        val main = Handler(Looper.getMainLooper())
        if (base.isBlank()) { onResult(false, "нет связи с сервером"); return }
        val device = anonId(ctx)
        Thread {
            var ok = false; var err: String? = "Не удалось подключиться"
            try {
                val body = JSONObject().put("email", email).put("password", password).put("device", device)
                val (code, text) = postWithCode("$base/auth/register", body)
                if (text != null) {
                    val o = JSONObject(text)
                    if (code in 200..299 && o.optBoolean("ok", false)) { ok = true; err = null }
                    else err = o.optString("error", "Ошибка ($code)")
                }
            } catch (e: Exception) { Log.w("Uploader", "register fail: ${e.message}") }
            main.post { onResult(ok, err) }
        }.start()
    }

    /** Подтверждение почты кодом при регистрации: привязывает устройство и выдаёт сессию. */
    fun verifyConfirm(ctx: Context, email: String, code: String, onResult: (AuthResult) -> Unit) {
        confirmCode(ctx, "/auth/verify/confirm", email, code, onResult)
    }

    /** Переотправка кода верификации. Сервер всегда отвечает ok (не раскрывает наличие аккаунта). */
    fun verifyResend(ctx: Context, email: String, onResult: (Boolean) -> Unit) {
        val base = BuildConfig.COLLECTOR_URL
        val main = Handler(Looper.getMainLooper())
        if (base.isBlank()) { onResult(false); return }
        Thread {
            var ok = false
            try {
                val (code, _) = postWithCode("$base/auth/verify/resend", JSONObject().put("email", email))
                ok = code in 200..299
            } catch (e: Exception) { Log.w("Uploader", "resend fail: ${e.message}") }
            main.post { onResult(ok) }
        }.start()
    }

    /**
     * Вход, шаг 1. onResult(ok, pending, errorOrNull).
     *  - ok=true, pending="2fa" → пароль верный, код 2FA отправлен на почту → веди на OtpScreen(2fa).
     *  - ok=false, pending="verify" → почта не подтверждена, код верификации переотправлен → веди на OtpScreen(verify).
     *  - ok=false, pending=null → неверный пароль (401) или иная ошибка.
     */
    fun login(ctx: Context, email: String, password: String, onResult: (Boolean, String?, String?) -> Unit) {
        val base = BuildConfig.COLLECTOR_URL
        val main = Handler(Looper.getMainLooper())
        if (base.isBlank()) { onResult(false, null, "нет связи с сервером"); return }
        val device = anonId(ctx)
        Thread {
            var ok = false; var pending: String? = null; var err: String? = "Не удалось подключиться"
            try {
                val body = JSONObject().put("email", email).put("password", password).put("device", device)
                val (code, text) = postWithCode("$base/auth/login", body)
                if (text != null) {
                    val o = JSONObject(text)
                    pending = o.optString("pending", "").ifBlank { null }
                    if (code in 200..299 && o.optBoolean("ok", false)) { ok = true; err = null }
                    else err = o.optString("error", "Ошибка ($code)")
                }
            } catch (e: Exception) { Log.w("Uploader", "login fail: ${e.message}") }
            main.post { onResult(ok, pending, err) }
        }.start()
    }

    /** Вход, шаг 2: подтверждение 2FA-кода из письма. Выдаёт сессию. */
    fun loginConfirm(ctx: Context, email: String, code: String, onResult: (AuthResult) -> Unit) {
        confirmCode(ctx, "/auth/login/confirm", email, code, onResult)
    }

    // Общий обработчик подтверждения кода (verify/confirm и login/confirm возвращают одинаковый контракт).
    private fun confirmCode(ctx: Context, path: String, email: String, code: String, onResult: (AuthResult) -> Unit) {
        val base = BuildConfig.COLLECTOR_URL
        val main = Handler(Looper.getMainLooper())
        if (base.isBlank()) { onResult(AuthResult(false, "нет связи с сервером", 0L, null, null, false)); return }
        val device = anonId(ctx)
        Thread {
            var res = AuthResult(false, "Не удалось подключиться", 0L, null, null, false)
            try {
                val body = JSONObject().put("email", email).put("code", code).put("device", device)
                val (c, text) = postWithCode("$base$path", body)
                res = parseAuthResult(c, text)
            } catch (e: Exception) { Log.w("Uploader", "confirm fail: ${e.message}") }
            main.post { onResult(res) }
        }.start()
    }

    private fun parseAuthResult(code: Int, text: String?): AuthResult {
        if (text == null) return AuthResult(false, "Не удалось подключиться", 0L, null, null, false)
        return try {
            val o = JSONObject(text)
            val status = o.optString("status", "").ifBlank { null }
            val deviceLimit = status == "device_limit"
            if (code in 200..299 && o.optBoolean("ok", false)) {
                val until = if (o.optBoolean("pro", false)) o.optLong("expires_ms", 0L) else 0L
                AuthResult(true, null, until, status, o.optString("token", "").ifBlank { null }, false)
            } else {
                AuthResult(false, o.optString("error", "Ошибка ($code)"), 0L, status, null, deviceLimit)
            }
        } catch (e: Exception) { AuthResult(false, "Ошибка ($code)", 0L, null, null, false) }
    }

    /** Удаление аккаунта/данных. С email+паролем — весь аккаунт; иначе только данные этого устройства. */
    fun deleteAccount(ctx: Context, email: String?, password: String?, onResult: (Boolean, String?) -> Unit) {
        val base = BuildConfig.COLLECTOR_URL
        val main = Handler(Looper.getMainLooper())
        if (base.isBlank()) { onResult(false, "нет связи с сервером"); return }
        val device = anonId(ctx)
        Thread {
            var ok = false; var err: String? = "Не удалось подключиться"
            try {
                val body = JSONObject().put("device", device)
                if (!email.isNullOrBlank()) body.put("email", email)
                if (!password.isNullOrBlank()) body.put("password", password)
                val (code, text) = postWithCode("$base/account/delete", body)
                if (text != null) {
                    val o = JSONObject(text)
                    if (code in 200..299 && o.optBoolean("ok", false)) { ok = true; err = null }
                    else err = o.optString("error", "Ошибка ($code)")
                }
            } catch (e: Exception) { Log.w("Uploader", "delete fail: ${e.message}") }
            main.post { onResult(ok, err) }
        }.start()
    }

    /** Сброс пароля, шаг 1: запросить код на почту. Сервер всегда отвечает ok (не раскрывает наличие аккаунта). */
    fun resetRequest(ctx: Context, email: String, onResult: (Boolean, String?) -> Unit) {
        val base = BuildConfig.COLLECTOR_URL
        val main = Handler(Looper.getMainLooper())
        if (base.isBlank()) { onResult(false, "нет связи с сервером"); return }
        Thread {
            var ok = false; var err: String? = "Не удалось подключиться"
            try {
                val (code, text) = postWithCode("$base/auth/reset/request", JSONObject().put("email", email))
                if (code in 200..299) { ok = true; err = null }
                else if (text != null) err = JSONObject(text).optString("error", "Ошибка ($code)")
            } catch (e: Exception) { Log.w("Uploader", "reset req fail: ${e.message}") }
            main.post { onResult(ok, err) }
        }.start()
    }

    /** Сброс пароля, шаг 2: подтвердить код из письма и задать новый пароль. */
    fun resetConfirm(ctx: Context, email: String, code: String, password: String, onResult: (Boolean, String?) -> Unit) {
        val base = BuildConfig.COLLECTOR_URL
        val main = Handler(Looper.getMainLooper())
        if (base.isBlank()) { onResult(false, "нет связи с сервером"); return }
        Thread {
            var ok = false; var err: String? = "Не удалось подключиться"
            try {
                val body = JSONObject().put("email", email).put("token", code).put("password", password)
                val (c, text) = postWithCode("$base/auth/reset/confirm", body)
                if (text != null) {
                    val o = JSONObject(text)
                    if (c in 200..299 && o.optBoolean("ok", false)) { ok = true; err = null }
                    else err = o.optString("error", "Ошибка ($c)")
                }
            } catch (e: Exception) { Log.w("Uploader", "reset confirm fail: ${e.message}") }
            main.post { onResult(ok, err) }
        }.start()
    }

    private fun postWithCode(url: String, body: JSONObject): Pair<Int, String?> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 8000; c.readTimeout = 15000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }
        c.disconnect()
        return code to text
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

    /** POST с чтением тела ответа. readTimeout больше — LLM на сервере может думать. */
    private fun postForResponse(url: String, body: JSONObject): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 8000; c.readTimeout = 45000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)
            ?.bufferedReader()?.use { it.readText() }
        c.disconnect()
        return if (code in 200..299) text else null
    }

    private fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun anonId(ctx: Context): String =
        try {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        } catch (e: Exception) { "unknown" }
}
