package pro.kudadengi.app.ui

import pro.kudadengi.app.ui.theme.LocalBrand
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import pro.kudadengi.app.BuildConfig
import pro.kudadengi.app.Uploader

private val privacyOptions = listOf(
    Triple(0, "Выключено", "Ничего не отправлять"),
    Triple(1, "Минимум", "Обезличенные суммы по категориям"),
    Triple(2, "Нормально", "С названиями мест, лучший разбор")
)

@Composable
fun ProfileScreen(vm: KdViewModel, nav: NavHostController) {
    val context = LocalContext.current
    val brand = LocalBrand.current
    val ui = vm.ui
    var showDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        Text("Профиль", color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 28.sp)

        // --- Аккаунт ---
        Spacer(Modifier.height(20.dp))
        SectionTitle("Аккаунт", Modifier.padding(start = 4.dp, bottom = 8.dp))
        KdCard {
            val email = ui.accountEmail
            if (email != null) {
                Text("Вы вошли как", color = brand.inkSoft, fontSize = 13.sp)
                Text(email, color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(14.dp))
                SecondaryButton("Выйти") {
                    vm.logout(context)
                    Toast.makeText(context, "Вы вышли из аккаунта", Toast.LENGTH_SHORT).show()
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Удалить аккаунт",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clickable { showDelete = true }
                )
            } else {
                Text(
                    "Сохрани Pro на случай смены телефона. Приложение работает и без аккаунта.",
                    color = brand.inkSoft,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
                PrimaryButton("Войти или зарегистрироваться") {
                    nav.navigate("auth_welcome")
                }
            }
        }

        // --- Тариф ---
        Spacer(Modifier.height(24.dp))
        SectionTitle("Тариф", Modifier.padding(start = 4.dp, bottom = 8.dp))
        KdCard {
            if (ui.isPro) {
                Text("Pro активен", color = brand.brandInk, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    if (ui.proUntilHuman.isNotBlank()) "Действует до ${ui.proUntilHuman}" else "Спасибо, что поддерживаешь проект!",
                    color = brand.inkSoft,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else {
                Text("Free", color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "Pro соберёт все банки в одну картину, разложит траты по категориям и включит AI-советник.",
                    color = brand.inkSoft,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                )
                BuyProButton(vm, "Оформить Pro — $PRICE_YEAR")
            }
        }

        // --- Приватность ---
        Spacer(Modifier.height(24.dp))
        SectionTitle("Данные на анализ", Modifier.padding(start = 4.dp, bottom = 8.dp))
        KdCard(padding = 8) {
            privacyOptions.forEach { (level, label, desc) ->
                PrivacyOptionRow(
                    label = label,
                    desc = desc,
                    selected = ui.analyticsLevel == level,
                    onClick = { vm.setAnalyticsLevel(context, level) }
                )
            }
        }

        // --- Прочее ---
        Spacer(Modifier.height(24.dp))
        KdCard {
            Text(
                "Открытый код на GitHub →",
                color = brand.brandInk,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openUrl(context, GITHUB_URL) }
                    .padding(vertical = 6.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text("Версия ${BuildConfig.VERSION_NAME}", color = brand.inkSoft, fontSize = 13.sp)
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showDelete) {
        DeleteAccountDialog(
            email = ui.accountEmail ?: "",
            onDismiss = { showDelete = false },
            onConfirm = { pass ->
                Uploader.deleteAccount(context, ui.accountEmail, pass) { ok, err ->
                    if (ok) {
                        vm.onDeleted(context)
                        Toast.makeText(context, "Аккаунт и данные удалены", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, err ?: "Не получилось", Toast.LENGTH_LONG).show()
                    }
                }
                showDelete = false
            }
        )
    }
}

@Composable
private fun PrivacyOptionRow(label: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    val brand = LocalBrand.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(
                    if (selected) brand.brandInk else androidx.compose.ui.graphics.Color.Transparent,
                    CircleShape
                )
                .border(1.5.dp, if (selected) brand.brandInk else brand.line, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Text("✓", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(desc, color = brand.inkSoft, fontSize = 13.sp)
        }
    }
}

@Composable
private fun DeleteAccountDialog(email: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val context = LocalContext.current
    var pass by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Удалить аккаунт?") },
        text = {
            Column {
                Text("Удалятся аккаунт $email и все связанные данные на сервере — без возможности восстановления. Введите пароль для подтверждения.")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    singleLine = true,
                    label = { Text("Пароль") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (pass.length < 6) Toast.makeText(context, "Введите пароль", Toast.LENGTH_SHORT).show()
                else onConfirm(pass)
            }) { Text("Удалить навсегда", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
