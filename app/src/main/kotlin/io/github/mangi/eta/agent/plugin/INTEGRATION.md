# Flat 4.2 plugin framework — integration handoff

## Scope and provenance

Target: `/workspace/eta-rebase-clean`, branch `integration/flat-4.2`, starting HEAD `db14c02d` (clean baseline plus local diagnostics). Source: **only commit `3b378f33`**, `flat/feat/chat-flat-rich-ui`. No old fusion workspace was used.

All 16 upstream `agent/plugin` Kotlin files and all 6 upstream plugin test files are present. Imported the exact upstream JNI C bridge, arm64 `libeta_quickjs.so`, and QuickJS-NG MIT license. Added data-only chart/task contracts, a snapshot/catalog test, native rebuild scripts, and a read-only provenance audit. No UI, runtime entry point, Gradle, manifest, Room schema, existing ProGuard file, or global license was edited. Framework presence is not runtime integration.

## Framework inventory

- `connector/BuiltinConnectors`: Pixiv, GitHub, Xiaohongshu, Bilibili complete manifest/JS templates; `CustomWebConnectorGenerator`: custom website connector generation.
- `model/PluginModels`, `PluginManifestParser`: auth fields/types, manifest, permissions, contributions, installed/pending records and validation.
- `model/PluginViewModels`, `PluginViewParser`: complete bounded declarative node tree including charts, steps, forms, images and actions; no renderer imported.
- `js/PluginJsEngine`: synchronous Eta JS prelude, session abstraction, timeout/memory/stack limits and native engine; `QuickJsNativeBridge`: lazy JNI loading and syntax/evaluation calls.
- `runtime/PluginAuthStore`: WebView cookie bridge, allowlisted cookie domains, token fields, Android Keystore AES-GCM secret storage and disconnect.
- `runtime/PluginHostBridge`: permission-gated HTTP, network/address checks, files, storage, auth and tool registration.
- `runtime/PluginManager`: installation, staging/user confirmation, lifecycle, builtin template updates, surface enablement, execution outcomes/circuit breaking, panel/tool/message actions.
- `runtime/PluginPackageArchive`, `PluginStorage`, `PluginValidator`: bounded archive handling, registry/pending queue, manifest/script/view validation.
- `tool/AgentPluginToolCatalog`, `PluginToolExecutor`: list/validate/stage tools, frozen enabled tool snapshot and model executor dispatch.

## Baseline adaptations (actual edits)

1. `agent.model.provider.AgentHttpClient` and `AgentModelClient` imports changed to baseline `agent.model.*`; `agent.model.catalog.AgentToolSchema` changed to baseline `agent.model.AgentToolSchema`. Existing `ToolCall`, `ToolResult`, `ToolExecutor`, `function` and `AgentHttpClient.client` signatures inspected, not replaced.
2. Source namespace and target namespace/applicationId are both `io.github.mangi.eta`. JNI exports already match this namespace; do not rename them to a Flat application ID. Five exported methods statically matched to Kotlin external declarations. Runtime directories are Context-relative, not copied `/data/data` paths. Connector IDs `com.eta.connector.*` are stable plugin identifiers, not Android app package names.
3. Baseline has no `ui.markdown.rich` chart/task contracts. Extracted only the seven chart/task data types from the source commit's `RichBlockModels.kt` into `model/PluginRichModels.kt`, preserving their fields, defaults and serialization annotations. Parser/model/test imports now use plugin-owned contracts. UI integration must map these to rich-renderer types, or make renderers import these canonical contracts. Do not duplicate classes under the same package or pass unrelated chart/task types directly.
4. Added `@Keep` to the JNI bridge/HostBridge contract and concrete `PluginHostBridge.call`: native code resolves `call(String,String):String` by name. Baseline already keeps native method names; release shrinker behavior still needs testing.
5. Upstream PowerShell builder relocated under `scripts/native` with repo/source paths adjusted. Added offline Linux builder pinned to QuickJS-NG `6ec23107805f2bec02cd06d70eceee037c6095b9`. Both future builders request 16 KiB ELF alignment. Neither builder was executed.

## Every host integration surface to wire later

