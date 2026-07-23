package pro.kudadengi.app.ui

import pro.kudadengi.app.ui.theme.LocalBrand
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

// --- Модель разбора (устойчива к отсутствию новых полей в старом кэше) ---
private data class Health(val score: Int, val label: String, val headline: String)
private data class Cat(val name: String, val amount: Long, val share: Int, val verdict: String, val comment: String)
private data class Rec(val text: String, val saving: Long, val effort: String)
private data class Advice(
    val summary: String,
    val health: Health?,
    val findings: List<String>,
    val categories: List<Cat>,
    val recommendations: List<Rec>,
    val totalSaving: Long,
    val priority: String?
)

private fun parseAdvice(raw: String?): Advice? {
    if (raw.isNullOrBlank()) return null
    return try {
        val o = JSONObject(raw)
        val health = o.optJSONObject("health")?.let {
            Health(
                score = it.optInt("score", 0).coerceIn(0, 100),
                label = it.optString("label", ""),
                headline = it.optString("headline", "")
            )
        }
        val findings = o.optJSONArray("findings")?.let { arr ->
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        } ?: emptyList()
        val categories = o.optJSONArray("categories")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let {
                    Cat(
                        name = it.optString("name"),
                        amount = it.optLong("amount", 0),
                        share = it.optInt("share", 0),
                        verdict = it.optString("verdict", "ok"),
                        comment = it.optString("comment", "")
                    )
                }
            }
        } ?: emptyList()
        val recs = o.optJSONArray("recommendations")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let {
                    Rec(
                        text = it.optString("text"),
                        saving = it.optLong("saving", 0),
                        effort = it.optString("effort", "")
                    )
                }
            }
        } ?: emptyList()
        Advice(
            summary = o.optString("summary", ""),
            health = health,
            findings = findings,
            categories = categories,
            recommendations = recs,
            totalSaving = o.optLong("total_saving", 0),
            priority = o.optString("priority", "").ifBlank { null }
        )
    } catch (e: Exception) { null }
}

