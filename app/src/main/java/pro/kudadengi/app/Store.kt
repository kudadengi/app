package pro.kudadengi.app

import android.content.Context
import org.json.JSONArray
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
    fun isPro(): Boolean = sp.getBoolean("pro", false)
    fun setPro(v: Boolean) = sp.edit().putBoolean("pro", v).apply()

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
