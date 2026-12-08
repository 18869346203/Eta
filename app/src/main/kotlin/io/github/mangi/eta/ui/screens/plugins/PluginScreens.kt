package io.github.mangi.eta.ui.screens.plugins

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.agent.plugin.model.PluginSurface
import io.github.mangi.eta.agent.plugin.runtime.PluginManager
import io.github.mangi.eta.agent.plugin.runtime.PluginPendingInstallStore
import io.github.mangi.eta.ui.components.MiuixScaffoldPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text

@Composable
internal fun PluginListScreen(context: Context, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val manager = remember(context) { PluginManager.get(context) }
    val plugins by manager.plugins.collectAsState()
    val pending by PluginPendingInstallStore.pending.collectAsState()
    val scope = rememberCoroutineScope()
    MiuixScaffoldPage(title = "插件", onBack = onBack) {
        pending.forEach { item ->
            item(key = "pending-${item.stagingId}") {
                Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("待确认安装：${item.manifest.name} ${item.manifest.version}")
                        Text("来源：${item.sourceLabel}")
                        Text("权限：${item.manifest.permissions.joinToString { it.label }.ifBlank { "无" }}")
                        Text("工具：${item.registeredTools.joinToString { it.name }.ifBlank { "无" }}")
                        BasicComponent(
                            title = "确认安装",
                            summary = "确认后插件仍为停用状态",
                            onClick = { scope.launch(Dispatchers.IO) { runCatching { manager.confirmPendingInstall(item.stagingId) } } },
                        )
                        BasicComponent(title = "取消安装", onClick = { PluginPendingInstallStore.dismiss(item.stagingId) })
                    }
                }
            }
        }
        if (plugins.isEmpty()) item { Text("尚未安装插件", Modifier.padding(20.dp)) }
        plugins.forEach { plugin ->
            item(key = plugin.manifest.id) {
                BasicComponent(
                    title = plugin.manifest.name,
                    summary = "${plugin.manifest.version} · ${if (plugin.enabled) "已启用" else "已停用"}",
                    onClick = { onOpen(plugin.manifest.id) },
                )
            }
        }
    }
}

@Composable
internal fun PluginDetailScreen(context: Context, pluginId: String, onOpenPanel: (String) -> Unit, onBack: () -> Unit) {
    val manager = remember(context) { PluginManager.get(context) }
    val plugins by manager.plugins.collectAsState()
    val plugin = plugins.firstOrNull { it.manifest.id == pluginId }
    val scope = rememberCoroutineScope()
    MiuixScaffoldPage(title = plugin?.manifest?.name ?: "插件详情", onBack = onBack) {
        if (plugin == null) {
            item { Text("插件不存在", Modifier.padding(20.dp)) }
            return@MiuixScaffoldPage
        }
        item { Text(plugin.manifest.description, Modifier.padding(16.dp)) }
        item { Text("作者：${plugin.manifest.author}　版本：${plugin.manifest.version}", Modifier.padding(horizontal = 16.dp)) }
        item { Text("来源：${plugin.source}", Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("启用插件")
                Switch(checked = plugin.enabled, onCheckedChange = { manager.setEnabled(pluginId, it) })
            }
        }
        item { Text("权限", Modifier.padding(16.dp)) }
        plugin.manifest.permissions.forEach { permission -> item { Text("${permission.label}：${permission.description}", Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) } }
        item { Text("工具", Modifier.padding(16.dp)) }
        plugin.registeredTools.forEach { tool -> item { Text("${tool.name}：${tool.description}", Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) } }
        PluginSurface.entries.forEach { surface ->
            val available = when (surface) {
                PluginSurface.PANELS -> plugin.manifest.contributes.panels.isNotEmpty()
                PluginSurface.COMPOSER_ACTIONS -> plugin.manifest.contributes.composerActions.isNotEmpty()
                PluginSurface.MESSAGE_ACTIONS -> plugin.manifest.contributes.messageActions.isNotEmpty()
                PluginSurface.OVERLAY -> plugin.manifest.contributes.overlay?.enabled == true
            }
            if (available) item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(surface.label)
                    Switch(checked = plugin.isSurfaceEnabled(surface), onCheckedChange = { manager.setSurfaceEnabled(pluginId, surface, it) })
                }
            }
        }
        plugin.manifest.contributes.panels.forEach { panel -> item { BasicComponent(title = panel.title, onClick = { onOpenPanel(panel.id) }) } }
        item { BasicComponent(title = "卸载插件", onClick = { scope.launch(Dispatchers.IO) { manager.uninstall(pluginId) } }) }
    }
}

@Composable
internal fun PluginPanelScreen(context: Context, pluginId: String, panelId: String, onBack: () -> Unit) {
    val manager = remember(context) { PluginManager.get(context) }
    val result = androidx.compose.runtime.produceState<Result<io.github.mangi.eta.agent.plugin.model.PluginViewDocument>?>(null, pluginId, panelId) {
        value = withContext(Dispatchers.IO) { manager.loadPanelView(pluginId, panelId) }
    }.value
    MiuixScaffoldPage(title = "插件面板", onBack = onBack) {
        val document = result?.getOrNull()
        if (result == null) item { Text("正在加载…", Modifier.padding(16.dp)) }
        else if (document == null) item { Text(result.exceptionOrNull()?.message ?: "面板加载失败", Modifier.padding(16.dp)) }
        else item { Text(document.root.toString(), Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
    }
}
