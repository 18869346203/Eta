package io.github.mangi.eta.data.update.standalone

import java.net.URI

/** No author endpoints or cloud-share defaults. Construct explicitly at the product boundary. */
internal class UpdateSource(
    val repoUrl: String,
    val homepage: String,
    manifestUrls: List<String>,
    val releaseApiUrl: String? = null,
    val releaseWebUrl: String? = null,
) {
    val manifestUrls: List<String> = manifestUrls.toList()

    init {
        require(this.manifestUrls.isNotEmpty() || releaseApiUrl != null || releaseWebUrl != null) {
            "At least one explicit update endpoint is required"
        }
        (listOf(repoUrl, homepage) + this.manifestUrls + listOfNotNull(releaseApiUrl, releaseWebUrl))
            .forEach { requireHttpsUrl(it) }
    }
}

internal fun requireHttpsUrl(value: String): String {
    val uri = runCatching { URI(value) }.getOrNull()
    require(uri != null && uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.rawUserInfo == null) {
        "Update URLs must be absolute HTTPS URLs without credentials"
    }
    return value
}
