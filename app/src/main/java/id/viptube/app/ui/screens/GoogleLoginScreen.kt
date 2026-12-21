package id.viptube.app.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import id.viptube.app.ui.theme.*

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GoogleLoginScreen(
    onBack: () -> Unit,
    onLoginDetected: () -> Unit
) {
    var statusText by remember { mutableStateOf("Masuk dengan akun Google kamu") }
    var isLoggedIn by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(VtBackground)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(VtSurface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = VtTextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Login Google / YouTube", color = VtTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(statusText, color = if (isLoggedIn) VtSponsorGreen else VtTextSecondary, fontSize = 11.sp)
            }
            if (isLoggedIn) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Selesai", tint = VtSponsorGreen)
                }
            }
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.userAgentString =
                        "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            val cookies = cm.getCookie("https://www.youtube.com").orEmpty()
                            if (cookies.contains("SAPISID") || cookies.contains("SID=") || (url?.contains("m.youtube.com") == true && cookies.contains("LOGIN_INFO"))) {
                                if (!isLoggedIn) {
                                    isLoggedIn = true
                                    statusText = "Berhasil masuk ke Akun Google!"
                                    onLoginDetected()
                                }
                            }
                        }
                    }
                    loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F")
                }
            }
        )
    }
}
