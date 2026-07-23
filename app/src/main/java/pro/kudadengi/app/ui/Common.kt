package pro.kudadengi.app.ui

import pro.kudadengi.app.ui.theme.LocalBrand
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// --- Форматирование денег ---
// Операции/категории хранятся в копейках; ответы советника — уже в рублях (целых).
fun formatRubKopecks(kopecks: Long): String =
    "%,d".format(kopecks / 100).replace(',', ' ') + " ₽"

fun formatRubWhole(rub: Long): String =
    "%,d".format(rub).replace(',', ' ') + " ₽"

val CardShape = RoundedCornerShape(20.dp)
val PillShape = RoundedCornerShape(percent = 50)

/** Карточка: скруглённая поверхность с тонкой обводкой line. */
@Composable
fun KdCard(
    modifier: Modifier = Modifier,
    padding: Int = 18,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalBrand.current.line)
    ) {
        Column(Modifier.padding(padding.dp), content = content)
    }
}

/** Основная pill-кнопка (green_ink на белом тексте, тач-таргет ≥48dp). */
@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = PillShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = LocalBrand.current.brandInk,
            contentColor = androidx.compose.ui.graphics.Color.White
        )
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

/** Вторичная pill-кнопка (обводка brand). */
@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = PillShape,
        border = BorderStroke(1.dp, LocalBrand.current.brandInk),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalBrand.current.brandInk)
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/** Заголовок секции (мелкий, приглушённый, bold). */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        color = LocalBrand.current.inkSoft,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp
    )
}

/** Предупреждающая карточка (оранжевая): батарея, тишина, лимит устройств. */
@Composable
fun WarnCard(
    title: String,
    body: String,
    action: String? = null,
    onAction: () -> Unit = {}
) {
    val brand = LocalBrand.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = brand.warnBg,
        border = BorderStroke(1.dp, brand.warnBorder)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(title, color = brand.warnInk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(
                body,
                color = brand.warnInk,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = if (action != null) 14.dp else 0.dp)
            )
            if (action != null) {
                Button(
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = brand.orange,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    )
                ) {
                    Text(action, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

/** Строка «ключ — значение» (категория и сумма). */
@Composable
fun KeyValueRow(name: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            name,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
