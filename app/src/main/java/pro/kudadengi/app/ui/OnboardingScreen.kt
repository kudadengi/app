package pro.kudadengi.app.ui

import pro.kudadengi.app.ui.theme.LocalBrand
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun OnboardingScreen(
    modifier: Modifier = Modifier,
    onGrant: () -> Unit,
    onGithub: () -> Unit
) {
    val brand = LocalBrand.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp)
    ) {
        Text("Куда Деньги", color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)

        Text(
            "Куда уходят\nтвои деньги?",
            color = brand.ink,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            modifier = Modifier.padding(top = 24.dp, bottom = 12.dp)
        )
        Text(
            "Приложение читает уведомления от твоих банков и собирает все траты в одну картину. Ничего вводить не надо.",
            color = brand.inkSoft,
            fontSize = 17.sp
        )

        KdCard(modifier = Modifier.padding(top = 20.dp)) {
            Bullet("Только чтение. Переводить деньги приложение не может.")
            Bullet("Ты сам решаешь, что уходит на анализ — можно и выключить.")
            Bullet("Код открыт — можно проверить, что мы только читаем.")
            Bullet("Отключить доступ можно в любой момент.")
        }

        Spacer(Modifier.height(28.dp))
        PrimaryButton("Разрешить доступ к уведомлениям", onClick = onGrant)

        Text(
            "Найди «Куда Деньги» в списке и включи доступ.",
            color = brand.inkSoft,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp).fillMaxWidth()
        )
        Text(
            "Открытый код на GitHub →",
            color = brand.brandInk,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 16.dp)
                .fillMaxWidth()
                .clickable(onClick = onGithub)
        )
    }
}

@Composable
private fun Bullet(text: String) {
    Row(
        modifier = Modifier.padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.Start
    ) {
        Text("✓  ", color = LocalBrand.current.brandInk, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(text, color = LocalBrand.current.ink, fontSize = 15.sp)
    }
}
