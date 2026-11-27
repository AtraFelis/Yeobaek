package io.yeobaek.domain

enum class EventKind { RESUMED, PAUSED }

data class UsageEvent(val atMillis: Long, val activityClass: String?, val kind: EventKind)

object DeviceUsage {
    fun unavailable(app: ObservedApp, window: UsageWindow, reason: MeasurementReason): UsagePeriod =
        UsagePeriod.device(app, window) {
            if (reason == MeasurementReason.ACCESS_REVOKED) Measurement.Partial(null, reason)
            else Measurement.Unmeasured(reason)
        }

    fun observed(app: ObservedApp, window: UsageWindow, events: List<UsageEvent>): UsagePeriod {
        val (spans, hasIncompleteEvents) = confirmedSpans(window, events)
        val union = unionOf(spans)
        return UsagePeriod.device(app, window) { date ->
            val start = window.midnight(date)
            val end = window.midnight(date.plusDays(1))
            val millis = union.sumOf { span ->
                (minOf(end, span.end) - maxOf(start, span.start)).coerceAtLeast(0)
            }
            val reason = when {
                hasIncompleteEvents -> MeasurementReason.INCOMPLETE_EVENTS
                millis == 0L -> MeasurementReason.NO_CONFIRMED_SPANS
                else -> MeasurementReason.OBSERVED_SPANS_ONLY
            }
            Measurement.Partial(millis.takeIf { it > 0 }, reason)
        }
    }

    private data class Span(val start: Long, val end: Long)

    private fun confirmedSpans(window: UsageWindow, events: List<UsageEvent>): Pair<List<Span>, Boolean> {
        val spans = mutableListOf<Span>()
        val eligible = events.filter { !it.activityClass.isNullOrBlank() && it.atMillis in window.startMillis until window.endMillis }
        var incomplete = eligible.size != events.size

        // The public Android event exposes the class name. Multiple instances of
        // the same class cannot be distinguished. Discard a conflicting run
        // until the observed resumes have drained, then allow a fresh pair.
        for (activityEvents in eligible.distinct().groupBy(UsageEvent::activityClass).values) {
            val times = activityEvents.groupBy(UsageEvent::atMillis).toSortedMap()
            var openCount = 0
            var start: Long? = null
            for ((time, sameTime) in times) {
                val resumes = sameTime.count { it.kind == EventKind.RESUMED }
                val pauses = sameTime.size - resumes
                when {
                    resumes == 1 && pauses == 0 && openCount == 0 -> start = time
                    resumes == 0 && pauses == 1 && start != null -> {
                        spans += Span(start, time)
                        start = null
                    }
                    else -> {
                        incomplete = true
                        start = null
                    }
                }
                openCount = (openCount + resumes - pauses).coerceAtLeast(0)
            }
            if (openCount != 0) incomplete = true
        }
        return spans to incomplete
    }

    private fun unionOf(spans: List<Span>): List<Span> {
        val union = mutableListOf<Span>()
        for (span in spans.sortedBy(Span::start)) {
            val prior = union.lastOrNull()
            if (prior == null || span.start > prior.end) {
                union += span
            } else {
                union[union.lastIndex] = Span(prior.start, maxOf(prior.end, span.end))
            }
        }
        return union
    }
}
