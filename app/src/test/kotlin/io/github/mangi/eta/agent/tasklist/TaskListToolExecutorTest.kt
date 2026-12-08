package io.github.mangi.eta.agent.tasklist

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class TaskListToolExecutorTest {
    @Test fun invalidItemsReturnErrorWithoutSnapshot() {
        val result = TaskListToolExecutor.execute(JSONObject("""{"items":[]}"""))
        assertFalse(JSONObject(result.content).getBoolean("ok"))
        assertEquals("INVALID_ARGUMENT", JSONObject(result.content).getString("code"))
        assertNull(result.command)
    }

    @Test fun successCarriesSnapshotAndProgress() {
        val result = TaskListToolExecutor.execute(JSONObject("""{"title":"Work","items":[{"title":"A","status":"completed"},{"title":"B","status":"in_progress"}]}"""))
        val payload = JSONObject(result.content)
        assertTrue(payload.getBoolean("ok"))
        assertEquals(1, payload.getInt("completed"))
        assertEquals(2, payload.getInt("total"))
        assertEquals("B", payload.getString("current"))
        assertEquals("Work", TaskListSnapshot.decode(result.command)?.title)
        assertFalse(result.sensitive)
        assertTrue(result.images.isEmpty())
    }

    @Test fun catalogAppendsWithoutReplacingExistingTools() {
        val tools = JSONArray().put(JSONObject().put("sentinel", true))
        AgentTaskListToolCatalog.appendTo(tools)
        assertEquals(2, tools.length())
        assertTrue(tools.getJSONObject(0).getBoolean("sentinel"))
        val function = tools.getJSONObject(1).getJSONObject("function")
        assertEquals("update_task_list", function.getString("name"))
        assertEquals("items", function.getJSONObject("parameters").getJSONArray("required").getString(0))
    }
}
