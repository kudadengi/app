package pro.kudadengi.app.ui

import pro.kudadengi.app.ui.theme.LocalBrand
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pro.kudadengi.app.BuildConfig

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(vm: KdViewModel, onGoHistory: () -> Unit) {
    val context = LocalContext.current
    val brand = LocalBrand.current
    val ui = vm.ui

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        // Заголовок + бейдж тарифа. Длинный тап по логотипу — тест Pro (только debug).
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Куда Деньги",
                color = brand.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                modifier = Modifier
                    .weight(1f)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { if (BuildConfig.DEBUG) vm.toggleProForTest(context) }
                    )
            )
            TierPill(ui.isPro)
        }

        if (!ui.privacyChosen) {
            Spacer(Modifier.height(16.dp))
            ConsentCard(vm)
        }

        Spacer(Modifier.height(16.dp))
        StatusRow()

        // Батарея — критично на агрессивных прошивках.
        if (!ui.batteryExempt) {
            Spacer(Modifier.height(12.dp))
            WarnCard(
                "Чтобы не терять траты",
                "Прошивки часто выгружают фоновые приложения. Отключи экономию батареи для «Куда Деньги».",
                "Отключить экономию батареи"
            ) { requestBatteryExemption(context) }
        }

        // Heartbeat: больше суток тишины.
        if (ui.ops.isNotEmpty() && ui.lastSeen > 0 &&
            System.currentTimeMillis() - ui.lastSeen > 26 * 3600_000L
        ) {
            Spacer(Modifier.height(12.dp))
            WarnCard(
                "Больше суток тишина",
                "От банков давно не приходили уведомления. Проверь, что доступ включён и приложение не в экономии батареи."
            )
        }

        // Анти-фрод: устройство сверх лимита аккаунта.
        if (ui.lastSub == "device_limit") {
            Spacer(Modifier.height(12.dp))
            WarnCard(
                "Слишком много устройств",
                "На этом аккаунте уже максимум устройств с Pro (3). Зайди с основного телефона или отвяжи неиспользуемое."
            )
        }

        Spacer(Modifier.height(16.dp))
        KdCard {
            Text("Потрачено в этом месяце", color = brand.inkSoft, fontSize = 15.sp)
            Text(
                formatRubKopecks(ui.spentKopecks),
                color = brand.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 44.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
            )
            Text(
                if (ui.ops.isEmpty()) "Ждём первое уведомление от банка…" else "Поймано операций: ${ui.opsCount}",
                color = brand.inkSoft,
                fontSize = 14.sp
            )
        }

        // Короткий обзор: топ-категории (Pro, все банки). Полная лента — во вкладке «История».
        if (ui.isPro && ui.byCategory.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            SectionTitle("На что уходит · все банки", Modifier.padding(start = 4.dp, bottom = 8.dp))
            KdCard {
                ui.byCategory.take(4).forEachIndexed { i, pair ->
                    if (i > 0) Spacer(Modifier.height(12.dp))
                    KeyValueRow(pair.first, formatRubKopecks(pair.second))
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Смотреть все операции →",
                    color = brand.brandInk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable(onClick = onGoHistory)
                )
            }
        } else if (ui.ops.isNotEmpty() && !ui.isPro) {
            Spacer(Modifier.height(16.dp))
            FreeUpsellCard(vm)
        }

        if (ui.ops.isEmpty()) {
            Spacer(Modifier.height(28.dp))
            Text(
                "Соверши любую покупку картой — уведомление банка появится здесь через секунду.",
                color = brand.inkSoft,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TierPill(pro: Boolean) {
    val brand = LocalBrand.current
    Surface(
        shape = PillShape,
        color = if (pro) brand.brand else MaterialTheme.colorScheme.surface,
        border = if (pro) null else androidx.compose.foundation.BorderStroke(1.dp, brand.line)
    ) {
        Text(
            if (pro) "PRO" else "Free",
            color = if (pro) androidx.compose.ui.graphics.Color.White else brand.inkSoft,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun StatusRow() {
    val brand = LocalBrand.current
    KdCard(padding = 14) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(10.dp)
                    .background(brand.brand, CircleShape)
            )
            Spacer(Modifier.width(10.dp))
            Text("Слежу за твоими тратами", color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

@Composable
private fun ConsentCard(vm: KdViewModel) {
    val context = LocalContext.current
    val brand = LocalBrand.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = brand.consentBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, brand.consentBorder)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text("Как мы делаем разбор", color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(
                "Точный разбор трат может считать наш сервер. По умолчанию на него ничего не уходит — ты сам решаешь: отправлять обезличенные суммы по категориям, добавить названия мест или оставить выключенным. Всё считается на телефоне, доступа к счёту нет.",
                color = brand.inkSoft,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
            )
            PrimaryButton("Понятно") { vm.markPrivacyChosen(context) }
        }
    }
}

@Composable
private fun FreeUpsellCard(vm: KdViewModel) {
    val brand = LocalBrand.current
    val ins = vm.ui.monthInsight
    val strong = ins != null && ins.foundKopecks >= 30_000L
    val moreBanks = vm.ui.banksSeen > 1
    val title: String
    val body: String
    if (strong) {
        title = "Нашли ~${formatRubKopecks(ins!!.foundKopecks)}, которые можно вернуть"
        body = "Больше всего уходит на «${ins.topCategory}». Pro (990 ₽/год) окупается первой же находкой — покажет все банки и разбор трат."
    } else if (moreBanks) {
        title = "У тебя несколько банков"
        body = "Бесплатно показываем один банк. Pro соберёт все твои карты в одну картину и включит AI-советник."
    } else {
        title = "Собери все банки вместе"
        body = "Pro покажет все твои банки вместе, разложит траты по категориям и подскажет, где утекают деньги."
    }
    KdCard {
        Text(title, color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(body, color = brand.inkSoft, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
        BuyProButton(vm, "Оформить Pro — $PRICE_YEAR")
    }
}

private fun requestBatteryExemption(context: android.content.Context) {
    try {
        context.startActivity(
            android.content.Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}")
            )
        )
    } catch (e: Exception) {
        try {
            context.startActivity(android.content.Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (e2: Exception) {
            Toast.makeText(context, "Откройте настройки батареи вручную", Toast.LENGTH_SHORT).show()
        }
    }
}
