package com.reda.kickflow.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.reda.kickflow.R
import com.reda.kickflow.data.auth.browserUserAgent
import kotlinx.coroutines.delay

private const val KICK_URL = "https://kick.com/"

// A WebView set up for signing in to Kick (also used for the pop-up window
// that "Continue with Google/Apple" opens).
@SuppressLint("SetJavaScriptEnabled")
private fun newLoginWebView(
    context: Context,
    onProgress: (Int) -> Unit,
    onNavigated: (WebView) -> Unit,
    onPopup: (WebView) -> Unit,
    onPopupClosed: (WebView) -> Unit,
): WebView = WebView(context).apply webview@{
    layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
    )
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.javaScriptCanOpenWindowsAutomatically = true
    settings.setSupportMultipleWindows(true)
    settings.userAgentString = browserUserAgent(settings.userAgentString)
    // WebView normally tags every request with "X-Requested-With: <app id>",
    // which reveals an embedded browser; send nothing instead (where supported).
    if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
        runCatching { WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet()) }
    }
    CookieManager.getInstance().apply {
        setAcceptCookie(true)
        setAcceptThirdPartyCookies(this@webview, true)
    }
    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) = onProgress(newProgress)

        // Sign-in buttons open a pop-up that talks back to the page that opened
        // it, so it must be a real child window, not a navigation of this one.
        override fun onCreateWindow(
            view: WebView,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message,
        ): Boolean {
            val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
            val child = newLoginWebView(view.context, onProgress, onNavigated, onPopup, onPopupClosed)
            transport.webView = child
            resultMsg.sendToTarget()
            onPopup(child)
            return true
        }

        override fun onCloseWindow(window: WebView) = onPopupClosed(window)
    }
    webViewClient = object : WebViewClient() {
        // Only web pages open in here; intent:// and similar app links do not.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val scheme = request.url.scheme
            return scheme != "http" && scheme != "https"
        }

        override fun onPageFinished(view: WebView, url: String?) = onNavigated(view)
    }
}

// Signs in through Kick's own website inside a WebView, so passwords, captchas
// and two-factor codes are handled by Kick's page — KickFlow never sees the
// password. Once Kick sets its session cookie the app takes the session, wipes
// the WebView's copy and goes back.
@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel(),
    onSignedIn: () -> Unit = {},
) {
    val checking by viewModel.checking.collectAsStateWithLifecycle()
    val signedIn by viewModel.signedIn.collectAsStateWithLifecycle()

    var webView by remember { mutableStateOf<WebView?>(null) }
    var popup by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }

    LaunchedEffect(signedIn) {
        if (signedIn) onSignedIn()
    }

    fun checkCookies() {
        val view = webView ?: return
        viewModel.onCookies(
            CookieManager.getInstance().getCookie(KICK_URL),
            view.settings.userAgentString,
        )
    }

    fun closePopup(window: WebView?) {
        if (window != null && window === popup) {
            popup = null
            runCatching {
                window.stopLoading()
                window.destroy()
            }
            checkCookies()
        }
    }

    // Kick's login is a pop-up on a single-page site, so the session cookie can
    // appear without any page load: look at the cookies regularly as well.
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            checkCookies()
        }
    }

    // Back closes a sign-in pop-up first, then steps through the WebView's
    // own history, then leaves the screen.
    BackHandler(enabled = popup != null) { closePopup(popup) }
    BackHandler(enabled = popup == null && canGoBack) { webView?.goBack() }

    DisposableEffect(Unit) {
        onDispose {
            listOfNotNull(popup, webView).forEach { view ->
                runCatching {
                    view.stopLoading()
                    view.destroy()
                }
            }
            popup = null
            webView = null
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = stringResource(if (checking) R.string.login_checking else R.string.login_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            if (checking || progress in 1..99) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    newLoginWebView(
                        context = context,
                        onProgress = { progress = it },
                        onNavigated = { view ->
                            if (view === webView) canGoBack = view.canGoBack()
                            checkCookies()
                        },
                        onPopup = { popup = it },
                        onPopupClosed = { closePopup(it) },
                    ).also {
                        webView = it
                        it.loadUrl(KICK_URL)
                    }
                },
            )
            popup?.let { window ->
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { window },
                        )
                        IconButton(
                            onClick = { closePopup(window) },
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.login_close_window),
                            )
                        }
                    }
                }
            }
        }
    }
}
