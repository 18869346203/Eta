package io.github.mangi.eta.ui.screens.mcp

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mangi.eta.R
import io.github.mangi.eta.agent.mcp.McpServerManager
import io.github.mangi.eta.agent.mcp.validateMcpEndpoint
import io.github.mangi.eta.data.model.AppearanceUiStyle
import io.github.mangi.eta.data.model.McpAuthorizationType
import io.github.mangi.eta.data.model.McpDiscoveryTruncation
import io.github.mangi.eta.data.model.McpProtocolMode
import io.github.mangi.eta.data.model.McpServerSetting
import io.github.mangi.eta.data.model.McpToolDefinition
import io.github.mangi.eta.data.repository.McpServerRepository
import io.github.mangi.eta.ui.app.LocalUiStyle
import io.github.mangi.eta.ui.components.EtaPreferenceGroupItem
import io.github.mangi.eta.ui.components.ListEmptyState
import io.github.mangi.eta.ui.components.MiuixDialogActions
import io.github.mangi.eta.ui.components.MiuixScaffoldPage
import io.github.mangi.eta.ui.components.MiuixSecureTextField
import io.github.mangi.eta.ui.components.MiuixTopBarActionButton
import io.github.mangi.eta.ui.components.StatusSuccess
import io.github.mangi.eta.ui.components.coui.CouiButton
import io.github.mangi.eta.ui.components.coui.CouiButtonRole
import io.github.mangi.eta.ui.components.coui.CouiConfirmDialog
import io.github.mangi.eta.ui.components.coui.CouiIcon
import io.github.mangi.eta.ui.components.coui.CouiLazyScaffoldPage
import io.github.mangi.eta.ui.components.coui.CouiPageBottomSpacer
import io.github.mangi.eta.ui.components.coui.CouiPageDefaults
import io.github.mangi.eta.ui.components.coui.CouiPreference
import io.github.mangi.eta.ui.components.coui.CouiPreferenceGroup
import io.github.mangi.eta.ui.components.coui.CouiScaffoldPage
import io.github.mangi.eta.ui.components.coui.CouiSectionTitle
import io.github.mangi.eta.ui.components.coui.CouiSwitchPreference
import io.github.mangi.eta.ui.components.coui.CouiText
import io.github.mangi.eta.ui.components.coui.CouiTextField
import io.github.mangi.eta.ui.components.coui.CouiTextKind
import io.github.mangi.eta.ui.components.coui.CouiTopAppBarIconButton
import io.github.mangi.eta.ui.components.currentGlassOverlayBackdrop
import io.github.mangi.eta.ui.components.glassOverlayTextFieldColors
import io.github.mangi.eta.ui.markdown.MarkdownTone
import io.github.mangi.eta.ui.markdown.StaticMarkdown
import io.github.mangi.eta.ui.navigation.AppRoute
import io.github.mangi.eta.ui.screens.tools.GroupBatchTogglePill
import io.github.suqi8.coui.kmp.basic.Switch as CouiSwitch
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.theme.COUITheme as CouiTheme
import io.github.suqi8.coui.kmp.utils.CouiHapticEffect
import io.github.suqi8.coui.kmp.utils.rememberCouiHaptic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.Add
import top.yukonga.miuix.kmp.icon.glass.Refresh
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun McpServersScreen(
    onNavigate: (AppRoute) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val servers by McpServerRepository.serversFlow().collectAsState(initial = emptyList())
    var showAdd by remember { mutableStateOf(false) }
    val nameState = remember { TextFieldState() }
    val urlState = remember { TextFieldState() }
    val tokenState = remember { TextFieldState() }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val totalTools = servers.sumOf { it.tools.size }
    val totalEnabledTools = servers.sumOf { server ->
        server.tools.count { it.name in server.enabledToolNames }
    }
    val allServersToolsEnabled = totalTools > 0 && totalEnabledTools == totalTools
    val onToggleAllServersTools: () -> Unit = {
        val target = !allServersToolsEnabled
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    McpServerRepository.setAllServersToolsEnabled(target)
                }
            }.onFailure { failure ->
                Toast.makeText(
                    context,
                    failure.message ?: resources.getString(R.string.settings_write_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val onConfirmAdd: () -> Unit = {
        val normalizedName = nameState.text.toString().trim()
        val normalizedUrl = urlState.text.toString().trim()
        val token = tokenState.text.toString()
        error = when {
            normalizedName.isBlank() -> resources.getString(R.string.mcp_name_required)
            else -> runCatching { validateMcpEndpoint(normalizedUrl) }
                .exceptionOrNull()?.message
        }
        if (error == null) {
            scope.launch {
                working = true
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val draft = McpServerSetting(
                            id = "",
                            name = normalizedName,
                            url = normalizedUrl,
                            protocolMode = McpProtocolMode.AUTO,
                            authorizationType = if (token.isBlank()) {
                                McpAuthorizationType.NONE
                            } else {
                                McpAuthorizationType.BEARER
                            },
                        )
                        val discovered = McpServerManager.discover(draft, token)
                        McpServerRepository.add(discovered, token)
                    }
                }
                working = false
                result.onSuccess {
                    showAdd = false
                    nameState.clearText()
                    urlState.clearText()
                    tokenState.clearText()
                    error = null
                    val messageRes = if (it.toolsTruncationReason != null) {
                        R.string.mcp_server_added_truncated
                    } else {
                        R.string.mcp_server_added
                    }
                    Toast.makeText(
                        context,
                        resources.getString(messageRes, it.tools.size),
                        Toast.LENGTH_SHORT,
                    ).show()
                }.onFailure {
                    error = it.message ?: resources.getString(R.string.mcp_connection_failed)
                }
            }
        }
    }

    var testingServers by remember { mutableStateOf(false) }
    val serverTestStates = remember { mutableStateMapOf<String, McpTestState>() }
    val onTestServers: () -> Unit = {
        if (!testingServers && servers.isNotEmpty()) {
            scope.launch {
                testingServers = true
                serverTestStates.clear()
                val snapshot = servers
                snapshot.forEach { serverTestStates[it.id] = McpTestState.Testing }
                // 并发探测：每个服务各自 async，互不拖累；单个服务 20 秒兜底。
                val results = coroutineScope {
                    snapshot.map { server ->
                        async(Dispatchers.IO) {
                            val outcome = runCatching {
                                withTimeout(20_000L) {
                                    // refresh = discover(initialize + tools/list) + 写库：
                                    // 连得通就顺手把工具列表刷新，行里的 x/y 也跟着更新
                                    McpServerManager.refresh(server.id)
                                }
                            }
                            server.id to outcome.fold(
                                onSuccess = { McpTestState.Connected },
                                onFailure = { failure ->
                                    McpTestState.Failed(
                                        failure.message?.take(120) ?: failure.javaClass.simpleName,
                                    )
                                },
                            )
                        }
                    }.awaitAll()
                }
                results.forEach { (id, state) -> serverTestStates[id] = state }
                testingServers = false
                val connected = results.count { it.second == McpTestState.Connected }
                Toast.makeText(
                    context,
                    resources.getString(R.string.mcp_test_summary, connected, snapshot.size),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val onTestServer: (String) -> Unit = { serverId ->
        val state = serverTestStates[serverId]
        if (!testingServers && state != McpTestState.Testing) {
            scope.launch {
                serverTestStates[serverId] = McpTestState.Testing
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        withTimeout(20_000L) { McpServerManager.refresh(serverId) }
                    }
                }
                serverTestStates[serverId] = outcome.fold(
                    onSuccess = { McpTestState.Connected },
                    onFailure = { failure ->
                        McpTestState.Failed(failure.message?.take(120) ?: failure.javaClass.simpleName)
                    },
                )
            }
        }
    }

    when (LocalUiStyle.current) {
        AppearanceUiStyle.COUI -> {
            CouiScaffoldPage(
                title = stringResource(R.string.route_mcp_servers),
                onBack = onBack,
                actions = {
                    CouiTopAppBarIconButton(
                        icon = COUIIcons.Add,
                        contentDescription = stringResource(R.string.mcp_add_server),
                        onClick = { showAdd = true },
                    )
                },
                overlay = {
                    CouiConfirmDialog(
                        visible = showAdd,
                        title = stringResource(R.string.mcp_add_server),
                        message = null,
                        confirmText = if (working) stringResource(R.string.mcp_connecting) else stringResource(R.string.mcp_add_server),
                        confirmEnabled = !working,
                        cancelEnabled = !working,
                        onConfirm = onConfirmAdd,
                        onDismissRequest = { if (!working) showAdd = false },
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CouiTextField(
                                state = nameState,
                                label = stringResource(R.string.mcp_server_name),
                                singleLine = true,
                                enabled = !working,
                            )
                            CouiTextField(
                                state = urlState,
                                label = stringResource(R.string.mcp_server_url),
                                singleLine = true,
                                enabled = !working,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            )
                            CouiTextField(
                                state = tokenState,
                                label = stringResource(R.string.mcp_bearer_optional),
                                singleLine = true,
                                enabled = !working,
                                secretVisible = false,
                            )
                            error?.let {
                                Text(
                                    text = it,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                },
            ) {
                CouiPreferenceGroup(
                    title = stringResource(R.string.mcp_configured_servers, servers.size),
                    headerActions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            McpTestAllPill(
                                testing = testingServers,
                                enabled = servers.isNotEmpty(),
                                onClick = onTestServers,
                            )
                            if (totalTools > 0) {
                                GroupBatchTogglePill(
                                    allEnabled = allServersToolsEnabled,
                                    onToggleAll = onToggleAllServersTools,
                                )
                            }
                        }
                    },
                ) {
                    if (servers.isEmpty()) {
                        item {
                            ListEmptyState(
                                title = stringResource(R.string.mcp_empty_title),
                                summary = stringResource(R.string.mcp_empty_summary),
                                icon = Icons.Rounded.Hub,
                                action = {
                                    CouiButton(
                                        text = stringResource(R.string.mcp_add_server),
                                        role = CouiButtonRole.Primary,
                                        onClick = { showAdd = true },
                                    )
                                },
                            )
                        }
                    } else {
                        servers.forEach { server ->
                            val summaryRes = if (server.toolsTruncationReason != null) {
                                R.string.mcp_server_row_summary_truncated
                            } else {
                                R.string.mcp_server_row_summary
                            }
                            item(key = server.id) {
                                val baseSummary = stringResource(
                                    summaryRes,
                                    server.activeTools.size,
                                    server.tools.size,
                                )
                                val testState = serverTestStates[server.id]
                                CouiPreference(
                                    title = server.name,
                                    summary = mcpServerSummary(baseSummary, testState),
                                    summaryColor = when (testState) {
                                        is McpTestState.Connected -> StatusSuccess
                                        is McpTestState.Failed -> McpWarningYellow
                                        else -> Color.Unspecified
                                    },
                                    onClick = { onNavigate(AppRoute.McpServerDetail(server.id)) },
                                    trailing = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            McpStatusDot(testState)
                                            McpRowTestButton(
                                                testing = testState == McpTestState.Testing,
                                                enabled = !testingServers && testState != McpTestState.Testing,
                                                onClick = { onTestServer(server.id) },
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                CouiPageBottomSpacer()
            }
        }

        AppearanceUiStyle.MIUIX -> {
            MiuixScaffoldPage(
                title = stringResource(R.string.route_mcp_servers),
                onBack = onBack,
                actions = {
                    MiuixTopBarActionButton(
                        icon = MiuixIcons.Glass.Add,
                        contentDescription = stringResource(R.string.mcp_add_server),
                        onClick = { showAdd = true },
                    )
                },
                overlay = {
                    GlassDialog(
                        show = showAdd,
                        backdrop = currentGlassOverlayBackdrop(),
                        title = stringResource(R.string.mcp_add_server),
                        onDismissRequest = { if (!working) showAdd = false },
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                GlassTextField(
                                    state = nameState,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    label = stringResource(R.string.mcp_server_name),
                                    enabled = !working,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                GlassTextField(
                                    state = urlState,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    label = stringResource(R.string.mcp_server_url),
                                    enabled = !working,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                MiuixSecureTextField(
                                    state = tokenState,
                                    label = stringResource(R.string.mcp_bearer_optional),
                                    colors = glassOverlayTextFieldColors(),
                                    enabled = !working,
                                    visible = false,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                error?.let {
                                    Text(
                                        text = it,
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.error,
                                    )
                                }
                            }
                            MiuixDialogActions(
                                modifier = Modifier.padding(top = 16.dp),
                                confirmText = if (working) {
                                    stringResource(R.string.mcp_connecting)
                                } else {
                                    stringResource(R.string.mcp_add_server)
                                },
                                confirmEnabled = !working,
                                onCancel = { showAdd = false },
                                onConfirm = onConfirmAdd,
                            )
                        }
                    }
                },
            ) {
                item(key = "servers") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            SmallTitle(stringResource(R.string.mcp_configured_servers, servers.size))
                        }
                        McpTestAllPill(
                            testing = testingServers,
                            enabled = servers.isNotEmpty(),
                            onClick = onTestServers,
                        )
                        if (totalTools > 0) {
                            GroupBatchTogglePill(
                                allEnabled = allServersToolsEnabled,
                                onToggleAll = onToggleAllServersTools,
                            )
                        }
                    }
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        if (servers.isEmpty()) {
                            ListEmptyState(
                                title = stringResource(R.string.mcp_empty_title),
                                summary = stringResource(R.string.mcp_empty_summary),
                                icon = Icons.Rounded.Hub,
                                action = {
                                    TextButton(
                                        text = stringResource(R.string.mcp_add_server),
                                        onClick = { showAdd = true },
                                    )
                                },
                            )
                        } else {
                            servers.forEach { server ->
                                val summaryRes = if (server.toolsTruncationReason != null) {
                                    R.string.mcp_server_row_summary_truncated
                                } else {
                                    R.string.mcp_server_row_summary
                                }
                                ArrowPreference(
                                    title = server.name,
                                    summary = mcpServerSummary(
                                        stringResource(
                                            summaryRes,
                                            server.activeTools.size,
                                            server.tools.size,
                                        ),
                                        serverTestStates[server.id],
                                    ),
                                    onClick = { onNavigate(AppRoute.McpServerDetail(server.id)) },
                                    endActions = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            McpStatusDot(serverTestStates[server.id])
                                            McpRowTestButton(
                                                testing = serverTestStates[server.id] == McpTestState.Testing,
                                                enabled = !testingServers &&
                                                    serverTestStates[server.id] != McpTestState.Testing,
                                                onClick = { onTestServer(server.id) },
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun McpServerDetailScreen(
    serverId: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val servers by McpServerRepository.serversFlow().collectAsState(initial = emptyList())
    val server = servers.firstOrNull { it.id == serverId }
    var working by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showToken by remember { mutableStateOf(false) }
    val tokenState = remember { TextFieldState() }

    var optimisticServerEnabled by remember(server?.id, server?.enabled) {
        mutableStateOf(server?.enabled ?: true)
    }
    var optimisticEnabledTools by remember(server?.id, server?.enabledToolNames) {
        mutableStateOf(server?.enabledToolNames.orEmpty())
    }

    val onToggleServerEnabled: (Boolean) -> Unit = { enabled ->
        val current = server
        if (current != null) {
            val previous = optimisticServerEnabled
            optimisticServerEnabled = enabled
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        McpServerRepository.update(current.copy(enabled = enabled))
                    }
                }.onFailure { failure ->
                    optimisticServerEnabled = previous
                    Toast.makeText(
                        context,
                        failure.message ?: resources.getString(R.string.settings_write_failed),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    val onToggleTool: (McpToolDefinition, Boolean) -> Unit = { tool, enabled ->
        val previous = optimisticEnabledTools
        optimisticEnabledTools = previous.toMutableSet().apply {
            if (enabled) add(tool.name) else remove(tool.name)
        }
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    McpServerRepository.setToolEnabled(serverId, tool.name, enabled)
                }
            }.onFailure { failure ->
                optimisticEnabledTools = previous
                Toast.makeText(
                    context,
                    failure.message ?: resources.getString(R.string.settings_write_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val onToggleAllTools: (Boolean) -> Unit = { enabled ->
        val current = server
        if (current != null) {
            val previous = optimisticEnabledTools
            optimisticEnabledTools = if (enabled) {
                current.tools.mapTo(linkedSetOf()) { it.name }
            } else {
                emptySet()
            }
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        McpServerRepository.setAllToolsEnabled(serverId, enabled)
                    }
                }.onFailure { failure ->
                    optimisticEnabledTools = previous
                    Toast.makeText(
                        context,
                        failure.message ?: resources.getString(R.string.settings_write_failed),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    val onRefresh: () -> Unit = {
        scope.launch {
            working = true
            val result = withContext(Dispatchers.IO) {
                runCatching { McpServerManager.refresh(serverId) }
            }
            working = false
            Toast.makeText(
                context,
                result.fold(
                    onSuccess = {
                        val messageRes = if (it.toolsTruncationReason != null) {
                            R.string.mcp_refreshed_truncated
                        } else {
                            R.string.mcp_refreshed
                        }
                        resources.getString(messageRes, it.tools.size)
                    },
                    onFailure = { it.message ?: resources.getString(R.string.mcp_refresh_failed) },
                ),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val saveToken: () -> Unit = {
        server?.let { current ->
            val token = tokenState.text.toString()
            scope.launch(Dispatchers.IO) {
                McpServerRepository.update(
                    current.copy(
                        authorizationType = if (token.isBlank()) {
                            McpAuthorizationType.NONE
                        } else {
                            McpAuthorizationType.BEARER
                        },
                    ),
                    bearerToken = token,
                )
            }
            tokenState.clearText()
            showToken = false
        }
    }

    when (LocalUiStyle.current) {
        AppearanceUiStyle.COUI -> {

            CouiLazyScaffoldPage(
                title = server?.name ?: stringResource(R.string.route_mcp_server_detail),
                onBack = onBack,
                actions = {
                    CouiTopAppBarIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.mcp_refresh_tools),
                        enabled = server != null && !working,
                        onClick = onRefresh,
                    )
                },
                overlay = {
                    CouiConfirmDialog(
                        visible = showToken,
                        title = stringResource(R.string.mcp_update_token),
                        message = stringResource(R.string.mcp_update_token_summary),
                        confirmText = stringResource(R.string.action_save),
                        onConfirm = saveToken,
                        onDismissRequest = { showToken = false },
                    ) {
                        val focusRequester = remember { FocusRequester() }
                        val window = LocalWindowInfo.current
                        val keyboard = LocalSoftwareKeyboardController.current
                        LaunchedEffect(showToken, window) {
                            if (showToken) {
                                snapshotFlow { window.isWindowFocused }.first { it }
                                if (focusRequester.requestFocus()) keyboard?.show()
                            }
                        }
                        CouiTextField(
                            state = tokenState,
                            inputModifier = Modifier.focusRequester(focusRequester),
                            enabled = showToken,
                            label = stringResource(R.string.mcp_bearer_token),
                            secretVisible = false,
                        )
                    }

                    CouiConfirmDialog(
                        visible = showDelete,
                        title = stringResource(R.string.mcp_delete_server),
                        message = stringResource(R.string.mcp_delete_confirm, server?.name.orEmpty()),
                        confirmText = stringResource(R.string.ui_delete_3755f5),
                        destructive = true,
                        onConfirm = {
                            scope.launch {
                                withContext(Dispatchers.IO) { McpServerRepository.delete(serverId) }
                                onBack()
                            }
                        },
                        onDismissRequest = { showDelete = false },
                    )
                },
            ) {
                if (server == null) {
                    item(key = "missing") {
                        ListEmptyState(title = stringResource(R.string.mcp_server_missing))
                    }
                    return@CouiLazyScaffoldPage
                }
                item(key = "server-settings") {
                    CouiPreferenceGroup(title = stringResource(R.string.mcp_server_settings)) {
                        item {
                            CouiSwitchPreference(
                                title = stringResource(R.string.mcp_enable_server),
                                summary = server.url,
                                checked = optimisticServerEnabled,
                                onCheckedChange = onToggleServerEnabled,
                            )
                        }
                        item {
                            CouiPreference(
                                title = stringResource(R.string.mcp_update_token),
                                summary = stringResource(
                                    if (server.authorizationType == McpAuthorizationType.BEARER) {
                                        R.string.mcp_token_configured
                                    } else {
                                        R.string.mcp_no_authentication
                                    },
                                ),
                                onClick = { showToken = true },
                            )
                        }
                    }
                }

                val enabledCount = server.tools.count { it.name in optimisticEnabledTools }
                val allEnabled = server.tools.isNotEmpty() && enabledCount == server.tools.size
                item(key = "tools-header") {
                    CouiSectionTitle(
                        text = stringResource(
                            R.string.ui_misc_mcp_tools_enabled_header,
                            stringResource(R.string.mcp_tools_count, server.tools.size),
                            enabledCount,
                        ),
                        trailing = {
                            if (server.tools.isNotEmpty()) {
                                GroupBatchTogglePill(
                                    allEnabled = allEnabled,
                                    onToggleAll = { onToggleAllTools(!allEnabled) },
                                )
                            }
                        },
                    )
                }

                server.toolsTruncationReason?.let { reason ->
                    item(key = "tools-truncated") {
                        CouiPreferenceGroup {
                            item {
                                CouiPreference(
                                    title = stringResource(R.string.mcp_tools_truncated_title, server.tools.size),
                                    summary = stringResource(reason.summaryRes()),
                                    titleColor = CouiTheme.colorScheme.error,
                                    showChevron = false,
                                )
                            }
                        }
                    }
                }

                if (server.tools.isEmpty()) {
                    item(key = "tools-empty") {
                        CouiPreferenceGroup {
                            item {
                                ListEmptyState(
                                    title = stringResource(R.string.mcp_no_tools),
                                    summary = stringResource(R.string.mcp_refresh_tools_hint),
                                    icon = Icons.Rounded.Refresh,
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = server.tools,
                        key = { _, tool -> "mcp-tool-${tool.name}" },
                    ) { index, tool ->
                        EtaPreferenceGroupItem(
                            isFirst = index == 0,
                            isLast = index == server.tools.lastIndex,
                        ) {
                            McpToolSwitchRow(
                                tool = tool,
                                checked = tool.name in optimisticEnabledTools,
                                onCheckedChange = { enabled -> onToggleTool(tool, enabled) },
                            )
                        }
                    }
                }

                item(key = "delete-server") {
                    CouiPreferenceGroup {
                        item {
                            CouiPreference(
                                title = stringResource(R.string.mcp_delete_server),
                                titleColor = CouiTheme.colorScheme.error,
                                summary = stringResource(R.string.mcp_delete_server_summary),
                                showChevron = false,
                                onClick = { showDelete = true },
                            )
                        }
                    }
                }
            }
        }

        AppearanceUiStyle.MIUIX -> {
            MiuixScaffoldPage(
                title = server?.name ?: stringResource(R.string.route_mcp_server_detail),
                onBack = onBack,
                actions = {
                    MiuixTopBarActionButton(
                        icon = MiuixIcons.Glass.Refresh,
                        contentDescription = stringResource(R.string.mcp_refresh_tools),
                        enabled = server != null && !working,
                        onClick = onRefresh,
                    )
                },
                overlay = {
                    val overlayBackdrop = currentGlassOverlayBackdrop()
                    GlassDialog(
                        show = showToken,
                        backdrop = overlayBackdrop,
                        title = stringResource(R.string.mcp_update_token),
                        summary = stringResource(R.string.mcp_update_token_summary),
                        onDismissRequest = { showToken = false },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            MiuixSecureTextField(
                                state = tokenState,
                                label = stringResource(R.string.mcp_bearer_token),
                                colors = glassOverlayTextFieldColors(),
                                visible = false,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            MiuixDialogActions(
                                confirmText = stringResource(R.string.action_save),
                                onCancel = { showToken = false },
                                onConfirm = saveToken,
                            )
                        }
                    }

                    GlassDialog(
                        show = showDelete,
                        backdrop = overlayBackdrop,
                        title = stringResource(R.string.mcp_delete_server),
                        summary = stringResource(R.string.mcp_delete_confirm, server?.name.orEmpty()),
                        onDismissRequest = { showDelete = false },
                    ) {
                        MiuixDialogActions(
                            confirmText = stringResource(R.string.ui_delete_3755f5),
                            destructive = true,
                            onCancel = { showDelete = false },
                            onConfirm = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { McpServerRepository.delete(serverId) }
                                    onBack()
                                }
                            },
                        )
                    }
                },
            ) {
                if (server == null) {
                    item(key = "missing") {
                        ListEmptyState(title = stringResource(R.string.mcp_server_missing))
                    }
                    return@MiuixScaffoldPage
                }
                item(key = "server") {
                    SmallTitle(stringResource(R.string.mcp_server_settings))
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        SwitchPreference(
                            title = stringResource(R.string.mcp_enable_server),
                            summary = server.url,
                            checked = optimisticServerEnabled,
                            onCheckedChange = onToggleServerEnabled,
                        )
                        ArrowPreference(
                            title = stringResource(R.string.mcp_update_token),
                            summary = stringResource(
                                if (server.authorizationType == McpAuthorizationType.BEARER) {
                                    R.string.mcp_token_configured
                                } else {
                                    R.string.mcp_no_authentication
                                },
                            ),
                            onClick = { showToken = true },
                        )
                    }
                }

                val enabledCount = server.tools.count { it.name in optimisticEnabledTools }
                val allEnabled = server.tools.isNotEmpty() && enabledCount == server.tools.size
                item(key = "tools-header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            SmallTitle(
                                stringResource(
                                    R.string.ui_misc_mcp_tools_enabled_header,
                                    stringResource(R.string.mcp_tools_count, server.tools.size),
                                    enabledCount,
                                ),
                            )
                        }
                        if (server.tools.isNotEmpty()) {
                            GroupBatchTogglePill(
                                allEnabled = allEnabled,
                                onToggleAll = { onToggleAllTools(!allEnabled) },
                            )
                        }
                    }
                }

                server.toolsTruncationReason?.let { reason ->
                    item(key = "tools-truncated") {
                        Card(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                        ) {
                            BasicComponent(
                                title = stringResource(R.string.mcp_tools_truncated_title, server.tools.size),
                                titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                                summary = stringResource(reason.summaryRes()),
                            )
                        }
                    }
                }

                if (server.tools.isEmpty()) {
                    item(key = "tools-empty") {
                        Card(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                        ) {
                            ListEmptyState(
                                title = stringResource(R.string.mcp_no_tools),
                                summary = stringResource(R.string.mcp_refresh_tools_hint),
                                icon = Icons.Rounded.Refresh,
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = server.tools,
                        key = { _, tool -> "mcp-tool-${tool.name}" },
                    ) { index, tool ->
                        EtaPreferenceGroupItem(
                            isFirst = index == 0,
                            isLast = index == server.tools.lastIndex,
                        ) {
                            McpToolSwitchRow(
                                tool = tool,
                                checked = tool.name in optimisticEnabledTools,
                                onCheckedChange = { enabled -> onToggleTool(tool, enabled) },
                            )
                        }
                    }
                }

                item(key = "delete") {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(top = 4.dp, bottom = 12.dp),
                    ) {
                        BasicComponent(
                            title = stringResource(R.string.mcp_delete_server),
                            titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                            summary = stringResource(R.string.mcp_delete_server_summary),
                            onClick = { showDelete = true },
                        )
                    }
                }
            }
        }
    }
}

/**
 * MCP 单个工具行：
 * - 顶行左侧展示工具名称，右侧固定放置开关（展开长说明时开关仍保持在顶行右侧，绝不被长文挤到底部）；
 * - 说明默认折叠为 1～2 行紧凑摘要，长说明提供「展开 / 收起」并按 Markdown 排版展示全文。
 */
@Composable
private fun McpToolSwitchRow(
    tool: McpToolDefinition,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayTitle = tool.title.ifBlank { tool.name }
    val showRawName = tool.title.isNotBlank() && tool.title != tool.name
    val fallbackSummary = if (tool.readOnlyHint == true) {
        stringResource(R.string.mcp_read_only_tool)
    } else {
        stringResource(R.string.mcp_may_modify_data)
    }
    val rawDescription = tool.description.trim()
    val collapsedPreview = remember(rawDescription, fallbackSummary) {
        if (rawDescription.isBlank()) fallbackSummary else collapseDescriptionPreview(rawDescription)
    }
    val isinherentlyMultiLine = remember(rawDescription) {
        rawDescription.count { it == '\n' } >= 2 || rawDescription.length > 90
    }
    var hasVisualOverflow by remember(collapsedPreview) { mutableStateOf(false) }
    var expanded by rememberSaveable(tool.name) { mutableStateOf(false) }
    val canExpand = rawDescription.isNotBlank() && (isinherentlyMultiLine || hasVisualOverflow || expanded)

    when (LocalUiStyle.current) {
        AppearanceUiStyle.COUI -> {
            val colors = CouiPageDefaults.themeColors()
            val couiHaptic = rememberCouiHaptic()
            val headerInteraction = remember { MutableInteractionSource() }
            var optimisticChecked by remember(checked) { mutableStateOf(checked) }
            val commitToggle: (Boolean) -> Unit = { target ->
                optimisticChecked = target
                onCheckedChange(target)
            }

            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .padding(horizontal = CouiPageDefaults.rowPadding, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .toggleable(
                            value = optimisticChecked,
                            interactionSource = headerInteraction,
                            indication = null,
                            enabled = true,
                            role = Role.Switch,
                            onValueChange = { target ->
                                couiHaptic(CouiHapticEffect.Switch)
                                commitToggle(target)
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        CouiText(
                            text = displayTitle,
                            kind = CouiTextKind.ItemTitle,
                            color = colors.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (showRawName) {
                            CouiText(
                                text = tool.name,
                                kind = CouiTextKind.GroupFooter,
                                color = colors.summary.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    CouiSwitch(
                        checked = optimisticChecked,
                        onCheckedChange = commitToggle,
                        enabled = true,
                    )
                }

                Spacer(Modifier.height(4.dp))

                if (!expanded) {
                    Text(
                        text = collapsedPreview,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.summary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { result ->
                            if (result.hasVisualOverflow != hasVisualOverflow) {
                                hasVisualOverflow = result.hasVisualOverflow
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (canExpand) {
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { expanded = true }
                                } else {
                                    Modifier
                                },
                            ),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.title.copy(alpha = 0.04f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        StaticMarkdown(
                            content = rawDescription,
                            tone = MarkdownTone.Thinking,
                        )
                    }
                }

                if (canExpand) {
                    Row(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(role = Role.Button) { expanded = !expanded }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        CouiText(
                            text = stringResource(
                                if (expanded) R.string.ui_misc_collapse_description else R.string.ui_misc_expand_description,
                            ),
                            kind = CouiTextKind.GroupFooter,
                            color = colors.accent,
                        )
                        CouiIcon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = colors.accent,
                        )
                    }
                }
            }
        }

        AppearanceUiStyle.MIUIX -> {
            val headerInteraction = remember { MutableInteractionSource() }
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .padding(horizontal = 16.dp, vertical = 13.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = checked,
                            interactionSource = headerInteraction,
                            indication = null,
                            enabled = true,
                            role = Role.Switch,
                            onValueChange = onCheckedChange,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayTitle,
                            fontSize = MiuixTheme.textStyles.headline1.fontSize,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (showRawName) {
                            Text(
                                text = tool.name,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = checked,
                        onCheckedChange = onCheckedChange,
                    )
                }

                Spacer(Modifier.height(4.dp))

                if (!expanded) {
                    Text(
                        text = collapsedPreview,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { result ->
                            if (result.hasVisualOverflow != hasVisualOverflow) {
                                hasVisualOverflow = result.hasVisualOverflow
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (canExpand) {
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { expanded = true }
                                } else {
                                    Modifier
                                },
                            ),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        StaticMarkdown(
                            content = rawDescription,
                            tone = MarkdownTone.Thinking,
                        )
                    }
                }

                if (canExpand) {
                    Row(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(role = Role.Button) { expanded = !expanded }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (expanded) R.string.ui_misc_collapse_description else R.string.ui_misc_expand_description,
                            ),
                            style = MiuixTheme.textStyles.footnote1.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MiuixTheme.colorScheme.primary,
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 将可能带大量换行、标题井号与列表前缀的 MCP 工具原始说明收敛为紧凑的折叠态预览文本。
 */
internal fun collapseDescriptionPreview(raw: String): String =
    raw.lineSequence()
        .map { line ->
            line.trim()
                .removePrefix("### ")
                .removePrefix("## ")
                .removePrefix("# ")
                .removePrefix("- ")
                .removePrefix("* ")
                .trim()
        }
        .filter { it.isNotEmpty() }
        .joinToString(" · ")

private fun McpDiscoveryTruncation.summaryRes(): Int = when (this) {
    McpDiscoveryTruncation.TOOL_LIMIT -> R.string.mcp_tools_truncated_tool_limit
    McpDiscoveryTruncation.PAGE_LIMIT -> R.string.mcp_tools_truncated_page_limit
    McpDiscoveryTruncation.SIZE_LIMIT -> R.string.mcp_tools_truncated_size_limit
    McpDiscoveryTruncation.CURSOR_LOOP -> R.string.mcp_tools_truncated_cursor_loop
}

/** MCP 连通测试的单个结果。 */
private sealed interface McpTestState {
    data object Testing : McpTestState
    data object Connected : McpTestState
    data class Failed(val reason: String?) : McpTestState
}

/**
 * 列表上方的「测试连通」入口。
 *
 * 点一次逐个探测：每个服务走一遍 `McpServerManager.discover`（initialize + tools/list），
 * 结果写回 [serverTestStates]，行摘要末尾就会带上「已连通 / 未连通」。
 * 用自绘文字胶囊而不是 TextButton，两个主题下都能直接控制颜色与禁用态。
 */
@Composable
private fun McpTestAllPill(
    testing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(if (testing) R.string.mcp_testing else R.string.mcp_test_connection)
    val isCoui = LocalUiStyle.current == AppearanceUiStyle.COUI
    val active = enabled && !testing
    val tint = when {
        !active -> MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.5f)
        isCoui -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.primary
    }
    Text(
        text = label,
        style = MiuixTheme.textStyles.footnote2,
        color = tint,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = active, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

/** 行摘要末尾追加连通状态；没测过就保持原样。 */
@Composable
private fun mcpServerSummary(base: String, state: McpTestState?): String = when (state) {
    null -> base
    McpTestState.Testing -> base + " · " + stringResource(R.string.mcp_testing)
    McpTestState.Connected -> base + " · " + stringResource(R.string.mcp_test_connected)
    is McpTestState.Failed -> {
        val detail = state.reason?.takeIf { it.isNotBlank() }
        base + " · " + if (detail != null) {
            stringResource(R.string.mcp_test_failed_reason, detail)
        } else {
            stringResource(R.string.mcp_test_failed)
        }
    }
}

/** 单条服务的「测试」按钮：只探测这一条，测的时候自己变「测试中…」并禁用。 */
@Composable
private fun McpRowTestButton(
    testing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(if (testing) R.string.mcp_testing else R.string.mcp_test_this_server)
    Text(
        text = label,
        style = MiuixTheme.textStyles.footnote2,
        color = if (enabled) {
            MiuixTheme.colorScheme.primary
        } else {
            MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.5f)
        },
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** 未连通用警示黄，不用红：MCP 服务连不上多半是服务没起，不是错误。 */
private val McpWarningYellow = Color(0xFFF5A623)
private val McpConnectedGreen = Color(0xFF34A853)

/**
 * 行尾状态圆点：绿=已连通，黄=未连通，灰=测试中，没测过不画。
 *
 * 只反映本次进入页面后测过的结果，不做「配置里工具数为 0 就染黄」这类推断，
 * 免得把「没测过」和「连不上」混成一种观感。
 */
@Composable
private fun McpStatusDot(state: McpTestState?) {
    val color = when (state) {
        McpTestState.Connected -> McpConnectedGreen
        is McpTestState.Failed -> McpWarningYellow
        McpTestState.Testing -> MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.4f)
        null -> return
    }
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color),
    )
}
