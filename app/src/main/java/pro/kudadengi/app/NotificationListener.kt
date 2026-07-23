package pro.kudadengi.app

import android.app.Notification
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import org.json.JSONObject

/**
 * Ядро прототипа: слушает уведомления, фильтрует по банкам, парсит и сохраняет ЛОКАЛЬНО.
 * На сервер уходит только обезличенный агрегат (категория+сумма+день), сырьё остаётся на телефоне.
 */
class NotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        ContextCompat.startForegroundService(this, Intent(this, KeepAliveService::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (!BankParser.isBank(pkg)) return

        val store = Store(applicationContext)
        store.markSeen(sbn.postTime) // heartbeat

        val ex = sbn.notification.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString()

        val op = BankParser.parse(pkg, title, text, sbn.postTime) ?: return

        val isFirst = store.count() == 0
        if (!store.add(op)) return // дубль push — не обрабатываем

        val category = Categorizer.categorize(op)
        Uploader.event(applicationContext, "op", JSONObject().put("bank", op.bank).put("dir", op.direction))
        // opt-in: обезличенный агрегат уходит только после явного выбора пользователя и не на уровне Off.
        if (store.privacyChosen() && store.analyticsLevel() >= 1) Uploader.sendAgg(applicationContext, op, category)
        if (isFirst) Uploader.event(applicationContext, "first_op")
    }
}
