package pro.kudadengi.app.ui

import pro.kudadengi.app.ui.theme.LocalBrand
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import pro.kudadengi.app.KeepAliveService

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Главная", Icons.Filled.Home),
    Tab("history", "История", Icons.Filled.ReceiptLong),
    Tab("advice", "Советник", Icons.Filled.AutoAwesome),
    Tab("profile", "Профиль", Icons.Filled.Person)
)

@Composable
fun KudaDengiApp(vm: KdViewModel) {
    val context = LocalContext.current
    val ui = vm.ui

    // Запрос POST_NOTIFICATIONS (Android 13+) — тихо, без обработки результата.
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* результат не важен: тосты/пуши best-effort */ }

    // Логика Activity.onResume: держим сервис живым, синхронизируем подписку, обновляем состояние.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.refresh(context)
        if (vm.ui.hasAccess) {
            ContextCompat.startForegroundService(context, Intent(context, KeepAliveService::class.java))
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        vm.syncSubscription(context)
    }

    // Одноразовые тосты из ViewModel.
    LaunchedEffect(vm.toast) {
        vm.toast?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            vm.consumeToast()
        }
    }

    if (!ui.hasAccess) {
        Scaffold { inner ->
            OnboardingScreen(
                modifier = Modifier.padding(inner),
                onGrant = {
                    Uploader_event(context, "perm_click")
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
                onGithub = { openUrl(context, GITHUB_URL) }
            )
        }
    } else {
        MainScaffold(vm)
    }
}

@Composable
private fun MainScaffold(vm: KdViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute in tabs.map { it.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) BottomBar(nav, currentRoute)
        }
    ) { inner ->
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.padding(inner)
        ) {
            composable("home") { HomeScreen(vm, onGoHistory = { nav.navigate("history") { launchSingleTop = true } }) }
            composable("history") { HistoryScreen(vm) }
            composable("advice") { AdviceScreen(vm) }
            composable("profile") { ProfileScreen(vm, nav) }
            authGraph(vm, nav)
        }
    }
}

@Composable
private fun BottomBar(nav: NavHostController, currentRoute: String?) {
    val brand = LocalBrand.current
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = currentRoute == tab.route,
                onClick = {
                    if (currentRoute != tab.route) {
                        nav.navigate(tab.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = brand.brandInk,
                    selectedTextColor = brand.brandInk,
                    indicatorColor = brand.consentBg,
                    unselectedIconColor = brand.inkSoft,
                    unselectedTextColor = brand.inkSoft
                )
            )
        }
    }
}

const val GITHUB_URL = "https://github.com/kudadengi/app"

fun openUrl(context: android.content.Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: Exception) { /* нет браузера — молча */ }
}

// Обёртка, чтобы не тащить Uploader import в каждый экран для событий воронки.
fun Uploader_event(context: android.content.Context, name: String) {
    pro.kudadengi.app.Uploader.event(context, name)
}
