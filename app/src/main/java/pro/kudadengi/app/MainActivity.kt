package pro.kudadengi.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val root by lazy { ScrollView(this) }
    private val store by lazy { Store(this) }
    private val bg = Color.parseColor("#F7F5F2")
    private val ink = Color.parseColor("#1C1C1E")
    private val inkSoft = Color.parseColor("#57544F")
    private val green = Color.parseColor("#00C566")
    private val orange = Color.parseColor("#FF7A3D")
    private val line = Color.parseColor("#EAE6DF")
    private val github = "https://github.com/kudadengi/app"
    private var adviceLoading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root.setBackgroundColor(bg)
        setContentView(root)
        Uploader.event(this, "open")
        InsightReceiver.schedule(this) // недельный пуш «нашли N ₽»
    }

    override fun onResume() {
        super.onResume()
        if (hasNotificationAccess()) {
            ContextCompat.startForegroundService(this, Intent(this, KeepAliveService::class.java))
            requestPostNotifications()
        }
        render()
        // Синхронизируем подписку с сервером. Если ждём оплату — проверяем заказ напрямую
        // (фолбэк на случай, если webhook от ЮKassa не дошёл), иначе обычный статус.
        val pending = store.pendingOrder()
        if (pending != null) Uploader.verifyPayment(this, pending) { u, s -> applySub(u, s) }
        else Uploader.subStatus(this) { u, s -> applySub(u, s) }
    }

    private fun applySub(until: Long, status: String) {
        val changed = until != store.proUntil() || status != store.lastSub()
        store.setProUntil(until)
        store.setLastSub(status)
        if (until > 0 && store.pendingOrder() != null) {
            store.setPendingOrder("")
            Toast.makeText(this, "Pro активирован. Спасибо!", Toast.LENGTH_LONG).show()
        }
        if (changed) render()
    }

    private fun render() {
        val granted = hasNotificationAccess()
        if (granted && !store.flag("perm")) {
            store.setFlag("perm")
            Uploader.event(this, "perm_granted")
        }
        root.removeAllViews()
        root.addView(if (granted) mainScreen() else onboarding())
    }

    // --- Онбординг ---
    private fun onboarding(): View {
        val col = column()
        col.addView(logo())
        col.addView(text("Куда уходят\nтвои деньги?", 34f, ink, bold = true).apply { setPadding(0, dp(24), 0, dp(12)) })
        col.addView(text("Приложение читает уведомления от твоих банков и собирает все траты в одну картину. Ничего вводить не надо.", 17f, inkSoft))

        col.addView(card().apply {
            addView(bullet("Только чтение. Переводить деньги приложение не может."))
            addView(bullet("Ты сам решаешь, что уходит на анализ — можно и выключить."))
            addView(bullet("Код открыт — можно проверить, что мы только читаем."))
            addView(bullet("Отключить доступ можно в любой момент."))
        }.also { (it.layoutParams as LinearLayout.LayoutParams).topMargin = dp(20) })

        col.addView(primaryButton("Разрешить доступ к уведомлениям") {
            Uploader.event(this, "perm_click")
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }.also { (it.layoutParams as LinearLayout.LayoutParams).topMargin = dp(28) })

        col.addView(text("Найди «Куда Деньги» в списке и включи доступ.", 14f, inkSoft, gravity = Gravity.CENTER)
            .also { it.setPadding(0, dp(12), 0, 0) })
        col.addView(linkText("Открытый код на GitHub →") { openUrl(github) }
            .also { it.setPadding(0, dp(16), 0, 0) })
        return col
    }

    // --- Главный экран ---
    private fun mainScreen(): View {
        val col = column()
        col.addView(headerRow())

        // Первый запуск: явное согласие на отправку данных для разбора (дефолт — Нормально).
        if (!store.privacyChosen()) col.addView(consentCard())

        val ops = store.visibleOps()
        val spent = store.spentThisMonthKopecks()

        // Статус слежения
        col.addView(statusRow().also { (it.layoutParams as LinearLayout.LayoutParams).topMargin = dp(16) })

        // Шаг батареи — критично для надёжности на агрессивных прошивках
        if (!isBatteryExempt()) {
            col.addView(warnCard(
                "Чтобы не терять траты",
                "Прошивки часто выгружают фоновые приложения. Отключи экономию батареи для «Куда Деньги».",
                "Отключить экономию батареи"
            ) { requestBatteryExemption() })
        }

        // Heartbeat: давно нет уведомлений
        val last = store.lastSeen()
        if (ops.isNotEmpty() && last > 0 && System.currentTimeMillis() - last > 26 * 3600_000L) {
            col.addView(warnCard(
                "Больше суток тишина",
                "От банков давно не приходили уведомления. Проверь, что доступ включён и приложение не в экономии батареи.",
                null
            ) {})
        }

        // Анти-фрод: устройство сверх лимита аккаунта (3) — Pro тут не действует.
        if (store.lastSub() == "device_limit") {
            col.addView(warnCard(
                "Слишком много устройств",
                "На этом аккаунте уже максимум устройств с Pro (3). Зайди с основного телефона или отвяжи неиспользуемое.",
                null
            ) {})
        }

        col.addView(card().apply {
            addView(text("Потрачено в этом месяце", 15f, inkSoft))
            addView(text(rub(spent), 44f, ink, bold = true).also { it.setPadding(0, dp(6), 0, dp(2)) })
            addView(text(if (ops.isEmpty()) "Ждём первое уведомление от банка…" else "Поймано операций: ${ops.size}", 14f, inkSoft))
        }.also { (it.layoutParams as LinearLayout.LayoutParams).topMargin = dp(16) })

        // Переключатель приватности — что уходит на анализ (виден всегда).
        col.addView(privacyRow())

        // Аккаунт — опциональный вход/регистрация для сохранения Pro.
        col.addView(accountRow())

        // Тариф: Pro — разбор по категориям (все банки) + AI-советник; Free — апселл на Pro.
        if (store.isPro()) {
            val byCat = store.spendByCategoryThisMonth()
            if (byCat.isNotEmpty()) {
                col.addView(text("На что уходит · все банки", 15f, inkSoft, bold = true).also { it.setPadding(dp(4), dp(24), 0, dp(8)) })
                col.addView(categoryCard(byCat))
            }
            col.addView(adviceSection(monthKey()))
        } else if (ops.isNotEmpty()) {
            val ins = store.monthInsight()
            if (ins != null && ins.foundKopecks >= 30_000L) {
                col.addView(proCard(
                    "Нашли ~${rub(ins.foundKopecks)}, которые можно вернуть",
                    "Больше всего уходит на «${ins.topCategory}». Pro (990 ₽/год) окупается первой же находкой — покажет все банки и разбор трат.",
                    "Оформить Pro — $priceYear"
                ) { openPro() })
            } else {
                val more = store.banksSeen().size > 1
                col.addView(proCard(
                    if (more) "У тебя несколько банков" else "Собери все банки вместе",
                    if (more) "Бесплатно показываем один банк. Pro соберёт все твои карты в одну картину и включит AI-советник."
                    else "Pro покажет все твои банки вместе, разложит траты по категориям и подскажет, где утекают деньги.",
                    "Оформить Pro — $priceYear"
                ) { openPro() })
            }
        }

        if (ops.isEmpty()) {
            col.addView(text("Соверши любую покупку картой — уведомление банка появится здесь через секунду.", 15f, inkSoft, gravity = Gravity.CENTER)
                .also { it.setPadding(0, dp(28), 0, 0) })
        } else {
            col.addView(text("Последние операции", 15f, inkSoft, bold = true).also { it.setPadding(dp(4), dp(24), 0, dp(8)) })
            ops.take(40).forEach { col.addView(opRow(it)) }
        }
        return col
    }

    private fun statusRow(): View {
        val row = card()
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(dp(18), dp(14), dp(18), dp(14))
        val dot = View(this).apply {
            background = GradientDrawable().apply { setColor(green); shape = GradientDrawable.OVAL }
            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { gravity = Gravity.CENTER_VERTICAL; rightMargin = dp(10) }
        }
        row.addView(dot)
        row.addView(text("Слежу за твоими тратами", 15f, ink, bold = true))
        return row
    }

    private fun opRow(op: Op): View {
        val rowCard = card()
        rowCard.orientation = LinearLayout.HORIZONTAL
        rowCard.gravity = Gravity.CENTER_VERTICAL
        rowCard.setPadding(dp(18), dp(14), dp(18), dp(14))
        (rowCard.layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)

        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        left.addView(text(op.merchant ?: op.bank, 16f, ink, bold = true).apply { maxLines = 1 })
        val time = SimpleDateFormat("d MMM, HH:mm", Locale("ru")).format(Date(op.ts))
        left.addView(text("${op.bank} · $time", 13f, inkSoft).apply { maxLines = 1 })
        rowCard.addView(left)

        // Сумма: ширина WRAP_CONTENT — иначе MATCH_PARENT из хелпера text() съедает
        // всю ширину строки и левая колонка схлопывается в ноль (баг «гигантские пустые карточки»).
        val amt = if (op.amountKopecks < 0) rub(-op.amountKopecks) else "+" + rub(op.amountKopecks)
        val amtView = text(amt, 17f, if (op.amountKopecks < 0) ink else green, bold = true)
        amtView.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { leftMargin = dp(12) }
        rowCard.addView(amtView)
        return rowCard
    }

    // --- helpers ---
    private fun hasNotificationAccess() =
        NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)

    private fun isBatteryExempt(): Boolean {
        val pm = getSystemService(PowerManager::class.java)
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun requestBatteryExemption() {
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun requestPostNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    private fun rub(kopecks: Long): String {
        val rubbles = kopecks / 100
        return "%,d".format(rubbles).replace(',', ' ') + " ₽"
    }

    private fun column() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(28), dp(20), dp(40))
    }

    private fun logo(): View = TextView(this).apply {
        text = "Куда Деньги"; textSize = 19f; setTypeface(null, Typeface.BOLD); setTextColor(ink)
    }

    // --- Тариф Free/Pro ---
    private fun headerRow(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val lg = logo()
        lg.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lg.setOnLongClickListener { toggleProForTest(); true } // тест Pro, пока нет биллинга
        row.addView(lg)
        row.addView(tierPill())
        return row
    }

    private fun tierPill(): View {
        val pro = store.isPro()
        return TextView(this).apply {
            text = if (pro) "PRO" else "Free"
            textSize = 13f; setTypeface(null, Typeface.BOLD)
            setTextColor(if (pro) Color.WHITE else inkSoft)
            setPadding(dp(14), dp(6), dp(14), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                if (pro) setColor(green) else { setColor(Color.WHITE); setStroke(dp(1), line) }
            }
            setOnClickListener { openPro() }
        }
    }

    private fun categoryCard(items: List<Pair<String, Long>>): View {
        val c = card()
        items.take(8).forEachIndexed { i, pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(if (i == 0) 0 else 12), 0, 0)
            }
            val name = text(pair.first, 15f, ink)
            name.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            row.addView(name)
            val amt = text(rub(pair.second), 15f, ink, bold = true)
            amt.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(12) }
            row.addView(amt)
            c.addView(row)
        }
        return c
    }

    private fun proCard(title: String, body: String, cta: String?, onClick: () -> Unit): View {
        val c = card().apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(16) }
        c.addView(text(title, 16f, ink, bold = true))
        c.addView(text(body, 14f, inkSoft).also { it.setPadding(0, dp(6), 0, if (cta != null) dp(14) else 0) })
        if (cta != null) {
            c.addView(Button(this).apply {
                text = cta; textSize = 15f; isAllCaps = false
                setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { setColor(green); cornerRadius = dp(999).toFloat() }
                setPadding(0, dp(12), 0, dp(12))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                setOnClickListener { onClick() }
            })
        }
        return c
    }

    private fun linkText(label: String, onClick: () -> Unit): TextView =
        text(label, 14f, green, bold = true, gravity = Gravity.CENTER).apply { setOnClickListener { onClick() } }

    private val priceYear = "990 ₽/год"

    private fun openPro() {
        if (store.isPro()) {
            val until = store.proUntilHuman()
            Toast.makeText(this, if (until.isNotBlank()) "Pro активен до $until" else "Pro активен", Toast.LENGTH_SHORT).show()
            return
        }
        startCheckout("pro_year")
    }

    private fun startCheckout(plan: String) {
        val email = store.accountEmail()
        if (email.isNullOrBlank()) askEmailThenCheckout(plan) else doCheckout(plan, email)
    }

    // Чек 54-ФЗ обязателен → перед оплатой нужен email покупателя (он же сохранит Pro при смене телефона).
    private fun askEmailThenCheckout(plan: String) {
        val input = EditText(this).apply {
            hint = "Почта для чека"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle("Куда прислать чек")
            .setMessage("На эту почту придёт чек об оплате. Она же сохранит Pro, если сменишь телефон.")
            .setView(box)
            .setPositiveButton("Продолжить") { _, _ ->
                val e = input.text.toString().trim()
                if (e.length < 5 || !e.contains("@") || !e.substringAfterLast("@").contains(".")) {
                    Toast.makeText(this, "Введите корректную почту", Toast.LENGTH_SHORT).show()
                } else {
                    store.setAccountEmail(e)
                    doCheckout(plan, e)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun doCheckout(plan: String, email: String) {
        Uploader.event(this, "checkout_start")
        Toast.makeText(this, "Открываю оплату…", Toast.LENGTH_SHORT).show()
        Uploader.checkout(this, plan, email) { order, url ->
            if (url != null) {
                if (order != null) store.setPendingOrder(order)
                openUrl(url)
            } else {
                Toast.makeText(this, "Не удалось открыть оплату. Попробуй позже.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openUrl(u: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (e: Exception) {}
    }

    private fun toggleProForTest() {
        val now = !store.isPro()
        store.setPro(now)
        Toast.makeText(this, if (now) "Pro включён (тест)" else "Pro выключен", Toast.LENGTH_SHORT).show()
        render()
    }

    // --- Приватность ---
    private val privacyLabels = arrayOf("Выключено", "Минимум", "Нормально")

    private fun consentCard(): View {
        val c = card().apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(16)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EEF9F1")); cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#CDEBD7"))
            }
        }
        c.addView(text("Как мы делаем разбор", 16f, ink, bold = true))
        c.addView(text("Разбор трат считает наш сервер. Чтобы он был точным, по умолчанию приложение отправляет туда суммы и названия мест твоих покупок — только для анализа, без доступа к счёту. Это можно ужать до обезличенного минимума или выключить.", 14f, inkSoft)
            .also { it.setPadding(0, dp(6), 0, dp(14)) })
        c.addView(Button(this).apply {
            text = "Оставить как есть"; textSize = 15f; isAllCaps = false
            setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { setColor(green); cornerRadius = dp(999).toFloat() }
            setPadding(0, dp(12), 0, dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            setOnClickListener { store.markPrivacyChosen(); render() }
        })
        c.addView(linkText("Настроить приватность") { showPrivacyDialog() }.also { it.setPadding(0, dp(12), 0, 0) })
        return c
    }

    private fun privacyRow(): View {
        val row = card()
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(18), dp(14), dp(18), dp(14))
        (row.layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
        val l = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        l.addView(text("Данные на анализ", 15f, ink, bold = true))
        l.addView(text(privacyLabels[store.analyticsLevel()], 13f, inkSoft))
        row.addView(l)
        val edit = text("Изменить ›", 14f, green, bold = true)
        edit.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        row.addView(edit)
        row.setOnClickListener { showPrivacyDialog() }
        return row
    }

    private fun showPrivacyDialog() {
        val items = arrayOf(
            "Выключено — ничего не отправлять",
            "Минимум — обезличенные суммы по категориям",
            "Нормально — с названиями мест, лучший разбор"
        )
        AlertDialog.Builder(this)
            .setTitle("Что уходит на анализ")
            .setSingleChoiceItems(items, store.analyticsLevel()) { d, which ->
                store.setAnalyticsLevel(which)
                store.markPrivacyChosen()
                d.dismiss()
                render()
            }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    // --- Аккаунт ---
    private fun accountRow(): View {
        val row = card()
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(18), dp(14), dp(18), dp(14))
        (row.layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
        val l = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val email = store.accountEmail()
        l.addView(text(if (email != null) "Аккаунт" else "Войти или зарегистрироваться", 15f, ink, bold = true))
        l.addView(text(email ?: "Сохрани Pro на случай смены телефона", 13f, inkSoft).apply { maxLines = 1 })
        row.addView(l)
        val go = text("→", 18f, green, bold = true)
        go.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        row.addView(go)
        row.setOnClickListener { showAuthDialog() }
        return row
    }

    private fun showAuthDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val emailIn = EditText(this).apply {
            hint = "Почта"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(store.accountEmail() ?: "")
        }
        val passIn = EditText(this).apply {
            hint = "Пароль (6+ символов)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        box.addView(emailIn)
        box.addView(passIn)
        box.addView(text("Нужно, только чтобы сохранить Pro и восстановить его на другом телефоне. Приложение работает и без аккаунта.", 13f, inkSoft)
            .also { it.setPadding(0, dp(12), 0, 0) })
        val dlg = AlertDialog.Builder(this)
            .setTitle("Аккаунт")
            .setView(box)
            .setPositiveButton("Войти", null)
            .setNeutralButton("Регистрация", null)
            .setNegativeButton("Отмена", null)
            .create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                doAuth("login", emailIn.text.toString(), passIn.text.toString(), dlg)
            }
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                doAuth("register", emailIn.text.toString(), passIn.text.toString(), dlg)
            }
        }
        dlg.show()
    }

    private fun doAuth(mode: String, email: String, pass: String, dlg: AlertDialog) {
        val e = email.trim()
        if (!e.contains("@") || pass.length < 6) {
            Toast.makeText(this, "Введи почту и пароль от 6 символов", Toast.LENGTH_SHORT).show()
            return
        }
        Uploader.auth(this, mode, e, pass) { ok, err, until, status ->
            if (ok) {
                store.setAccountEmail(e)
                store.setProUntil(until)
                store.setLastSub(status ?: "")
                dlg.dismiss()
                val msg = when {
                    until > 0 -> "Готово — Pro восстановлен"
                    status == "device_limit" -> "Вошёл как $e. Но на аккаунте уже максимум устройств с Pro (3)."
                    else -> "Готово, вошёл как $e"
                }
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                render()
            } else {
                Toast.makeText(this, err ?: "Не получилось", Toast.LENGTH_LONG).show()
            }
        }
    }

    // --- AI-советник ---
    private fun monthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    private fun adviceSection(month: String): View {
        if (adviceLoading) return proCard("AI-советник", "Считаю твой разбор…", null) {}
        if (store.analyticsLevel() == 0) {
            return proCard("AI-советник выключен",
                "Отправка данных выключена. Включи «Минимум» или «Нормально», чтобы получить разбор трат.",
                "Настроить приватность") { showPrivacyDialog() }
        }
        val cached = store.cachedAdvice(month)
        if (cached != null) {
            return try { adviceCard(org.json.JSONObject(cached), month) }
            catch (e: Exception) { adviceButtonCard(month) }
        }
        return adviceButtonCard(month)
    }

    private fun adviceButtonCard(month: String): View =
        proCard("AI-советник",
            "Разберу твои траты за месяц и подскажу, где сократить без боли.",
            "Разобрать мои траты") { runAdvice(month) }

    private fun runAdvice(month: String) {
        if (store.spendByCategoryThisMonth().isEmpty()) {
            Toast.makeText(this, "Пока нет трат за месяц для разбора", Toast.LENGTH_SHORT).show()
            return
        }
        adviceLoading = true
        render()
        val profile = store.monthProfile(store.analyticsLevel() >= 2)
        Uploader.requestAdvice(this, month, store.analyticsLevel(), profile) { res ->
            adviceLoading = false
            if (res != null) store.setCachedAdvice(month, res.toString())
            else Toast.makeText(this, "Не получилось получить разбор. Попробуй позже.", Toast.LENGTH_SHORT).show()
            render()
        }
    }

    private fun adviceCard(a: org.json.JSONObject, month: String): View {
        val c = card().apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(16) }
        c.addView(text("AI-советник", 16f, ink, bold = true))
        val summary = a.optString("summary")
        if (summary.isNotBlank()) c.addView(text(summary, 15f, ink).also { it.setPadding(0, dp(8), 0, dp(2)) })

        a.optJSONArray("findings")?.let { arr ->
            for (i in 0 until arr.length()) c.addView(bulletDot(arr.optString(i)))
        }
        a.optJSONArray("recommendations")?.let { arr ->
            if (arr.length() > 0) c.addView(text("Что сделать", 14f, inkSoft, bold = true).also { it.setPadding(0, dp(12), 0, dp(2)) })
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                val saving = r.optLong("saving", 0)
                val t = r.optString("text")
                c.addView(bulletDot(if (saving > 0) "$t  (~${rub(saving)}/мес)" else t))
            }
        }
        val total = a.optLong("total_saving", 0)
        if (total > 0) c.addView(text("Можно вернуть до ${rub(total)}/мес", 16f, green, bold = true).also { it.setPadding(0, dp(12), 0, dp(6)) })

        c.addView(Button(this).apply {
            text = "Разобрать заново"; textSize = 14f; isAllCaps = false
            setTextColor(green); setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(999).toFloat(); setStroke(dp(1), green) }
            setPadding(0, dp(10), 0, dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(12) }
            setOnClickListener { runAdvice(month) }
        })
        return c
    }

    private fun bulletDot(s: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, dp(6))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val dot = text("•", 15f, green, bold = true)
        dot.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            .apply { rightMargin = dp(10) }
        row.addView(dot)
        val t = text(s, 15f, ink)
        t.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        row.addView(t)
        return row
    }

    private fun text(s: String, size: Float, color: Int, bold: Boolean = false, gravity: Int = Gravity.START): TextView =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            setGravity(gravity)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

    private fun bullet(s: String): View = TextView(this).apply {
        text = "✓  $s"; textSize = 15f; setTextColor(ink); setPadding(0, dp(8), 0, dp(8))
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(18), dp(20), dp(18))
        background = GradientDrawable().apply {
            setColor(Color.WHITE); cornerRadius = dp(18).toFloat(); setStroke(dp(1), line)
        }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    }

    private fun warnCard(title: String, body: String, action: String?, onClick: () -> Unit): View {
        val c = card().apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFF4EE")); cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#FFD9C4"))
            }
        }
        c.addView(text(title, 16f, Color.parseColor("#8A3D16"), bold = true))
        c.addView(text(body, 14f, Color.parseColor("#8A3D16")).also { it.setPadding(0, dp(6), 0, if (action != null) dp(14) else 0) })
        if (action != null) {
            c.addView(Button(this).apply {
                text = action; textSize = 15f; isAllCaps = false
                setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
                background = GradientDrawable().apply { setColor(orange); cornerRadius = dp(999).toFloat() }
                setPadding(0, dp(12), 0, dp(12))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                setOnClickListener { onClick() }
            })
        }
        return c
    }

    private fun primaryButton(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label; textSize = 17f; isAllCaps = false
        setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
        background = GradientDrawable().apply { setColor(green); cornerRadius = dp(999).toFloat() }
        setPadding(0, dp(16), 0, dp(16))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        setOnClickListener { onClick() }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
