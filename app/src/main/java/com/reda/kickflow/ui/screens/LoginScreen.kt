package com.reda.kickflow.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reda.kickflow.R
import com.reda.kickflow.data.account.KickWebSession
import com.reda.kickflow.data.account.browserUserAgent
import com.reda.kickflow.data.account.desktopUserAgent
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine

// Signing in to Kick: kick.com's own login page in a WebView. When the
// session cookie appears the viewer is signed in and this screen closes. The
// token can also be pasted by hand (the fallback when the page misbehaves).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var desktopSite by remember { mutableStateOf(false) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var showPasteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.done) {
        if (state.done) onClose()
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.login_title)) },
            navigationIcon = {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.navigate_back),
                    )
                }
            },
            actions = {
                IconButton(onClick = { reloadTick++ }) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.login_reload),
                    )
                }
                IconButton(onClick = { desktopSite = !desktopSite }) {
                    Icon(
                        imageVector = if (desktopSite) Icons.Filled.PhoneAndroid else Icons.Filled.Computer,
                        contentDescription = stringResource(
                            if (desktopSite) R.string.login_mobile_site else R.string.login_desktop_site,
                        ),
                    )
                }
                IconButton(onClick = { showPasteDialog = true }) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = stringResource(R.string.login_paste_title),
                    )
                }
            },
        )

        if (state.checking) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                text = stringResource(R.string.login_checking),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        state.message?.let { message ->
            MessageBar(
                text = loginMessageText(message),
                onDismiss = viewModel::dismissMessage,
            )
        }

        KickLoginWebView(
            desktopSite = desktopSite,
            reloadTick = reloadTick,
            onCookies = viewModel::onCookies,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
        )
    }

    if (showPasteDialog) {
        PasteTokenDialog(
            onDismiss = { showPasteDialog = false },
            onSubmit = { text ->
                showPasteDialog = false
                viewModel.submitPasted(text)
            },
        )
    }
}

@Composable
private fun loginMessageText(message: LoginMessage): String = when (message) {
    LoginMessage.NoToken -> stringResource(R.string.login_error_no_token)
    LoginMessage.InvalidSession -> stringResource(R.string.login_error_invalid)
    LoginMessage.StorageFailed -> stringResource(R.string.login_error_storage)
    is LoginMessage.Failed -> if (message.httpStatus != null) {
        stringResource(R.string.login_error_failed_http, message.httpStatus)
    } else {
        stringResource(R.string.login_error_failed)
    }
}

@Composable
private fun MessageBar(text: String, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.login_dismiss)) }
        }
    }
}

@Composable
private fun PasteTokenDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.login_paste_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.login_paste_help),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.login_paste_label)) },
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.sign_in))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.login_cancel)) }
        },
    )
}

// The WebView shows kick.com with a plain Chrome user agent. Cookies are
// cleared first so a stale session cannot be picked up; then the page's
// cookies are read once a second (the login happens inside the page, often
// without any navigation) until the session cookie appears.
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun KickLoginWebView(
    desktopSite: Boolean,
    reloadTick: Int,
    onCookies: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var cookiesCleared by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    val currentOnCookies by rememberUpdatedState(onCookies)

    val defaultAgent = remember { WebSettings.getDefaultUserAgent(context) }
    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                // Only web pages load inside the view; anything else (intent:,
                // market:) is ignored.
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean {
                    val scheme = request.url.scheme
                    return scheme != "http" && scheme != "https"
                }

                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                    loadError = null
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError,
                ) {
                    if (request.isForMainFrame) {
                        loadError = error.description?.toString().orEmpty().ifBlank { "error" }
                    }
                }

                override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                    canGoBack = view.canGoBack()
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    progress = newProgress
                }
            }
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    LaunchedEffect(Unit) {
        suspendCancellableCoroutine<Unit> { continuation ->
            KickWebSession.clearCookies { if (continuation.isActive) continuation.resume(Unit) }
        }
        cookiesCleared = true
    }

    LaunchedEffect(cookiesCleared) {
        if (!cookiesCleared) return@LaunchedEffect
        while (true) {
            delay(1_000)
            currentOnCookies(KickWebSession.cookieHeader())
        }
    }

    BackHandler(enabled = canGoBack) { webView.goBack() }

    // The mode and reload request already applied to the view.
    val applied = remember { arrayOfNulls<Pair<Boolean, Int>>(1) }

    Box(modifier = modifier) {
        if (cookiesCleared) {
            AndroidView(
                factory = { webView },
                modifier = Modifier.fillMaxSize(),
                update = { view ->
                    val wanted = desktopSite to reloadTick
                    if (applied[0] != wanted) {
                        applied[0] = wanted
                        view.settings.userAgentString = if (desktopSite) {
                            desktopUserAgent(defaultAgent)
                        } else {
                            browserUserAgent(defaultAgent)
                        }
                        view.settings.useWideViewPort = desktopSite
                        view.settings.loadWithOverviewMode = desktopSite
                        view.loadUrl(KickWebSession.START_URL)
                    }
                },
            )
        } else {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }

        if (progress in 1..99 && loadError == null) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
            )
        }

        loadError?.let {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(
                        text = stringResource(R.string.login_load_failed),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = { webView.reload() }) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
        }
    }
}
