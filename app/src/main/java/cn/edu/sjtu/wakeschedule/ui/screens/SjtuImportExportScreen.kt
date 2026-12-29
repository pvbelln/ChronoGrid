package cn.edu.sjtu.wakeschedule.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FilePresent
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.time.LocalDate

private const val SJTU_PORTAL_URL = "https://i.sjtu.edu.cn/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N253508&layout=default"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SjtuImportExportScreen(
    activeScheduleName: String,
    onBack: () -> Unit,
    onImportSjtuRaw: (rawContent: String, importAsNew: Boolean, onSuccess: () -> Unit) -> Unit,
    onLoadSjtuSample: (asNew: Boolean) -> Unit,
    onExportJson: (android.net.Uri) -> Unit,
    onExportCsv: (android.net.Uri) -> Unit,
    onExportIcs: (android.net.Uri) -> Unit,
    onImportJson: (android.net.Uri, Boolean) -> Unit,
    onImportCsv: (android.net.Uri, Boolean) -> Unit,
    onPostMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var importAsNewSchedule by remember { mutableStateOf(false) }

    // SAF Launchers
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(onExportJson) }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let(onExportCsv) }

    val exportIcsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri -> uri?.let(onExportIcs) }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { onImportJson(it, importAsNewSchedule) } }

    var csvAppendMode by remember { mutableStateOf(false) }
    val importCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { onImportCsv(it, csvAppendMode) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("交大教务导入与多格式导出", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("交大教务网 (i.sjtu.edu.cn)") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("文件导入导出 & 示例") }
                )
            }

            if (selectedTab == 0) {
                SjtuWebViewImportTab(
                    importAsNewSchedule = importAsNewSchedule,
                    onImportAsNewChange = { importAsNewSchedule = it },
                    onExtractedContent = { raw ->
                        onImportSjtuRaw(raw, importAsNewSchedule) {
                            onBack()
                        }
                    },
                    onErrorMessage = onPostMessage
                )
            } else {
                MultiFormatImportExportTab(
                    activeScheduleName = activeScheduleName,
                    importAsNewSchedule = importAsNewSchedule,
                    onImportAsNewChange = { importAsNewSchedule = it },
                    csvAppendMode = csvAppendMode,
                    onCsvAppendChange = { csvAppendMode = it },
                    onLoadSample = {
                        onLoadSjtuSample(importAsNewSchedule)
                        onBack()
                    },
                    onPasteImport = { raw ->
                        onImportSjtuRaw(raw, importAsNewSchedule) {
                            onBack()
                        }
                    },
                    onTriggerImportJson = {
                        importJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                    },
                    onTriggerImportCsv = {
                        importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/*", "*/*"))
                    },
                    onTriggerExportJson = {
                        exportJsonLauncher.launch("${activeScheduleName}_备份_${LocalDate.now()}.json")
                    },
                    onTriggerExportCsv = {
                        exportCsvLauncher.launch("${activeScheduleName}_${LocalDate.now()}.csv")
                    },
                    onTriggerExportIcs = {
                        exportIcsLauncher.launch("${activeScheduleName}_${LocalDate.now()}.ics")
                    }
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SjtuWebViewImportTab(
    importAsNewSchedule: Boolean,
    onImportAsNewChange: (Boolean) -> Unit,
    onExtractedContent: (String) -> Unit,
    onErrorMessage: (String) -> Unit
) {
    val today = remember { LocalDate.now() }
    val defaultAcademicYear = remember(today) {
        if (today.monthValue >= 8) today.year else today.year - 1
    }
    val yearOptions = remember(defaultAcademicYear) {
        listOf(
            defaultAcademicYear - 2,
            defaultAcademicYear - 1,
            defaultAcademicYear,
            defaultAcademicYear + 1
        ).map { it.toString() }
    }
    var selectedYear by remember { mutableStateOf(defaultAcademicYear.toString()) }

    // 正方系统学期代码：3=第一学期(秋), 12=第二学期(春), 16=第三学期(夏)
    val termOptions = remember {
        listOf(
            "3" to "秋季(第1学期)",
            "12" to "春季(第2学期)",
            "16" to "夏季小学期"
        )
    }
    var selectedTermCode by remember {
        mutableStateOf(
            when (today.monthValue) {
                in 2..6 -> "12"
                7 -> "16"
                else -> "3"
            }
        )
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canWebGoBack by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf(SJTU_PORTAL_URL) }
    var loadProgress by remember { mutableIntStateOf(0) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    BackHandler(enabled = canWebGoBack) {
        webViewRef?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 抓取参数与一键提取控制面板
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "1. 在下方完成 jAccount 登录 → 2. 选择学年学期 → 3. 点击提取",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    yearOptions.forEach { y ->
                        val next = (y.toInt() + 1).toString().takeLast(2)
                        FilterChip(
                            selected = selectedYear == y,
                            onClick = { selectedYear = y },
                            label = { Text("$y-$next") }
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    termOptions.forEach { (code, label) ->
                        FilterChip(
                            selected = selectedTermCode == code,
                            onClick = { selectedTermCode = code },
                            label = { Text(label) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("新建课表保存", style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.width(6.dp))
                        Switch(checked = importAsNewSchedule, onCheckedChange = onImportAsNewChange)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { webViewRef?.reload() },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "刷新网页")
                        }
                        IconButton(
                            onClick = {
                                CookieManager.getInstance().removeAllCookies(null)
                                webViewRef?.clearCache(true)
                                webViewRef?.loadUrl(SJTU_PORTAL_URL)
                                onErrorMessage("已清除登录会话并重新打开 jAccount 登录入口")
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "重置登录")
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC8161D)),
                            onClick = {
                                val wv = webViewRef
                                if (wv == null) {
                                    onErrorMessage("浏览器组件尚未就绪")
                                } else {
                                    val script = SjtuJwParserBridge.buildScript(selectedYear, selectedTermCode)
                                    wv.evaluateJavascript(script, null)
                                }
                            }
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("一键提取交大课表", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Text(
                    text = "当前地址：$currentUrl",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 内置交大教务 WebView
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        builtInZoomControls = true
                        displayZoomControls = false
                    }
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onKbJsonReceived(payload: String) {
                                mainHandler.post {
                                    onExtractedContent(payload)
                                }
                            }

                            @JavascriptInterface
                            fun onFetchError(errMsg: String) {
                                mainHandler.post {
                                    onErrorMessage(errMsg)
                                }
                            }
                        },
                        "SjtuBridge"
                    )

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val scheme = request?.url?.scheme?.lowercase().orEmpty()
                            // 仅拦截非 http/https 自定义协议（如 jaccount 唤起交我办 App 的协议无安装时防崩溃）
                            return scheme != "http" && scheme != "https"
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            if (!url.isNullOrBlank()) currentUrl = url
                            canWebGoBack = view?.canGoBack() == true
                            if (url?.contains("i.sjtu.edu.cn") == true) {
                                view?.evaluateJavascript(
                                    cn.edu.sjtu.wakeschedule.importer.SjtuJwParser.XHR_CAPTURE_HOOK_SCRIPT,
                                    null
                                )
                            }
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            loadProgress = newProgress
                        }
                    }

                    loadUrl(SJTU_PORTAL_URL)
                    webViewRef = this
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

private object SjtuJwParserBridge {
    fun buildScript(year: String, termCode: String): String =
        cn.edu.sjtu.wakeschedule.importer.SjtuJwParser.buildWebViewFetchScript(year, termCode)
}

@Composable
private fun MultiFormatImportExportTab(
    activeScheduleName: String,
    importAsNewSchedule: Boolean,
    onImportAsNewChange: (Boolean) -> Unit,
    csvAppendMode: Boolean,
    onCsvAppendChange: (Boolean) -> Unit,
    onLoadSample: () -> Unit,
    onPasteImport: (String) -> Unit,
    onTriggerImportJson: () -> Unit,
    onTriggerImportCsv: () -> Unit,
    onTriggerExportJson: () -> Unit,
    onTriggerExportCsv: () -> Unit,
    onTriggerExportIcs: () -> Unit
) {
    var pastedText by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // 1. 上海交大真实格式示例课表快速体验
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.School, contentDescription = null, tint = Color(0xFFC8161D))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("上海交大标准示例课表体验", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "内置 10 门按 i.sjtu.edu.cn 正方 kbList 规范构造的交大真实课程（含东上院/下院/陈瑞球楼、单双周、晚间 11-13 节连排），无需登录即可一键测试全部界面与小组件美化效果。",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onLoadSample,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC8161D)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("一键载入上海交大示例课表")
                }
            }
        }

        // 2. 导出课表
        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text("导出当前课表（$activeScheduleName）", fontWeight = FontWeight.Bold)
                Text(
                    "支持完整备份（含自定义时间方案和美化主题）、Excel 表格以及系统日历文件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onTriggerExportJson, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("导出完整备份 (.json，含时间方案与主题)")
                }
                OutlinedButton(onClick = onTriggerExportCsv, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FilePresent, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("导出电子表格 (.csv，Excel 直接打开)")
                }
                OutlinedButton(onClick = onTriggerExportIcs, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("导出系统日历日程 (.ics，支持日历提醒)")
                }
            }
        }

        // 3. 本地文件导入
        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text("从本地文件导入课表", fontWeight = FontWeight.Bold)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("导入时新建独立课表（关闭则覆盖当前）", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = importAsNewSchedule, onCheckedChange = onImportAsNewChange)
                }
                Button(onClick = onTriggerImportJson, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("从 JSON 备份或交大 kbList 文件导入 (.json)")
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("CSV 导入为追加模式（关闭则替换当前）", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = csvAppendMode, onCheckedChange = onCsvAppendChange)
                }
                OutlinedButton(onClick = onTriggerImportCsv, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("从 CSV 表格导入（兼容 WakeUp CSV）")
                }
            }
        }

        // 4. 离线粘贴 i.sjtu.edu.cn JSON / HTML 导入
        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text("离线粘贴交大教务 JSON / 网页 HTML 导入", fontWeight = FontWeight.Bold)
                Text(
                    "在电脑浏览器登录 i.sjtu.edu.cn 后，可将 xskbcx_cxXsKb.html 接口返回的 JSON 或课表页面 HTML 粘贴至下方直接解析：",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pastedText,
                    onValueChange = { pastedText = it },
                    label = { Text("粘贴包含 kbList 的 JSON 或正方课表 HTML") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = pastedText.isNotBlank(),
                    onClick = { onPasteImport(pastedText) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("解析粘贴内容并导入")
                }
            }
        }
    }
}
