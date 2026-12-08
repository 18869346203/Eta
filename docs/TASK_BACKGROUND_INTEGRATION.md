# Task list / 聊天背景独立移植接线说明

## 范围与来源

- 目标：`/workspace/eta-rebase-clean`，`integration/flat-4.2`。
- 来源：Flat `3b378f33`，直接读取该 Git 对象；未使用旧融合工程。
- 移植 `agent/tasklist` 全部三个文件及原快照测试，补充 catalog/executor 契约测试。
- 移植 `ChatBackgroundLayer`、`ChatBackgroundPresets`、`ChatBackgroundStorage`、`ChatBackgroundSettingsSection` 及背景配置测试（其中依赖 AppearanceSettings.chatBackground 的一项接线测试暂不搬入，其余 12 项保留，待统一接线补回）。
- 将 Flat `AppearanceSettings.kt` 中的三个背景类型原样拆到新增 `data/model/ChatBackgroundSettings.kt`，不覆盖当前 AppearanceSettings。
- 背景资源按三语提取到独立 `chat_background_strings.xml`，使用 `eta_chat_bg_*` / `eta_appearance_group_chat_background` 前缀以避免并行富文本资源重名，不改共享 strings.xml。
- 适配当前分支的 `agent.model.AgentToolSchema`、`agent.model.AgentModelClient` 包路径。移除 `rememberFlatChatPalette`，改用现有 MiuixTheme 的 surface/onSurface；不移植 FlatChatChrome、Flat 输入框或侧栏。
- **本提交仅提供独立实现，没有注册工具或启用聊天背景。** 不修改 AgentChatBody、InputBar、SettingsDataStore、AppearanceSettings、导航、现有工具目录及调度文件；下列工作由集成负责人在统一接线时处理。

## 1. Task list 工具接线

1. 在 `agent/model/AgentToolCatalog.kt` 的合适目录汇总位置调用 `AgentTaskListToolCatalog.appendTo(target)`，只注册一次。
2. 在现有 `AgentToolDirectory` / `LocalToolProfile` / 工具开关展示与筛选机制中加入 `update_task_list`。该工具只生成结构化进度，不需要 Root、GUI、网络或敏感数据权限；仍须遵循总工具开关与统一执行入口。
3. 在 `agent/tool/AgentLocalTools.kt` 的工具分派中增加：
   ```kotlin
   AgentTaskListToolCatalog.TOOL_NAME -> TaskListToolExecutor.execute(args)
   ```
   应返回原始 ToolResult，不能只取 content 再包装，否则 command 中的快照丢失。保留既有统一错误处理、取消与审计行为。
4. 当前 `AgentModelClient.ToolResult.command` 已存在，AgentLoop 将 `result.command` 传到工具完成事件；`agent/runtime/AgentRuntimeWire.kt` 已读写事件 command。不要盲搬 Flat 的 IPC 文件。联调确认持久会话、断线重连和历史回放均保留 command，不被显示用 shell 命令格式化器覆盖。
5. 提示词可说明三步及以上复杂任务先建立清单、关键阶段更新、结束时显式更新状态；每次是**完整替换快照**而非增量。支持 pending/in_progress/completed/failed，解析器兼容别名并最多保留 24 项。进度是模型报告，不是任务实际成功的证明。
6. UI 消费者尚未搬入：只对工具名 `update_task_list` 解码 `TaskListSnapshot.decode(command)`，需要时回退参数；使用当前会话当前运行的最新快照。新增进度展示应独立于 Flat 输入栏，结束后归档到工作过程，避免同一次更新重复出现多个卡片。切换会话、新任务、取消、失败和重连不能串用旧清单。不要把 JSON 当 shell 命令展示。
7. 若未接好消费者，可先不注册工具；不要向模型承诺客户端已有底部进度条。源码 catalog 的原始说明包含该预期，因此注册与消费者应一起验收。

## 2. 背景配置持久化接线（本次不改共享存储）

1. 由配置负责人在现有 AppearanceSettings 中新增：
   ```kotlin
   val chatBackground: ChatBackgroundSettings = ChatBackgroundSettings()
   ```
   使用本次独立类型，不能再复制同名枚举/数据类。
2. 在 SettingsDataStore 读取和更新链路中完整保存七个字段：type、presetId、customImagePath、blurDp、dimAlpha、surfaceStyle、cardAlpha。枚举用 persistedValue 与 fromPersistedValue；旧安装缺键时使用模型默认值（NONE、mist_blue、null、0、0.16、SOLID_CARD、0.92）。不要覆盖当前 uiStyle/interfaceScale 等字段。
3. 更新应以最新值作原子 transform，不能捕获陈旧 AppearanceSettings 后整对象覆盖。持久化入口拒绝 NaN/Infinity，限制 blurDp 0..24、dimAlpha 0..0.65、cardAlpha 0.55..0.96；旧损坏值恢复默认。未知 presetId 渲染时回退第一套。
4. 不在本次另建第二份后台配置源，避免将来 SettingsDataStore 与独立偏好文件相互覆盖。当前 ChatBackgroundStorage 只负责图片文件，不是设置 DataStore。

