package pro.kudadengi.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pro.kudadengi.app.Uploader

const val PRICE_YEAR = "990 ₽/год"
const val PRICE_MONTH = "99 ₽/мес"

private fun validEmail(e: String): Boolean =
    e.length >= 5 && e.contains("@") && e.substringAfterLast("@").contains(".")

/** Кнопка покупки Pro со всем флоу: выбор плана → (при отсутствии) почта для чека → checkout. */
@Composable
fun BuyProButton(vm: KdViewModel, label: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var showPlans by remember { mutableStateOf(false) }
    var pendingPlan by remember { mutableStateOf<String?>(null) } // план ждёт ввода почты

    PrimaryButton(label, modifier = modifier) { showPlans = true }

    fun doCheckout(plan: String, email: String) {
        Uploader.event(context, "checkout_start")
        Toast.makeText(context, "Открываю оплату…", Toast.LENGTH_SHORT).show()
        Uploader.checkout(context, plan, email) { order, url ->
            if (url != null) {
                if (order != null) vm.setPendingOrder(order)
                openUrl(context, url)
            } else {
                Toast.makeText(context, "Не удалось открыть оплату. Попробуй позже.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun startCheckout(plan: String) {
        val email = vm.ui.accountEmail
        if (email.isNullOrBlank()) pendingPlan = plan else doCheckout(plan, email)
    }

    if (showPlans) {
        AlertDialog(
            onDismissRequest = { showPlans = false },
            title = { Text("Подписка Pro") },
            text = {
                Column {
                    // Ключи совпадают с billing.json на сервере.
                    SecondaryButton("Год — 990 ₽  (выгоднее)") {
                        showPlans = false; startCheckout("pro_year")
                    }
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton("Месяц — 99 ₽") {
                        showPlans = false; startCheckout("pro_month")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPlans = false }) { Text("Отмена") } }
        )
    }

    pendingPlan?.let { plan ->
        var email by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingPlan = null },
            title = { Text("Куда прислать чек") },
            text = {
                Column {
                    Text("На эту почту придёт чек об оплате. Она же сохранит Pro, если сменишь телефон.")
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        singleLine = true,
                        label = { Text("Почта для чека") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val e = email.trim()
                    if (!validEmail(e)) {
                        Toast.makeText(context, "Введите корректную почту", Toast.LENGTH_SHORT).show()
                    } else {
                        vm.setReceiptEmail(context, e)
                        pendingPlan = null
                        doCheckout(plan, e)
                    }
                }) { Text("Продолжить") }
            },
            dismissButton = { TextButton(onClick = { pendingPlan = null }) { Text("Отмена") } }
        )
    }
}
