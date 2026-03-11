package com.wrapperapp

import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import androidx.compose.ui.viewinterop.AndroidView
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.wrapperapp.ui.theme.WrapperAppTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.activity.addCallback
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem


private const val PREFS_NAME = "reader_prefs"
private const val KEY_READER = "reader_mode"
private const val KEY_DARK = "dark_mode"
private const val KEY_FONT = "font_size"

private const val KEY_BOOKMARKS = "bookmarks"


data class Bookmark(
    val url: String,
    val title: String,
    val savedAt: Long
)

class MainActivity : ComponentActivity() {
    private var webViewRef: WebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            WrapperAppTheme {
                WebViewScreen(
                    onWebViewReady = { webViewRef = it }
                )
            }
        }

        onBackPressedDispatcher.addCallback(this) {
            if (webViewRef?.canGoBack() == true) {
                webViewRef?.goBack()
            } else {
                finish()
            }
        }


    }


}


@Composable
fun WebViewScreen(onWebViewReady: (WebView) -> Unit) {

    var localWebViewRef by remember { mutableStateOf<WebView?>(null) }
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
    }

    var readerMode by remember {
        mutableStateOf(prefs.getBoolean(KEY_READER, true))
    }
    var darkMode by remember {
        mutableStateOf(prefs.getBoolean(KEY_DARK, true))
    }
    var fontSize by remember {
        mutableStateOf(prefs.getInt(KEY_FONT, 18))
    }

    var bookmarks by remember {
        mutableStateOf<List<Bookmark>>(loadBookmarks(prefs))
    }

    var currentUrl by remember { mutableStateOf<String?>(null) }
    var currentTitle by remember { mutableStateOf<String?>(null) }

    var showMoreMenu by remember { mutableStateOf(false) }

    var showBookmarks by remember { mutableStateOf(false) }


    val isArticlePage = remember(currentUrl) {
        currentUrl?.let {
            it.contains("/news/") ||
                    it.contains("/opinion/") ||
                    it.contains("/business/")
        } ?: false
    }

    val isBookmarked = bookmarks.any { it.url == currentUrl }

    fun toggleBookmark() {
        val url = currentUrl ?: return
        val title = currentTitle ?: return

        val alreadyBookmarked = bookmarks.any { it.url == url }

        bookmarks = if (alreadyBookmarked) {
            bookmarks.filterNot { it.url == url }
        } else {
            bookmarks + Bookmark(
                url = url,
                title = title,
                savedAt = System.currentTimeMillis()
            )
        }

        saveBookmarks(prefs, bookmarks)
    }

    LaunchedEffect(readerMode, darkMode, fontSize) {
        localWebViewRef?.let { webView ->
            applyAllCss(
                webView = webView,
                readerMode = readerMode,
                darkMode = darkMode,
                fontSize = fontSize
            )
        }
    }



    LaunchedEffect(readerMode, darkMode, fontSize) {
        prefs.edit()
            .putBoolean(KEY_READER, readerMode)
            .putBoolean(KEY_DARK, darkMode)
            .putInt(KEY_FONT, fontSize)
            .apply()
    }


    Column(modifier = Modifier.fillMaxSize()) {

        // ─── CONTROL BAR ───
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Button(onClick = { readerMode = !readerMode }) {
                    Text(if (readerMode) "Reader ON" else "Reader OFF")
                }
            }

            item {
                Button(onClick = { darkMode = !darkMode }) {
                    Text(if (darkMode) "Dark ON" else "Dark OFF")
                }
            }

            item {
                Button(onClick = {
                    fontSize = when (fontSize) {
                        18 -> 24
                        24 -> 32
                        else -> 18
                    }
                }) {
                    Text("Font")
                }
            }

            item {
                Button(
                    enabled = isArticlePage,
                    onClick = { toggleBookmark() }
                ) {
                    Text(if (isBookmarked) "★" else "☆")
                }
            }

            item {
                Button(onClick = { showBookmarks = true }) {
                    Text("📚")
                }
            }
            item {
                Box {
                    Button(onClick = { showMoreMenu = true }) {
                        Text("⋮")
                    }

                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Save for Offline") },
                            onClick = {
                                // Placeholder only – logic comes later
                                showMoreMenu = false
                            }
                        )
                    }
                }
            }

        }


        // ─── CONTENT AREA ───
        if (showBookmarks) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Button(onClick = { showBookmarks = false }) {
                    Text("Back")
                }

                bookmarks
                    .sortedByDescending { it.savedAt }
                    .forEach { bookmark ->
                        Button(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            onClick = {
                                showBookmarks = false
                                localWebViewRef?.loadUrl(bookmark.url)
                            }
                        ) {
                            Text(bookmark.title)
                        }
                    }
            }
        } else {
            // WebView
            AndroidView(
                modifier = Modifier.weight(1f),
                factory = { context ->
                    WebView(context).also {
                        localWebViewRef = it
                        onWebViewReady(it)
                    }.apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT

                        webViewClient = object : WebViewClient() {
                            override fun onPageCommitVisible(view: WebView?, url: String?) {
                                view ?: return

                                currentUrl = url
                                currentTitle = view.title

                                applyAllCss(
                                    webView = view,
                                    readerMode = readerMode,
                                    darkMode = darkMode,
                                    fontSize = fontSize
                                )

                            }

                        }

                        webChromeClient = WebChromeClient()
                        loadUrl("https://www.thehindu.com")
                    }
                }
            )
        }

    }
}


