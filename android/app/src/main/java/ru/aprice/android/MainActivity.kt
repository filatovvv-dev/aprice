package ru.aprice.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import ru.aprice.android.ui.AppNavHost
import ru.aprice.android.ui.theme.APriceTheme

/** Единственная Activity приложения: хост Compose-навигации ([AppNavHost]). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            APriceTheme {
                AppNavHost()
            }
        }
    }
}
