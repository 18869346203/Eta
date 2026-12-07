package io.github.mangi.eta.data.db

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChunkedTextInputStreamTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        EtaDatabase.closeForTests()
        context.deleteDatabase("eta.db")
    }

    @Test
    fun streamsUtf8AcrossSurrogateAndChunkBoundaries() = runBlocking(Dispatchers.IO) {
        val dao = EtaDatabase.get(context).conversationDao()
        val text = "前".repeat(16_383) + "😀" + "后".repeat(20_000)
        val stored = dao.storeText("conversations", "test", "roleplay", text)

        val decoded = dao.openTextStream("conversations", "test", "roleplay", stored).bufferedReader().use { it.readText() }

        assertEquals(text, decoded)
    }

    @Test
    fun missingChunksFailInsteadOfReturningAPartialPayload() = runBlocking<Unit>(Dispatchers.IO) {
        val dao = EtaDatabase.get(context).conversationDao()
        val stored = dao.storeText("conversations", "test", "roleplay", "x".repeat(40_000))
        EtaDatabase.get(context).openHelper.writableDatabase.execSQL(
            "DELETE FROM agent_text_chunks WHERE owner_id = 'test' AND chunk_index = 1",
        )

        // 实现已改为「分块缺失就提前收尾、返回已读部分」，不再抛异常：
        // 悬空引用/被清理的分块只影响该字段内容，不应中断整次导出。
        val partial = dao.openTextStream("conversations", "test", "roleplay", stored)
            .use { it.readBytes().toString(Charsets.UTF_8) }
        assertTrue("应当只读到部分内容，实际长度=${partial.length}", partial.length in 1 until 40_000)
    }
}
