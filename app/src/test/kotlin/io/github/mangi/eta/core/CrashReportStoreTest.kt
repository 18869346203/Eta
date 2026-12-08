package io.github.mangi.eta.core

import android.app.Application
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33])
class CrashReportStoreTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Before fun clear() { assertTrue(CrashReportStore.clearReports(context)) }

    @Test fun reportsAreByteBoundedIncludingMultibyteText() {
        assertEquals(CrashReportStore.MAX_REPORT_BYTES,
            CrashReportStore.boundedReport("诊断".repeat(40_000)).size)
        assertEquals("short", CrashReportStore.boundedReport("short").toString(Charsets.UTF_8))
    }

    @Test fun breadcrumbLevelIsAllowlistedAndRingIsBounded() {
        repeat(200) { CrashReportStore.recordBreadcrumb("WARN") }
        CrashReportStore.recordBreadcrumb("Bearer private-secret")
        val text = CrashReportStore.buildDiagnosticBundleText(context)
        assertFalse(text.contains("private-secret"))
        assertTrue(text.contains("[OTHER]"))
        assertEquals(150, text.lineSequence().count { it.endsWith("]") })
    }

    @Test fun reportReadsAreBoundedAndOnlyAcceptOwnedNames() {
        val dir = File(context.noBackupFilesDir, "crash_reports").apply { mkdirs() }
        File(dir, "unrelated.txt").writeText("private-secret")
        File(dir, "crash_123.txt").writeText("x".repeat(100_000))
        assertEquals(listOf("crash_123.txt"), CrashReportStore.listReports(context).map { it.name })
        val text = CrashReportStore.buildDiagnosticBundleText(context)
        assertTrue(text.length <= CrashReportStore.MAX_REPORT_BYTES)
        assertFalse(text.contains("private-secret"))
    }

    @Test fun writesPruneReportsAndRejectTraversal() {
        repeat(25) {
            assertNotNull(CrashReportStore.writeReportFile(context, "crash_$it.txt", "x".repeat(40_000)))
        }
        val dir = File(context.noBackupFilesDir, "crash_reports")
        assertEquals(10, dir.listFiles().orEmpty().count { it.extension == "txt" })
        assertTrue(CrashReportStore.listReports(context).all { it.length() <= CrashReportStore.MAX_REPORT_BYTES })
        assertNull(CrashReportStore.writeReportFile(context, "../outside.txt", "payload"))
    }

    @Test fun deletingReportsAlsoDeletesCachedExports() {
        val dir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
        File(dir, "export.txt").writeText("report")
        assertTrue(CrashReportStore.clearReports(context))
        assertTrue(dir.listFiles().orEmpty().isEmpty())
        assertTrue(CrashReportStore.listReports(context).isEmpty())
    }

    @Test fun stackUsesExistingMessageFreeRenderer() {
        val failure = IllegalStateException("token=private-secret", IllegalArgumentException("chat text"))
        failure.addSuppressed(IllegalStateException("password=hidden"))
        val text = failure.safeStackTrace()
        assertTrue(text.contains("IllegalStateException"))
        assertFalse(text.contains("private-secret"))
        assertFalse(text.contains("chat text"))
        assertFalse(text.contains("hidden"))
    }
}
