package pro.kudadengi.app.ui

import android.app.Application
import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import pro.kudadengi.app.AuthResult
import pro.kudadengi.app.Insight
import pro.kudadengi.app.Op
import pro.kudadengi.app.Store
import pro.kudadengi.app.Uploader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Снимок состояния для Compose. Пересобирается из Store на каждый refresh(). */
data class KdUi(
    val hasAccess: Boolean = false,
    val batteryExempt: Boolean = true,
    val ops: List<Op> = emptyList(),
    val spentKopecks: Long = 0L,
    val opsCount: Int = 0,
    val byCategory: List<Pair<String, Long>> = emptyList(),
    val isPro: Boolean = false,
    val proUntilHuman: String = "",
    val analyticsLevel: Int = 0,
    val privacyChosen: Boolean = false,
    val accountEmail: String? = null,
    val lastSub: String = "",
    val monthInsight: Insight? = null,
    val banksSeen: Int = 0,
    val lastSeen: Long = 0L,
    val adviceJson: String? = null,
    val adviceLoading: Boolean = false
)

/**
 * Единый держатель состояния экранов. Оборачивает Store (SharedPreferences) и системные
 * проверки (доступ к уведомлениям, экономия батареи). Сеть — через Uploader; после ответа refresh().
 */
class KdViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private var adviceLoading = false

    var ui by mutableStateOf(KdUi())
        private set

    // Одноразовые тосты (активация Pro, ошибки разбора) — экран показывает и вызывает consumeToast().
    var toast by mutableStateOf<String?>(null)
        private set

    fun consumeToast() { toast = null }

    fun refresh(ctx: Context) {
        val access = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        if (access && !store.flag("perm")) {
            store.setFlag("perm")
            Uploader.event(ctx, "perm_granted")
        }
        val pm = ctx.getSystemService(PowerManager::class.java)
        val batteryExempt = pm?.isIgnoringBatteryOptimizations(ctx.packageName) ?: true
        val visible = store.visibleOps()
        ui = KdUi(
            hasAccess = access,
            batteryExempt = batteryExempt,
            ops = visible,
            spentKopecks = store.spentThisMonthKopecks(),
            opsCount = visible.size,
            byCategory = store.spendByCategoryThisMonth(),
            isPro = store.isPro(),
            proUntilHuman = store.proUntilHuman(),
            analyticsLevel = store.analyticsLevel(),
            privacyChosen = store.privacyChosen(),
            accountEmail = store.accountEmail(),
            lastSub = store.lastSub(),
            monthInsight = store.monthInsight(),
            banksSeen = store.banksSeen().size,
            lastSeen = store.lastSeen(),
            adviceJson = store.cachedAdvice(monthKey()),
            adviceLoading = adviceLoading
        )
    }

    fun syncSubscription(ctx: Context) {
        val pending = store.pendingOrder()
        if (pending != null) Uploader.verifyPayment(ctx, pending) { u, s -> applySub(ctx, u, s) }
        else Uploader.subStatus(ctx) { u, s -> applySub(ctx, u, s) }
    }

    private fun applySub(ctx: Context, until: Long, status: String) {
        val changed = until != store.proUntil() || status != store.lastSub()
        store.setProUntil(until)
        store.setLastSub(status)
        if (until > 0 && store.pendingOrder() != null) {
            store.setPendingOrder("")
            toast = "Pro активирован. Спасибо!"
        }
        if (changed) refresh(ctx)
    }

    fun setAnalyticsLevel(ctx: Context, level: Int) {
        store.setAnalyticsLevel(level)
        store.markPrivacyChosen()
        refresh(ctx)
    }

    fun markPrivacyChosen(ctx: Context) {
        store.markPrivacyChosen()
        refresh(ctx)
    }

    fun toggleProForTest(ctx: Context) {
        store.setPro(!store.isPro())
        refresh(ctx)
    }

    fun setPendingOrder(id: String) = store.setPendingOrder(id)

    /** Почта для чека 54-ФЗ (она же сохранит Pro при смене телефона). */
    fun setReceiptEmail(ctx: Context, email: String) {
        store.setAccountEmail(email)
        refresh(ctx)
    }

    fun runAdvice(ctx: Context) {
        if (store.spendByCategoryThisMonth().isEmpty()) {
            toast = "Пока нет трат за месяц для разбора"
            return
        }
        adviceLoading = true
        refresh(ctx)
        val profile = store.monthProfile(store.analyticsLevel() >= 2)
        Uploader.requestAdvice(ctx, monthKey(), store.analyticsLevel(), profile) { res ->
            adviceLoading = false
            if (res != null) store.setCachedAdvice(monthKey(), res.toString())
            else toast = "Не получилось получить разбор. Попробуй позже."
            refresh(ctx)
        }
    }

    /** Успешное подтверждение кода (verify/2fa): сохраняем аккаунт, токен и статус Pro. */
    fun applyAuthSuccess(ctx: Context, email: String, res: AuthResult) {
        store.setAccountEmail(email)
        store.setSessionToken(res.token)
        store.setProUntil(res.proUntil)
        store.setLastSub(res.status ?: "")
        refresh(ctx)
    }

    fun logout(ctx: Context) {
        store.clearAccount()
        refresh(ctx)
    }

    // Пароль входа держим только в памяти между шагом 1 (login) и переотправкой 2FA-кода.
    private var pendingLoginEmail: String? = null
    private var pendingLoginPassword: String? = null

    fun rememberPendingLogin(email: String, password: String) {
        pendingLoginEmail = email
        pendingLoginPassword = password
    }

    /** Переотправка 2FA-кода = повторный шаг 1 входа сохранённой парой email/пароль. */
    fun resendLogin(ctx: Context, onDone: (Boolean) -> Unit) {
        val e = pendingLoginEmail
        val p = pendingLoginPassword
        if (e == null || p == null) { onDone(false); return }
        Uploader.login(ctx, e, p) { ok, pending, _ -> onDone(ok && pending == "2fa") }
    }

    fun onDeleted(ctx: Context) {
        store.clearAccount()
        refresh(ctx)
    }

    private fun monthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
}
