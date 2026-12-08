package io.github.mangi.eta.agent.plugin.tool

import io.github.mangi.eta.agent.plugin.model.PluginToolDeclaration
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class PluginRunSnapshotTest {
    @Test fun emptySnapshotDoesNotExposeTools() {
        val tools = JSONArray()
        PluginRunSnapshot.EMPTY.appendModelTools(tools)
        assertEquals(0, tools.length())
        assertNull(PluginRunSnapshot.EMPTY.resolve("unknown"))
    }

    @Test fun projectsFrozenDeclarationWithoutLoadingPluginManager() {
        val tool = PluginRunTool("plugin_sample_12345678", "example.test", "Test",
            PluginToolDeclaration("sample", "description", "{\"type\":\"object\",\"properties\":{}}"))
        val snapshot = PluginRunSnapshot(listOf(tool))
        val tools = JSONArray()
        snapshot.appendModelTools(tools)
        assertSame(tool, snapshot.resolve(tool.modelName))
        assertNull(snapshot.resolve("sample"))
        val function = tools.getJSONObject(0).getJSONObject("function")
        assertEquals(tool.modelName, function.getString("name"))
        assertEquals("object", function.getJSONObject("parameters").getString("type"))
    }

    @Test fun catalogOnlyExposesListValidateAndStagingNotConfirmation() {
        val tools = JSONArray()
        AgentPluginToolCatalog.appendTo(tools)
        val names = (0 until tools.length()).map {
            tools.getJSONObject(it).getJSONObject("function").getString("name")
        }.toSet()
        assertEquals(setOf("plugin_list", "plugin_validate", "plugin_stage_install"), names)
        assertEquals(AgentPluginToolCatalog.names, names)
    }
}
