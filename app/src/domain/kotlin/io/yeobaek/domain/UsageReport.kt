package io.yeobaek.domain

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

data class ObservedApp(val packageName: String, val label: String) {
    init {
        require(packageName.isNotBlank())
    }
}

data class UsageWindow(val startMillis: Long, val endMillis: Long, val zone: ZoneId) {
    init {
        require(startMillis < endMillis)
    }

    val firstDate: LocalDate get() = dateAt(startMillis)
    val lastDate: LocalDate get() = dateAt(endMillis - 1)

    internal fun dates() = generateSequence(firstDate) { it.plusDays(1) }.takeWhile { it <= lastDate }

    internal fun midnight(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()

    internal fun isMondayWeek() =
        firstDate.dayOfWeek == DayOfWeek.MONDAY &&
            startMillis == midnight(firstDate) &&
            endMillis == midnight(firstDate.plusWeeks(1))

    private fun dateAt(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    companion object {
        val MAX_DEVICE_WINDOW_MILLIS = Duration.ofHours(24).toMillis()

        fun last24Hours(endMillis: Long, zone: ZoneId) =
            UsageWindow(endMillis - MAX_DEVICE_WINDOW_MILLIS, endMillis, zone)

        fun days(start: LocalDate, endExclusive: LocalDate, zone: ZoneId) = UsageWindow(
            start.atStartOfDay(zone).toInstant().toEpochMilli(),
            endExclusive.atStartOfDay(zone).toInstant().toEpochMilli(),
            zone,
        )
    }
}

enum class Source { DEVICE, SYNTHETIC }

enum class MeasurementReason {
    ACCESS_REQUIRED, ACCESS_REVOKED, QUERY_UNAVAILABLE, NO_CONFIRMED_SPANS,
    OBSERVED_SPANS_ONLY, INCOMPLETE_EVENTS, NO_RECORD, INCOMPLETE_RECORD,
}

sealed interface Measurement {
    data class Complete(val millis: Long) : Measurement {
        init {
            require(millis >= 0)
        }
    }

    data class Partial(val observedMillis: Long?, val reason: MeasurementReason) : Measurement {
        init {
            require(observedMillis == null || observedMillis > 0)
        }
    }

    data class Unmeasured(val reason: MeasurementReason) : Measurement
}

data class DayUsage(val date: LocalDate, val measurement: Measurement)

@ConsistentCopyVisibility
data class DailyAverage internal constructor(val totalMillis: Long, val validDays: Int) {
    val displayMinutes: Long get() = roundedMinutes(totalMillis, validDays)
}

@ConsistentCopyVisibility
data class UsagePeriod private constructor(
    val source: Source,
    val app: ObservedApp,
    val window: UsageWindow,
    val days: List<DayUsage>,
) {
    private val completeDays = days.mapNotNull { it.measurement as? Measurement.Complete }
    internal val totalCompleteMillis = completeDays.sumOf { it.millis }
    val validDays = completeDays.size
    val average = if (validDays == 0) null else DailyAverage(totalCompleteMillis, validDays)

    companion object {
        fun synthetic(app: ObservedApp, window: UsageWindow, records: List<DayUsage>): UsagePeriod {
            val byDate = records.groupBy(DayUsage::date)
            return UsagePeriod(
                Source.SYNTHETIC,
                app,
                window,
                window.dates().map { date -> DayUsage(date, syntheticDay(window, date, byDate[date].orEmpty())) }.toList(),
            )
        }

        private fun syntheticDay(window: UsageWindow, date: LocalDate, records: List<DayUsage>): Measurement {
            if (records.isEmpty()) return Measurement.Complete(0)
            val measurement = records.singleOrNull()?.measurement
                ?: return Measurement.Partial(null, MeasurementReason.INCOMPLETE_RECORD)
            if (measurement is Measurement.Unmeasured) return Measurement.Complete(0)
            if (measurement is Measurement.Complete) {
                val start = window.midnight(date)
                val end = window.midnight(date.plusDays(1))
                if (start < window.startMillis || end > window.endMillis || end <= start || measurement.millis > end - start) {
                    return Measurement.Partial(null, MeasurementReason.INCOMPLETE_RECORD)
                }
            }
            return measurement
        }

        internal fun device(app: ObservedApp, window: UsageWindow, perDay: (LocalDate) -> Measurement) =
            UsagePeriod(Source.DEVICE, app, window, window.dates().map { DayUsage(it, perDay(it)) }.toList())
    }
}

enum class ComparisonReason {
    DEVICE_OBSERVATION, NEEDS_TWO_WEEKS, DIFFERENT_APPS, DIFFERENT_ZONES,
    NON_CONSECUTIVE_WEEKS, NO_COMPLETE_DAYS, INCOMPLETE_WEEKS,
}

sealed interface WeeklyComparison {
    data class Withheld(val reason: ComparisonReason) : WeeklyComparison
    data class Available(val previousMillis: Long, val currentMillis: Long) : WeeklyComparison {
        val differenceMillis = currentMillis - previousMillis
    }
}

data class UsageReport(val current: UsagePeriod, val previous: UsagePeriod? = null) {
    val comparison: WeeklyComparison = when {
        current.source == Source.DEVICE || previous?.source == Source.DEVICE ->
            WeeklyComparison.Withheld(ComparisonReason.DEVICE_OBSERVATION)
        previous == null -> WeeklyComparison.Withheld(ComparisonReason.NEEDS_TWO_WEEKS)
        previous.app.packageName != current.app.packageName -> WeeklyComparison.Withheld(ComparisonReason.DIFFERENT_APPS)
        previous.window.zone != current.window.zone -> WeeklyComparison.Withheld(ComparisonReason.DIFFERENT_ZONES)
        !previous.window.isMondayWeek() || !current.window.isMondayWeek() ||
            previous.window.endMillis != current.window.startMillis ->
            WeeklyComparison.Withheld(ComparisonReason.NON_CONSECUTIVE_WEEKS)
        previous.validDays == 0 || current.validDays == 0 -> WeeklyComparison.Withheld(ComparisonReason.NO_COMPLETE_DAYS)
        previous.validDays != 7 || current.validDays != 7 -> WeeklyComparison.Withheld(ComparisonReason.INCOMPLETE_WEEKS)
        else -> WeeklyComparison.Available(previous.totalCompleteMillis, current.totalCompleteMillis)
    }
}

fun roundedMinutes(millis: Long, days: Int = 1): Long {
    require(days > 0)
    val divisor = 60_000L * days
    val whole = millis / divisor
    val remainder = millis % divisor
    return if (abs(remainder) * 2 < divisor) whole else whole + if (remainder < 0) -1 else 1
}
