# Flat web safety / image search / standalone update integration

## Scope and provenance

Source: **Flat `3b378f33`**, target branch: `integration/flat-4.2`.
This change adds source modules, tests and separate resource files only. It does not wire application entry points or activate new tools. No old fusion implementation was copied. No authorization flow, browser login, update check, download or installation is automatically started.

Imported from the specified commit:

- `data/model/ExternalLinkPolicy.kt`: confirmation preferences (always ask, snooze 24 hours, never ask).
- `ui/components/SafeUriHandlerHost.kt`: Compose `LocalUriHandler` provider and custom-app confirmation dialog.
- `agent/web/PublicImageSearch.kt` and its original two parser tests: Bing metadata, Pixiv JSON, image fallback, author, dimensions and referer.
- `data/update/AppUpdateChecker.kt` and its tests, adapted into **`data/update/standalone/`**. The pre-existing checker remains untouched.
- The source's `MarkdownInline.kt` URI policy functions extracted into **`data/model/ExternalUriPolicy.kt`**; no entire Markdown implementation copied by this change.
- Only `link_*` strings from the source's English / Simplified Chinese / Traditional Chinese resources, in new `strings_web_safety.xml` files.

`UpdateSource.kt`, URI policy tests and update-source guard tests are new adaptation code.

## Deferred integration points (not edited here)

### App root and links

Wrap the relevant application content with `SafeUriHandlerHost { ... }` **inside** the theme and glass-backdrop providers. Descendants must use `LocalUriHandler.current.openUri(...)` to receive the policy. Calls directly invoking `startActivity`, browser navigation, WebView redirects, or a separately supplied `UriHandler` are not intercepted.

The host now imports the standalone policy from `data.model`, rather than the older Markdown filter. A later integration should align Markdown link recognition with `data.model.safeLinkUrl` / `isCustomAppSchemeUrl`; otherwise custom schemes may be filtered out before reaching the host. Any concurrent Markdown import is independent of this commit: do not assume both policies stay synchronized automatically.

Settings can later expose `ExternalLinkPreferences.getMode/applyMode`. `SNOOZE_24H` uses wall-clock milliseconds; an expired snooze behaves as always-ask. Cancellation does not persist the selected mode. `NEVER_ASK` is a global custom-scheme preference, not a per-origin permission. This is retained Flat behavior, not a claim that custom schemes are intrinsically safe.

Compatibility adaptations:

- Flat's `DialogActions` becomes this branch's existing `MiuixDialogActions`.
- Existing `GlassDialog`, `currentGlassOverlayBackdrop`, Miuix styles and icons are reused; no UI library or Gradle change.
- Low-level `launchExternalUriSafely` validates the URI again before constructing `ACTION_VIEW`, but confirmation belongs to the host; callers must not use this launcher to bypass confirmation.
- Blocked protocols include javascript, data, file, content and intent. This is protocol filtering, **not** a destination allowlist, phishing scanner or network/SSRF boundary. Built-in http(s), mailto, tel, sms and geo do not prompt; custom schemes require `scheme://...` and the preference policy.

### Image-search tool and presentation

A later `AgentWebTools` adapter can call `PublicImageSearch.search(transport, query, maxResults, source, ensureActive, cookieProvider)` on its IO execution path. Register its schema/catalog and dispatch separately; this change does not edit `AgentLocalTools` or enable a tool. Map `ImageSearchPage` / `ImageSearchItem` to the chosen result schema and image-card renderer; preserve `limited`, source URL, fallback URL, referer, author and dimensions rather than reporting a complete search.

- Reuses this branch's `WebHttpTransport`, `WebResponseDecoder`, `WebSearchException`, OkHttp, JSON and Jsoup. No Gradle dependency added.
- **Default `cookieProvider` is `{ null }`**, unlike Flat's automatic `CookieManager` read. For `source="pixiv"`, an integration may explicitly inject an already-authorized session. No login/authorization UI is opened. Without a supplied session, it falls back to Bing with `site:pixiv.net`.
- Query validation and the public API's 1–10 result clamp are retained. Tests cover parser fixtures, not current provider availability.
- Flat's broad Pixiv `runCatching` fallback and host-suffix referer heuristics are retained. The supplied transport/cancellation callback must be managed by the caller. The parser returns external metadata, not trusted instructions; it does not prove an image exists, grants access, or is safe to render. The inherited parser/empty-result behavior is not a comprehensive challenge detector.

### Explicit fusion-product update configuration

Use an alias to avoid confusing this module with the existing checker:

