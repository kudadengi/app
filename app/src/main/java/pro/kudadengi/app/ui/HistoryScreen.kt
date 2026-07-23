package pro.kudadengi.app.ui

import pro.kudadengi.app.ui.theme.LocalBrand
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pro.kudadengi.app.Op
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(vm: KdViewModel) {
    val brand = LocalBrand.current
    val ops = vm.ui.ops

    if (ops.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Пока нет операций",
                color = brand.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Соверши любую покупку картой — уведомление банка появится здесь через секунду.",
                color = brand.inkSoft,
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    // Группировка по календарному дню (ops уже отсортированы по времени убыв.).
    val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dayTitleFmt = SimpleDateFormat("d MMMM", Locale("ru"))
    val groups = ops.groupBy { dayKeyFmt.format(Date(it.ts)) }
        .toList() // сохраняем порядок появления (уже по убыванию времени)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp
        )
    ) {
        groups.forEach { (_, dayOps) ->
            val spent = dayOps.filter { it.amountKopecks < 0 }.sumOf { -it.amountKopecks }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, top = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        dayTitleFmt.format(Date(dayOps.first().ts)),
                        color = brand.inkSoft,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    if (spent > 0) {
                        Text(
                            formatRubKopecks(spent),
                            color = brand.inkSoft,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
            items(dayOps.size) { idx ->
                OpRow(dayOps[idx])
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun OpRow(op: Op) {
    val brand = LocalBrand.current
    val timeFmt = remember_timeFmt
    KdCard(padding = 14) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    op.merchant ?: op.bank,
                    color = brand.ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${op.bank} · ${timeFmt.format(Date(op.ts))}",
                    color = brand.inkSoft,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val debit = op.amountKopecks < 0
            Text(
                if (debit) formatRubKopecks(-op.amountKopecks) else "+" + formatRubKopecks(op.amountKopecks),
                color = if (debit) brand.ink else brand.brandInk,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}

private val remember_timeFmt = SimpleDateFormat("d MMM, HH:mm", Locale("ru"))
