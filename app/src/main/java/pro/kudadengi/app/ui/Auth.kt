package pro.kudadengi.app.ui

import pro.kudadengi.app.ui.theme.LocalBrand
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import kotlinx.coroutines.delay
import pro.kudadengi.app.Uploader

// --- Валидаторы ---
private fun validEmailAuth(e: String) = e.length >= 5 && e.contains("@") && e.substringAfterLast("@").contains(".")
private fun validCode(c: String) = c.length == 6 && c.all { it.isDigit() }

/** Регистрация всех auth/otp/reset-экранов в общем NavHost. */
fun NavGraphBuilder.authGraph(vm: KdViewModel, nav: NavHostController) {
    composable("auth_welcome") { AuthWelcomeScreen(nav) }
    composable("register") { RegisterScreen(vm, nav) }
    composable("login") { LoginScreen(vm, nav) }
    composable(
        "otp/{purpose}/{email}",
        arguments = listOf(
            navArgument("purpose") { type = NavType.StringType },
            navArgument("email") { type = NavType.StringType }
        )
    ) { entry ->
        val purpose = entry.arguments?.getString("purpose") ?: "verify"
        val email = Uri.decode(entry.arguments?.getString("email") ?: "")
        OtpScreen(vm, nav, purpose, email)
    }
    composable(
        "reset_request?email={email}",
        arguments = listOf(navArgument("email") { type = NavType.StringType; defaultValue = "" })
    ) { entry ->
        val email = Uri.decode(entry.arguments?.getString("email") ?: "")
        ResetRequestScreen(nav, email)
    }
    composable(
        "reset_confirm/{email}",
        arguments = listOf(navArgument("email") { type = NavType.StringType })
    ) { entry ->
        val email = Uri.decode(entry.arguments?.getString("email") ?: "")
        ResetConfirmScreen(nav, email)
    }
}

/** Общий каркас auth-экрана: кнопка назад, заголовок, подзаголовок, скролл. */
@Composable
private fun AuthScaffold(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val brand = LocalBrand.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = brand.ink)
            Spacer(Modifier.width(8.dp))
            Text("Назад", color = brand.ink, fontSize = 15.sp)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, color = brand.ink, fontWeight = FontWeight.Bold, fontSize = 28.sp)
        if (subtitle != null) {
            Text(subtitle, color = brand.inkSoft, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(24.dp))
        content()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    password: Boolean = false,
    number: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                number -> KeyboardType.NumberPassword
                password -> KeyboardType.Password
                else -> KeyboardType.Email
            }
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun AuthWelcomeScreen(nav: NavHostController) {
    AuthScaffold(
        title = "Аккаунт",
        subtitle = "Нужен, только чтобы сохранить Pro и восстановить его на другом телефоне. Приложение работает и без аккаунта.",
        onBack = { nav.popBackStack() }
    ) {
        PrimaryButton("Создать аккаунт") { nav.navigate("register") }
        Spacer(Modifier.height(12.dp))
        SecondaryButton("Войти") { nav.navigate("login") }
    }
}

