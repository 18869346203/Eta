# Flat 4.2 rich Markdown port

Source: `flat/feat/chat-flat-rich-ui`, pinned tree `3b378f33`.
Files were read from that Git tree (not eta-fusion). The default resource blob was retrieved from the same commit's raw GitHub URL after promisor fetch failed, and its Git blob hash was verified before adaptation.

## Included

- MarkdownContent dispatch, document conversion/models, inline image/link parsing and styling.
- Bar/line/donut charts, Mermaid preview/fullscreen and bundled JS/MIT license.
- Gallery/stack images, task/status cards, interactive forms, document reading/editing, syntax highlighting.
- Rich parser/state/highlighter Kotlin tests and streaming parser additions; existing math test kept on baseline API.
- English/default, Simplified Chinese and Traditional Chinese rich strings.
- Invalid closed rich JSON continues to ordinary highlighted code; unfinished JSON gets a streaming placeholder. Mermaid retains source/error UI.

No chat toolbar, input bar, Gradle or dependency catalog changes.

## Local adaptations

- RichDialogChrome uses existing Miuix and replaces donor FlatChatChrome dependencies; no Material3.
- RichImageState and relocated ChatNetworkImageLoader are scoped to this package. Network cache/retry/explicit Referer/fallback remain; PublicImageSearch-specific inferred Referer mapping is not imported. Local decoding supports directly readable files, content URIs and bounded data URLs; no private/root-copy or MediaStore-path fallback.
- Image preview uses the existing ChatImagePreviewer.open signature, without unsupported referers/fallbacks parameters. Thus thumbnails can load while fullscreen HTTP images may fail; existing previewer network decoding is outside this change.
- Documents without an interaction host keep edits in a local remembered revision store instead of silently discarding them. This is not persistent across disposal/restart.

## Required external integration (not connected here)

Provide `LocalRichMarkdownHost` using `RichMarkdownInteractionHost(onSendPrompt, onFillInput, revisionStore, formStateStore)` at conversation scope, and `LocalMarkdownMessageId` with each message's stable ID. Both are nullable by default. Without a host, send/fill/follow-up actions are unavailable; form submissions and document revisions do not have conversation-level persistence. Without message IDs, hosted keys can collide (`anon` + block ID/offset).

The existing `LocalChatImagePreviewer` provider must surround the content for image preview. Fullscreen remote image Referer/fallback support needs a separate compatible previewer change, intentionally not made here. PublicImageSearch site-specific Referer inference is also not wired.

Link dispatch still uses the application's existing URI handler; external link confirmation/safe browser policy is not installed by this port.

## Validation

Executed: `python3 app/src/test/python/test_rich_markdown_port.py` — 5 source/resource contract tests passed. Checks resource references/locale key parity, no Material3/chat-shell imports, code-fallback source contract and Mermaid assets/license presence. These are NOT behavioral Kotlin tests.

Executed scoped `git diff --check`: application source checks clean; the unmodified vendored `mermaid.min.js` has upstream trailing-whitespace warnings (kept byte-for-byte). Imported Kotlin parser/state/highlighter tests have NOT been run. No Gradle compilation, emulator or device UI verification; compilation success is not claimed. Android/Compose APIs, WebView rendering, gallery gestures, editor lifecycle and runtime callbacks still require integration validation.

Suggested next validation: run the existing project's supported Gradle unit-test/compile tasks without altering its build files, then exercise malformed/streaming blocks and hostless/hosted UI on device. If a rich block cannot parse, keep the existing code fallback rather than bypassing validation.
