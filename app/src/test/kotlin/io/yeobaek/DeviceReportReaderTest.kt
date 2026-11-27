package io.yeobaek

import io.yeobaek.domain.EventKind
import io.yeobaek.domain.Measurement
import io.yeobaek.domain.MeasurementReason
import io.yeobaek.domain.ObservedApp
import io.yeobaek.domain.UsageEvent
import io.yeobaek.domain.UsageWindow
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceReportReaderTest {
    private val app = ObservedApp("fixture.selected", "예제 앱")
    private val window = UsageWindow(1_000, 300_000, ZoneOffset.UTC)

    // F-01-AC-001/002/005
    @Test fun narrowsTheReadToOneSelectedPackageTwoEventKindsAndTheRequestedWindow() {
        val source = FakeEvents(listOf(true, true)) { query ->
            assertEquals(setOf(app.packageName), query.packageNames)
            assertEquals(setOf(EventKind.RESUMED, EventKind.PAUSED), query.kinds)
            assertEquals(window, query.window)
            assertTrue(query.accepts(app.packageName, 1_000, EventKind.RESUMED))
            assertFalse(query.accepts("fixture.unselected", 1_000, EventKind.RESUMED))
            assertFalse(query.accepts(null, 1_000, EventKind.RESUMED))
            assertFalse(query.accepts(app.packageName, 1_000, null))
            assertFalse(query.accepts(app.packageName, 999, EventKind.RESUMED))
            assertFalse(query.accepts(app.packageName, 300_000, EventKind.PAUSED))
            listOf(UsageEvent(1_000, "Fixture", EventKind.RESUMED), UsageEvent(120_000, "Fixture", EventKind.PAUSED))
        }

        val result = DeviceReportReader(source).read(app, window)
        assertEquals(1, source.reads)
        assertEquals(2, source.accessChecks)
        assertEquals(Measurement.Partial(119_000, MeasurementReason.OBSERVED_SPANS_ONLY), result.days.single().measurement)
        assertNull(result.average)
    }

    // F-01-AC-003, F-11-AC-002
    @Test fun deniedAccessNeverCallsPlatformAndRemainsUnmeasured() {
        val source = FakeEvents(listOf(false)) { error("Read without access") }
        val result = DeviceReportReader(source).read(app, window)

        assertEquals(0, source.reads)
        assertEquals(1, source.accessChecks)
        assertEquals(Measurement.Unmeasured(MeasurementReason.ACCESS_REQUIRED), result.days.single().measurement)
    }

    // F-01-AC-003, F-11-AC-002
    @Test fun revocationAfterReadingDiscardsEvenConfirmedSpans() {
        val source = FakeEvents(listOf(true, false)) {
            listOf(UsageEvent(1_000, "Fixture", EventKind.RESUMED), UsageEvent(120_000, "Fixture", EventKind.PAUSED))
        }
        val result = DeviceReportReader(source).read(app, window)

        assertEquals(2, source.accessChecks)
        assertEquals(Measurement.Partial(null, MeasurementReason.ACCESS_REVOKED), result.days.single().measurement)
    }

    // F-01-AC-003
    @Test fun platformExceptionStillRechecksAccessAndReportsRevocation() {
        val source = FakeEvents(listOf(true, false)) { throw SecurityException() }
        val result = DeviceReportReader(source).read(app, window)

        assertEquals(2, source.accessChecks)
        assertEquals(Measurement.Partial(null, MeasurementReason.ACCESS_REVOKED), result.days.single().measurement)
    }

    // F-01-AC-003, F-11-AC-002
    @Test fun unavailablePlatformResultWithAccessRemainsUnmeasured() {
        val unavailable = listOf<(SelectedUsageQuery) -> List<UsageEvent>?>({ null }, { throw IllegalStateException() })
        for (read in unavailable) {
            val source = FakeEvents(listOf(true, true), read)
            val result = DeviceReportReader(source).read(app, window)

            assertEquals(2, source.accessChecks)
            assertEquals(Measurement.Unmeasured(MeasurementReason.QUERY_UNAVAILABLE), result.days.single().measurement)
        }
    }

    private class FakeEvents(
        permissions: List<Boolean>,
        private val read: (SelectedUsageQuery) -> List<UsageEvent>?,
    ) : DeviceEvents {
        private val modes = permissions.iterator()
        var reads = 0
            private set
        var accessChecks = 0
            private set

        override fun hasAccess(): Boolean {
            accessChecks++
            return modes.next()
        }

        override fun readEvents(query: SelectedUsageQuery): List<UsageEvent>? {
            assertEquals(setOf("fixture.selected"), query.packageNames)
            reads++
            return read(query)
        }
    }
}
