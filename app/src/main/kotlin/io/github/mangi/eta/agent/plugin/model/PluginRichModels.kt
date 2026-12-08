package io.github.mangi.eta.agent.plugin.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

// Data-only contracts extracted from Flat 3b378f33 RichBlockModels.kt.
// Kept in plugin scope so the clean baseline does not depend on Flat UI.
@Serializable
internal enum class ChartKind {
    Bar,
    Line,
    Donut,
}

@Immutable
@Serializable
internal data class ChartDataPoint(
    val label: String,
    val value: Float,
    val colorHex: String? = null,
)

@Immutable
@Serializable
internal data class ChartSeries(
    val name: String,
    val values: List<Float>,
    val colorHex: String? = null,
)

@Immutable
@Serializable
internal data class ChartBlockSpec(
    val kind: ChartKind,
    val title: String? = null,
    val subtitle: String? = null,
    val unit: String? = null,
    val labels: List<String> = emptyList(),
    val series: List<ChartSeries> = emptyList(),
    val slices: List<ChartDataPoint> = emptyList(),
)

@Serializable
internal enum class TaskStepState {
    Pending,
    Running,
    Completed,
    Failed,
}

@Immutable
@Serializable
internal data class TaskStepSpec(
    val title: String,
    val detail: String? = null,
    val state: TaskStepState = TaskStepState.Pending,
)

@Immutable
@Serializable
internal data class TaskStatusSpec(
    val title: String,
    val summary: String? = null,
    val status: TaskStepState = TaskStepState.Running,
    val progress: Float? = null,
    val steps: List<TaskStepSpec> = emptyList(),
)
