package io.github.mangi.eta.data.update.standalone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {
    private val checker = AppUpdateChecker(UpdateSource(
        repoUrl = "https://github.com/example/fusion",
        homepage = "https://github.com/example/fusion/CHANGELOG.md",
        manifestUrls = listOf("https://updates.example.org/update.json"),
    ))

    @Test
    fun newerPatchVersionIsNewer() {
        assertTrue(checker.isNewer("3.0.7", "3.0.6"))
    }

    @Test
    fun sameVersionIsNotNewer() {
        assertFalse(checker.isNewer("3.0.6", "3.0.6"))
    }

    @Test
    fun olderVersionIsNotNewer() {
        assertFalse(checker.isNewer("3.0.5", "3.0.6"))
    }

    @Test
    fun missingSegmentsCountAsZero() {
        assertTrue(checker.isNewer("3.1", "3.0.9"))
        assertFalse(checker.isNewer("3.0", "3.0.1"))
    }

    @Test
    fun vPrefixIsIgnored() {
        assertTrue(checker.isNewer("v3.1.0", "3.0.6"))
        assertFalse(checker.isNewer("v3.0.6", "3.0.6"))
    }

    @Test
    fun debugSuffixIsIgnored() {
        assertFalse(checker.isNewer("3.0.6", "3.0.6-debug"))
        assertTrue(checker.isNewer("3.0.10", "3.0.9-debug"))
    }

    @Test
    fun buildMetadataIsIgnored() {
        assertFalse(checker.isNewer("3.0.6", "3.0.6+a1b2c3d"))
        assertFalse(checker.isNewer("3.0.6", "3.0.6-debug+a1b2c3d"))
        assertTrue(checker.isNewer("3.0.7", "3.0.6+a1b2c3d"))
    }

    @Test
    fun parseReleaseDoesNotInventCloudLinks() {
        val json = """
            {
              "tag_name": "v4.2.0",
              "html_url": "https://github.com/example/fusion/releases/tag/v4.2.0",
              "body": "新增搜图卡片与连接器中心\n修复若干问题"
            }
        """.trimIndent()
        val parsed = checker.parseReleaseJson(json)
        assertEquals("4.2.0", parsed.version)
        assertEquals("", parsed.quarkUrl)
        assertEquals("", parsed.baiduUrl)
        assertEquals("", parsed.baiduPasscode)
        assertTrue(parsed.changelog.contains("新增搜图卡片"))
    }

    @Test
    fun parseReleaseExtractsCustomCloudLinksAndPasscodes() {
        val json = """
            {
              "tag_name": "v4.3.0",
              "html_url": "https://github.com/example/fusion/releases/tag/v4.3.0",
              "body": "更新说明：\n1. 新特性\n夸克网盘：https://pan.quark.cn/s/newquark123 提取码：qk99\n百度网盘：https://pan.baidu.com/s/newbaidu456?pwd=bd88"
            }
        """.trimIndent()
        val parsed = checker.parseReleaseJson(json)
        assertEquals("https://pan.quark.cn/s/newquark123", parsed.quarkUrl)
        assertEquals("qk99", parsed.quarkPasscode)
        assertEquals("https://pan.baidu.com/s/newbaidu456?pwd=bd88", parsed.baiduUrl)
        assertEquals("bd88", parsed.baiduPasscode)
        assertFalse(parsed.changelog.contains("pan.quark.cn"))
    }

    @Test
    fun parseRedirectLocationExtractsTagAndHandlesUnpublishedRepo() {
        val tagged = checker.parseRedirectLocation(
            "https://github.com/example/fusion/releases/tag/v4.3.0",
        )
        assertEquals("4.3.0", tagged?.version)
        assertEquals("", tagged?.quarkUrl)
        assertEquals("", tagged?.baiduUrl)

        val unpublished = checker.parseRedirectLocation(
            "https://github.com/example/fusion/releases",
        )
        assertEquals("0.0.0", unpublished?.version)
        assertFalse(checker.isNewer(unpublished!!.version, "4.2.0"))

        assertEquals(null, checker.parseRedirectLocation(null))
        assertEquals(null, checker.parseRedirectLocation("https://github.com/example/fusion"))
    }

    @Test
    fun parseUpdateManifestJsonParsesAllFields() {
        val json = """
            {
              "version": "v4.3.0",
              "versionCode": 2026120901,
              "changelog": "1. 新增功能 A\n2. 优化功能 B",
              "quarkUrl": "https://pan.quark.cn/s/customquark",
              "quarkPasscode": "qk12",
              "baiduUrl": "https://pan.baidu.com/s/custombaidu?pwd=bd34",
              "baiduPasscode": "bd34",
              "homepage": "https://github.com/example/fusion/CHANGELOG.md"
            }
        """.trimIndent()
        val parsed = checker.parseUpdateManifestJson(json)
        assertEquals("4.3.0", parsed.version)
        assertEquals(2026120901L, parsed.versionCode)
        assertEquals("1. 新增功能 A\n2. 优化功能 B", parsed.changelog)
        assertEquals("https://pan.quark.cn/s/customquark", parsed.quarkUrl)
        assertEquals("qk12", parsed.quarkPasscode)
        assertEquals("https://pan.baidu.com/s/custombaidu?pwd=bd34", parsed.baiduUrl)
        assertEquals("bd34", parsed.baiduPasscode)
        assertEquals("https://github.com/example/fusion/CHANGELOG.md", parsed.url)
    }

    @Test
    fun parseUpdateManifestJsonKeepsMissingLinksEmptyAndExtractsQueryPasscode() {
        val json = """
            {
              "version": "4.2.1",
              "versionCode": 2026120801,
              "baiduUrl": "https://pan.baidu.com/s/customonly?pwd=xy78"
            }
        """.trimIndent()
        val parsed = checker.parseUpdateManifestJson(json)
        assertEquals("4.2.1", parsed.version)
        assertEquals(2026120801L, parsed.versionCode)
        assertEquals("", parsed.quarkUrl)
        assertEquals("", parsed.quarkPasscode)
        assertEquals("https://pan.baidu.com/s/customonly?pwd=xy78", parsed.baiduUrl)
        assertEquals("xy78", parsed.baiduPasscode)
        assertEquals("https://github.com/example/fusion/CHANGELOG.md", parsed.url)
    }

    @Test
    fun parseUpdateManifestJsonRejectsInvalidOrEmptyManifest() {
        val invalidResult = runCatching { checker.parseUpdateManifestJson("not-json") }
        assertTrue(invalidResult.exceptionOrNull() is java.io.IOException)

        val emptyResult = runCatching { checker.parseUpdateManifestJson("""{"changelog":"only"}""") }
        assertTrue(emptyResult.exceptionOrNull() is java.io.IOException)
    }

    @Test
    fun isNewerReleasePrefersVersionCodeAndFallsBackToVersionName() {
        val sameNameHigherCode = AppLatestRelease(
            version = "4.2.0",
            url = "https://github.com/example/fusion/CHANGELOG.md",
            versionCode = 2026120702L,
        )
        assertTrue(checker.isNewer(sameNameHigherCode, "4.2.0-coexist", 2026120701L))

        val sameCode = AppLatestRelease(
            version = "4.2.1",
            url = "https://github.com/example/fusion/CHANGELOG.md",
            versionCode = 2026120701L,
        )
        assertFalse(checker.isNewer(sameCode, "4.2.0-coexist", 2026120701L))

        val lowerCode = AppLatestRelease(
            version = "4.3.0",
            url = "https://github.com/example/fusion/CHANGELOG.md",
            versionCode = 2026120601L,
        )
        assertFalse(checker.isNewer(lowerCode, "4.2.0-coexist", 2026120701L))

        val noCode = AppLatestRelease(
            version = "4.2.1",
            url = "https://github.com/example/fusion/CHANGELOG.md",
            versionCode = 0L,
        )
        assertTrue(checker.isNewer(noCode, "4.2.0-coexist", 2026120701L))
    }
}
