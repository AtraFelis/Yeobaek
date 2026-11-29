package io.yeobaek

import android.content.Context
import android.graphics.Typeface
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import io.yeobaek.domain.ComparisonReason
import io.yeobaek.domain.Measurement
import io.yeobaek.domain.MeasurementReason
import io.yeobaek.domain.Source
import io.yeobaek.domain.UsagePeriod
import io.yeobaek.domain.UsageReport
import io.yeobaek.domain.WeeklyComparison
import io.yeobaek.domain.roundedMinutes
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

internal class UsageReportView(context: Context) : LinearLayout(context) {
    init {
        orientation = VERTICAL
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }

    fun showLoading() {
        removeAllViews()
        line(context.getString(R.string.reading_usage))
    }

    fun show(report: UsageReport) {
        val current = report.current
        if (current.source == Source.DEVICE) {
            showDevice(listOf(current))
            return
        }
        removeAllViews()
        line(context.getString(R.string.synthetic_source), heading = true)
        line(context.getString(R.string.app_choice_format, current.app.label, current.app.packageName))
        line(context.getString(R.string.report_zone, current.window.zone.id))
        report.previous?.let { period(it, R.string.previous_period) }
        period(current, R.string.current_period)
        line(context.getString(R.string.weekly_comparison), heading = true)
        val comparisonWithheld = when (val comparison = report.comparison) {
            is WeeklyComparison.Withheld -> {
                val message = context.getString(R.string.comparison_withheld, reason(comparison.reason))
                line(message)
                message
            }
            is WeeklyComparison.Available -> {
                line(context.getString(
                    R.string.comparison_totals,
                    summaryDuration(comparison.previousMillis, roundedMinutes(comparison.previousMillis)),
                    summaryDuration(comparison.currentMillis, roundedMinutes(comparison.currentMillis)),
                ))
                line(change(comparison.differenceMillis))
                null
            }
        }
        addCalculationBasis(calculationBasis(report, comparisonWithheld))
    }

