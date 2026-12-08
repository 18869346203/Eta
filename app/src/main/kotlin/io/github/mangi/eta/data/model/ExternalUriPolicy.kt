package io.github.mangi.eta.data.model

internal fun safeLinkUrl(url: String): String? {
    val trimmed = url.trim()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.isISOControl() }) return null
    val colonIndex = trimmed.indexOf(':')
    if (colonIndex <= 0) return null
    val scheme = trimmed.substring(0, colonIndex).lowercase()
    if (!SCHEME_NAME_REGEX.matches(scheme)) return null
    if (scheme in BLOCKED_LINK_SCHEMES) return null
    if (scheme in BUILTIN_SAFE_SCHEMES) {
        val rest = trimmed.substring(colonIndex + 1)
        return trimmed.takeIf { rest.isNotBlank() }
    }
    if (!trimmed.startsWith("$scheme://", ignoreCase = true)) return null
    val afterAuthority = trimmed.substring(colonIndex + 3)
    return trimmed.takeIf { afterAuthority.isNotBlank() }
}

internal fun isCustomAppSchemeUrl(url: String): Boolean {
    val scheme = url.trim().substringBefore(':', "").lowercase()
    return scheme.isNotEmpty() && scheme !in BUILTIN_SAFE_SCHEMES
}

private val SCHEME_NAME_REGEX = Regex("^[a-z][a-z0-9+.-]{1,31}$")
private val BUILTIN_SAFE_SCHEMES = setOf("http", "https", "mailto", "tel", "sms", "geo")
private val BLOCKED_LINK_SCHEMES = setOf(
    "javascript",
    "vbscript",
    "data",
    "file",
    "content",
    "intent",
    "android-app",
    "blob",
    "about",
    "jar",
    "resource",
)
