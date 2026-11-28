package io.yeobaek

import io.yeobaek.domain.DeviceUsage
import io.yeobaek.domain.EventKind
import io.yeobaek.domain.MeasurementReason
import io.yeobaek.domain.ObservedApp
import io.yeobaek.domain.UsageEvent
import io.yeobaek.domain.UsagePeriod
import io.yeobaek.domain.UsageWindow
import java.util.concurrent.CancellationException

internal class SelectedUsageQuery(packageName: String, val window: UsageWindow) {
    init {
        require(packageName.isNotBlank())
        require(window.endMillis - window.startMillis in 1..UsageWindow.MAX_DEVICE_WINDOW_MILLIS)
    }

    val packageNames = setOf(packageName)
    val kinds = setOf(EventKind.RESUMED, EventKind.PAUSED)

    fun acceptsScope(packageName: String?, atMillis: Long) =
        packageName in packageNames && atMillis in window.startMillis until window.endMillis

    fun accepts(packageName: String?, atMillis: Long, kind: EventKind?) =
        acceptsScope(packageName, atMillis) && kind in kinds
}

internal interface DeviceEvents {
    fun hasAccess(): Boolean
    fun readEvents(query: SelectedUsageQuery): List<UsageEvent>?
}

internal class DeviceReportReader(private val device: DeviceEvents) {
    fun read(app: ObservedApp, window: UsageWindow): UsagePeriod {
        if (!device.hasAccess()) {
            return DeviceUsage.unavailable(app, window, MeasurementReason.ACCESS_REQUIRED)
        }
        val query = SelectedUsageQuery(app.packageName, window)
        val events = try {
            device.readEvents(query)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            null
        }
        return when {
            !device.hasAccess() -> DeviceUsage.unavailable(app, window, MeasurementReason.ACCESS_REVOKED)
            events == null -> DeviceUsage.unavailable(app, window, MeasurementReason.QUERY_UNAVAILABLE)
            else -> DeviceUsage.observed(app, window, events)
        }
    }
}
