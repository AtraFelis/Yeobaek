package io.yeobaek

import io.yeobaek.domain.DeviceUsage
import io.yeobaek.domain.EventKind
import io.yeobaek.domain.MeasurementReason
import io.yeobaek.domain.ObservedApp
import io.yeobaek.domain.UsageEvent
import io.yeobaek.domain.UsagePeriod
import io.yeobaek.domain.UsageWindow
import java.util.concurrent.CancellationException

internal class SelectedUsageQuery(packageNames: Set<String>, val window: UsageWindow) {
    val packageNames = packageNames.toSet()
    val kinds = setOf(EventKind.RESUMED, EventKind.PAUSED)

    init {
        require(this.packageNames.isNotEmpty() && this.packageNames.none(String::isBlank))
        require(window.endMillis - window.startMillis in 1..UsageWindow.MAX_DEVICE_WINDOW_MILLIS)
    }

    fun acceptsScope(packageName: String?, atMillis: Long) =
        packageName in packageNames && atMillis in window.startMillis until window.endMillis

    fun accepts(packageName: String?, atMillis: Long, kind: EventKind?) =
        acceptsScope(packageName, atMillis) && kind in kinds
}

internal interface DeviceEvents {
    fun hasAccess(): Boolean
    fun readEvents(query: SelectedUsageQuery): Map<String, List<UsageEvent>>?
}

internal class DeviceReportReader(private val device: DeviceEvents) {
    fun read(apps: List<ObservedApp>, window: UsageWindow): List<UsagePeriod> {
        val selected = apps.distinctBy(ObservedApp::packageName)
        if (selected.isEmpty()) return emptyList()
        if (!device.hasAccess()) {
            return selected.map { DeviceUsage.unavailable(it, window, MeasurementReason.ACCESS_REQUIRED) }
        }
        val query = SelectedUsageQuery(selected.map(ObservedApp::packageName).toSet(), window)
        val events = try {
            device.readEvents(query)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            null
        }
        val accessRetained = device.hasAccess()
        return selected.map { app ->
            when {
                !accessRetained -> DeviceUsage.unavailable(app, window, MeasurementReason.ACCESS_REVOKED)
                events == null -> DeviceUsage.unavailable(app, window, MeasurementReason.QUERY_UNAVAILABLE)
                else -> DeviceUsage.observed(app, window, events[app.packageName].orEmpty())
            }
        }
    }
}
