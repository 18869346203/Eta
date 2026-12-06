package io.github.mangi.eta.ui.markdown.rich

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Schema
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import android.graphics.Bitmap
import android.webkit.WebView
import android.view.View
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.graphics.Color as AndroidColor
import java.io.ByteArrayInputStream
import org.json.JSONObject
import androidx.compose.ui.unit.sp
import io.github.mangi.eta.R
import io.github.mangi.eta.ui.components.EtaMonospace
import io.github.mangi.eta.ui.markdown.MarkdownStyle
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 聊天流内的 Mermaid 预览卡（100% Compose 原生绘制，绝不内嵌 WebView）。
 *
 * - 支持概览与源码切换、快捷复制、以及唤起独立无模糊全屏 WebView 预览弹窗。
 */
@Composable
internal fun MermaidPreviewCard(
    spec: MermaidBlockSpec,
    style: MarkdownStyle,
    isStreamingOpen: Boolean,
    modifier: Modifier = Modifier,
) {
    var showSource by rememberSaveable(spec.code) { mutableStateOf(false) }
    var showFullscreen by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }

    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_400L)
            copied = false
        }
    }

    val kindLabel = spec.kind.displayLabel()
    val cardTitle = spec.title ?: kindLabel

    Column(
        modifier = modifier
            .fillMaxWidth()
            .squircleSurface(color = style.codeBackground, cornerRadius = 14.dp)
            .squircleBorder(width = 0.5.dp, color = style.subtleBorderColor, cornerRadius = 14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 38.dp)
                .background(style.codeHeaderBackground)
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountTree,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = MiuixTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = cardTitle,
                style = MiuixTheme.textStyles.footnote2.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = style.strongColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "MERMAID",
                style = MiuixTheme.textStyles.footnote2.copy(
                    fontFamily = EtaMonospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = style.secondaryColor,
                modifier = Modifier.padding(end = 4.dp),
            )
            IconButton(
                onClick = { showSource = !showSource },
                minWidth = 32.dp,
                minHeight = 32.dp,
            ) {
                Icon(
                    imageVector = if (showSource) Icons.Rounded.Schema else Icons.Rounded.Code,
                    contentDescription = stringResource(
                        if (showSource) R.string.rich_mermaid_view_diagram else R.string.rich_mermaid_view_source,
                    ),
                    modifier = Modifier.size(15.dp),
                    tint = style.secondaryColor,
                )
            }
            IconButton(
                onClick = {
                    @Suppress("DEPRECATION")
                    clipboard.setText(AnnotatedString(spec.code))
                    copied = true
                },
                minWidth = 32.dp,
                minHeight = 32.dp,
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(if (copied) R.string.copy_copied else R.string.copy_code),
                    modifier = Modifier.size(14.dp),
                    tint = if (copied) MiuixTheme.colorScheme.primary else style.secondaryColor,
                )
            }
            if (!isStreamingOpen && spec.code.isNotBlank()) {
                IconButton(
                    onClick = { showFullscreen = true },
                    minWidth = 32.dp,
                    minHeight = 32.dp,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = stringResource(R.string.rich_mermaid_open_fullscreen),
                        modifier = Modifier.size(14.dp),
                        tint = MiuixTheme.colorScheme.primary,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(style.subtleBorderColor),
        )

        if (showSource) {
            val codePalette = rememberCodeHighlightPalette(style.isDark)
            val highlighted = remember(spec.code, codePalette) {
                CodeSyntaxHighlighter.highlight(spec.code, "mermaid", codePalette)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 11.dp),
            ) {
                Text(
                    text = highlighted,
                    style = style.code,
                    softWrap = false,
                )
            }
        } else {
            // COUI 主题下聊天流整体被 layerBackdrop 捕获，WebView 的自绘表面每帧重绘都会露出底色，
            // 表现为持续闪动。改成「渲染完成即截图，之后只显示静态位图」：
            // WebView 退化成 alpha=0 的隐形渲染器，画面上只剩一张不会再变的 Bitmap。
            val backgroundArgb = if (style.isDark) {
                AndroidColor.parseColor("#121212")
            } else {
                AndroidColor.WHITE
            }
            var snapshot by remember(spec.code, style.isDark) { mutableStateOf<Bitmap?>(null) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            ) {
                snapshot?.let { bitmap ->
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = cardTitle,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                }
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (snapshot == null) 1f else 0f },
                    factory = { context ->
                        WebView(context).apply {
                            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                            setBackgroundColor(backgroundArgb)
                            settings.apply {
                                javaScriptEnabled = true
                                allowFileAccess = true
                                @Suppress("DEPRECATION")
                                allowFileAccessFromFileURLs = true
                                blockNetworkLoads = true
                                loadsImagesAutomatically = false
                                useWideViewPort = true
                                loadWithOverviewMode = true
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): WebResourceResponse? {
                                    val url = request?.url?.toString().orEmpty()
                                    if (url.startsWith("file:///android_asset/mermaid/")) return null
                                    return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    view?.evaluateJavascript(
                                        "window.renderMermaid(${JSONObject.quote(spec.code)}, ${style.isDark})",
                                        null,
                                    )
                                    val target = view ?: return
                                    // mermaid 渲染是异步的，按几个时间点各抓一次，抓到有内容的就定格
                                    listOf(280L, 700L, 1500L).forEach { wait ->
                                        target.postDelayed({
                                            if (snapshot == null) {
                                                captureWebView(target, backgroundArgb)?.let { snapshot = it }
                                            }
                                        }, wait)
                                    }
                                }
                            }
                            loadUrl("file:///android_asset/mermaid/mermaid_preview.html")
                        }
                    },
                )
            }
            val previewRows = remember(spec.code) {
                spec.code.lineSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("%%") }
                    .take(4)
                    .toList()
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isStreamingOpen) {
                            stringResource(R.string.rich_mermaid_streaming)
                        } else {
                            stringResource(R.string.rich_mermaid_summary, kindLabel, spec.nodeCountHint)
                        },
                        style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.5.sp),
                        color = style.secondaryColor,
                    )
                    if (!isStreamingOpen && spec.code.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.primary.copy(alpha = if (style.isDark) 0.16f else 0.10f))
                                .border(
                                    width = 0.5.dp,
                                    color = MiuixTheme.colorScheme.primary.copy(alpha = 0.28f),
                                    shape = CircleShape,
                                )
                                .clickable { showFullscreen = true }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MiuixTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.rich_mermaid_render_button),
                                style = MiuixTheme.textStyles.footnote2.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                if (previewRows.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(style.quoteBackground)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        previewRows.forEach { line ->
                            Text(
                                text = line,
                                style = style.code.copy(fontSize = 11.5.sp, lineHeight = 17.sp),
                                color = style.secondaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFullscreen) {
        MermaidFullscreenDialog(
            spec = spec,
            isDark = style.isDark,
            onDismiss = { showFullscreen = false },
        )
    }
}

/** 把 WebView 当前内容抓成位图；抽样 9 点确认不是空白帧，空白返回 null 交给下一次重试。 */
private fun captureWebView(view: WebView, backgroundArgb: Int): Bitmap? {
    val width = view.width
    val height = view.height
    if (width <= 0 || height <= 0) return null
    return runCatching {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(backgroundArgb)
        view.draw(canvas)
        var colored = 0
        for (fx in floatArrayOf(0.2f, 0.5f, 0.8f)) {
            for (fy in floatArrayOf(0.2f, 0.5f, 0.8f)) {
                val px = (width * fx).toInt().coerceIn(0, width - 1)
                val py = (height * fy).toInt().coerceIn(0, height - 1)
                if (bitmap.getPixel(px, py) != backgroundArgb) colored++
            }
        }
        if (colored < 2) {
            bitmap.recycle()
            null
        } else {
            bitmap
        }
    }.getOrNull()
}
