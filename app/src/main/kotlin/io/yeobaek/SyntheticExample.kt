package io.yeobaek

import io.yeobaek.domain.DayUsage
import io.yeobaek.domain.Measurement
import io.yeobaek.domain.MeasurementReason
import io.yeobaek.domain.ObservedApp
import io.yeobaek.domain.UsagePeriod
import io.yeobaek.domain.UsageReport
import io.yeobaek.domain.UsageWindow
import java.time.LocalDate
import java.time.ZoneId

internal object SyntheticExample {
    private val zone = ZoneId.of("Asia/Seoul")
    private val firstMonday = LocalDate.of(2026, 11, 9)

    fun report(label: String, includeMissing: Boolean): UsageReport {
        val app = ObservedApp("synthetic.example", label)
        val previous = week(app, firstMonday, completeDays(10, 20, 0, 10, 20, 10, 0))
        val currentDays = completeDays(10, 20, 30, 0, 20, 10, 15).toMutableList()
        if (includeMissing) {
            currentDays[2] = Measurement.Partial(450_000, MeasurementReason.INCOMPLETE_RECORD)
            currentDays[4] = Measurement.Unmeasured(MeasurementReason.NO_RECORD)
        }
        return UsageReport(week(app, firstMonday.plusWeeks(1), currentDays), previous)
    }

    private fun completeDays(vararg minutes: Int): List<Measurement> =
        minutes.map { Measurement.Complete(it * 60_000L) }

    private fun week(app: ObservedApp, monday: LocalDate, days: List<Measurement>): UsagePeriod =
        UsagePeriod.synthetic(
            app,
            UsageWindow.days(monday, monday.plusWeeks(1), zone),
            days.mapIndexed { index, measurement -> DayUsage(monday.plusDays(index.toLong()), measurement) },
        )
}
