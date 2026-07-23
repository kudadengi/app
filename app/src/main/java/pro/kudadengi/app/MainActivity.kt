package pro.kudadengi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import pro.kudadengi.app.ui.KdViewModel
import pro.kudadengi.app.ui.KudaDengiApp
import pro.kudadengi.app.ui.theme.KudaDengiTheme

/**
 * Единственная Activity приложения. Весь UI — на Jetpack Compose (см. пакет ui/).
 * Логика фона (слушатель уведомлений, KeepAliveService, парсинг) не тронута.
 */
class MainActivity : ComponentActivity() {

    private val vm: KdViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Uploader.event(this, "open")
        InsightReceiver.schedule(this) // недельный пуш «нашли N ₽»
        vm.refresh(this) // первичный снимок до первого onResume — без мигания онбординга
        setContent {
            KudaDengiTheme {
                KudaDengiApp(vm)
            }
        }
    }
}
