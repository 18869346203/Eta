package io.github.mangi.eta.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mangi.eta.agent.tool.AgentTaskItem
import io.github.mangi.eta.agent.tool.AgentTaskListStore
import io.github.mangi.eta.agent.tool.AgentTaskStatus
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 输入框上方的实时任务清单（可折叠卡片）。
 *
 * 折叠态一行：勾选图标 + 「任务清单 x/y · 当前步骤」+ 旋转箭头；
 * 展开后显示进度条和全部步骤，最多 240dp 可滚动。
 */
@Composable
internal fun TaskProgressBar(
    conversationId: String,
    isStreaming: Boolean,
    modifier: Modifier = Modifier,
) {
    val all by AgentTaskListStore.all.collectAsState()
    val tasks = (all[conversationId] ?: all[""] ?: all.values.singleOrNull()).orEmpty()
    if (tasks.isEmpty()) return
    val completed = tasks.count { it.status == AgentTaskStatus.COMPLETED }
    val total = tasks.size
    val fraction = completed.toFloat() / total.toFloat()
    val current = tasks.firstOrNull { it.status == AgentTaskStatus.IN_PROGRESS }
        ?: tasks.firstOrNull { it.status == AgentTaskStatus.PENDING }
    var expanded by rememberSaveable(conversationId) { mutableStateOf(false) }
    val arrow by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = 700f),
        label = "task_arrow",
    )
    val colors = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .shadow(4.dp, shape, clip = false, ambientColor = colors.onSurface.copy(alpha = 0.10f), spotColor = colors.onSurface.copy(alpha = 0.10f))
            .clip(shape)
            .background(colors.surface, shape)
            .border(0.5.dp, colors.outline.copy(alpha = 0.35f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(colors.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Checklist,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colors.primary,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "任务清单",
                    style = MiuixTheme.textStyles.footnote1.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = "$completed/$total · ${current?.title ?: "已完成"}",
                    style = MiuixTheme.textStyles.footnote2.copy(fontSize = 11.sp),
                    color = colors.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = if (expanded) "收起" else "展开",
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = arrow },
                tint = colors.onSurfaceVariantSummary,
            )
        }

        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(colors.onSurface.copy(alpha = 0.10f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (fraction >= 1f) StatusSuccess else colors.primary),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .heightIn(max = 240.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                tasks.forEach { task -> TaskRow(task) }
            }
        }
    }
}

@Composable
private fun TaskRow(task: AgentTaskItem) {
    val colors = MiuixTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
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
                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 12.5.sp),
                color = if (task.status == AgentTaskStatus.PENDING) {
                    colors.onSurfaceVariantSummary
                } else {
                    colors.onSurface
                },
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
