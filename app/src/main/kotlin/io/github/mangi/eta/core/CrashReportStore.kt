package io.github.mangi.eta.core

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Process
import androidx.core.content.FileProvider
import io.github.mangi.eta.BuildConfig
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/** Selectively adapted from Flat 4.2.0 (3b378f33). Local only; never starts UI on failure. */
internal object CrashReportStore {
    internal const val MAX_REPORT_FILES = 10
    internal const val MAX_REPORT_BYTES = 32 * 1024
    private const val MAX_EXPORT_FILES = 3
    private const val MAX_BREADCRUMBS = 150
    private val installed = AtomicBoolean()
    private val handlingCrash = AtomicBoolean()
    private val breadcrumbs = ArrayDeque<String>()
    private val storageLock = Any()

    fun install(application: Application) {
        // Only the main process owns the handler, breadcrumbs and report writes.
        if (Application.getProcessName() != application.packageName) return
        if (!installed.compareAndSet(false, true)) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                if (handlingCrash.compareAndSet(false, true)) {
                    runCatching {
                        writeReportFile(application, "crash_${System.currentTimeMillis()}.txt",
                            buildEnvironmentSummaryText() + "\nTime: ${System.currentTimeMillis()}\n" +
                                "--- Stacktrace (messages omitted) ---\n" + error.safeStackTrace() +
                                breadcrumbSection())
                    }
                }
            } finally {
                // Always preserve Android / pre-existing crash handling, even if persistence fails.
                // No Activity launch, restart, or replacement of the normal crash lifecycle.
                try {
                    previous?.uncaughtException(thread, error)
                } finally {
                    Process.killProcess(Process.myPid())
                    exitProcess(10)
                }
            }
        }
    }

    /** Intentionally excludes log messages: regex redaction cannot reliably hide arbitrary payloads. */
    fun recordBreadcrumb(level: String) {
        runCatching {
            val safeLevel = when (level) { "INFO", "WARN", "ERROR" -> level; else -> "OTHER" }
            synchronized(breadcrumbs) {
                if (breadcrumbs.size >= MAX_BREADCRUMBS) breadcrumbs.removeFirst()
                breadcrumbs.addLast("${System.currentTimeMillis()} [$safeLevel]")
            }
        }
    }

    private fun breadcrumbSection(): String = synchronized(breadcrumbs) {
        "\n--- Log event levels (no message content) ---\n" + breadcrumbs.joinToString("\n") + "\n"
    }

    fun buildEnvironmentSummaryText(): String =
        "App: Eta ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
            "Android API: ${android.os.Build.VERSION.SDK_INT}\n"

    /** Called off the UI thread; excludes raw system traces, descriptions and process names. */
    fun checkSystemExitCrash(context: Context) {
        runCatching {
            val am = context.getSystemService(ActivityManager::class.java) ?: return
            val marker = File(crashDir(context), "last_exit")
            val lastSeen = marker.takeIf { it.length() <= 32 }?.let {
                runCatching { it.readText().toLongOrNull() }.getOrNull()
            } ?: 0L
            val candidate = am.getHistoricalProcessExitReasons(context.packageName, 0, 5)
                .filter { it.processName == context.packageName && it.timestamp > lastSeen &&
                    it.reason in setOf(ApplicationExitInfo.REASON_CRASH,
                        ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_ANR) }
                .maxByOrNull { it.timestamp } ?: return
            // Do not let a metadata-only exit record hide the richer Java report.
            if (candidate.reason == ApplicationExitInfo.REASON_CRASH && listReports(context).any {
                    it.name.startsWith("crash_") && kotlin.math.abs(it.lastModified() - candidate.timestamp) <= 5_000L
                }) {
                marker.writeText(candidate.timestamp.toString())
                return
            }
            val file = writeReportFile(context, "exit_${candidate.timestamp}.txt",
                buildEnvironmentSummaryText() + "ExitReason: ${candidate.reason}\n" +
                    "ExitStatus: ${candidate.status}\nExitTimestamp: ${candidate.timestamp}\n" +
                    "System trace and description omitted for privacy.\n")
            if (file != null) marker.writeText(candidate.timestamp.toString())
        }
    }

    private fun crashDir(context: Context): File =
        File(context.noBackupFilesDir, "crash_reports").apply { mkdirs() }

    fun listReports(context: Context): List<File> = synchronized(storageLock) {
        crashDir(context).listFiles { f -> f.isFile && REPORT_NAME.matches(f.name) }
            ?.sortedByDescending { it.lastModified() }.orEmpty().take(MAX_REPORT_FILES)
    }

    internal fun writeReportFile(context: Context, name: String, content: String): File? =
        synchronized(storageLock) {
            runCatching {
                require(REPORT_NAME.matches(name))
                val dir = crashDir(context)
                val target = File(dir, name)
                // Prune before writing: never exceed the count cap, even on repeated failures.
                dir.listFiles { f -> f.isFile && REPORT_NAME.matches(f.name) }
                    ?.sortedByDescending { it.lastModified() }
                    ?.filter { it != target }?.drop(MAX_REPORT_FILES - 1)?.forEach {
                        check(it.delete()) { "Cannot prune diagnostic report" }
                    }
                val temp = File(dir, "pending.tmp")
                temp.writeBytes(boundedReport(content))
                check(temp.renameTo(target)) { "Cannot publish diagnostic report" }
                target
            }.getOrNull()
        }

    internal fun boundedReport(text: String): ByteArray = text.toByteArray(Charsets.UTF_8).let {
        if (it.size <= MAX_REPORT_BYTES) it else it.copyOf(MAX_REPORT_BYTES)
    }

    fun buildDiagnosticBundleText(context: Context): String = runCatching {
        buildString {
            append("=== Eta Local Diagnostics ===\n")
            append(buildEnvironmentSummaryText())
            append("No messages, credentials, device IDs or raw system traces collected.\n")
            append("Stored reports: ").append(listReports(context).size).append('\n')
            append(breadcrumbSection())
            listReports(context).firstOrNull()?.let { latest ->
                append("\n--- Latest report ---\n")
                append(latest.inputStream().use { it.readNBytes(MAX_REPORT_BYTES).toString(Charsets.UTF_8) })
            }
        }.let { boundedReport(it).toString(Charsets.UTF_8) }
    }.getOrDefault("Local diagnostics unavailable.")

    fun clearReports(context: Context): Boolean = synchronized(storageLock) {
        runCatching {
            val reports = crashDir(context).listFiles().orEmpty()
            val exports = File(context.cacheDir, "diagnostics").listFiles().orEmpty()
            (reports.asList() + exports.asList()).forEach { file -> check(file.delete()) }
            synchronized(breadcrumbs) { breadcrumbs.clear() }
            true
        }.getOrDefault(false)
    }

    /** Only called from the explicit Share button; grants a single URI, never uploads. */
    fun createShareDiagnosticIntent(context: Context, text: String): Intent? = synchronized(storageLock) {
        runCatching {
            val dir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
            val now = System.currentTimeMillis()
            dir.listFiles()?.filter { now - it.lastModified() > 24 * 3600_000L }
                ?.forEach { check(it.delete()) }
            dir.listFiles()?.sortedByDescending { it.lastModified() }
                ?.drop(MAX_EXPORT_FILES - 1)?.forEach { check(it.delete()) }
            val file = File.createTempFile("eta-diagnostic-", ".txt", dir)
            file.writeBytes(boundedReport(text))
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.diagnostics", file)
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("Eta diagnostics", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }.getOrNull()
    }

    private val REPORT_NAME = Regex("(?:crash|exit)_[0-9]+\\.txt")
}
