package io.github.mangi.eta.data.model

import org.junit.Assert.*
import org.junit.Test

class ExternalUriPolicyTest {
    @Test fun blocksExecutableAndLocalSchemes() {
        listOf("javascript:alert(1)", "FILE:///sdcard/a", "content://private/a", "intent://a", "data:text/html,a", "android-app://x").forEach {
            assertNull(it, safeLinkUrl(it))
        }
    }
    @Test fun rejectsMalformedLinks() {
        listOf("", "https:", "custom://", "app:opaque", "https://a b", "https://a\u0000b").forEach {
            assertNull(it, safeLinkUrl(it))
        }
    }
    @Test fun acceptsAndClassifiesSupportedLinks() {
        assertEquals("https://example.org", safeLinkUrl(" https://example.org "))
        assertFalse(isCustomAppSchemeUrl("https://example.org"))
        assertFalse(isCustomAppSchemeUrl("mailto:hello@example.org"))
        assertEquals("CUSTOM://open", safeLinkUrl("CUSTOM://open"))
        assertTrue(isCustomAppSchemeUrl("CUSTOM://open"))
    }
}
