package pro.kudadengi.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

/**
 * Ретеншн-луп: раз в ~неделю считает инсайт месяца локально и, если есть что вернуть,
 * шлёт пуш «нашли N ₽» — вернуть пользователя в приложение и подтолкнуть к Pro.
 * Срабатывает по будильнику AlarmManager и после ребута; каждый раз перепланирует следующий.
 */
class InsightReceiver : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent) {
        try {
            val ins = Store(ctx).monthInsight()
            if (ins != null && ins.foundKopecks >= MIN_KOPECKS) notifyInsight(ctx, ins)
        } catch (_: Exception) {
        } finally {
            schedule(ctx) // перепланируем следующий показ (и после будильника, и после ребута)
        }
    }

    private fun notifyInsight(ctx: Context, ins: Insight) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Сводки и находки", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val pi = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setContentTitle("Нашли ${rub(ins.foundKopecks)}, которые можно вернуть")
            .setContentText("Больше всего уходит на «${ins.topCategory}». Загляни в разбор трат.")
            .setSmallIcon(R.drawable.ic_launcher)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        nm.notify(NOTIF_ID, n)
    }

    private fun rub(kopecks: Long): String =
        "%,d".format(kopecks / 100).replace(',', ' ') + " ₽"

    companion object {
        private const val CHANNEL = "insights"
        private const val NOTIF_ID = 42
        private const val MIN_KOPECKS = 30_000L // не дёргаем ради мелочи (< 300 ₽)
        private const val WEEK_MS = 7L * 24 * 3600 * 1000

        /** Планирует следующий недельный показ (неточный будильник — экономит батарею, спец-разрешения не нужны). */
        fun schedule(ctx: Context) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = PendingIntent.getBroadcast(
                ctx, 7, Intent(ctx, InsightReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val next = System.currentTimeMillis() + WEEK_MS
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
            } catch (_: Exception) {
                am.set(AlarmManager.RTC_WAKEUP, next, pi)
            }
        }
    }
}
