package io.yeobaek

import android.annotation.TargetApi
import android.app.usage.UsageEvents
import android.app.usage.UsageEvents.Event
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.filters.SdkSuppress
import io.yeobaek.domain.DayUsage
import io.yeobaek.domain.DeviceUsage
import io.yeobaek.domain.EventKind
import io.yeobaek.domain.Measurement
import io.yeobaek.domain.MeasurementReason
import io.yeobaek.domain.ObservedApp
import io.yeobaek.domain.UsageEvent
import io.yeobaek.domain.UsagePeriod
import io.yeobaek.domain.UsageReport
import io.yeobaek.domain.UsageWindow
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class UsageReportInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    // F-01-AC-001/002/005: this is the builder used by the production OS call.
    @SdkSuppress(minSdkVersion = 35)
    @TargetApi(35)
    @Test fun platformQueryContainsOnlyTheSelectedPackagesAndLifecycleEventTypes() {
        val window = UsageWindow(1_000, 5_000, ZoneId.of("Asia/Seoul"))
        val packages = setOf(SETTINGS_PACKAGE, context.packageName)
        val query = AndroidUsageEvents.buildQuery(SelectedUsageQuery(packages, window))
        assertEquals(packages, query.packageNames)
        assertEquals(setOf(Event.ACTIVITY_RESUMED, Event.ACTIVITY_PAUSED), query.eventTypes.toSet())
        assertEquals(window.startMillis, query.beginTimeMillis)
        assertEquals(window.endMillis, query.endTimeMillis)
    }

    // F-11-AC-006/008
    @Test fun syntheticCalculationBasisExplainsCoverageAndResetsWithTheResult() {
        withActivity { activity ->
            tap(activity, R.id.open_demo)
            val complete = reportLines(activity)
            assertCalculationBasisState(activity, expanded = false)
            val completeBasis = expandCalculationBasis(activity)
            assertEquals(
                listOf(
                    getString(R.string.calculation_basis_synthetic),
                    getString(R.string.calculation_basis_previous_days, 7),
                    getString(R.string.calculation_basis_current_days, 7),
                ),
                completeBasis,
            )
            val averageRules = completeBasis.first()
            assertTrue("완전 측정일의 사용시간 합계를 완전 측정일 수로 나눈" in averageRules)
            assertTrue("사용시간이 0분이어도 하루 전체를 측정했다면 포함" in averageRules)
            assertTrue("미측정일과 부분 누락일은 합계와 일수에서 제외" in averageRules)
            assertTrue("완전 측정일이 없으면 일평균을 보류" in averageRules)
            assertEquals(complete, reportLines(activity))
            tap(activity, R.id.calculation_basis_toggle)
            assertCalculationBasisState(activity, expanded = false)
            expandCalculationBasis(activity)

            tap(activity, R.id.demo_variant)
            val incomplete = reportLines(activity)
            val withheld = getString(R.string.comparison_withheld, getString(R.string.comparison_incomplete_weeks))
            assertTrue(withheld in incomplete)
            assertCalculationBasisState(activity, expanded = false)
            assertEquals(
                listOf(
                    getString(R.string.calculation_basis_synthetic),
                    getString(R.string.calculation_basis_previous_days, 7),
                    getString(R.string.calculation_basis_current_days, 5),
                    withheld,
                ),
                expandCalculationBasis(activity),
            )
            assertEquals(incomplete, reportLines(activity))
            tap(activity, R.id.close_report)
            assertCalculationBasisRemoved(activity)
        }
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
                assertNotNull(activity.findViewById<Button>(R.id.app_picker))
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
            assertEquals(
                listOf(
                    getString(R.string.calculation_basis_synthetic),
                    getString(R.string.calculation_basis_current_days, 0),
                    getString(R.string.comparison_withheld, getString(R.string.comparison_needs_two_weeks)),
                ),
                expandCalculationBasis(activity),
            )
        }
    }

    // F-11-AC-007
    @Test fun deviceCalculationBasisExplainsObservedSpansAndTheLimitOnCoverage() {
        val app = ObservedApp("synthetic.device", "Example")
        val date = LocalDate.of(2026, 11, 16)
        val window = UsageWindow.days(date, date.plusDays(1), ZoneId.of("Asia/Seoul"))
        val events = listOf(
            UsageEvent(window.startMillis + 60_000L, "ExampleActivity", EventKind.RESUMED),
            UsageEvent(window.startMillis + 120_000L, "ExampleActivity", EventKind.PAUSED),
        )
        val partial = DeviceUsage.observed(app, window, events)
        val unmeasured = DeviceUsage.unavailable(app, window, MeasurementReason.QUERY_UNAVAILABLE)
        val withheld = getString(R.string.comparison_withheld, getString(R.string.comparison_device))
        val cases = listOf(
            partial to getString(R.string.partial_measurement, 1),
            unmeasured to getString(R.string.unmeasured, getString(R.string.reason_query_unavailable)),
        )

        withActivity { activity ->
            for ((period, measurement) in cases) {
                onMain { activity.findViewById<UsageReportView>(R.id.report_content).show(UsageReport(period)) }
                val summary = reportLines(activity)
                assertTrue(getString(R.string.device_source) in summary)
                assertTrue(getString(R.string.device_window, "2026-11-16 00:00:00", "2026-11-17 00:00:00") in summary)
                assertTrue(getString(R.string.date_and_measurement, date.toString(), measurement) in summary)
                assertTrue(withheld in summary)
                assertCalculationBasisState(activity, expanded = false)
                val basis = expandCalculationBasis(activity)
                assertEquals(listOf(getString(R.string.calculation_basis_device), withheld), basis)
                assertTrue("시작과 종료가 모두 확인된 구간의 사용시간만 합산" in basis.first())
                assertTrue("조회 기간 전체를 측정했는지는 확인할 수 없습니다" in basis.first())
                assertEquals(summary, reportLines(activity))
            }
        }
    }

    // F-01-AC-001/002/003/005, F-11-AC-002/006/007
    @Test fun actualUsageAccessShowsOnlySelectedAppsAndRevocationDropsSelectionAndResult() {
        assumeTrue("This test changes an app-op and runs on an isolated emulator", shell("getprop ro.kernel.qemu").trim() == "1")
        val selected = setOf(SETTINGS_PACKAGE, CONTACTS_PACKAGE)
        assertEquals(2, selected.size)
        assertFalse(context.packageName in selected)

        val store = SelectedAppsStore(context)
        assertTrue(store.write(emptySet()))
        setUsageAccess("ignore")
        try {
            val started = System.currentTimeMillis()
            withActivity { activity ->
                assertEquals(getString(R.string.access_required), accessStatus(activity))
                selectPackages(activity, selected)
                assertFalse(store.containsSelection())
                tap(activity, R.id.read_usage)
                await("denied request is unmeasured") {
                    reportLines(activity).any { getString(R.string.reason_access_required) in it }
                }
                assertFalse(reportLines(activity).any { getString(R.string.complete_zero) in it })
                assertCalculationBasisState(activity, expanded = false)
                val withheld = getString(R.string.comparison_withheld, getString(R.string.comparison_device))
                val basis = listOf(getString(R.string.calculation_basis_device), withheld)
                assertEquals(basis, expandCalculationBasis(activity))

                setUsageAccess("allow")
                await("granted usage-access app-op is reflected in the screen") {
                    accessStatus(activity) == getString(R.string.access_granted)
                }
                selectPackages(activity, selected)
                assertEquals(selected, store.read())
                shell("am start -W -a android.settings.SETTINGS")
                SystemClock.sleep(500) // Allow the emulator to resume Settings before moving to Home.
                shell("am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p $CONTACTS_PACKAGE")
                SystemClock.sleep(1_100) // Give Contacts a separate resumed interval before bringing Yeobaek back.
                shell("am start -W --activity-single-top -n " + context.packageName + "/.MainActivity")
                await("original activity is back in the foreground") {
                    onMain { activity.window.decorView.hasWindowFocus() }
                }
                assertTrue(reportLines(activity).isEmpty())

                val window = UsageWindow(started, System.currentTimeMillis(), ZoneId.systemDefault())
                val fixturePackages = selected + context.packageName
                var expectedEvents = emptyMap<String, List<UsageEvent>>()
                await("both selected apps and unselected Yeobaek generated confirmed usage intervals") {
                    val fixtureEvents = platformFixtureEvents(fixturePackages, window)
                    expectedEvents = fixtureEvents.filterKeys { it in selected }
                    fixturePackages.all { packageName ->
                        DeviceUsage.observed(
                            ObservedApp(packageName, "OS fixture"),
                            window,
                            fixtureEvents[packageName].orEmpty(),
                        ).days.any { (it.measurement as Measurement.Partial).observedMillis != null }
                    }
                }
                val device = AndroidUsageEvents(context)
                assertEquals(expectedEvents, device.readEvents(SelectedUsageQuery(selected, window)))
                tap(activity, R.id.read_usage)
                await("each selected app report contains an observed interval and comparison hold") {
                    val lines = reportLines(activity)
                    getString(R.string.device_source) in lines &&
                        lines.any { getString(R.string.comparison_device) in it }
                }
                val observed = reportLines(activity)
                assertTrue(selected.all { packageName -> observed.any { it.endsWith("($packageName)") } })
                assertFalse(observed.any { it.endsWith("(${context.packageName})") })
                assertFalse(observed.any { getString(R.string.complete_zero) in it })
                val headings = observed.indices.filter { index ->
                    selected.any { packageName -> observed[index].endsWith("($packageName)") }
                } + observed.indexOf(getString(R.string.weekly_comparison))
                val partialPrefix = getString(R.string.partial_measurement, 1)
                    .substringBefore(getString(R.string.duration_minutes, 1))
                for ((from, to) in headings.zipWithNext()) {
                    assertTrue(
                        "Expected observed duration in ${observed[from]}",
                        observed.subList(from + 1, to).any { partialPrefix in it },
                    )
                }
                val windowPrefix = getString(R.string.device_window, "__", "__").substringBefore("__")
                assertEquals(1, observed.count { it.startsWith(windowPrefix) })
                assertEquals(1, observed.count { it == getString(R.string.report_zone, window.zone.id) })
                assertEquals(mapOf("package_names" to selected), context.getSharedPreferences("managed_apps", 0).all)
                assertCalculationBasisState(activity, expanded = false)
                assertEquals(basis, expandCalculationBasis(activity))

                onMain {
                    assertTrue(activity.findViewById<Button>(R.id.read_usage).performClick())
                    assertNull(activity.findViewById<View>(R.id.calculation_basis))
                    assertTrue(activity.findViewById<Button>(R.id.close_report).performClick())
                }
                assertTrue(reportLines(activity).isEmpty())
                assertCalculationBasisRemoved(activity)

                onMain {
                    activity.findViewById<Button>(R.id.read_usage).performClick()
                    activity.findViewById<Button>(R.id.app_picker).performClick()
                    appCheckbox(activity, CONTACTS_PACKAGE).performClick()
                    activity.findViewById<Button>(R.id.apply_app_selection).performClick()
                }
                assertEquals(setOf(SETTINGS_PACKAGE), store.read())
                assertTrue(reportLines(activity).isEmpty())
                selectPackages(activity, selected)
                tap(activity, R.id.read_usage)
                await("new query displays a report after cancellation") {
                    getString(R.string.device_source) in reportLines(activity)
                }
                assertCalculationBasisState(activity, expanded = false)
                assertEquals(basis, expandCalculationBasis(activity))

                setUsageAccess("ignore")
                await("revoking the app-op clears the old report and selection") {
                    accessStatus(activity) == getString(R.string.access_revoked) &&
                        reportLines(activity).isEmpty() &&
                        onMain {
                            !activity.findViewById<Button>(R.id.read_usage).isEnabled
                        } && !store.containsSelection()
                }
                assertCalculationBasisRemoved(activity)
                assertFalse(SETTINGS_PACKAGE in accessStatus(activity))
            }
        } finally {
            setUsageAccess("default")
            store.write(emptySet())
        }
    }

    @Test fun reopeningPickerPrunesAppsThatBecameUnavailableWhileActive() {
        assumeTrue("This test changes a fixture app's enabled state on an isolated emulator", shell("getprop ro.kernel.qemu").trim() == "1")
        val store = SelectedAppsStore(context)
        setUsageAccess("allow")
        try {
            assertTrue(store.write(emptySet()))
            withActivity { activity ->
                selectPackages(activity, setOf(SETTINGS_PACKAGE, CONTACTS_PACKAGE))
                val disabled = shell("pm disable-user --user 0 $CONTACTS_PACKAGE")
                assertTrue(disabled, "disabled-user" in disabled)
                tap(activity, R.id.app_picker)
                onMain {
                    val candidates = activity.findViewById<LinearLayout>(R.id.app_candidates)
                    assertNull(candidates.findViewWithTag<CheckBox>(CONTACTS_PACKAGE))
                }
                tap(activity, R.id.cancel_app_selection)
                assertEquals(setOf(SETTINGS_PACKAGE), store.read())
                shell("pm default-state --user 0 $CONTACTS_PACKAGE")
                tap(activity, R.id.app_picker)
                assertFalse(onMain { appCheckbox(activity, CONTACTS_PACKAGE).isChecked })
                tap(activity, R.id.cancel_app_selection)
            }
        } finally {
            shell("pm default-state --user 0 $CONTACTS_PACKAGE")
            setUsageAccess("default")
            store.write(emptySet())
        }
    }

    // F-01-AC-006/009/010: only confirmed identifiers survive an activity restart.
    @Test fun confirmedSelectionPersistsButCancelledEditsAndRevokedAccessDoNot() {
        assumeTrue("This test changes an app-op and runs on an isolated emulator", shell("getprop ro.kernel.qemu").trim() == "1")
        val store = SelectedAppsStore(context)
        assertTrue(store.write(emptySet()))
        setUsageAccess("allow")
        val selected = setOf(SETTINGS_PACKAGE, context.packageName)
        try {
            withActivity { activity ->
                selectPackages(activity, selected)
                assertEquals(selected, store.read())
                tap(activity, R.id.app_picker)
                onMain { appCheckbox(activity, SETTINGS_PACKAGE).performClick() }
                tap(activity, R.id.cancel_app_selection)
                assertEquals(selected, store.read())
                assertTrue(onMain { activity.findViewById<Button>(R.id.read_usage).isEnabled })
            }

            val preferences = context.getSharedPreferences("managed_apps", 0)
            assertEquals(mapOf("package_names" to selected), preferences.all)
            val file = File(context.applicationInfo.dataDir, "shared_prefs/managed_apps.xml")
            assertTrue("The selection must reach the device file", file.isFile)
            assertTrue(selected.all { it in file.readText() })

            assertTrue(store.write(selected + "fixture.unavailable"))
            withActivity { activity ->
                assertEquals(selected, store.read())
                assertTrue(reportLines(activity).isEmpty())
                tap(activity, R.id.app_picker)
                onMain {
                    assertTrue(selected.all { appCheckbox(activity, it).isChecked })
                }
                tap(activity, R.id.clear_app_selection)
                tap(activity, R.id.apply_app_selection)
                assertEquals(emptySet<String>(), store.read())
                assertFalse(onMain { activity.findViewById<Button>(R.id.read_usage).isEnabled })
                assertTrue(reportLines(activity).isEmpty())
                selectPackages(activity, selected)
            }

            setUsageAccess("ignore")
            withActivity { activity ->
                assertFalse(store.containsSelection())
                assertTrue(reportLines(activity).isEmpty())
                assertFalse(onMain { activity.findViewById<Button>(R.id.read_usage).isEnabled })
            }
            setUsageAccess("allow")
            assertTrue(preferences.edit().putString("package_names", "wrong type").commit())
            withActivity { activity ->
                assertFalse(store.containsSelection())
                assertFalse(onMain { activity.findViewById<Button>(R.id.read_usage).isEnabled })
                assertTrue(reportLines(activity).isEmpty())
            }
        } finally {
            setUsageAccess("default")
            store.write(emptySet())
        }
    }

    private fun platformFixtureEvents(
        packages: Set<String>,
        window: UsageWindow,
    ): Map<String, List<UsageEvent>> {
        val stats = context.getSystemService(UsageStatsManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return packages.associateWith { packageName ->
                val query = AndroidUsageEvents.buildQuery(SelectedUsageQuery(setOf(packageName), window))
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

    private fun selectPackages(activity: MainActivity, packageNames: Set<String>) {
        tap(activity, R.id.app_picker)
        tap(activity, R.id.clear_app_selection)
        onMain {
            for (packageName in packageNames) {
                val checkbox = appCheckbox(activity, packageName)
                checkbox.performClick()
                assertTrue(checkbox.isChecked)
            }
        }
        tap(activity, R.id.apply_app_selection)
        await("explicit launcher selection enables the read button") {
            onMain { activity.findViewById<Button>(R.id.read_usage).isEnabled }
        }
    }

    private fun appCheckbox(activity: MainActivity, packageName: String): CheckBox =
        checkNotNull(activity.findViewById<LinearLayout>(R.id.app_candidates).findViewWithTag(packageName))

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
        (0 until report.childCount)
            .map { report.getChildAt(it) as TextView }
            .filter { it.id != R.id.calculation_basis_toggle && it.id != R.id.calculation_basis }
            .map { it.text.toString() }
    }

    private fun assertCalculationBasisState(activity: MainActivity, expanded: Boolean) = onMain {
        val toggle = activity.findViewById<Button>(R.id.calculation_basis_toggle)
        val basis = activity.findViewById<TextView>(R.id.calculation_basis)
        assertEquals(View.VISIBLE, toggle.visibility)
        assertEquals(if (expanded) View.VISIBLE else View.GONE, basis.visibility)
        val label = if (expanded) R.string.hide_calculation_basis else R.string.show_calculation_basis
        val state = if (expanded) R.string.calculation_basis_expanded else R.string.calculation_basis_collapsed
        assertEquals(getString(label), toggle.text.toString())
        assertEquals(getString(state), toggle.stateDescription.toString())
    }

    private fun expandCalculationBasis(activity: MainActivity): List<String> {
        tap(activity, R.id.calculation_basis_toggle)
        assertCalculationBasisState(activity, expanded = true)
        return onMain { activity.findViewById<TextView>(R.id.calculation_basis).text.toString().lines() }
    }

    private fun assertCalculationBasisRemoved(activity: MainActivity) = onMain {
        assertNull(activity.findViewById<View>(R.id.calculation_basis_toggle))
        assertNull(activity.findViewById<View>(R.id.calculation_basis))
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
        const val CONTACTS_PACKAGE = "com.google.android.contacts"
    }
}