@Composable
fun AdviceScreen(vm: KdViewModel) {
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
        Text("Советник", color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 28.sp)
        Text(
            "Разбор трат и где сократить без боли",
            color = brand.inkSoft,
            fontSize = 15.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
        )

        when {
            !ui.isPro -> ProStub(vm)
            ui.adviceLoading -> LoadingCard()
            ui.analyticsLevel == 0 -> EnableAnalyticsCard(vm)
            else -> {
                val advice = parseAdvice(ui.adviceJson)
                if (advice == null) IntroCard(vm)
                else RichAdvice(advice) { vm.runAdvice(context) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ProStub(vm: KdViewModel) {
    val brand = LocalBrand.current
    KdCard {
        Text("AI-советник — в Pro", color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(
            "Pro разберёт твои траты за месяц, оценит здоровье бюджета и подскажет, где реально сократить. Окупается первой же находкой.",
            color = brand.inkSoft,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
        )
        BuyProButton(vm, "Оформить Pro — $PRICE_YEAR")
    }
}

@Composable
private fun LoadingCard() {
    val brand = LocalBrand.current
    KdCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = brand.brandInk,
                strokeWidth = 3.dp
            )
            Spacer(Modifier.width(14.dp))
            Text("Считаю твой разбор…", color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun EnableAnalyticsCard(vm: KdViewModel) {
    val context = LocalContext.current
    val brand = LocalBrand.current
    KdCard {
        Text("Включите разбор", color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(
            "Отправка данных на анализ выключена. Включи «Нормально» (лучший разбор с названиями мест) или «Минимум» (только обезличенные суммы по категориям). Всё считается на телефоне.",
            color = brand.inkSoft,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
        )
        PrimaryButton("Включить разбор (Нормально)") { vm.setAnalyticsLevel(context, 2) }
        Spacer(Modifier.height(10.dp))
        SecondaryButton("Только обезличенно (Минимум)") { vm.setAnalyticsLevel(context, 1) }
    }
}

@Composable
private fun IntroCard(vm: KdViewModel) {
    val context = LocalContext.current
    val brand = LocalBrand.current
    KdCard {
        Text("Готов разобрать твои траты", color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(
            "Разберу траты за месяц, оценю здоровье бюджета и подскажу, где сократить без боли.",
            color = brand.inkSoft,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
        )
        PrimaryButton("Разобрать мои траты") { vm.runAdvice(context) }
    }
}

@Composable
private fun RichAdvice(a: Advice, onRerun: () -> Unit) {
    val brand = LocalBrand.current

    // Здоровье бюджета
    if (a.health != null) {
        HealthCard(a.health)
        Spacer(Modifier.height(16.dp))
    }

    if (a.summary.isNotBlank()) {
        KdCard {
            Text(a.summary, color = brand.ink, fontSize = 16.sp)
        }
        Spacer(Modifier.height(16.dp))
    }

    if (a.findings.isNotEmpty()) {
        SectionTitle("Что нашли", Modifier.padding(start = 4.dp, bottom = 8.dp))
        KdCard {
            a.findings.forEachIndexed { i, f ->
                if (i > 0) Spacer(Modifier.height(6.dp))
                BulletDot(f)
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (a.categories.isNotEmpty()) {
        SectionTitle("Категории", Modifier.padding(start = 4.dp, bottom = 8.dp))
        KdCard {
            a.categories.forEachIndexed { i, c ->
                if (i > 0) {
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.material3.HorizontalDivider(color = brand.line)
                    Spacer(Modifier.height(12.dp))
                }
                CategoryRow(c)
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (a.recommendations.isNotEmpty()) {
        SectionTitle("Что сделать", Modifier.padding(start = 4.dp, bottom = 8.dp))
        a.recommendations.forEachIndexed { i, r ->
            if (i > 0) Spacer(Modifier.height(8.dp))
            RecommendationCard(r)
        }
        Spacer(Modifier.height(16.dp))
    }

    if (a.totalSaving > 0 || a.priority != null) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CardShape,
            color = brand.consentBg,
            border = androidx.compose.foundation.BorderStroke(1.dp, brand.consentBorder)
        ) {
            Column(Modifier.padding(18.dp)) {
                if (a.totalSaving > 0) {
                    Text(
                        "Можно вернуть до ${formatRubWhole(a.totalSaving)}/мес",
                        color = brand.brandInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
                if (a.priority != null) {
                    Text(
                        "Начни с этого: ${a.priority}",
                        color = brand.ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(top = if (a.totalSaving > 0) 8.dp else 0.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    SecondaryButton("Разобрать заново", onClick = onRerun)
}

@Composable
private fun HealthCard(h: Health) {
    val brand = LocalBrand.current
    val color = when {
        h.score >= 70 -> brand.healthGood
        h.score >= 40 -> brand.healthMid
        else -> brand.healthBad
    }
    KdCard(padding = 20) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp)) {
                CircularProgressIndicator(
                    progress = { h.score / 100f },
                    modifier = Modifier.size(96.dp),
                    color = color,
                    trackColor = brand.line,
                    strokeWidth = 9.dp
                )
                Text("${h.score}", color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 30.sp)
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text("Здоровье бюджета", color = brand.inkSoft, fontSize = 13.sp)
                if (h.label.isNotBlank()) {
                    Text(h.label, color = color, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                if (h.headline.isNotBlank()) {
                    Text(
                        h.headline,
                        color = brand.ink,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(c: Cat) {
    val brand = LocalBrand.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                c.name,
                color = brand.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            VerdictBadge(c.verdict)
        }
        Row(modifier = Modifier.padding(top = 2.dp)) {
            Text(formatRubWhole(c.amount), color = brand.ink, fontSize = 15.sp)
            if (c.share > 0) {
                Text("  ·  ${c.share}%", color = brand.inkSoft, fontSize = 15.sp)
            }
        }
        if (c.comment.isNotBlank()) {
            Text(c.comment, color = brand.inkSoft, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun RecommendationCard(r: Rec) {
    val brand = LocalBrand.current
    KdCard {
        Text(r.text, color = brand.ink, fontSize = 15.sp)
        Row(
            modifier = Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (r.saving > 0) {
                Text(
                    "сэкономишь ~${formatRubWhole(r.saving)}/мес",
                    color = brand.brandInk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (r.effort.isNotBlank()) EffortBadge(r.effort)
        }
    }
}

@Composable
private fun VerdictBadge(verdict: String) {
    val brand = LocalBrand.current
    val (label, color) = when (verdict) {
        "high" -> "много" to brand.verdictHigh
        "watch" -> "следить" to brand.verdictWatch
        else -> "ок" to brand.verdictOk
    }
    Badge(label, color)
}

@Composable
private fun EffortBadge(effort: String) {
    val brand = LocalBrand.current
    val label = when (effort) {
        "easy" -> "просто"
        "medium" -> "средне"
        else -> effort
    }
    Badge(label, brand.inkSoft)
}

@Composable
private fun Badge(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(percent = 50),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            label,
            color = color,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun BulletDot(text: String) {
    val brand = LocalBrand.current
    Row(modifier = Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Text("•  ", color = brand.brandInk, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(text, color = brand.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
    }
}
