package io.yeobaek

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.AppOpsManager.OPSTR_GET_USAGE_STATS
import android.app.usage.UsageEvents.Event
import android.app.usage.UsageEventsQuery
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import io.yeobaek.domain.EventKind
import io.yeobaek.domain.UsageEvent
import java.util.concurrent.CancellationException

internal class AndroidUsageEvents(private val context: Context) : DeviceEvents {
    private val appOps = context.getSystemService(AppOpsManager::class.java)
    private val usageStats = context.getSystemService(UsageStatsManager::class.java)

    @Suppress("DEPRECATION") // Android 15 exposes this check under its former name.
    override fun hasAccess(): Boolean = try {
        val mode = if (Build.VERSION.SDK_INT >= 36) {
            appOps.checkOpRawNoThrow(OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName, null)
        } else {
            appOps.unsafeCheckOpRawNoThrow(OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (_: RuntimeException) {
        false
    }

    fun startWatching(listener: AppOpsManager.OnOpChangedListener) {
        appOps.startWatchingMode(OPSTR_GET_USAGE_STATS, context.packageName, listener)
    }

    fun stopWatching(listener: AppOpsManager.OnOpChangedListener) {
        appOps.stopWatchingMode(listener)
    }

    // DeviceReportReader checks the usage app-op before and after this read.
    @SuppressLint("MissingPermission")
    override fun readEvents(query: SelectedUsageQuery): List<UsageEvent>? {
        if (Thread.currentThread().isInterrupted) throw CancellationException()
        val platformQuery = buildQuery(query)
        val events = usageStats.queryEvents(platformQuery) ?: return null
        val event = Event()
        return buildList {
            while (events.getNextEvent(event)) {
                if (Thread.currentThread().isInterrupted) throw CancellationException()
                val kind = when (event.eventType) {
                    Event.ACTIVITY_RESUMED -> EventKind.RESUMED
                    Event.ACTIVITY_PAUSED -> EventKind.PAUSED
                    else -> null
                }
                if (kind != null && query.accepts(event.packageName, event.timeStamp, kind)) {
                    add(UsageEvent(event.timeStamp, event.className, kind))
                }
            }
        }
    }

    companion object {
        internal fun buildQuery(query: SelectedUsageQuery): UsageEventsQuery =
            UsageEventsQuery.Builder(query.window.startMillis, query.window.endMillis)
                .setPackageNames(query.packageNames.single())
                .setEventTypes(Event.ACTIVITY_RESUMED, Event.ACTIVITY_PAUSED)
                .build()
    }
}