```kotlin
import io.github.mangi.eta.data.update.standalone.AppUpdateChecker as StandaloneUpdateChecker
import io.github.mangi.eta.data.update.standalone.UpdateSource

// Product-owned configuration, deliberately no built-in default source.
val checker = StandaloneUpdateChecker(
    UpdateSource(
        repoUrl = configuredFusionRepository,
        homepage = configuredFusionChangelog,
        manifestUrls = configuredFusionManifestUrls,
        releaseApiUrl = configuredFusionReleaseApiOrNull,
        releaseWebUrl = configuredFusionReleaseRedirectOrNull,
    ),
)
// Run only on an explicitly selected IO/check action, never during construction.
val release = checker.fetchLatest()
val newer = checker.isNewer(release, installedVersionName, installedVersionCode)
```

All configured URLs must be absolute HTTPS URLs without embedded credentials. At least one manifest/API/redirect endpoint is required; there is no zero-argument checker, default repository, default mirror or implicit author source. The manifest list is copied on construction. Do not substitute the Flat author's endpoint when fusion configuration is absent: disable the update-check action and explain that the product source has not been configured.

Compatibility and fallback behavior:

1. Manifest URLs are tried in configured order. Failures can fall back only to explicitly configured Release API / Release web endpoints. Web-only fallback is supported. An unconfigured fallback fails locally, without a request.
2. `versionCode` comparison takes precedence when both installed and offered codes are positive; otherwise Flat's version-name comparison is used (not a complete SemVer implementation).
3. Manifest `homepage` falls back only to the configured fusion homepage. Missing cloud URLs/passcodes remain **empty**. `EtaFlatLinks` is not imported. Cloud URLs can appear only when explicitly supplied by the configured manifest or Release body; the caller must hide absent download buttons.
4. HTTPS is required for returned homepage/cloud URLs. Release redirect parsing is restricted to the configured repository's origin/path. Automatic HTTP redirects are disabled for manifest/API requests, so mirrors that rely on 302 redirects require direct configured URLs or an explicitly reviewed redirect implementation.
5. The checker is now an instance in a separate package; release data is a separate type. Old settings callers are deliberately unaffected. Adapt data at the integration boundary rather than replacing old imports globally.
6. Parser errors are independent of Android `AppStrings` resources; user-facing localization belongs to the future UI adapter.
7. This is an update **checker**, not a signed-update installer. No APK download, signature verification, installation, scheduling, or external authorization occurs. HTTPS validation does not establish the authenticity of the fusion product or prevent an operator from explicitly configuring the wrong source. Response-size bounds, full SemVer semantics and manifest-signature validation are not added here.

## Protected files and parallel work

No changes from this task to AppRoot / AgentAppRoot, SettingsScreen, AgentLocalTools, Gradle files, Manifest or CrashReportStore. The existing `data/update/AppUpdateChecker.kt` is unchanged. Only the paths enumerated above, their tests, new resource files and this document belong to the commit.

Other Markdown/Mermaid/task-list files appeared in the shared working tree during the task. They are outside this commit: no reset, cleanup, broad staging or inclusion of those changes is performed.

## Validation and reproducibility

- **23 JVM tests passed**: original two image parser tests, 14 adapted Flat update tests, three URI-policy tests and four new explicit-source tests.
- Actual Kotlin source compiled, including the existing real web transport/decoder and parsing dependencies; no fake Android/Web transport stubs used for these tests.
- Standalone validation used Kotlin compiler 2.4.0, JUnit 4.13.2, OkHttp JVM 5.5.1, Okio JVM 3.17.0, Jsoup 1.24.1 and JSON 20260814. The compiler was invoked independently of the Android Gradle build. This does not certify the entire app dependency graph.
- Separate XML files parse successfully and all host `R.string` references exist in default resources.
- Local evidence/runner: `/workspace/web-safety-check/run.py`, `compile.log`, `junit.log`. Re-run from this repository using `python3 /workspace/web-safety-check/run.py`; local compiler/dependency paths are recorded in that runner. These are validation artifacts outside the commit, not a new build system.
- Attempted `/workspace/.tools/gradle-9.7.1/bin/gradle --offline :app:testDebugUnitTest --tests '*PublicImageSearchTest' --tests '*standalone*' --console=plain`. It stopped at **SDK location not found**; log: `/workspace/web-safety-gradle.log`.

With an Android SDK available, set `ANDROID_HOME` outside the repository and rerun Gradle, adding `--tests '*ExternalUriPolicyTest'`. Do not edit protected Gradle/Manifest files to bypass the environment failure. If app-wide compilation fails because of unrelated parallel changes, retain the isolated JVM test result and report the Android build blocker separately.

Not validated: Compose compilation/rendering, SharedPreferences expiry persistence on a device, actual app switching, real Bing/Pixiv requests, real fusion update endpoints, or application-wide integration. No claim of those checks passing is made.
