package io.github.mangi.eta.data.update.standalone

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** 最新可用版本信息，[version] 已去掉 tag 的 v 前缀，附带清单明确提供的可选下载信息。 */
internal data class AppLatestRelease(
    val version: String,
    val url: String,
    val changelog: String = "",
    val quarkUrl: String = "",
    val quarkPasscode: String = "",
    val baiduUrl: String = "",
    val baiduPasscode: String = "",
    val versionCode: Long = 0L,
)

/**
 * 应用更新检查：优先按序读取显式配置的 `update.json` 端点，
 * 全部失败后再回落至 GitHub Releases API / 302 探测。
 *
 * 支持从 `update.json` 或 Release body 提取双网盘链接与提取码，
 * 未填写网盘信息时保持为空；所有更新端点必须由融合产品显式配置。
 */
internal class AppUpdateChecker(private val source: UpdateSource) {

    fun fetchLatest(): AppLatestRelease {
        var manifestError: Throwable? = null
        val fromManifest = runCatching { fetchLatestFromManifestMirrors() }
            .onFailure { manifestError = it }
            .getOrNull()
        if (fromManifest != null) return fromManifest

        return runCatching { fetchLatestFromGitHubRelease() }
            .getOrElse { fallbackErr ->
                throw (manifestError ?: fallbackErr)
            }
    }

