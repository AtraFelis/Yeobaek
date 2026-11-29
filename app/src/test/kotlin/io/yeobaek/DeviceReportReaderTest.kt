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
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceReportReaderTest {
    private val app = ObservedApp("fixture.selected", "예제 앱")
    private val second = ObservedApp("fixture.second", "두 번째 앱")
    private val window = UsageWindow(1_000, 300_000, ZoneOffset.UTC)
    private val firstEvents = listOf(
        UsageEvent(1_000, "Fixture", EventKind.RESUMED),
        UsageEvent(120_000, "Fixture", EventKind.PAUSED),
    )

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
            mapOf(app.packageName to firstEvents)
        }

        val result = DeviceReportReader(source).read(listOf(app), window).single()
        assertEquals(1, source.reads)
        assertEquals(2, source.accessChecks)
        assertEquals(Measurement.Partial(119_000, MeasurementReason.OBSERVED_SPANS_ONLY), result.days.single().measurement)
        assertNull(result.average)
    }

    @Test fun readsSelectedAppsOnceAndKeepsIdenticalActivityNamesSeparate() {
        val source = FakeEvents(listOf(true, true)) { query ->
            assertEquals(setOf(app.packageName, second.packageName), query.packageNames)
            mapOf(
                app.packageName to firstEvents,
                second.packageName to listOf(
                    UsageEvent(2_000, "Fixture", EventKind.RESUMED),
                    UsageEvent(240_000, "Fixture", EventKind.PAUSED),
                ),
                "fixture.unselected" to firstEvents,
            )
        }

        val results = DeviceReportReader(source).read(listOf(app, second, app), window)
        assertEquals(1, source.reads)
        assertEquals(listOf(app, second), results.map { it.app })
        assertTrue(results.all { it.window == window })
        assertEquals(
            listOf(
                Measurement.Partial(119_000, MeasurementReason.OBSERVED_SPANS_ONLY),
                Measurement.Partial(238_000, MeasurementReason.OBSERVED_SPANS_ONLY),
            ),
            results.map { it.days.single().measurement },
        )
    }

    @Test fun emptySelectionDoesNotCheckAccessOrQueryThePlatform() {
        val source = FakeEvents(emptyList()) { error("Empty selection reached platform") }
        assertTrue(DeviceReportReader(source).read(emptyList(), window).isEmpty())
        assertEquals(0, source.accessChecks)
        assertEquals(0, source.reads)
        assertThrows(IllegalArgumentException::class.java) { SelectedUsageQuery(emptySet(), window) }
        assertThrows(IllegalArgumentException::class.java) { SelectedUsageQuery(setOf(""), window) }
    }

    @Test fun missingEventsForOneAppDoNotEraseAnotherAppsObservation() {
        val source = FakeEvents(listOf(true, true)) { mapOf(app.packageName to firstEvents) }
        val results = DeviceReportReader(source).read(listOf(app, second), window)
        assertEquals(
            listOf(
                Measurement.Partial(119_000, MeasurementReason.OBSERVED_SPANS_ONLY),
                Measurement.Partial(null, MeasurementReason.NO_CONFIRMED_SPANS),
            ),
            results.map { it.days.single().measurement },
        )
    }

    // F-01-AC-003, F-11-AC-002
    @Test fun deniedAccessNeverCallsPlatformAndRemainsUnmeasured() {
        val source = FakeEvents(listOf(false)) { error("Read without access") }
        val result = DeviceReportReader(source).read(listOf(app), window).single()

        assertEquals(0, source.reads)
        assertEquals(1, source.accessChecks)
        assertEquals(Measurement.Unmeasured(MeasurementReason.ACCESS_REQUIRED), result.days.single().measurement)
    }

    // F-01-AC-003, F-11-AC-002
    @Test fun revocationAfterReadingDiscardsEvenConfirmedSpans() {
        val source = FakeEvents(listOf(true, false)) {
            mapOf(app.packageName to firstEvents, second.packageName to firstEvents)
        }
        val results = DeviceReportReader(source).read(listOf(app, second), window)

        assertEquals(2, source.accessChecks)
        assertTrue(results.all {
            it.days.single().measurement == Measurement.Partial(null, MeasurementReason.ACCESS_REVOKED)
        })
    }

    // F-01-AC-003
    @Test fun platformExceptionStillRechecksAccessAndReportsRevocation() {
        val source = FakeEvents(listOf(true, false)) { throw SecurityException() }
        val result = DeviceReportReader(source).read(listOf(app), window).single()

        assertEquals(2, source.accessChecks)
        assertEquals(Measurement.Partial(null, MeasurementReason.ACCESS_REVOKED), result.days.single().measurement)
    }

    // F-01-AC-003, F-11-AC-002
    @Test fun unavailablePlatformResultWithAccessRemainsUnmeasured() {
        val unavailable = listOf<(SelectedUsageQuery) -> Map<String, List<UsageEvent>>?>({ null }, { throw IllegalStateException() })
        for (read in unavailable) {
            val source = FakeEvents(listOf(true, true), read)
            val results = DeviceReportReader(source).read(listOf(app, second), window)

            assertEquals(2, source.accessChecks)
            assertTrue(results.all {
                it.days.single().measurement == Measurement.Unmeasured(MeasurementReason.QUERY_UNAVAILABLE)
            })
        }
    }

    private class FakeEvents(
        permissions: List<Boolean>,
        private val read: (SelectedUsageQuery) -> Map<String, List<UsageEvent>>?,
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

        override fun readEvents(query: SelectedUsageQuery): Map<String, List<UsageEvent>>? {
            reads++
            return read(query)
        }
    }
}
