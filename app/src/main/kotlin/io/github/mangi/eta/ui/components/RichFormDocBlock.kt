package io.github.mangi.eta.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mangi.eta.ui.components.custom.LocalCustomComposer
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class FormField(val id: String, val label: String, val type: String)
internal data class FormSpec(val title: String?, val fields: List<FormField>, val submitLabel: String)
internal data class DocSpec(val title: String?, val body: String)

internal fun parseFormSpec(content: String): FormSpec? {
    val trimmed = content.trim()
    if (!trimmed.startsWith("```form")) return null
    val start = trimmed.indexOf('{'); val end = trimmed.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    return runCatching {
        val o = JSONObject(trimmed.substring(start, end + 1))
        val arr = o.optJSONArray("fields") ?: return null
        val fields = List(arr.length()) { i ->
            val f = arr.getJSONObject(i)
            FormField(
                id = f.optString("id").ifBlank { "f$i" },
                label = f.optString("label").ifBlank { "字段 ${i + 1}" },
                type = f.optString("type", "text").lowercase(),
            )
        }
        if (fields.isEmpty()) return null
        FormSpec(
            title = o.optString("title").takeIf { it.isNotBlank() },
            fields = fields,
            submitLabel = o.optString("submitLabel").takeIf { it.isNotBlank() } ?: "提交",
        )
    }.getOrNull()
}

internal fun parseDocSpec(content: String): DocSpec? {
    val trimmed = content.trim()
    if (!trimmed.startsWith("```doc")) return null
    val start = trimmed.indexOf('{'); val end = trimmed.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    return runCatching {
        val o = JSONObject(trimmed.substring(start, end + 1))
        val body = o.optString("body")
        if (body.isBlank()) return null
        DocSpec(o.optString("title").takeIf { it.isNotBlank() }, body)
    }.getOrNull()
}

@Composable
internal fun RichFormBlock(spec: FormSpec, modifier: Modifier = Modifier) {
    val scheme = MiuixTheme.colorScheme
    val values = remember(spec) { mutableStateMapOf<String, Boolean>() }
    val texts = remember(spec) { mutableStateMapOf<String, String>() }
    val composer = LocalCustomComposer.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerHigh)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        spec.title?.let {
            Text(
                text = it,
                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                color = scheme.onSurface,
            )
        }
        spec.fields.forEach { field ->
            if (field.type == "checkbox" || field.type == "toggle") {
                val checked = values[field.id] == true
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { values[field.id] = !checked },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(18.dp).height(18.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (checked) scheme.primary else scheme.onSurface.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (checked) Text("✓", style = MiuixTheme.textStyles.footnote2, color = Color.White)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(field.label, style = MiuixTheme.textStyles.footnote2.copy(fontSize = 12.5.sp), color = scheme.onSurface)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(field.label, style = MiuixTheme.textStyles.footnote2.copy(fontSize = 12.sp), color = scheme.onSurfaceVariantSummary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(scheme.onSurface.copy(alpha = 0.05f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        BasicTextField(
                            value = texts[field.id].orEmpty(),
                            onValueChange = { texts[field.id] = it },
                            textStyle = MiuixTheme.textStyles.footnote2.copy(color = scheme.onSurface),
                            cursorBrush = SolidColor(scheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.End)
                .clip(CircleShape)
                .background(scheme.primary)
                .clickable {
                    val parts = mutableListOf<String>()
                    spec.fields.forEach { f ->
                        if (f.type == "checkbox" || f.type == "toggle") {
                            if (values[f.id] == true) parts += "${f.label}: 是"
                        } else {
                            val v = texts[f.id].orEmpty().trim()
                            if (v.isNotEmpty()) parts += "${f.label}: $v"
                        }
                    }
                    val result = "表单填写结果：\n" + parts.joinToString("\n")
                    composer?.edit {
                        replace(0, length, result)
                    }
                }
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            Text(spec.submitLabel, style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium), color = scheme.onPrimary)
        }
    }
}

@Composable
internal fun RichDocBlock(spec: DocSpec, modifier: Modifier = Modifier) {
    val scheme = MiuixTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    var expanded by remember(spec) { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerHigh)
            .clickable { expanded = !expanded }
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = spec.title ?: "文档",
                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "复制",
                style = MiuixTheme.textStyles.footnote2,
                color = scheme.primary,
                modifier = Modifier.clickable {
                    clipboard.setText(AnnotatedString(spec.body))
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = spec.body,
            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 12.5.sp, lineHeight = 20.sp),
            color = scheme.onSurface,
            maxLines = if (expanded) Int.MAX_VALUE else 6,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
