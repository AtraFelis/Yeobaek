package io.yeobaek

import android.annotation.TargetApi
import android.app.usage.UsageEvents
import android.app.usage.UsageEvents.Event
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.filters.SdkSuppress
import io.yeobaek.domain.DayUsage
import io.yeobaek.domain.DeviceUsage
import io.yeobaek.domain.EventKind
import io.yeobaek.domain.Measurement
import io.yeobaek.domain.ObservedApp
import io.yeobaek.domain.UsageEvent
import io.yeobaek.domain.UsagePeriod
import io.yeobaek.domain.UsageReport
import io.yeobaek.domain.UsageWindow
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class UsageReportInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    // F-01-AC-001/002/005: this is the builder used by the production OS call.
    @SdkSuppress(minSdkVersion = 35)
    @TargetApi(35)
    @Test fun platformQueryContainsOnlyTheSelectedPackageAndLifecycleEventTypes() {
        val window = UsageWindow(1_000, 5_000, ZoneId.of("Asia/Seoul"))
        val query = AndroidUsageEvents.buildQuery(SelectedUsageQuery(SETTINGS_PACKAGE, window))
        assertEquals(setOf(SETTINGS_PACKAGE), query.packageNames)
        assertEquals(setOf(Event.ACTIVITY_RESUMED, Event.ACTIVITY_PAUSED), query.eventTypes.toSet())
        assertEquals(window.startMillis, query.beginTimeMillis)
        assertEquals(window.endMillis, query.endTimeMillis)
    }

    // F-01-AC-004, F-11-AC-001/002/003/004/005
    @Test fun explicitDemoShowsComparisonThenDistinguishesZeroFromMissingCoverage() {
        withActivity { activity ->
            assertTrue(reportLines(activity).isEmpty())
            val explanation = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                R.string.access_explanation_legacy
            } else {
                R.string.access_explanation
            }
            onMain {
                assertNotNull(activity.findViewById<Spinner>(R.id.app_picker))
                assertFalse(activity.findViewById<Button>(R.id.read_usage).isEnabled)
                assertEquals(
                    getString(explanation),
                    activity.findViewById<TextView>(R.id.access_explanation).text.toString(),
                )
            }
            tap(activity, R.id.open_demo)
            val complete = reportLines(activity)
            assertTrue(getString(R.string.synthetic_source) in complete)
            assertTrue(getString(R.string.previous_period, "2026-11-09", "2026-11-15") in complete)
            assertTrue(getString(R.string.current_period, "2026-11-16", "2026-11-22") in complete)
            assertTrue(getString(R.string.report_zone, "Asia/Seoul") in complete)
            assertEquals(2, complete.count { it == getString(R.string.complete_days, 7, 7) })
            assertTrue(getString(R.string.daily_average, durationMinutes(10), 7) in complete)
            assertTrue(getString(R.string.daily_average, durationMinutes(15), 7) in complete)
            val totals = getString(R.string.comparison_totals, durationMinutes(70), durationMinutes(105))
            assertTrue(totals in complete)
            assertTrue(getString(R.string.comparison_increase, 35) in complete)

            tap(activity, R.id.demo_variant)
            val incomplete = reportLines(activity)
            assertTrue(getString(R.string.complete_days, 5, 7) in incomplete)
            assertTrue(getString(R.string.daily_average, durationMinutes(11), 5) in incomplete)
            assertTrue(incomplete.any { getString(R.string.complete_zero) in it })
            assertTrue(incomplete.any { getString(R.string.reason_no_record) in it })
            assertTrue(incomplete.any { getString(R.string.reason_incomplete_record) in it })
            assertTrue(incomplete.any { getString(R.string.comparison_incomplete_weeks) in it })
            assertFalse(getString(R.string.comparison_increase, 35) in incomplete)
            assertFalse(totals in incomplete)

            tap(activity, R.id.close_report)
            assertTrue(reportLines(activity).isEmpty())
        }
    }

    @Test fun syntheticSummaryDistinguishesRoundedZeroFromMeasuredZeroAndMissing() {
        val app = ObservedApp("synthetic.example", "Example")
        val previousMonday = LocalDate.of(2026, 11, 9)
        val zone = ZoneId.of("Asia/Seoul")
        fun week(firstDay: LocalDate, firstMillis: Long, validDays: Int = 7): UsagePeriod =
            UsagePeriod.synthetic(
                app,
                UsageWindow.days(firstDay, firstDay.plusWeeks(1), zone),
                List(validDays) { day ->
                    DayUsage(firstDay.plusDays(day.toLong()), Measurement.Complete(if (day == 0) firstMillis else 0L))
                },
            )

        withActivity { activity ->
            val currentMonday = previousMonday.plusWeeks(1)
            onMain {
                activity.findViewById<UsageReportView>(R.id.report_content).show(
                    UsageReport(week(currentMonday, 0L), week(previousMonday, 20_000L)),
                )
            }
            val comparison = reportLines(activity)
            val roundedZero = "0분으로 반올림 (30초 미만)"
            val exactZero = durationMinutes(0)
            assertEquals(
                listOf(
                    getString(R.string.daily_average, roundedZero, 7),
                    getString(R.string.daily_average, exactZero, 7),
                    getString(R.string.comparison_totals, roundedZero, exactZero),
                ),
                comparison.filter { it.startsWith("이 기간의 일평균") || it.startsWith("이전 주 총계") },
            )
            assertTrue(getString(R.string.comparison_rounded_decrease) in comparison)

            onMain {
                activity.findViewById<UsageReportView>(R.id.report_content).show(UsageReport(week(currentMonday, 0L, 0)))
            }
            val missing = reportLines(activity)
            assertTrue(getString(R.string.average_unavailable) in missing)
            assertFalse(missing.any { exactZero in it || roundedZero in it })
        }
    }

    // F-01-AC-001/002/003/005, F-11-AC-002
    @Test fun actualUsageAccessShowsOnlySelectedAppAndRevocationDropsSelectionAndResult() {
        assumeTrue("This test changes an app-op and runs on an isolated emulator", shell("getprop ro.kernel.qemu").trim() == "1")
        val launcher = shell("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME")
            .lineSequence()
            .map(String::trim)
            .last { '/' in it }
            .substringBefore('/')
        assertFalse(launcher == SETTINGS_PACKAGE)

        setUsageAccess("ignore")
        try {
            withActivity { activity ->
                assertEquals(getString(R.string.access_required), accessStatus(activity))
                selectPackage(activity, SETTINGS_PACKAGE)
                tap(activity, R.id.read_usage)
                await("denied request is unmeasured") {
                    reportLines(activity).any { getString(R.string.reason_access_required) in it }
                }
                assertFalse(reportLines(activity).any { getString(R.string.complete_zero) in it })

                setUsageAccess("allow")
                await("granted usage-access app-op is reflected in the screen") {
                    accessStatus(activity) == getString(R.string.access_granted)
                }
                val started = System.currentTimeMillis()
                shell("am start -W -a android.settings.SETTINGS")
                SystemClock.sleep(500) // Allow the emulator to resume Settings before moving to Home.
                shell("input keyevent KEYCODE_HOME")
                SystemClock.sleep(500) // Give Home a resumed interval before bringing Yeobaek back.
                shell("am start -W --activity-single-top -n " + context.packageName + "/.MainActivity")
                await("original activity is back in the foreground") {
                    onMain { activity.window.decorView.hasWindowFocus() }
                }
                assertTrue(reportLines(activity).isEmpty())

                val window = UsageWindow(started, System.currentTimeMillis(), ZoneId.systemDefault())
                val fixturePackages = setOf(SETTINGS_PACKAGE, launcher)
                var expectedEvents = emptyList<UsageEvent>()
                await("both fixture packages generated confirmed usage intervals") {
                    val fixtureEvents = platformFixtureEvents(fixturePackages, window)
                    expectedEvents = fixtureEvents[SETTINGS_PACKAGE].orEmpty()
                    fixturePackages.all { packageName ->
                        DeviceUsage.observed(
                            ObservedApp(packageName, "OS fixture"),
                            window,
                            fixtureEvents[packageName].orEmpty(),
                        ).days.any { (it.measurement as Measurement.Partial).observedMillis != null }
                    }
                }
                val device = AndroidUsageEvents(context)
                assertEquals(expectedEvents, device.readEvents(SelectedUsageQuery(SETTINGS_PACKAGE, window)))
                tap(activity, R.id.read_usage)
                await("selected app report contains an observed interval and comparison hold") {
                    val lines = reportLines(activity)
                    getString(R.string.device_source) in lines && lines.any {
                        getString(R.string.partial_under_minute) in it ||
                            getString(R.string.partial_measurement, 1).substringBefore("1") in it
                    } && lines.any { getString(R.string.comparison_device) in it }
                }
                val observed = reportLines(activity)
                assertTrue(observed.any { SETTINGS_PACKAGE in it })
                assertFalse(observed.any { launcher in it })
                assertFalse(observed.any { getString(R.string.complete_zero) in it })

                setUsageAccess("ignore")
                await("revoking the app-op clears the old report and selection") {
                    accessStatus(activity) == getString(R.string.access_revoked) &&
                        reportLines(activity).isEmpty() &&
                        onMain {
                            activity.findViewById<Spinner>(R.id.app_picker).selectedItemPosition == 0 &&
                                !activity.findViewById<Button>(R.id.read_usage).isEnabled
                        }
                }
                assertFalse(SETTINGS_PACKAGE in accessStatus(activity))
            }
        } finally {
            setUsageAccess("default")
        }
    }

    private fun platformFixtureEvents(
        packages: Set<String>,
        window: UsageWindow,
    ): Map<String, List<UsageEvent>> {
        val stats = context.getSystemService(UsageStatsManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return packages.associateWith { packageName ->
                val query = AndroidUsageEvents.buildQuery(SelectedUsageQuery(packageName, window))
                collectFixtureEvents(stats.queryEvents(query), setOf(packageName), window, scoped = true)
                    .getValue(packageName)
            }
        }
        val result = stats.queryEvents(window.startMillis, window.endMillis)
        return collectFixtureEvents(result, packages, window)
    }

    private fun collectFixtureEvents(
        result: UsageEvents?,
        packages: Set<String>,
        window: UsageWindow,
        scoped: Boolean = false,
    ): Map<String, List<UsageEvent>> {
        assertNotNull(result)
        val event = Event()
        val events = packages.associateWith { mutableListOf<UsageEvent>() }
        while (result!!.getNextEvent(event)) {
            val packageEvents = events[event.packageName]
            if (scoped) {
                assertNotNull("The OS returned an unrequested package", packageEvents)
                assertTrue(event.timeStamp in window.startMillis until window.endMillis)
            }
            if (packageEvents == null) continue
            val kind = when (event.eventType) {
                Event.ACTIVITY_RESUMED -> EventKind.RESUMED
                Event.ACTIVITY_PAUSED -> EventKind.PAUSED
                else -> {
                    assertFalse("The OS returned an unrequested event type", scoped)
                    continue
                }
            }
            if (event.timeStamp in window.startMillis until window.endMillis) {
                packageEvents.add(UsageEvent(event.timeStamp, event.className, kind))
            }
        }
        return events
    }

    private fun selectPackage(activity: MainActivity, packageName: String) {
        onMain {
            val picker = activity.findViewById<Spinner>(R.id.app_picker)
            assertEquals(0, picker.selectedItemPosition)
            val index = (1 until picker.count).single {
                picker.getItemAtPosition(it).toString().endsWith(" (" + packageName + ")")
            }
            picker.setSelection(index)
        }
        await("explicit launcher selection enables the read button") {
            onMain { activity.findViewById<Button>(R.id.read_usage).isEnabled }
        }
    }

    private fun withActivity(block: (MainActivity) -> Unit) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setClass(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val activity = instrumentation.startActivitySync(intent) as MainActivity
        try {
            instrumentation.waitForIdleSync()
            block(activity)
        } finally {
            onMain { activity.finish() }
            instrumentation.waitForIdleSync()
        }
    }

    private fun tap(activity: MainActivity, viewId: Int) = onMain {
        val button = activity.findViewById<Button>(viewId)
        assertTrue(button.isEnabled)
        assertTrue(button.performClick())
    }

    private fun reportLines(activity: MainActivity): List<String> = onMain {
        val report = activity.findViewById<LinearLayout>(R.id.report_content)
        (0 until report.childCount).map { (report.getChildAt(it) as TextView).text.toString() }
    }

    private fun accessStatus(activity: MainActivity): String = onMain {
        activity.findViewById<TextView>(R.id.access_status).text.toString()
    }

    private fun getString(id: Int, vararg args: Any): String = context.getString(id, *args)

    private fun durationMinutes(minutes: Long): String = getString(R.string.duration_minutes, minutes)

    private fun setUsageAccess(mode: String) {
        shell("appops set " + context.packageName + " GET_USAGE_STATS " + mode)
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader()
            .use { it.readText() }

    private fun await(description: String, predicate: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 8_000
        do {
            if (predicate()) return
            SystemClock.sleep(50)
        } while (SystemClock.uptimeMillis() < deadline)
        throw AssertionError(description)
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return checkNotNull(result).getOrThrow()
    }

    private companion object {
        const val SETTINGS_PACKAGE = "com.android.settings"
    }
}
