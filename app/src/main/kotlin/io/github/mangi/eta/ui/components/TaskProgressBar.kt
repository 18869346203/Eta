package io.github.mangi.eta.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mangi.eta.R
import io.github.mangi.eta.agent.tool.AgentTaskItem
import io.github.mangi.eta.agent.tool.AgentTaskListStore
import io.github.mangi.eta.agent.tool.AgentTaskStatus
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 输入框上方的实时任务清单（eta-flat 同款折叠卡片）：
 * 折叠时单行「x/y · 当前步骤」+ 迷你进度条 + 旋转箭头；展开显示全部步骤（最多 220dp 滚动）。
 */
@Composable
internal fun TaskProgressBar(
    conversationId: String,
    isStreaming: Boolean,
    modifier: Modifier = Modifier,
) {
    val all by AgentTaskListStore.all.collectAsState()
    // 只认本会话；不再回落到「唯一一份清单」，否则切会话时会看到上一条会话的残留清单。
    val storeKey = when {
        all.containsKey(conversationId) -> conversationId
        all.containsKey("") -> ""
        else -> null
    }
    val tasks = storeKey?.let { all[it] }.orEmpty()
    if (tasks.isEmpty()) return
    val completed = tasks.count { it.status == AgentTaskStatus.COMPLETED }
    val total = tasks.size
    val fraction = if (total > 0) completed.toFloat() / total.toFloat() else 0f
    val current = tasks.firstOrNull { it.status == AgentTaskStatus.IN_PROGRESS }
        ?: tasks.firstOrNull { it.status == AgentTaskStatus.PENDING }
    val allDone = total > 0 && completed == total
    var expanded by rememberSaveable(conversationId) { mutableStateOf(false) }
    var dismissed by rememberSaveable(conversationId) { mutableStateOf(false) }
    // 全部完成就收工：停 4 秒让人看清结果后自动消失；展开着读的时候不打扰。
    LaunchedEffect(allDone, expanded, tasks.size) {
        if (allDone && !expanded) {
            delay(4_000)
            dismissed = true
        } else if (!allDone) {
            dismissed = false
        }
    }
    LaunchedEffect(dismissed) {
        if (dismissed) {
            delay(220)
            storeKey?.let { AgentTaskListStore.clear(it) }
        }
    }
    if (dismissed) {
        // 淡出后彻底移除，避免占着底部高度
        return
    }
    val arrow by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "task_arrow",
    )
    val colors = MiuixTheme.colorScheme
    val progressColor = if (allDone) StatusSuccess else colors.primary
    val shape = RoundedCornerShape(18.dp)
    val summary = buildString {
        append("$completed/$total")
        val title = current?.title ?: if (allDone) "已完成" else null
        if (!title.isNullOrBlank()) append(" · ").append(title)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .shadow(4.dp, shape, clip = false, ambientColor = colors.onSurface.copy(alpha = 0.10f), spotColor = colors.onSurface.copy(alpha = 0.10f))
            .clip(shape)
            .background(colors.surface, shape)
            .border(0.5.dp, colors.outline.copy(alpha = 0.35f), shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Checklist,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = progressColor,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = summary,
                style = MiuixTheme.textStyles.body2.copy(fontSize = 13.sp),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.onSurface.copy(alpha = 0.10f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(progressColor),
                )
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .clickable { dismissed = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.task_list_dismiss),
                    modifier = Modifier.size(13.dp),
                    tint = colors.onSurfaceVariantSummary,
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = stringResource(if (expanded) R.string.task_list_collapse else R.string.task_list_expand),
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = arrow },
                tint = colors.onSurfaceVariantSummary,
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(colors.outline.copy(alpha = 0.30f)),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    tasks.forEach { task ->
                        key(task.id) { TaskRow(task) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskRow(task: AgentTaskItem) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(
                    when (task.status) {
                        AgentTaskStatus.COMPLETED -> StatusSuccess
                        AgentTaskStatus.IN_PROGRESS -> colors.primary
                        AgentTaskStatus.PENDING -> colors.onSurface.copy(alpha = 0.18f)
                    },
                ),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = task.title,
                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 12.5.sp, fontWeight = if (task.status == AgentTaskStatus.IN_PROGRESS) FontWeight.Medium else FontWeight.Normal),
                color = if (task.status == AgentTaskStatus.PENDING) colors.onSurfaceVariantSummary else colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            task.note?.let { note ->
                Text(
                    text = note,
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
                    color = colors.onSurfaceVariantSummary.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}