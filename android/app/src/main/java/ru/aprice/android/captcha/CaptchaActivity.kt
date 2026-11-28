package ru.aprice.android.captcha

import android.app.Activity
import android.os.Bundle
import android.webkit.WebView

/**
 * Окно для ручного решения CAPTCHA площадки.
 *
 * Скелет: показывает пустой [WebView]. В отдельной задаче сюда будет передаваться адрес
 * страницы с CAPTCHA, а после решения — результат возвращаться в [ru.aprice.android.service.ScrapeService].
 */
class CaptchaActivity : Activity() {

    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        setContentView(webView)
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}
