package com.example

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

private val NavyBackdrop = Color(0xFF051026)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#051026")),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#051026"))
    )
    setContent {
      MonopolyWebGame()
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun MonopolyWebGame() {
  val context = LocalContext.current
  var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    val callback = filePathCallback
    filePathCallback = null
    if (uri != null) {
      callback?.onReceiveValue(arrayOf(uri))
    } else {
      callback?.onReceiveValue(null)
    }
  }

  BackHandler(enabled = true) {
    val wv = webViewRef
    if (wv == null) {
      (context as? ComponentActivity)?.finish()
      return@BackHandler
    }
    wv.evaluateJavascript("(function(){return window.handleAndroidBack?window.handleAndroidBack():false;})()") { result ->
      if (result != "true") {
        if (wv.canGoBack()) {
          wv.goBack()
        } else {
          (context as? ComponentActivity)?.finish()
        }
      }
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      filePathCallback?.onReceiveValue(null)
      filePathCallback = null
      webViewRef?.destroy()
      webViewRef = null
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(NavyBackdrop)
      .windowInsetsPadding(WindowInsets.safeDrawing)
  ) {
    AndroidView(
      modifier = Modifier.fillMaxSize(),
      factory = { ctx ->
        WebView(ctx).apply {
          layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
          )
          setBackgroundColor(AndroidColor.parseColor("#051026"))

          settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            useWideViewPort = true
            loadWithOverviewMode = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
              safeBrowsingEnabled = true
            }
            cacheMode = WebSettings.LOAD_DEFAULT
          }

          webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView?,
              request: WebResourceRequest?
            ): Boolean {
              val url = request?.url ?: return false
              val scheme = url.scheme.orEmpty()
              return if (scheme == "file" || scheme == "about" || scheme == "data" || scheme == "blob") {
                false
              } else {
                try {
                  context.startActivity(Intent(Intent.ACTION_VIEW, url))
                } catch (_: Exception) {
                  // Ignore if no handler is installed for the external URI.
                }
                true
              }
            }
          }

          webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
              webView: WebView?,
              callback: ValueCallback<Array<Uri>>?,
              params: FileChooserParams?
            ): Boolean {
              filePathCallback?.onReceiveValue(null)
              filePathCallback = callback
              return try {
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
                true
              } catch (_: Exception) {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = null
                false
              }
            }
          }

          loadUrl("file:///android_asset/index.html")
          webViewRef = this
        }
      }
    )
  }
}