| Surface | Contract / work for main integrator |
| --- | --- |
| Model tool catalog | Call `AgentPluginToolCatalog.appendTo(tools)` in the appropriate capability policy. It exposes `plugin_list`, `plugin_validate`, `plugin_stage_install`, not confirmation. Avoid advertising tools without routing. Source reference: `agent/model/catalog/AgentToolCatalog.kt`. |
| Per-run snapshot | Load `PluginRunSnapshot.load(appContext)` once for the intended chat operation; use `EMPTY` for unsupported operations/failure; append dynamic schemas with `appendModelTools`. Keep one snapshot for the entire run. Source reference: `AgentRuntimeRunExecutor`. |
| Executor routing | Construct `PluginToolExecutor(context, snapshot, userWorkspacePath)`, route `contains(name)` before fallback, and `close()` in finally. Dynamic schemas and executor must share the same snapshot. Existing terminal workspace initialization is required; alternate Linux mount mappings need explicit handling by the host. |
| Capability/subagent policy | Decide where management and registered plugin tools are permitted, include them in the same schema/allowlist filtering as other tools, and do not bypass run capability restrictions. |
| UI state/lifecycle | Subscribe to `PluginManager.get(context).plugins`; connect refresh/list/get, enable/disable/surface toggles, errors/circuit state, storage size and uninstall. Source adapter is `ui/state/AgentPluginsStore`; it is deliberately not imported. |
| Install confirmation | Observe `PluginPendingInstallStore.pending`, show permission/tool/source details, and call `confirmPendingInstall(stagingId)` only from explicit user confirmation. Dismiss via queue API. `plugin_stage_install` stages only; without the card wiring its success message does not mean a card is visible. Source `PluginInstallConfirmCard`. |
| Import/connectors | UI selects ZIP input or generated `BuiltinConnectors`/custom connector files; call manager import APIs off the main thread. No template is installed by this port. Beware manager `refresh()` updates already-installed builtin versions; manager construction is not a read-only diagnostic. |
| Auth UI | Browser login/cookie connection and token entry must use `authStore` with manifest domains/fields, explicit user action and disconnect. No old credentials, cookies, registry or private app data are imported. Source `PluginDetailScreen`/connector screens. |
| Panel renderer/navigation | Wire panel routes to `loadPanelView` and action callbacks; honor surface state, node budgets and plugin-relative image paths. Map chart/task types described above. Source `PluginPanelScreen`, `PluginViewRenderer`, `AgentPluginsScreen`. |
| Message cards/actions | Render tool-provided plugin views and dispatch `executeMessageAction`; preserve plugin/message identity and handle errors/circuit breaking. No existing chat reducer/card/runtime code changed here. |
| Persistence/process ownership | Registry: `filesDir/plugins/registry.json`; packages: `filesDir/plugins`; KV files: `filesDir/plugins_storage`; staging: `cacheDir/plugin_staging`; secrets: SharedPreferences `eta_plugin_secrets`, Keystore alias `eta_plugin_credentials_v1` (UID scoped). Queue and singleton/locks are process-local. UI/runtime process synchronization must be assessed, not assumed. No Room migration needed. |
| Threading/cancellation | JS and host calls are synchronous; use worker threads for validation/network/execution. Session limits exist but host run cancellation/resource lifetime and process boundaries need unified integration tests. |
| Packaging/license | Package arm64 `libeta_quickjs.so` and MIT notice; expose notice in the host license UI later. No extra service/permission/Gradle dependency added by this port. Include pinned upstream QuickJS source plus local JNI/build recipe in source distributions if rebuilding. |
| Authoring help | Upstream `assets/builtin_skills/plugin-builder/SKILL.md` is outside this task's allowlist and intentionally not copied. Host may import/review it later; this is documentation, not a missing framework executor. |

## Dependencies and native limitations

Existing baseline provides Android Context/Keystore/WebView/JSON, Compose `Immutable`, AndroidX `Keep`, OkHttp, coroutines StateFlow, serialization, JUnit 4 and JVM org.json. The imported plugin framework has no direct Nimbus JOSE, Room, new Compose UI renderer, or external QuickJS Maven dependency. Nimbus differences elsewhere in Flat are not plugin prerequisites. Existing `AgentLogger`/`AndroidAgentLogger` and `TerminalRuntime.userWorkspacePath` are reused.

Current baseline versions inspected: OkHttp 5.5.1, serialization 1.13.0, coroutines 1.11.0, JUnit 4.13.2, JVM JSON 20260814. No version catalog changed. HTTP bridge tests use JDK `com.sun.net.httpserver.HttpServer` (jdk.httpserver module).

**Native blocker for 16 KiB devices:** the exact upstream prebuilt has `PT_LOAD p_align=0x1000` (4 KiB). Do not claim 16 KiB readiness. Its SHA-256 is `e6a4bcb2289c4bd48027ce791fc648f01bc5f74377d131f13a20db7bdfd1e291`. Rebuild using the pinned QuickJS sources and an Android arm64 compiler, then inspect ELF alignment and test loading on actual devices. The upstream Windows recipe targets API 34 while baseline minSdk is 33: API-33 native compatibility remains unverified. Choose the host-supported minimum API in the later unified rebuild; do not silently bump Gradle/minSdk. Source archives for unrelated proot/pty components are not replaced.

## Verification and next steps

Performed only static local diagnostics: upstream file inventory/content hashes, namespace/import adaptation checks (all project-local imports resolve to declarations), five JNI exports, ELF headers/alignment, baseline API inspection, shell syntax, and diff whitespace/scope. Whitespace check passes excluding the byte-identical upstream MIT notice, whose line 2 contains an inherited single space; that notice was deliberately preserved unchanged. Audit evidence: `scripts/native/quickjs/port-audit.json`; reproduce without loading plugins:

```sh
python3 scripts/native/quickjs/audit-plugin-port.py
sh -n scripts/native/build-quickjs-native.sh
git diff --check
```

No Gradle compilation, JUnit execution, native build/loading, connector HTTP requests, plugin installation/execution, credential import, APK installation or push was performed. Some broad source-object queries hit partial-clone missing-object fetch errors; the imported 22 Kotlin/test files and 3 upstream native/license artifacts are individually verified by the audit. No unrelated missing objects were fabricated or substituted.

After the main agent completes all framework imports: unify host wiring, then compile and run `./gradlew :app:testDebugUnitTest --tests 'io.github.mangi.eta.agent.plugin.*'` and assemble/install through the agreed pipeline. Existing six suites cover manifest/view parsing, connectors, archive, validation and host bridge; new snapshot/catalog suite does not load a manager. Add device tests for Keystore persistence/disconnect, builtin update, install/dismiss/uninstall, enabled/surface state, circuit breaking, cancellation, process synchronization, JNI limits and minified release callback retention. If toolchain/source prerequisites are missing, keep this framework unconnected and report the blocker; do not substitute a stale fusion build or disable framework features to claim success.