private fun injectReaderModeCss(webView: WebView) {
    val css = """
        /* Hide clutter only */
        header,
        footer,
        nav,
        aside,
        iframe,
        .advertisement,
        .ads,
        .ad,
        .dfp-ad,
        .sticky,
        .subscribe,
        .newsletter,
        .cookie,
        .paywall {
            display: none !important;
        }

        /* Layout only */
        article, main {
            max-width: 720px !important;
            margin: auto !important;
        }
    """

    val js = """
        (function() {
            if (document.getElementById('reader-mode-style')) return;
            const style = document.createElement('style');
            style.id = 'reader-mode-style';
            style.innerHTML = `$css`;
            document.head.appendChild(style);
        })();
    """

    webView.evaluateJavascript(js, null)
}




private fun injectFontSizeCss(webView: WebView, fontSizePx: Int) {
    val css = """
        /* Main article text */
        p,
        li,
        blockquote {
            font-size: ${fontSizePx}px !important;
            line-height: 1.6 !important;
        }

        /* Headlines */
        h1 {
            font-size: ${fontSizePx + 10}px !important;
        }
        h2 {
            font-size: ${fontSizePx + 6}px !important;
        }
        h3 {
            font-size: ${fontSizePx + 4}px !important;
        }

        /* Article body containers used by The Hindu */
        div[itemprop="articleBody"] p,
        div[itemprop="articleBody"] span {
            font-size: ${fontSizePx}px !important;
        }
    """

    val js = """
        (function() {
            let style = document.getElementById('font-size-style');
            if (!style) {
                style = document.createElement('style');
                style.id = 'font-size-style';
                document.head.appendChild(style);
            }
            style.innerHTML = `$css`;
        })();
    """

    webView.evaluateJavascript(js, null)
}




private fun injectDarkModeCss(webView: WebView) {
    val css = """
        html, body {
            background-color: #121212 !important;
            color: #e0e0e0 !important;
        }

        article, main, section, div {
            background-color: #121212 !important;
        }

        p, span, li, h1, h2, h3, h4, h5 {
            color: #e0e0e0 !important;
        }

        a {
            color: #90caf9 !important;
        }

        img, video, iframe {
            filter: none !important;
        }
    """

    val js = """
        (function() {
            if (document.getElementById('dark-mode-style')) return;
            const style = document.createElement('style');
            style.id = 'dark-mode-style';
            style.innerHTML = `$css`;
            document.head.appendChild(style);
        })();
    """

    webView.evaluateJavascript(js, null)
}

private fun loadBookmarks(prefs: android.content.SharedPreferences): MutableList<Bookmark> {
    val json = prefs.getString(KEY_BOOKMARKS, null) ?: return mutableListOf()
    return try {
        val array = org.json.JSONArray(json)
        val list = mutableListOf<Bookmark>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                Bookmark(
                    url = obj.getString("url"),
                    title = obj.getString("title"),
                    savedAt = obj.getLong("savedAt")
                )
            )
        }
        list
    } catch (e: Exception) {
        mutableListOf()
    }
}

private fun saveBookmarks(
    prefs: android.content.SharedPreferences,
    bookmarks: List<Bookmark>
) {
    val array = org.json.JSONArray()
    bookmarks.forEach {
        val obj = org.json.JSONObject()
        obj.put("url", it.url)
        obj.put("title", it.title)
        obj.put("savedAt", it.savedAt)
        array.put(obj)
    }
    prefs.edit().putString(KEY_BOOKMARKS, array.toString()).apply()
}

private fun applyAllCss(
    webView: WebView,
    readerMode: Boolean,
    darkMode: Boolean,
    fontSize: Int
) {
    if (readerMode) {
        injectReaderModeCss(webView)
    } else {
        webView.evaluateJavascript(
            "document.getElementById('reader-mode-style')?.remove();",
            null
        )
    }

    injectFontSizeCss(webView, fontSize)

    if (darkMode) {
        injectDarkModeCss(webView)
    } else {
        webView.evaluateJavascript(
            "document.getElementById('dark-mode-style')?.remove();",
            null
        )
    }
}