## 3. 设置页 / 图片接线

在既有外观页合适位置调用 `ChatBackgroundSettingsSection`，传入同一个持久状态：

```kotlin
ChatBackgroundSettingsSection(
    settings = background,
    hasCustomWallpaper = !background.customImagePath.isNullOrBlank(),
    onUpdate = { transform -> /* 原子更新 chatBackground */ },
    onPickCustomWallpaper = { /* 启动系统图片选择器 */ },
    onResetDefault = { /* 重置设置并清理自有壁纸 */ },
)
```

- `onPickCustomWallpaper` 使用系统 Photo Picker/GetContent 选 image/*；取消不改设置。协程调用 `ChatBackgroundStorage.importWallpaper(context, uri)`，成功才保存 CUSTOM_IMAGE 与返回路径，null 时保留配置并提示失败。文件已复制到应用私有目录，不依赖长久 URI 权限。
- 导入会采样到最长边不超过 1920px，并转为 JPEG（质量 88），透明度/动画不保留。Flat 原实现不处理 EXIF 方向；真机应覆盖旋转照片。
- **串行执行导入/重置**，禁并发调用。原存储实现导入成功即清除旧文件：配置提交失败时旧路径可能已失效，UI 要降级纯色并允许重新选择，不能宣称图片/设置跨文件原子事务。后续如需严格事务，可拆成导入→提交设置→清理旧文件三阶段。
- 重置先持久化默认配置，再调用 clearCustomWallpaper；避免清理失败仍把旧图片当成当前背景。清理范围仅本应用 filesDir/chat_backgrounds。
- 该 section 是独立组件，不提供新导航目的地；无需搬 Flat SettingsScreen 或侧栏。

## 4. 聊天背景渲染接线

1. 在聊天根 Box 的消息列表后方放 `ChatBackgroundLayer(settings, Modifier.matchParentSize())`，同一背景只渲染一次；注意现有不透明列表容器不要遮住它。不改输入框布局、不破坏焦点、手势与原主题切换。
2. NONE 应保持原聊天页外观；可由调用方仅在非 NONE 时绘制背景。组件的 NONE 分支用于设置预览/兜底。
3. 消息卡片按现有主题亮暗调用 `resolveChatMessageCardSurface` / `resolveChatMessageCardBorder`。surface 为 null 表示不要施加新底板，沿用原样式；不代表强制清除现有容器背景。有背景时避免不透明的大面积列表底板遮挡。
4. 渐变有五套浅/深色预设；自定义图在 IO 解码、缓存，缺图/损坏图降级底色。当前模糊只作用于自定义图片，不作用于渐变；设置组件沿用 Flat 行为，在背景开启时显示模糊滑块，集成方可按图片类型收窄其可见性。
5. 不引入 backdrop 实时采样、FlatChatChrome、Flat 输入侧栏；主题读当前 MiuixTheme，需在 COUI/Miuix 两种主界面下分别检查实际颜色与可读性。

## 5. 验证与替代路径

定向测试（在有效 Android SDK 环境中）：

```sh
cd /workspace/eta-rebase-clean
ANDROID_HOME=/path/to/android-sdk sh ./gradlew :app:testDebugUnitTest \
  --tests 'io.github.mangi.eta.agent.tasklist.*' \
  --tests 'io.github.mangi.eta.data.model.ChatBackgroundSettingsTest' \
  --console=plain
```

本机已实际运行同一测试命令（加 --offline），在配置阶段因 **SDK location not found** 失败；没有进入编译或 JUnit，不能据此声称测试通过。Gradle 9.7.1 / Java 25 可启动。替代路径：在配好项目所需 compileSdk 37 minor 2 的开发机/CI 执行以上测试与 assembleDebug；不要为了绕过环境问题修改共享构建配置，也不以静态检查冒充真机验收。

待统一接线后验收：
- 工具 schema 只出现一次；成功/非法参数；command 跨 IPC、保存回放、取消、完成、失败及多会话隔离。
- 默认值兼容旧安装；背景选择与重启持久化；五套预设、浅/深色、三种卡片模式、滑块边界。
- 相册取消、损坏文件、超大图、文件被删、旋转照片、存储失败、快速重复导入及重置。
- 中文简繁/英文资源，输入框焦点与键盘、长列表滚动、配置切换不闪黑。

本次不推送、不安装 APK；提交只包含该任务明确列出的新增文件，其他并行工作不纳入。

静态核验：三语各 18 个资源，组件引用完整；26 个测试用例已加入但未执行；包路径与 Flat palette 依赖检查通过。背景测试通过 raw GitHub 获取后，以 Git blob SHA-1 对照 3b378f33 验证，其他背景资源亦逐文件验证来源 blob。