    fun showDevice(periods: List<UsagePeriod>) {
        removeAllViews()
        val window = periods.first().window
        line(context.getString(R.string.device_source), heading = true)
        line(context.getString(R.string.report_zone, window.zone.id))
        val formatter = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT).withZone(window.zone)
        line(
            context.getString(
                R.string.device_window,
                formatter.format(Instant.ofEpochMilli(window.startMillis)),
                formatter.format(Instant.ofEpochMilli(window.endMillis)),
            ),
            heading = true,
        )
        for (period in periods) {
            line(context.getString(R.string.app_choice_format, period.app.label, period.app.packageName), heading = true)
            measurements(period)
        }
        line(context.getString(R.string.weekly_comparison), heading = true)
        val withheld = context.getString(R.string.comparison_withheld, reason(ComparisonReason.DEVICE_OBSERVATION))
        line(withheld)
        addCalculationBasis(context.getString(R.string.calculation_basis_device) + "\n" + withheld)
    }

    private fun calculationBasis(report: UsageReport, comparisonWithheld: String?): String = buildList {
        add(context.getString(R.string.calculation_basis_synthetic))
        report.previous?.takeIf { it.source == Source.SYNTHETIC }?.let {
            add(context.getString(R.string.calculation_basis_previous_days, it.validDays))
        }
        add(context.getString(R.string.calculation_basis_current_days, report.current.validDays))
        comparisonWithheld?.let { add(it) }
    }.joinToString("\n")

    private fun addCalculationBasis(description: String) {
        val basis = TextView(context).apply {
            id = R.id.calculation_basis
            text = description
            textSize = 15f
            visibility = View.GONE
        }
        val toggle = Button(context).apply {
            id = R.id.calculation_basis_toggle
            setText(R.string.show_calculation_basis)
            stateDescription = context.getString(R.string.calculation_basis_collapsed)
            setOnClickListener {
                val expanded = basis.visibility != View.VISIBLE
                basis.visibility = if (expanded) View.VISIBLE else View.GONE
                setText(if (expanded) R.string.hide_calculation_basis else R.string.show_calculation_basis)
                stateDescription = context.getString(
                    if (expanded) R.string.calculation_basis_expanded else R.string.calculation_basis_collapsed,
                )
            }
        }
        addView(toggle)
        addView(basis)
    }

    private fun period(period: UsagePeriod, heading: Int) {
        val window = period.window
        line(context.getString(heading, window.firstDate.toString(), window.lastDate.toString()), heading = true)
        if (period.source == Source.SYNTHETIC) {
            line(context.getString(R.string.complete_days, period.validDays, period.days.size))
        }
        measurements(period)
    }

    private fun measurements(period: UsagePeriod) {
        val average = period.average
        line(if (average == null) {
            context.getString(R.string.average_unavailable)
        } else {
            context.getString(
                R.string.daily_average,
                summaryDuration(average.totalMillis, average.displayMinutes),
                average.validDays,
            )
        })
        period.days.forEach { line(context.getString(R.string.date_and_measurement, it.date.toString(), measurement(it.measurement))) }
    }

    private fun summaryDuration(millis: Long, minutes: Long): String =
        if (millis > 0 && minutes == 0L) context.getString(R.string.duration_rounded_zero)
        else context.getString(R.string.duration_minutes, minutes)

    private fun measurement(measurement: Measurement): String = when (measurement) {
        is Measurement.Complete -> {
            val minutes = roundedMinutes(measurement.millis)
            when {
                measurement.millis == 0L -> context.getString(R.string.complete_zero)
                minutes == 0L -> context.getString(R.string.complete_under_minute)
                else -> context.getString(R.string.complete_measurement, minutes)
            }
        }
        is Measurement.Unmeasured -> context.getString(R.string.unmeasured, reason(measurement.reason))
        is Measurement.Partial -> {
            val millis = measurement.observedMillis
            if (millis == null) {
                context.getString(R.string.partial_no_duration, reason(measurement.reason))
            } else {
                val minutes = roundedMinutes(millis)
                val observed = if (minutes == 0L) context.getString(R.string.partial_under_minute)
                    else context.getString(R.string.partial_measurement, minutes)
                if (measurement.reason == MeasurementReason.OBSERVED_SPANS_ONLY) observed
                else context.getString(R.string.partial_reason, observed, reason(measurement.reason))
            }
        }
    }

    private fun change(millis: Long): String {
        val minutes = roundedMinutes(millis)
        return when {
            millis == 0L -> context.getString(R.string.comparison_unchanged)
            minutes == 0L && millis > 0 -> context.getString(R.string.comparison_rounded_increase)
            minutes == 0L -> context.getString(R.string.comparison_rounded_decrease)
            millis > 0 -> context.getString(R.string.comparison_increase, minutes)
            else -> context.getString(R.string.comparison_decrease, abs(minutes))
        }
    }

    private fun reason(reason: MeasurementReason): String = when (reason) {
        MeasurementReason.ACCESS_REQUIRED -> context.getString(R.string.reason_access_required)
        MeasurementReason.ACCESS_REVOKED -> context.getString(R.string.reason_access_revoked)
        MeasurementReason.QUERY_UNAVAILABLE -> context.getString(R.string.reason_query_unavailable)
        MeasurementReason.NO_CONFIRMED_SPANS, MeasurementReason.OBSERVED_SPANS_ONLY -> context.getString(R.string.reason_no_spans)
        MeasurementReason.INCOMPLETE_EVENTS -> context.getString(R.string.reason_events_incomplete)
        MeasurementReason.NO_RECORD -> context.getString(R.string.reason_no_record)
        MeasurementReason.INCOMPLETE_RECORD -> context.getString(R.string.reason_incomplete_record)
    }

    private fun reason(reason: ComparisonReason): String = context.getString(when (reason) {
        ComparisonReason.DEVICE_OBSERVATION -> R.string.comparison_device
        ComparisonReason.NEEDS_TWO_WEEKS -> R.string.comparison_needs_two_weeks
        ComparisonReason.DIFFERENT_APPS -> R.string.comparison_different_apps
        ComparisonReason.DIFFERENT_ZONES -> R.string.comparison_different_zones
        ComparisonReason.NON_CONSECUTIVE_WEEKS -> R.string.comparison_non_consecutive
        ComparisonReason.NO_COMPLETE_DAYS -> R.string.comparison_no_complete_days
        ComparisonReason.INCOMPLETE_WEEKS -> R.string.comparison_incomplete_weeks
    })

    private fun line(value: String, heading: Boolean = false) {
        val density = resources.displayMetrics.density
        addView(TextView(context).apply {
            text = value
            textSize = if (heading) 19f else 15f
            isAccessibilityHeading = heading
            if (heading) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, ((if (heading) 16 else 4) * density).toInt(), 0, 0)
        })
    }
}
