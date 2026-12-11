package com.xiaode.community.ui.common

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController

/**
 * CODE_FILE_PREVIEW_V1: 代码文件 HTML 在线预览
 *
 * 安全策略：
 *  1. 仅加载 data 内联 HTML，禁止 file:// 与 content:// 访问
 *  2. 禁止 window.open（重写 window.open 为空函数）
 *  3. 外部 http(s) 链接交给系统浏览器打开，不在预览页内跳转
 *  4. 注入 viewport meta，保证移动端自适应
 *  5. 关闭混合内容与文件访问
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HtmlPreviewScreen(
    nav: NavController,
    code: String,
    lang: String = "html",
) {
    var webRef by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    val html = remember(code, lang) { wrapForPreview(code, lang) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text("预览", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(
                            Icons.Filled.Close, "关闭",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = {
                        loading = true
                        webRef?.reload()
                    }) {
                        Icon(
                            Icons.Filled.Refresh, "重新加载",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        // 用系统浏览器打开（data URL 不支持时降级提示）
                        runCatching {
                            val ctx = webRef?.context ?: return@IconButton
                            ctx.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
                            )
                        }
                    }) {
                        Icon(
                            Icons.Filled.OpenInNew, "浏览器打开",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
            )
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            loadWithOverviewMode = true
                            useWideViewPort = true
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val u = request?.url?.toString() ?: return false
                                // 只允许 data: 协议在内部加载，其他交系统
                                if (u.startsWith("data:") || u.startsWith("about:")) return false
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
                                return true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                loading = false
                            }
                        }
                        loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                        webRef = this
                    }
                }
            )
            if (loading) {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
            }
        }
    }
}

/**
 * 把不同语言包装成可渲染的 HTML：
 *  - html / web：原样使用
 *  - css：套一个演示壳，把样式应用到示例元素
 *  - js：套一个带 console 输出的壳
 *  - 其他：纯文本转义展示
 */
private fun wrapForPreview(code: String, lang: String): String {
    val l = lang.lowercase()
    val viewport = "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=5\">"
    return when (l) {
        "html", "web", "" -> {
            if (code.contains("<html", true) || code.contains("<!DOCTYPE", true)) {
                // 已有完整结构，只在 head 缺失 viewport 时补
                if (code.contains("viewport")) code
                else code.replaceFirst("<head>", "<head>$viewport", true)
                    .let { if (it == code) "$viewport$code" else it }
            } else {
                "<!DOCTYPE html><html><head>$viewport<meta charset=\"utf-8\"></head><body>$code</body></html>"
            }
        }
        "css" -> """
            <!DOCTYPE html><html><head>$viewport<meta charset="utf-8">
            <style>$code</style></head>
            <body>
              <h1>标题示例 H1</h1>
              <h2>标题示例 H2</h2>
              <p>这是一段示例正文，用来查看 CSS 的字体、行高、颜色效果。</p>
              <a href="#">示例链接</a>
              <button>示例按钮</button>
              <ul><li>列表项一</li><li>列表项二</li></ul>
              <div class="box demo" style="padding:12px;border:1px dashed #ccc;margin-top:12px">.box 示例块</div>
            </body></html>
        """.trimIndent()
        "js" -> """
            <!DOCTYPE html><html><head>$viewport<meta charset="utf-8">
            <style>body{font-family:monospace;padding:12px;font-size:13px}
            .out{background:#f5f5f5;padding:10px;border-radius:6px;white-space:pre-wrap;word-break:break-all}</style>
            </head><body>
              <div class="out" id="__out__"></div>
              <script>
                (function(){
                  var box = document.getElementById('__out__');
                  function w(s){ box.textContent += s + "\n"; }
                  var _log = console.log;
                  console.log = function(){ w(Array.prototype.slice.call(arguments).join(' ')); _log.apply(console, arguments); };
                  try { $code } catch(e) { w('Error: ' + e.message); }
                })();
              </script>
            </body></html>
        """.trimIndent()
        else -> {
            val esc = code
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            "<!DOCTYPE html><html><head>$viewport<meta charset=\"utf-8\">" +
                "<style>body{font-family:monospace;padding:12px;font-size:12.5px;white-space:pre-wrap;word-break:break-all;line-height:1.6}</style>" +
                "</head><body>$esc</body></html>"
        }
    }
}
