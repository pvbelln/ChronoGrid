package cn.edu.sjtu.wakeschedule.importer

import cn.edu.sjtu.wakeschedule.data.entity.CourseEntity
import cn.edu.sjtu.wakeschedule.model.CoursePalette
import cn.edu.sjtu.wakeschedule.model.ThemePresets
import cn.edu.sjtu.wakeschedule.model.WeekType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.jsoup.Jsoup

data class SjtuParseResult(
    val courses: List<CourseEntity>,
    val suggestedScheduleName: String?,
    val practicalNotes: List<String> = emptyList()
)

object SjtuJwParser {

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * 自动识别上海交大 i.sjtu.edu.cn 返回的 JSON (kbList) 或保存的网页 HTML 并解析为 CourseEntity 列表
     */
    fun parseAuto(
        rawContent: String,
        scheduleId: Long = 0L,
        palette: CoursePalette = ThemePresets.palettes.first()
    ): SjtuParseResult {
        val trimmed = rawContent.trim().removePrefix("\uFEFF")
        require(trimmed.isNotEmpty()) { "导入内容为空" }

        return if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            parseKbListJson(trimmed, scheduleId, palette)
        } else if (trimmed.contains("<table", ignoreCase = true) || trimmed.contains("timetable_con", ignoreCase = true)) {
            parseHtmlTable(trimmed, scheduleId, palette)
        } else {
            // 尝试提取内嵌的 JSON 对象
            val jsonStart = trimmed.indexOf("{\"")
            if (jsonStart >= 0 && trimmed.contains("\"kbList\"")) {
                parseKbListJson(trimmed.substring(jsonStart), scheduleId, palette)
            } else {
                throw IllegalArgumentException("未能识别为上海交大教务网课表 JSON (kbList) 或课表 HTML 页面")
            }
        }
    }

    /**
     * 解析 i.sjtu.edu.cn/kbcx/xskbcx_cxXsKb.html?gnmkdm=N2151 返回的 JSON 数据
     */
    fun parseKbListJson(
        jsonText: String,
        scheduleId: Long = 0L,
        palette: CoursePalette = ThemePresets.palettes.first()
    ): SjtuParseResult {
        val element: JsonElement = lenientJson.parseToJsonElement(jsonText.trim())
        val kbArray: JsonArray
        var suggestedName: String? = null
        val practicalNotes = mutableListOf<String>()

        when (element) {
            is JsonObject -> {
                kbArray = element["kbList"]?.jsonArray
                    ?: element["data"]?.let { d ->
                        (d as? JsonObject)?.get("kbList")?.jsonArray ?: (d as? JsonArray)
                    }
                    ?: throw IllegalArgumentException("JSON 中未找到 kbList 字段，请确认已成功登录 i.sjtu.edu.cn")

                val xsxx = element["xsxx"] as? JsonObject
                if (xsxx != null) {
                    val xnm = xsxx.stringOf("XNM", "xnm")
                    val xqm = xsxx.stringOf("XQM", "xqm")
                    if (xnm.isNotBlank()) {
                        val nextYear = xnm.toIntOrNull()?.plus(1)?.toString()
                        val yearLabel = if (nextYear != null) "$xnm-$nextYear" else xnm
                        val termLabel = when (xqm) {
                            "3", "1" -> "秋季学期"
                            "12", "2" -> "春季学期"
                            "16" -> "夏季学期"
                            else -> "学期"
                        }
                        suggestedName = "交大 $yearLabel $termLabel"
                    }
                }

                val sjkArray = element["sjkList"] as? JsonArray
                sjkArray?.forEach { item ->
                    val obj = item as? JsonObject ?: return@forEach
                    val name = obj.stringOf("kcmc", "sjkcgs")
                    val teacher = obj.stringOf("jsxm", "xm")
                    val weeks = obj.stringOf("qsjsz", "zcd")
                    if (name.isNotBlank()) {
                        practicalNotes += listOfNotNull(
                            name,
                            teacher.takeIf { it.isNotBlank() },
                            weeks.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                    }
                }
            }
            is JsonArray -> kbArray = element
            else -> throw IllegalArgumentException("不支持的 JSON 顶层结构")
        }

        val colorMap = linkedMapOf<String, Long>()
        fun assignColor(courseName: String): Long {
            return colorMap.getOrPut(courseName) {
                palette.colors[colorMap.size % palette.colors.size]
            }
        }

        val parsedCourses = mutableListOf<CourseEntity>()
        for (item in kbArray) {
            val obj = item as? JsonObject ?: continue
            val courseName = decodeHtmlEntities(obj.stringOf("kcmc", "courseName")).trim()
            if (courseName.isBlank()) continue

            val teacher = decodeHtmlEntities(obj.stringOf("xm", "jsxm", "rkjs", "teacher")).trim()
            val rawRoom = decodeHtmlEntities(obj.stringOf("cdmc", "jxdd", "jgmc", "room")).trim()
            val room = if (rawRoom == "无" || rawRoom == "未排地点") "" else rawRoom

            val dayOfWeek = parseDayOfWeek(obj.stringOf("xqj", "xqjmc", "dayOfWeek"))
            if (dayOfWeek !in 1..7) continue

            val rawNodes = obj.stringOf("jcs", "jcor", "jc")
            val nodeRanges = parseNodeRanges(rawNodes)
            if (nodeRanges.isEmpty()) continue

            val rawWeeks = obj.stringOf("zcd", "zcs", "qsjsz")
            val weekSegments = parseWeekSegments(rawWeeks)

            val rawKch = obj.stringOf("kch", "kcdm")
            val rawKchId = obj.stringOf("kch_id")
            val credit = obj.stringOf("xf")
            val jxbmc = obj.stringOf("jxbmc")
            val courseCode = resolveCleanCourseCode(rawKch, rawKchId, jxbmc)
            val xkbz = obj.stringOf("xkbz", "khfsmc")
            val note = listOfNotNull(
                jxbmc.takeIf { it.isNotBlank() },
                xkbz.takeIf { it.isNotBlank() }
            ).joinToString(" | ")

            val color = assignColor(courseName)

            for ((startNode, endNode) in nodeRanges) {
                val step = (endNode - startNode + 1).coerceAtLeast(1)
                for ((startWeek, endWeek, weekType) in weekSegments) {
                    parsedCourses += CourseEntity(
                        scheduleId = scheduleId,
                        courseName = courseName,
                        teacher = teacher,
                        room = room,
                        dayOfWeek = dayOfWeek,
                        startNode = startNode,
                        stepNodes = step,
                        startWeek = startWeek,
                        endWeek = endWeek,
                        weekType = weekType.code,
                        colorHex = color,
                        courseCode = courseCode,
                        credit = credit,
                        note = note
                    )
                }
            }
        }

        val deduplicated = parsedCourses.distinctBy {
            listOf(
                it.courseName,
                it.dayOfWeek,
                it.startNode,
                it.stepNodes,
                it.startWeek,
                it.endWeek,
                it.weekType,
                it.room
            )
        }

        return SjtuParseResult(
            courses = deduplicated,
            suggestedScheduleName = suggestedName,
            practicalNotes = practicalNotes
        )
    }

    /**
     * 解析新版正方教务系统网页 HTML (#kbgrid_table_0 / .timetable_con) 兜底导入
     */
    fun parseHtmlTable(
        html: String,
        scheduleId: Long = 0L,
        palette: CoursePalette = ThemePresets.palettes.first()
    ): SjtuParseResult {
        val doc = Jsoup.parse(html)
        val colorMap = linkedMapOf<String, Long>()
        fun assignColor(courseName: String): Long {
            return colorMap.getOrPut(courseName) {
                palette.colors[colorMap.size % palette.colors.size]
            }
        }

        val parsed = mutableListOf<CourseEntity>()
        val cells = doc.select("td[id]")
        for (td in cells) {
            val tdId = td.id() // 正方网格形如 "1-1" (星期1-第1节)
            val idMatch = Regex("""^([1-7])-(\d+)$""").find(tdId) ?: continue
            val dayOfWeek = idMatch.groupValues[1].toInt()
            val fallbackNode = idMatch.groupValues[2].toInt()

            val blocks = td.select(".timetable_con")
            for (block in blocks) {
                val title = block.selectFirst(".title")?.text()?.trim()
                    ?.removeSuffix("◇")?.removeSuffix("◆")?.trim()
                    ?: continue
                if (title.isBlank()) continue

                var rawNodeWeek = ""
                var room = ""
                var teacher = ""

                for (p in block.select("p, font")) {
                    val tipTitle = p.selectFirst("[title]")?.attr("title").orEmpty()
                    val text = p.text().trim()
                    when {
                        tipTitle.contains("节/周") || text.contains("周") && (text.contains("节") || text.startsWith("(")) -> {
                            if (rawNodeWeek.isBlank()) rawNodeWeek = text
                        }
                        tipTitle.contains("上课地点") || tipTitle.contains("教室") -> {
                            if (room.isBlank()) room = text
                        }
                        tipTitle.contains("教师") -> {
                            if (teacher.isBlank()) teacher = text
                        }
                    }
                }

                // 形如 "(1-2节)1-16周" 或 "(11-13节)1-8周(单),10-16周"
                val nodeMatch = Regex("""[\(（](\d+(?:-\d+)?)节[\)）]""").find(rawNodeWeek)
                val nodeRanges = if (nodeMatch != null) {
                    parseNodeRanges(nodeMatch.groupValues[1])
                } else {
                    listOf(fallbackNode to fallbackNode)
                }
                val weekPart = rawNodeWeek.replace(Regex("""[\(（][^\)）]*节[\)）]"""), "").trim()
                val weekSegments = parseWeekSegments(weekPart)
                val color = assignColor(title)

                for ((sNode, eNode) in nodeRanges) {
                    for ((sWeek, eWeek, wType) in weekSegments) {
                        parsed += CourseEntity(
                            scheduleId = scheduleId,
                            courseName = title,
                            teacher = teacher,
                            room = room,
                            dayOfWeek = dayOfWeek,
                            startNode = sNode,
                            stepNodes = (eNode - sNode + 1).coerceAtLeast(1),
                            startWeek = sWeek,
                            endWeek = eWeek,
                            weekType = wType.code,
                            colorHex = color
                        )
                    }
                }
            }
        }

        val deduplicated = parsed.distinctBy {
            listOf(it.courseName, it.dayOfWeek, it.startNode, it.stepNodes, it.startWeek, it.endWeek, it.weekType, it.room)
        }
        return SjtuParseResult(
            courses = deduplicated,
            suggestedScheduleName = doc.title().takeIf { it.isNotBlank() }
        )
    }

    /**
     * 解析星期字段：支持 "1".."7"、"星期一".."星期日"、"周一".."周日"
     */
    fun parseDayOfWeek(raw: String): Int {
        val s = raw.trim()
        s.toIntOrNull()?.let { if (it in 1..7) return it }
        return when {
            s.contains("一") || s.equals("Mon", true) -> 1
            s.contains("二") || s.equals("Tue", true) -> 2
            s.contains("三") || s.equals("Wed", true) -> 3
            s.contains("四") || s.equals("Thu", true) -> 4
            s.contains("五") || s.equals("Fri", true) -> 5
            s.contains("六") || s.equals("Sat", true) -> 6
            s.contains("日") || s.contains("天") || s.equals("Sun", true) -> 7
            else -> -1
        }
    }

    /**
     * 解析节次字符串：
     * 支持 "1-2", "11-13节", "3,4", "1-2,5-6", "第7节" 等格式，自动合并相邻连续节次
     */
    fun parseNodeRanges(raw: String): List<Pair<Int, Int>> {
        val cleaned = raw.replace("第", "").replace("节", "").trim()
        if (cleaned.isBlank()) return emptyList()

        val individualNodes = sortedSetOf<Int>()
        val parts = cleaned.split(",", "，", ";", "；", "、")
        for (part in parts) {
            val p = part.trim()
            if (p.isEmpty()) continue
            val rangeMatch = Regex("""(\d+)\s*[-~至]\s*(\d+)""").find(p)
            if (rangeMatch != null) {
                val a = rangeMatch.groupValues[1].toIntOrNull() ?: continue
                val b = rangeMatch.groupValues[2].toIntOrNull() ?: continue
                val low = minOf(a, b).coerceAtLeast(1)
                val high = maxOf(a, b).coerceAtLeast(low)
                for (n in low..high) individualNodes += n
            } else {
                Regex("""\d+""").findAll(p).forEach { m ->
                    m.value.toIntOrNull()?.takeIf { it >= 1 }?.let { individualNodes += it }
                }
            }
        }

        if (individualNodes.isEmpty()) return emptyList()

        // 合并连续节次为区间
        val result = mutableListOf<Pair<Int, Int>>()
        var curStart = individualNodes.first()
        var curEnd = curStart
        for (node in individualNodes.drop(1)) {
            if (node == curEnd + 1) {
                curEnd = node
            } else {
                result += curStart to curEnd
                curStart = node
                curEnd = node
            }
        }
        result += curStart to curEnd
        return result
    }

    /**
     * 解析正方教务周次字符串 zcd：
     * 支持 "1-16周", "1-15周(单)", "2-16周(双)", "1-8周,10-16周", "3,5,7,9周", "9周" 等所有变体
     */
    fun parseWeekSegments(raw: String): List<Triple<Int, Int, WeekType>> {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return listOf(Triple(1, 16, WeekType.ALL))

        // 若整串末尾统一带单双周但中间用逗号分隔离散周，先拆分片段独立识别
        val segments = cleaned.split(",", "，", ";", "；", "、")
        val globalTrailingFlag = when {
            segments.size > 1 && !segments.first().contains("周") && cleaned.endsWith("(单)") -> WeekType.ODD
            segments.size > 1 && !segments.first().contains("周") && cleaned.endsWith("(双)") -> WeekType.EVEN
            else -> null
        }

        val result = mutableListOf<Triple<Int, Int, WeekType>>()
        for (seg in segments) {
            val s = seg.trim()
            if (s.isEmpty()) continue
            val weekType = when {
                s.contains("单") -> WeekType.ODD
                s.contains("双") -> WeekType.EVEN
                globalTrailingFlag != null -> globalTrailingFlag
                else -> WeekType.ALL
            }
            val rangeMatch = Regex("""(\d+)\s*[-~至]\s*(\d+)""").find(s)
            if (rangeMatch != null) {
                val a = rangeMatch.groupValues[1].toIntOrNull() ?: continue
                val b = rangeMatch.groupValues[2].toIntOrNull() ?: continue
                val start = minOf(a, b).coerceAtLeast(1)
                val end = maxOf(a, b).coerceAtLeast(start)
                result += Triple(start, end, weekType)
            } else {
                val single = Regex("""(\d+)""").find(s)?.groupValues?.get(1)?.toIntOrNull()
                if (single != null && single >= 1) {
                    result += Triple(single, single, weekType)
                }
            }
        }

        return if (result.isEmpty()) listOf(Triple(1, 16, WeekType.ALL)) else result
    }

    /**
     * 构造在 i.sjtu.edu.cn WebView 内执行的课表抓取脚本
     */
    /**
     * 页面加载完成后注入：拦截页面自身的课表 XHR 响应（用户点击"查询"时），作为接口探测失败时的兜底
     */
    const val XHR_CAPTURE_HOOK_SCRIPT = """
        (function() {
            if (window.__sjtuHooked) return;
            window.__sjtuHooked = true;
            var origOpen = XMLHttpRequest.prototype.open;
            var origSend = XMLHttpRequest.prototype.send;
            XMLHttpRequest.prototype.open = function(m, u) { this.__u = u; return origOpen.apply(this, arguments); };
            XMLHttpRequest.prototype.send = function() {
                var xhr = this;
                xhr.addEventListener('load', function() {
                    try {
                        if (xhr.__u && String(xhr.__u).indexOf('xskbcx_cx') !== -1 && xhr.responseText && xhr.responseText.indexOf('"kbList"') !== -1) {
                            window.__sjtuKbCapture = xhr.responseText;
                        }
                    } catch (e) {}
                });
                return origSend.apply(this, arguments);
            };
        })();
    """

    fun buildWebViewFetchScript(selectedYear: String, selectedTermCode: String): String {
        return """
        (function() {
            try {
                var host = window.location.hostname || '';
                var href = window.location.href || '';
                if (host.indexOf('jaccount.sjtu.edu.cn') !== -1 || href.indexOf('jaccount') !== -1) {
                    window.SjtuBridge.onFetchError('当前处于 jAccount 登录页，请先登录成功进入教学信息服务网后再点击提取。');
                    return;
                }
                var domXnm = document.getElementById('xnm');
                var domXqm = document.getElementById('xqm');
                var xnm = '${selectedYear.trim()}' || (domXnm && domXnm.value) || '2026';
                var xqm = '${selectedTermCode.trim()}' || (domXqm && domXqm.value) || '3';
                var bodyData = 'xnm=' + encodeURIComponent(xnm) + '&xqm=' + encodeURIComponent(xqm) + '&kzlx=ck&xsdm=';
                if (host.indexOf('i.sjtu.edu.cn') === -1) {
                    window.SjtuBridge.onFetchError('请先完成 jAccount 登录并进入 i.sjtu.edu.cn 个人课表查询页后再提取。');
                    return;
                }
                var endpoints = [
                    '/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N253508',
                    '/kbcx/xskbcx_cxXsKb.html?gnmkdm=N253508',
                    '/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151',
                    '/kbcx/xskbcx_cxXsKb.html?gnmkdm=N2151'
                ];
                var lastInfo = '';

                function tryAt(i) {
                    if (i >= endpoints.length) {
                        if (window.__sjtuKbCapture && window.__sjtuKbCapture.indexOf('"kbList"') !== -1) {
                            window.SjtuBridge.onKbJsonReceived(window.__sjtuKbCapture);
                        } else if (document.querySelector('.timetable_con')) {
                            window.SjtuBridge.onKbJsonReceived(document.documentElement.outerHTML);
                        } else {
                            window.SjtuBridge.onFetchError('未获取到课表数据（' + lastInfo + '）。请确认已登录，并在页面上点击一次"查询"后重试。');
                        }
                        return;
                    }
                    var url = endpoints[i];
                    fetch(url, {
                        method: 'POST',
                        credentials: 'include',
                        headers: {
                            'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
                            'X-Requested-With': 'XMLHttpRequest'
                        },
                        body: bodyData
                    }).then(function(resp) {
                        lastInfo = url.split('?')[0] + ' HTTP ' + resp.status;
                        return resp.text();
                    }).then(function(text) {
                        if (text && text.indexOf('"kbList"') !== -1) {
                            window.SjtuBridge.onKbJsonReceived(text);
                        } else {
                            tryAt(i + 1);
                        }
                    }).catch(function(err) {
                        lastInfo = url.split('?')[0] + ' ' + err;
                        tryAt(i + 1);
                    });
                }

                tryAt(0);
            } catch (e) {
                window.SjtuBridge.onFetchError('脚本执行异常: ' + e.message);
            }
        })();
        """.trimIndent()
    }

    private val HEX_UUID_REGEX = Regex("^[0-9A-Fa-f]{24,36}$")
    private val JXB_CODE_REGEX = Regex("""(?:\(\d{4}-\d{4}-\d+\)-)?([A-Za-z]{2,8}\d{3,6}[A-Za-z]?)""")

    /**
     * 过滤交大正方 kch_id 中的 32 位十六进制内部 UUID，优先返回真实课程代码 (如 AI2618 / MATH1201H)
     */
    fun resolveCleanCourseCode(kch: String, kchId: String, jxbmcOrNote: String): String {
        val c1 = kch.trim()
        if (c1.isNotEmpty() && !HEX_UUID_REGEX.matches(c1)) return c1

        val c2 = kchId.trim()
        if (c2.isNotEmpty() && !HEX_UUID_REGEX.matches(c2)) return c2

        val extracted = JXB_CODE_REGEX.find(jxbmcOrNote)?.groupValues?.getOrNull(1)
        if (!extracted.isNullOrBlank()) return extracted

        return ""
    }

    private fun JsonObject.stringOf(vararg keys: String): String {
        for (k in keys) {
            val v = this[k] as? JsonPrimitive ?: continue
            val content = v.content.trim()
            if (content.isNotEmpty() && content != "null") return content
        }
        return ""
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
    }
}