@Composable
private fun RegisterScreen(vm: KdViewModel, nav: NavHostController) {
    val context = LocalContext.current
    var email by remember { mutableStateOf(vm.ui.accountEmail ?: "") }
    var pass by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    AuthScaffold(
        title = "Создать аккаунт",
        subtitle = "На почту придёт код подтверждения.",
        onBack = { nav.popBackStack() }
    ) {
        AuthField(email, { email = it }, "Почта")
        Spacer(Modifier.height(12.dp))
        AuthField(pass, { pass = it }, "Пароль (6+ символов)", password = true)
        Spacer(Modifier.height(12.dp))
        AuthField(pass2, { pass2 = it }, "Повторите пароль", password = true)
        Spacer(Modifier.height(20.dp))
        PrimaryButton(if (busy) "Отправляю…" else "Создать аккаунт", enabled = !busy) {
            val e = email.trim()
            when {
                !validEmailAuth(e) -> Toast.makeText(context, "Введите корректную почту", Toast.LENGTH_SHORT).show()
                pass.length < 6 -> Toast.makeText(context, "Пароль от 6 символов", Toast.LENGTH_SHORT).show()
                pass != pass2 -> Toast.makeText(context, "Пароли не совпадают", Toast.LENGTH_SHORT).show()
                else -> {
                    busy = true
                    Uploader.register(context, e, pass) { ok, err ->
                        busy = false
                        if (ok) {
                            Toast.makeText(context, "Код отправлен на почту", Toast.LENGTH_SHORT).show()
                            nav.navigate("otp/verify/${Uri.encode(e)}")
                        } else {
                            Toast.makeText(context, err ?: "Не получилось", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginScreen(vm: KdViewModel, nav: NavHostController) {
    val context = LocalContext.current
    val brand = LocalBrand.current
    var email by remember { mutableStateOf(vm.ui.accountEmail ?: "") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    AuthScaffold(
        title = "Вход",
        subtitle = "После пароля пришлём код подтверждения на почту.",
        onBack = { nav.popBackStack() }
    ) {
        AuthField(email, { email = it }, "Почта")
        Spacer(Modifier.height(12.dp))
        AuthField(pass, { pass = it }, "Пароль", password = true)
        Spacer(Modifier.height(8.dp))
        Text(
            "Забыли пароль?",
            color = brand.brandInk,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier
                .clickable { nav.navigate("reset_request?email=${Uri.encode(email.trim())}") }
                .padding(vertical = 6.dp)
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton(if (busy) "Проверяю…" else "Войти", enabled = !busy) {
            val e = email.trim()
            when {
                !validEmailAuth(e) -> Toast.makeText(context, "Введите корректную почту", Toast.LENGTH_SHORT).show()
                pass.length < 6 -> Toast.makeText(context, "Пароль от 6 символов", Toast.LENGTH_SHORT).show()
                else -> {
                    busy = true
                    Uploader.login(context, e, pass) { ok, pending, err ->
                        busy = false
                        when {
                            ok && pending == "2fa" -> {
                                vm.rememberPendingLogin(e, pass)
                                Toast.makeText(context, "Код отправлен на почту", Toast.LENGTH_SHORT).show()
                                nav.navigate("otp/2fa/${Uri.encode(e)}")
                            }
                            !ok && pending == "verify" -> {
                                Toast.makeText(context, err ?: "Подтвердите почту", Toast.LENGTH_LONG).show()
                                nav.navigate("otp/verify/${Uri.encode(e)}")
                            }
                            else -> Toast.makeText(context, err ?: "Не получилось", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OtpScreen(vm: KdViewModel, nav: NavHostController, purpose: String, email: String) {
    val context = LocalContext.current
    val brand = LocalBrand.current
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var cooldown by remember { mutableStateOf(0) }

    // Тик кулдауна переотправки.
    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown -= 1
        }
    }

    val title = if (purpose == "2fa") "Вход: код подтверждения" else "Подтвердите почту"

    AuthScaffold(
        title = title,
        subtitle = "Введите 6-значный код, отправленный на $email.",
        onBack = { nav.popBackStack() }
    ) {
        AuthField(code, { if (it.length <= 6) code = it.filter { c -> c.isDigit() } }, "Код из письма", number = true)
        Spacer(Modifier.height(20.dp))
        PrimaryButton(if (busy) "Проверяю…" else "Подтвердить", enabled = !busy) {
            if (!validCode(code)) {
                Toast.makeText(context, "Код — 6 цифр", Toast.LENGTH_SHORT).show()
            } else {
                busy = true
                val cb: (pro.kudadengi.app.AuthResult) -> Unit = { res ->
                    busy = false
                    when {
                        res.ok -> {
                            vm.applyAuthSuccess(context, email, res)
                            val msg = if (res.proUntil > 0) "Готово — Pro восстановлен" else "Готово, вошли как $email"
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            nav.popBackStack("profile", inclusive = false)
                        }
                        res.deviceLimit -> Toast.makeText(
                            context,
                            "На аккаунте уже максимум устройств с Pro (3). Отвяжи неиспользуемое устройство.",
                            Toast.LENGTH_LONG
                        ).show()
                        else -> Toast.makeText(context, res.error ?: "Неверный код", Toast.LENGTH_LONG).show()
                    }
                }
                if (purpose == "2fa") Uploader.loginConfirm(context, email, code, cb)
                else Uploader.verifyConfirm(context, email, code, cb)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            if (cooldown > 0) "Отправить код повторно ($cooldown)" else "Отправить код повторно",
            color = if (cooldown > 0) brand.inkSoft else brand.brandInk,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (cooldown > 0) Modifier
                    else Modifier.clickable {
                        cooldown = 30
                        if (purpose == "2fa") vm.resendLogin(context) { }
                        else Uploader.verifyResend(context, email) { }
                        Toast.makeText(context, "Код отправлен повторно", Toast.LENGTH_SHORT).show()
                    }
                )
        )
    }
}

@Composable
private fun ResetRequestScreen(nav: NavHostController, prefill: String) {
    val context = LocalContext.current
    var email by remember { mutableStateOf(prefill) }
    var busy by remember { mutableStateOf(false) }

    AuthScaffold(
        title = "Сброс пароля",
        subtitle = "Пришлём код на почту, если такой аккаунт есть.",
        onBack = { nav.popBackStack() }
    ) {
        AuthField(email, { email = it }, "Почта аккаунта")
        Spacer(Modifier.height(20.dp))
        PrimaryButton(if (busy) "Отправляю…" else "Прислать код", enabled = !busy) {
            val e = email.trim()
            if (!validEmailAuth(e)) {
                Toast.makeText(context, "Введите корректную почту", Toast.LENGTH_SHORT).show()
            } else {
                busy = true
                Uploader.resetRequest(context, e) { ok, err ->
                    busy = false
                    if (ok) {
                        Toast.makeText(context, "Если аккаунт есть — код отправлен на почту", Toast.LENGTH_LONG).show()
                        nav.navigate("reset_confirm/${Uri.encode(e)}")
                    } else {
                        Toast.makeText(context, err ?: "Не получилось", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}

@Composable
private fun ResetConfirmScreen(nav: NavHostController, email: String) {
    val context = LocalContext.current
    var code by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    AuthScaffold(
        title = "Новый пароль",
        subtitle = "Введите код из письма и новый пароль для $email.",
        onBack = { nav.popBackStack() }
    ) {
        AuthField(code, { if (it.length <= 6) code = it.filter { c -> c.isDigit() } }, "Код из письма", number = true)
        Spacer(Modifier.height(12.dp))
        AuthField(pass, { pass = it }, "Новый пароль (6+ символов)", password = true)
        Spacer(Modifier.height(20.dp))
        PrimaryButton(if (busy) "Сохраняю…" else "Сохранить", enabled = !busy) {
            when {
                !validCode(code) -> Toast.makeText(context, "Код — 6 цифр", Toast.LENGTH_SHORT).show()
                pass.length < 6 -> Toast.makeText(context, "Пароль от 6 символов", Toast.LENGTH_SHORT).show()
                else -> {
                    busy = true
                    Uploader.resetConfirm(context, email, code, pass) { ok, err ->
                        busy = false
                        if (ok) {
                            Toast.makeText(context, "Пароль обновлён — войдите с новым", Toast.LENGTH_LONG).show()
                            nav.popBackStack("login", inclusive = false)
                        } else {
                            Toast.makeText(context, err ?: "Не получилось", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }
}