    private fun fetchLatestFromManifestMirrors(): AppLatestRelease {
        var lastError: Throwable? = null
        for (manifestUrl in source.manifestUrls) {
            val request = Request.Builder()
                .url(manifestUrl)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .header("User-Agent", USER_AGENT)
                .build()
            val result = runCatching {
                manifestClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Update manifest request failed (HTTP ${response.code})")
                    }
                    parseUpdateManifestJson(response.body.string())
                }
            }
            val parsed = result.getOrNull()
            if (parsed != null) return parsed
            lastError = result.exceptionOrNull()
        }
        throw (lastError ?: IOException("All update manifest mirrors failed"))
    }

    private fun fetchLatestFromGitHubRelease(): AppLatestRelease {
        if (source.releaseApiUrl == null) return fetchLatestFromWebRedirect()
        val request = Request.Builder()
            .url(source.releaseApiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .build()
        val apiResult = runCatching {
            client.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> parseReleaseJson(response.body.string())
                    response.code == 404 -> noPublishedRelease()
                    response.code == 403 || response.code == 429 || response.code >= 500 -> null
                    else -> throw IOException(
                        "Release request failed (HTTP ${response.code})",
                    )
                }
            }
        }
        val direct = apiResult.getOrNull()
        if (direct != null) return direct
        val apiError = apiResult.exceptionOrNull()
        // 非限流/5xx 的明确客户端错误（排除网络异常）不再兜底，直接抛出；其余走无速率限制的 302 探测。
        if (apiError != null && apiError !is IOException) {
            throw apiError
        }
        return runCatching { fetchLatestFromWebRedirect() }
            .getOrElse { fallbackErr ->
                throw (apiError ?: fallbackErr)
            }
    }

    private fun fetchLatestFromWebRedirect(): AppLatestRelease {
        val request = Request.Builder()
            .url(source.releaseWebUrl ?: throw IOException("Release redirect not configured"))
            .head()
            .header("User-Agent", USER_AGENT)
            .build()
        noRedirectClient.newCall(request).execute().use { response ->
            if (response.code == 404) return noPublishedRelease()
            if (response.code in 300..399) {
                parseRedirectLocation(response.header("Location"))?.let { return it }
            }
            throw IOException(
                "Release request failed (HTTP ${response.code})",
            )
        }
    }

    internal fun parseRedirectLocation(location: String?): AppLatestRelease? {
        val raw = location?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            val resolved = runCatching { java.net.URI(source.repoUrl).resolve(raw) }.getOrNull() ?: return null
            val repo = java.net.URI(source.repoUrl)
            if (resolved.scheme != "https" || resolved.host != repo.host || resolved.port != repo.port ||
                resolved.rawUserInfo != null ||
                !resolved.path.startsWith(repo.path.trimEnd('/') + "/releases")) return null
        }
        if (raw.isEmpty()) return null
        val tagMatch = RELEASE_TAG_PATH_REGEX.find(raw)
        if (tagMatch != null) {
            val tag = tagMatch.groupValues[1].trim()
            if (tag.isEmpty()) return null
            val releaseUrl = if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
                raw
            } else {
                java.net.URI(source.repoUrl).resolve(raw).toString()
            }
            return AppLatestRelease(
                version = tag.removePrefix("v"),
                url = releaseUrl,
            )
        }
        val normalizedPath = raw.substringBefore('?').substringBefore('#').trimEnd('/')
        if (normalizedPath.endsWith("/releases")) {
            return noPublishedRelease()
        }
        return null
    }

    private fun noPublishedRelease(): AppLatestRelease = AppLatestRelease(
        version = "0.0.0",
        url = "${source.repoUrl}/releases",
    )

    internal fun parseUpdateManifestJson(rawJson: String): AppLatestRelease {
        val json = runCatching { JSONObject(rawJson) }
            .getOrElse {
                throw IOException("Update manifest is not valid JSON", it)
            }
        val version = json.optString("version").trim().removePrefix("v")
        val versionCode = json.optLong("versionCode", 0L)
        if (version.isEmpty() && versionCode <= 0L) {
            throw IOException("Update manifest missing version and versionCode")
        }
        val rawChangelog = json.optString("changelog").trim()
        val changelog = if (rawChangelog.length > MAX_CHANGELOG_CHARS) {
            rawChangelog.take(MAX_CHANGELOG_CHARS).trimEnd() + "…"
        } else {
            rawChangelog
        }
        val rawQuarkUrl = optionalUrl(json.optString("quarkUrl").trim())
        val quarkUrl = rawQuarkUrl.ifEmpty { "" }
        val rawQuarkCode = json.optString("quarkPasscode").trim()
        val quarkPasscode = when {
            rawQuarkCode.isNotEmpty() -> rawQuarkCode
            rawQuarkUrl.isNotEmpty() -> PASSCODE_QUERY_REGEX.find(quarkUrl)?.groupValues?.getOrNull(1).orEmpty()
            else -> ""
        }
        val rawBaiduUrl = optionalUrl(json.optString("baiduUrl").trim())
        val baiduUrl = rawBaiduUrl.ifEmpty { "" }
        val rawBaiduCode = json.optString("baiduPasscode").trim()
        val baiduPasscode = rawBaiduCode.ifEmpty {
            PASSCODE_QUERY_REGEX.find(baiduUrl)?.groupValues?.getOrNull(1)
                ?.takeIf { it.isNotEmpty() }
                ?: if (rawBaiduUrl.isEmpty()) "" else ""
        }
        val homepage = json.optString("homepage").trim().ifEmpty { source.homepage }
        return AppLatestRelease(
            version = version,
            url = requireHttpsUrl(homepage),
            changelog = changelog,
            quarkUrl = quarkUrl,
            quarkPasscode = quarkPasscode,
            baiduUrl = baiduUrl,
            baiduPasscode = baiduPasscode,
            versionCode = versionCode,
        )
    }

    internal fun parseReleaseJson(rawJson: String): AppLatestRelease {
        val json = runCatching { JSONObject(rawJson) }
            .getOrElse {
                throw IOException(
                    "Release response is not valid JSON",
                    it,
                )
            }
        val tag = json.optString("tag_name").trim()
        val url = json.optString("html_url").trim()
        if (tag.isEmpty() || url.isEmpty()) {
            throw IOException(
                "Release response missing tag_name/html_url",
            )
        }
        val body = json.optString("body").orEmpty()
        val parsedQuark = extractPanLink(body, QUARK_URL_REGEX)
        val parsedBaidu = extractPanLink(body, BAIDU_URL_REGEX)
        val changelog = extractChangelogSummary(body)
        return AppLatestRelease(
            version = tag.removePrefix("v"),
            url = requireHttpsUrl(url),
            changelog = changelog,
            quarkUrl = parsedQuark?.first ?: "",
            quarkPasscode = parsedQuark?.second ?: "",
            baiduUrl = parsedBaidu?.first ?: "",
            baiduPasscode = parsedBaidu?.second ?: "",
        )
    }

    private fun extractPanLink(body: String, urlRegex: Regex): Pair<String, String>? {
        for (rawLine in body.lineSequence()) {
            val line = rawLine.trim()
            val match = urlRegex.find(line) ?: continue
            val url = match.value.trimEnd(')', ']', '>', ',', ';', '。', '，')
            val codeFromQuery = PASSCODE_QUERY_REGEX.find(url)?.groupValues?.getOrNull(1).orEmpty()
            val codeFromLine = PASSCODE_LINE_REGEX.find(line)?.groupValues?.getOrNull(1).orEmpty()
            return requireHttpsUrl(url) to codeFromLine.ifBlank { codeFromQuery }
        }
        return null
    }

    private fun extractChangelogSummary(body: String): String {
        val cleaned = body.lineSequence()
            .map { it.trimEnd() }
            .filterNot { line ->
                val lower = line.trim().lowercase()
                lower.startsWith("quark:") ||
                    lower.startsWith("baidu:") ||
                    lower.startsWith("夸克网盘") ||
                    lower.startsWith("百度网盘")
            }
            .joinToString("\n")
            .trim()
        return if (cleaned.length > MAX_CHANGELOG_CHARS) {
            cleaned.take(MAX_CHANGELOG_CHARS).trimEnd() + "…"
        } else {
            cleaned
        }
    }

    fun isNewer(
        release: AppLatestRelease,
        currentVersionName: String,
        currentVersionCode: Long,
    ): Boolean {
        if (release.versionCode > 0L && currentVersionCode > 0L) {
            return release.versionCode > currentVersionCode
        }
        return isNewer(release.version, currentVersionName)
    }

    fun isNewer(latest: String, current: String): Boolean {
        val latestParts = latest.removePrefix("v").split('.')
        val currentParts =
            current.removePrefix("v").substringBefore('+').substringBefore('-').split('.')
        for (index in 0 until maxOf(latestParts.size, currentParts.size)) {
            val latestPart = latestParts.getOrNull(index) ?: "0"
            val currentPart = currentParts.getOrNull(index) ?: "0"
            val latestNumber = latestPart.toIntOrNull()
            val currentNumber = currentPart.toIntOrNull()
            if (latestNumber != null && currentNumber != null) {
                if (latestNumber != currentNumber) return latestNumber > currentNumber
            } else {
                val compared = latestPart.compareTo(currentPart)
                if (compared != 0) return compared > 0
            }
        }
        return false
    }

    private fun optionalUrl(value: String): String = if (value.isEmpty()) "" else requireHttpsUrl(value)

    private val manifestClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val noRedirectClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val RELEASE_TAG_PATH_REGEX = Regex("""/releases/tag/([^/?#]+)""")

    private val QUARK_URL_REGEX = Regex("""https?://pan\.quark\.cn/s/[A-Za-z0-9?=&_-]+""", RegexOption.IGNORE_CASE)
    private val BAIDU_URL_REGEX = Regex("""https?://pan\.baidu\.com/s/[A-Za-z0-9?=&_-]+""", RegexOption.IGNORE_CASE)
    private val PASSCODE_QUERY_REGEX = Regex("""[?&]pwd=([A-Za-z0-9]{4,8})""", RegexOption.IGNORE_CASE)
    private val PASSCODE_LINE_REGEX = Regex("""(?:提取码|密码|pwd)\s*[:：=]?\s*([A-Za-z0-9]{4,8})""", RegexOption.IGNORE_CASE)
    private val MAX_CHANGELOG_CHARS = 500
    private val USER_AGENT = "Eta-Flat-Update-Checker"
}
