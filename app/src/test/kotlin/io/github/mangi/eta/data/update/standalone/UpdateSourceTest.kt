package io.github.mangi.eta.data.update.standalone

import org.junit.Assert.*
import org.junit.Test

class UpdateSourceTest {
    private fun source(urls: List<String>) = UpdateSource("https://example.org/fusion", "https://example.org/changes", urls)

    @Test fun requiresExplicitEndpoint() {
        assertTrue(runCatching { source(emptyList()) }.isFailure)
    }
    @Test fun rejectsUnsafeEndpoints() {
        listOf("http://example.org/update", "file:///tmp/update", "https://user:secret@example.org/update", "not-a-url").forEach {
            assertTrue(it, runCatching { source(listOf(it)) }.isFailure)
        }
    }
    @Test fun copiesEndpointList() {
        val urls = mutableListOf("https://example.org/update.json")
        val config = source(urls)
        urls.clear()
        assertEquals(1, config.manifestUrls.size)
    }
    @Test fun noImplicitAuthorDownloadsAndUnsafePayloadRejected() {
        val checker = AppUpdateChecker(source(listOf("https://example.org/update.json")))
        val release = checker.parseUpdateManifestJson("""{"version":"1.2.3"}""")
        assertEquals("", release.quarkUrl)
        assertEquals("", release.baiduUrl)
        assertEquals("https://example.org/changes", release.url)
        assertTrue(runCatching {
            checker.parseUpdateManifestJson("""{"version":"1","homepage":"javascript:alert(1)"}""")
        }.isFailure)
        assertNull(checker.parseRedirectLocation("https://evil.example/fusion/releases/tag/v99"))
        assertNull(checker.parseRedirectLocation("https://example.org/other/releases/tag/v99"))
        assertEquals("2", checker.parseRedirectLocation("/fusion/releases/tag/v2")?.version)
    }
}
