package io.yeobaek.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageReportTest {
    private val monday = LocalDate.parse("2026-11-16")
    private val app = ObservedApp("fixture.one", "예제 앱")
    private val utc: ZoneId = ZoneOffset.UTC

    // F-08-AC-001
    @Test fun threeCompleteDaysProduceReproducibleAverage() {
        val window = UsageWindow.days(monday, monday.plusDays(3), utc)
        val input = listOf(10L, 20L, 30L).mapIndexed { index, minutes ->
            DayUsage(monday.plusDays(index.toLong()), Measurement.Complete(minutes * 60_000))
        }
        val period = UsagePeriod.synthetic(app, window, input)
        assertEquals(input, period.days)
        assertEquals(period, UsagePeriod.synthetic(app, window, input.reversed()))
        assertEquals(3, period.validDays)
        assertEquals(20L, period.average?.displayMinutes)
        assertEquals(WeeklyComparison.Withheld(ComparisonReason.NEEDS_TWO_WEEKS), UsageReport(period).comparison)
    }

    // F-01-AC-004, F-08-AC-002, F-11-AC-003
    @Test fun completeZeroCountsButUnmeasuredAndPartialDaysDoNot() {
        val days = listOf(
            Measurement.Complete(1_200_000),
            Measurement.Complete(0),
            Measurement.Unmeasured(MeasurementReason.NO_RECORD),
            Measurement.Partial(600_000, MeasurementReason.INCOMPLETE_RECORD),
        )
        val period = week(monday, days)

        assertEquals(2, period.validDays)
        assertEquals(10L, period.average?.displayMinutes)
        assertEquals(days, period.days.take(4).map { it.measurement })
        assertTrue(period.days.drop(4).all { it.measurement == Measurement.Unmeasured(MeasurementReason.NO_RECORD) })
        assertEquals(
            WeeklyComparison.Withheld(ComparisonReason.INCOMPLETE_WEEKS),
            UsageReport(period, week(monday.minusWeeks(1))).comparison,
        )
    }

    // F-08-AC-003
    @Test fun emptyDenominatorWithholdsAverageAndComparisonWithReason() {
        val period = week(monday, emptyList())
        assertNull(period.average)
        assertEquals(
            WeeklyComparison.Withheld(ComparisonReason.NO_COMPLETE_DAYS),
            UsageReport(period, week(monday.minusWeeks(1))).comparison,
        )
        for (validDays in 1..6) {
            val partial = week(monday, List(validDays) { Measurement.Complete(60_000) })
            assertEquals(validDays, partial.average?.validDays)
            assertEquals(
                WeeklyComparison.Withheld(ComparisonReason.INCOMPLETE_WEEKS),
                UsageReport(partial, week(monday.minusWeeks(1))).comparison,
            )
        }
    }

    // F-08-AC-004, F-11-AC-001, F-11-AC-004
    @Test fun weeklyComparisonUsesSignedRawDifferenceAndRoundsOnlyForDisplay() {
        val baseline = week(monday.minusWeeks(1), withFirstDay(90_000))
        val later = week(monday, withFirstDay(120_000))
        val increased = available(later, baseline)
        assertEquals(90_000L, increased.previousMillis)
        assertEquals(120_000L, increased.currentMillis)
        assertEquals(30_000L, increased.differenceMillis)
        assertEquals(2L, roundedMinutes(increased.previousMillis))
        assertEquals(2L, roundedMinutes(increased.currentMillis))
        assertEquals(1L, roundedMinutes(increased.differenceMillis))
    }

    // F-08-AC-004
    @Test fun displayRoundsSignedHalfMinutesAndRationalDayAverage() {
        val baseline = week(monday.minusWeeks(1), withFirstDay(90_000))
        val decreased = available(week(monday, withFirstDay(60_000)), baseline)
        assertEquals(-30_000L, decreased.differenceMillis)
        assertEquals(-1L, roundedMinutes(decreased.differenceMillis))
        assertEquals(0L, available(week(monday, withFirstDay(90_000)), baseline).differenceMillis)
        assertEquals(0L, roundedMinutes(29_999))
        assertEquals(1L, roundedMinutes(30_000))
        assertEquals(0L, roundedMinutes(-29_999))
        assertEquals(2L, roundedMinutes(90_000))
        assertEquals(0L, week(monday, List(6) { Measurement.Complete(30_000) } + Measurement.Complete(29_999)).average?.displayMinutes)
        assertEquals(1L, week(monday, List(7) { Measurement.Complete(30_000) }).average?.displayMinutes)
    }

    // F-08-AC-004
    @Test fun rejectsMismatchedAppZoneAndNonConsecutiveOrNonMondayWeeks() {
        val baseline = week(monday.minusWeeks(1))
        val cases = listOf(
            week(monday, target = ObservedApp("fixture.two", app.label)) to ComparisonReason.DIFFERENT_APPS,
            week(monday, zone = ZoneId.of("Asia/Seoul")) to ComparisonReason.DIFFERENT_ZONES,
            week(monday.plusWeeks(1)) to ComparisonReason.NON_CONSECUTIVE_WEEKS,
            week(monday.plusDays(1)) to ComparisonReason.NON_CONSECUTIVE_WEEKS,
        )
        for ((current, reason) in cases) {
            assertEquals(WeeklyComparison.Withheld(reason), UsageReport(current, baseline).comparison)
        }
        val onlySixDays = UsageWindow.days(monday, monday.plusDays(6), utc)
        val six = UsagePeriod.synthetic(app, onlySixDays, week(monday).days)
        assertEquals(
            WeeklyComparison.Withheld(ComparisonReason.NON_CONSECUTIVE_WEEKS),
            UsageReport(six, baseline).comparison,
        )
    }

    // F-08-AC-002/004
    @Test fun duplicateDateCannotFillAWeekAndOutOfRangeEntryIsIgnored() {
        val window = UsageWindow.days(monday, monday.plusWeeks(1), utc)
        val records = week(monday).days
        val duplicate = records.dropLast(1) + records.first() + DayUsage(monday.minusDays(1), Measurement.Complete(90))
        val period = UsagePeriod.synthetic(app, window, duplicate)
        assertEquals(5, period.validDays)
        assertTrue(period.days.first().measurement is Measurement.Partial)
        assertTrue(period.days.last().measurement is Measurement.Unmeasured)
        assertEquals(
            WeeklyComparison.Withheld(ComparisonReason.INCOMPLETE_WEEKS),
            UsageReport(period, week(monday.minusWeeks(1))).comparison,
        )
    }

    // F-01-AC-002, F-08-AC-002
    @Test fun discardsAmbiguousAndUnpairedEventsBeforeUnionAndKeepsDistinctClasses() {
        val start = Instant.parse("2026-11-16T00:00:00Z").toEpochMilli()
        val window = UsageWindow(start, start + 3_600_000, utc)
        fun r(at: Long, key: String?) = UsageEvent(start + at, key, EventKind.RESUMED)
        fun p(at: Long, key: String?) = UsageEvent(start + at, key, EventKind.PAUSED)
        val events = listOf(
            p(250_000, "B"), p(180_000, "A"), r(60_000, "A"), r(60_000, "A"), r(120_000, "B"),
            p(30_000, "left-open"), r(300_000, "right-open"),
            r(10_000, "ambiguous"), r(11_000, "ambiguous"), p(90_000, "ambiguous"), p(95_000, "ambiguous"),
            r(280_000, "ambiguous"), p(285_000, "ambiguous"),
            r(500_000, "simultaneous"), p(500_000, "simultaneous"),
            r(400_000, null), p(425_000, null),
            r(-1, "outside-low"), p(35_000, "outside-low"),
            r(300_000, "outside-high"), p(3_600_000, "outside-high"),
        )
        val period = DeviceUsage.observed(app, window, events)
        assertEquals(Measurement.Partial(195_000, MeasurementReason.INCOMPLETE_EVENTS), period.days.single().measurement)
        assertNull(period.average)
        assertEquals(WeeklyComparison.Withheld(ComparisonReason.DEVICE_OBSERVATION), UsageReport(period).comparison)
    }

    // F-08-AC-002
    @Test fun splitsAtLocalMidnightAndUsesElapsedTimeOnBothDstTransitions() {
        val zone = ZoneId.of("America/New_York")
        for ((day, hours) in listOf(LocalDate.parse("2026-03-08") to 23, LocalDate.parse("2026-11-01") to 25)) {
            val midnight = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val nextMidnight = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val window = UsageWindow(midnight - 60_000, nextMidnight + 60_000, zone)
            val period = DeviceUsage.observed(
                app, window, listOf(
                    UsageEvent(window.startMillis, "A", EventKind.RESUMED),
                    UsageEvent(nextMidnight, "A", EventKind.PAUSED),
                ),
            )
            assertEquals(listOf(day.minusDays(1), day, day.plusDays(1)), period.days.map { it.date })
            assertEquals(
                listOf(60_000L, hours * 3_600_000L, null),
                period.days.map { (it.measurement as Measurement.Partial).observedMillis },
            )
        }
    }

    // F-01-AC-003, F-11-AC-002
    @Test fun emptyDeviceResultsAndRevokedResultsNeverProduceObservedZero() {
        val end = Instant.parse("2026-11-16T12:00:00Z").toEpochMilli()
        val window = UsageWindow.last24Hours(end, utc)
        val empty = DeviceUsage.observed(app, window, emptyList())
        val revoked = DeviceUsage.unavailable(app, window, MeasurementReason.ACCESS_REVOKED)
        val denied = DeviceUsage.unavailable(app, window, MeasurementReason.ACCESS_REQUIRED)
        assertEquals(86_400_000L, window.endMillis - window.startMillis)
        assertTrue(empty.days.all { it.measurement == Measurement.Partial(null, MeasurementReason.NO_CONFIRMED_SPANS) })
        assertTrue(revoked.days.all { it.measurement == Measurement.Partial(null, MeasurementReason.ACCESS_REVOKED) })
        assertTrue(denied.days.all { it.measurement == Measurement.Unmeasured(MeasurementReason.ACCESS_REQUIRED) })
        assertEquals(0, empty.validDays)
        assertNull(empty.average)
    }

    private fun withFirstDay(millis: Long) =
        listOf(Measurement.Complete(millis)) + List(6) { Measurement.Complete(0) }

    private fun week(
        start: LocalDate,
        measurements: List<Measurement> = List(7) { Measurement.Complete(60_000) },
        target: ObservedApp = app,
        zone: ZoneId = utc,
    ) = UsagePeriod.synthetic(
        target, UsageWindow.days(start, start.plusWeeks(1), zone),
        measurements.mapIndexed { index, measurement -> DayUsage(start.plusDays(index.toLong()), measurement) },
    )

    private fun available(current: UsagePeriod, previous: UsagePeriod) =
        UsageReport(current, previous).comparison as WeeklyComparison.Available
}
