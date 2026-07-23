package pro.kudadengi.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.abs

/** Локальное хранилище операций, флагов конверсии и времени последнего уведомления (heartbeat). */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("kd", Context.MODE_PRIVATE)

    /** Добавляет операцию с дедупом. Возвращает false, если это повтор (банк дублирует push). */
    fun add(op: Op): Boolean {
        val existing = all()
        val dup = existing.take(40).any {
            it.bank == op.bank && it.amountKopecks == op.amountKopecks && abs(it.ts - op.ts) < 60_000
        }
        if (dup) return false
        val arr = JSONArray(sp.getString("ops", "[]"))
        arr.put(op.toJson())
        sp.edit().putString("ops", arr.toString()).apply()
        if (sp.getString("primary_bank", null) == null) {
            sp.edit().putString("primary_bank", op.bank).apply() // Free следит за первым банком
        }
        return true
    }

    fun all(): List<Op> {
        val arr = JSONArray(sp.getString("ops", "[]"))
        return (0 until arr.length())
            .map { Op.fromJson(arr.getJSONObject(it)) }
            .sortedByDescending { it.ts }
    }

    fun count(): Int = JSONArray(sp.getString("ops", "[]")).length()

    // --- Тариф (Free / Pro) ---
    // Pro активен, если действует подписка с сервера (pro_until). dev-тумблер работает ТОЛЬКО в debug-сборке.
    fun isPro(): Boolean = (BuildConfig.DEBUG && sp.getBoolean("dev_pro", false)) || proUntil() > System.currentTimeMillis()
    fun setPro(v: Boolean) = sp.edit().putBoolean("dev_pro", v).apply() // dev-тумблер (длинный тап по логотипу, только debug)
    fun proUntil(): Long = sp.getLong("pro_until", 0L)
    fun setProUntil(ms: Long) = sp.edit().putLong("pro_until", ms).apply() // истина с сервера /sub/status
    fun proUntilHuman(): String =
        if (proUntil() > 0) java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale("ru")).format(java.util.Date(proUntil())) else ""

    // Заказ, по которому ждём оплату (чтобы после возврата из браузера опросить статус).
    fun pendingOrder(): String? = sp.getString("pending_order", null)?.ifBlank { null }
    fun setPendingOrder(id: String) = sp.edit().putString("pending_order", id).apply()

    // Аккаунт (email). Опционально — нужен, чтобы сохранить/восстановить Pro на другом телефоне.
    fun accountEmail(): String? = sp.getString("account_email", null)?.ifBlank { null }
    fun setAccountEmail(e: String) = sp.edit().putString("account_email", e).apply()

    // Токен сессии с сервера (на будущее; сейчас основная идентификация — device).
    fun sessionToken(): String? = sp.getString("session_token", null)?.ifBlank { null }
    fun setSessionToken(t: String?) = sp.edit().putString("session_token", t ?: "").apply()

    /** Выход/удаление аккаунта: чистим локальные следы аккаунта и Pro (сами операции на телефоне остаются). */
    fun clearAccount() = sp.edit()
        .remove("account_email").remove("session_token").remove("pro_until").remove("last_sub").remove("pending_order").apply()

    // Последний статусный ответ сервера по подписке (none/expired/device_limit/active) — для UI.
    fun lastSub(): String = sp.getString("last_sub", "") ?: ""
    fun setLastSub(s: String) = sp.edit().putString("last_sub", s).apply()

    /** Банк, за которым следим бесплатно (первый пойманный). */
    fun primaryBank(): String? = sp.getString("primary_bank", null)

    /** Все банки, от которых видели операции. */
    fun banksSeen(): Set<String> = all().map { it.bank }.toSet()

    /** Операции с учётом тарифа: Free — только основной банк, Pro — все. */
    fun visibleOps(): List<Op> {
        if (isPro()) return all()
        val pb = primaryBank() ?: return all()
        return all().filter { it.bank == pb }
    }

    /** Траты за месяц с учётом тарифа. */
    fun spentThisMonthKopecks(): Long {
        val start = monthStart()
        return visibleOps().filter { it.ts >= start && it.amountKopecks < 0 }.sumOf { -it.amountKopecks }
    }

    /** Разбор трат по категориям за месяц (Pro, все банки). Категория → сумма в копейках. */
    fun spendByCategoryThisMonth(): List<Pair<String, Long>> {
        val start = monthStart()
        return all().filter { it.ts >= start && it.amountKopecks < 0 }
            .groupBy { Categorizer.categorize(it) }
            .map { (cat, list) -> cat to list.sumOf { -it.amountKopecks } }
            .sortedByDescending { it.second }
    }

    // --- Приватность: сколько данных уходит на анализ ---
    // 0 = Off (ничего), 1 = Минимум (обезличенно), 2 = Нормально (с мерчантами).
    // Дефолт 0 (Off) — opt-in: на сервер ничего не уходит, пока пользователь сам не включит.
    fun analyticsLevel(): Int = sp.getInt("analytics_level", 0)
    fun setAnalyticsLevel(v: Int) = sp.edit().putInt("analytics_level", v.coerceIn(0, 2)).apply()
    fun privacyChosen(): Boolean = sp.getBoolean("privacy_chosen", false)
    fun markPrivacyChosen() = sp.edit().putBoolean("privacy_chosen", true).apply()

    // Кэш совета за месяц (чтобы не дёргать LLM на каждый показ)
    fun cachedAdvice(month: String): String? = sp.getString("advice_$month", null)?.ifBlank { null }
    fun setCachedAdvice(month: String, json: String) = sp.edit().putString("advice_$month", json).apply()

    /**
     * Обезличенная сводка трат за месяц для AI-советника.
     * withMerchants — включать ли названия мерчантов (уровень «Нормально»). Всё считается на телефоне;
     * наружу уходит только результат этой функции.
     */
    fun monthProfile(withMerchants: Boolean): JSONObject {
        val start = monthStart()
        val ops = all().filter { it.ts >= start }
        val expenseOps = ops.filter { it.amountKopecks < 0 }
        val income = ops.filter { it.amountKopecks > 0 }.sumOf { it.amountKopecks }
        val expense = expenseOps.sumOf { -it.amountKopecks }

        val catsArr = JSONArray()
        expenseOps.groupBy { Categorizer.categorize(it) }
            .map { (c, l) -> c to l.sumOf { -it.amountKopecks } }
            .sortedByDescending { it.second }
            .forEach { catsArr.put(JSONObject().put("name", it.first).put("amount", it.second)) }

        val subsOps = expenseOps.filter { Categorizer.categorize(it) == "Подписки" }
        val subs = JSONObject().put("count", subsOps.size).put("total", subsOps.sumOf { -it.amountKopecks })

        val profile = JSONObject()
            .put("income", income)
            .put("expense", expense)
            .put("op_count", expenseOps.size)
            .put("by_category", catsArr)
            .put("subscriptions", subs)

        if (withMerchants) {
            val mArr = JSONArray()
            expenseOps.filter { it.merchant != null }
                .groupBy { it.merchant!! }
                .map { (m, l) -> m to l.sumOf { -it.amountKopecks } }
                .sortedByDescending { it.second }.take(12)
                .forEach { mArr.put(JSONObject().put("name", it.first).put("amount", it.second)) }
            profile.put("top_merchants", mArr)
        }
        return profile
    }

    /**
     * Инсайт месяца для ретеншн-лупа: потенциальная экономия = все подписки + 15% от топ-категории.
     * Считается локально. null, если трат нет.
     */
    fun monthInsight(): Insight? {
        val start = monthStart()
        val exp = all().filter { it.ts >= start && it.amountKopecks < 0 }
        if (exp.isEmpty()) return null
        val byCat = exp.groupBy { Categorizer.categorize(it) }
            .map { it.key to it.value.sumOf { op -> -op.amountKopecks } }
            .sortedByDescending { it.second }
        if (byCat.isEmpty()) return null
        val subs = byCat.firstOrNull { it.first == "Подписки" }?.second ?: 0L
        val top = byCat.first()
        val found = subs + top.second * 15 / 100
        return Insight(found, top.first, top.second, subs)
    }

    // Heartbeat: время последнего полученного уведомления банка (даже нераспознанного).
    fun markSeen(ts: Long) = sp.edit().putLong("last_seen", ts).apply()
    fun lastSeen(): Long = sp.getLong("last_seen", 0L)

    // Флаги для метрик конверсии (чтобы событие слалось один раз)
    fun flag(name: String): Boolean = sp.getBoolean("flag_$name", false)
    fun setFlag(name: String) = sp.edit().putBoolean("flag_$name", true).apply()

    private fun monthStart(): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.DAY_OF_MONTH, 1)
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }
}
