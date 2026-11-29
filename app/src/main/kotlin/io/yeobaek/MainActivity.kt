package io.yeobaek

import android.app.Activity
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import io.yeobaek.domain.Measurement
import io.yeobaek.domain.MeasurementReason
import io.yeobaek.domain.ObservedApp
import io.yeobaek.domain.Source
import io.yeobaek.domain.UsagePeriod
import io.yeobaek.domain.UsageReport
import io.yeobaek.domain.UsageWindow
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.Future

class MainActivity : Activity() {
    private lateinit var device: AndroidUsageEvents
    private lateinit var reader: DeviceReportReader
    private lateinit var selectionStore: SelectedAppsStore
    private lateinit var selectionSummary: TextView
    private lateinit var selectionError: TextView
    private lateinit var selectionEditor: LinearLayout
    private lateinit var candidateList: LinearLayout
    private lateinit var accessStatus: TextView
    private lateinit var readButton: Button
    private lateinit var demoVariantButton: Button
    private lateinit var closeButton: Button
    private lateinit var reportView: UsageReportView
    private var selected = emptyList<ObservedApp>()
    private var selectionInitialized = false
    private var selectionWriteFailed = false
    private var pendingRevocationCleanup = false
    private var includeMissingDemo = false
    private var resumed = false
    private var hasUsageAccess = false
    private var revocationNotice = false
    private var generation = 0L
    private var pending: Future<*>? = null
    private val worker = Executors.newSingleThreadExecutor()

    private val accessListener = AppOpsManager.OnOpChangedListener { _, _ ->
        runOnUiThread { if (resumed) syncAccess() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        device = AndroidUsageEvents(applicationContext)
        reader = DeviceReportReader(device)
        selectionStore = SelectedAppsStore(applicationContext)
        setContentView(buildScreen())
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        device.startWatching(accessListener)
        if (syncAccess()) {
            if (selectionInitialized) reconcileSelection() else restoreSelection()
        }
        selectionInitialized = true
    }

    override fun onPause() {
        resumed = false
        device.stopWatching(accessListener)
        closeEditor()
        clearReport()
        super.onPause()
    }

    override fun onDestroy() {
        worker.shutdownNow()
        selected = emptyList()
        super.onDestroy()
    }

    private fun syncAccess(): Boolean {
        val allowed = device.hasAccess()
        val revoked = hasUsageAccess && !allowed
        hasUsageAccess = allowed
        if (revoked || pendingRevocationCleanup || (!allowed && selectionStore.containsSelection())) {
            discardForRevocation()
            if (!allowed || pendingRevocationCleanup) return false
        }
        if (allowed) {
            revocationNotice = false
            accessStatus.setText(R.string.access_granted)
        } else if (!revocationNotice) {
            accessStatus.setText(R.string.access_required)
        }
        return allowed
    }

    private fun discardForRevocation() {
        selected = emptyList()
        pendingRevocationCleanup = !saveSelection(emptySet())
        closeEditor()
        updateSelectionSummary()
        clearReport()
        revocationNotice = true
        accessStatus.setText(
            if (pendingRevocationCleanup) R.string.access_revoked_cleanup_pending else R.string.access_revoked,
        )
    }

    private fun openSettings() {
        try {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.settings_unavailable, Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, R.string.settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun readSelectedApps() {
        val allowedBeforeRead = syncAccess()
        if (allowedBeforeRead) reconcileSelection()
        val apps = selected
        if (apps.isEmpty() || selectionWriteFailed || selectionEditor.visibility == View.VISIBLE) return
        clearReport()
        val queryWindow = UsageWindow.last24Hours(System.currentTimeMillis(), ZoneId.systemDefault())
        val requestGeneration = generation
        closeButton.visibility = View.VISIBLE
        reportView.showLoading()
        pending = worker.submit {
            val periods = reader.read(apps, queryWindow)
            if (!Thread.currentThread().isInterrupted) {
                runOnUiThread {
                    if (!resumed || requestGeneration != generation) return@runOnUiThread
                    val allowed = syncAccess()
                    if (requestGeneration != generation) return@runOnUiThread
                    pending = null
                    val deniedBeforeRead = periods.all { period ->
                        period.days.all { it.measurement == Measurement.Unmeasured(MeasurementReason.ACCESS_REQUIRED) }
                    }
                    val revokedDuringRead = periods.any { period ->
                        period.days.any { it.measurement == Measurement.Partial(null, MeasurementReason.ACCESS_REVOKED) }
                    }
                    if (revokedDuringRead || !allowed && !deniedBeforeRead) {
                        discardForRevocation()
                    } else {
                        showDeviceReport(periods)
                    }
                }
            }
        }
    }

    private fun showDemo(includeMissing: Boolean) {
        clearReport()
        includeMissingDemo = includeMissing
        showReport(SyntheticExample.report(getString(R.string.demo_app), includeMissing))
    }

    private fun showReport(report: UsageReport) {
        reportView.show(report)
        closeButton.visibility = View.VISIBLE
        demoVariantButton.visibility = if (report.current.source == Source.SYNTHETIC) View.VISIBLE else View.GONE
        demoVariantButton.setText(if (includeMissingDemo) R.string.show_complete_demo else R.string.show_incomplete_demo)
    }

    private fun showDeviceReport(periods: List<UsagePeriod>) {
        reportView.showDevice(periods)
        closeButton.visibility = View.VISIBLE
        demoVariantButton.visibility = View.GONE
    }

    private fun invalidateRead() {
        generation++
        pending?.cancel(true)
        pending = null
    }

    private fun clearReport() {
        invalidateRead()
        reportView.removeAllViews()
        demoVariantButton.visibility = View.GONE
        closeButton.visibility = View.GONE
    }

    private fun buildScreen(): ScrollView {
        val space = (24 * resources.displayMetrics.density).toInt()
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(space, space, space, space)
            isSaveEnabled = false
        }
        demoVariantButton = button(R.string.show_incomplete_demo, R.id.demo_variant) {
            showDemo(!includeMissingDemo)
        }.apply { visibility = View.GONE }
        closeButton = button(R.string.close_report, R.id.close_report) { clearReport() }.apply { visibility = View.GONE }
        reportView = UsageReportView(this).apply { id = R.id.report_content }
        content.addView(TextView(this).apply {
            setText(R.string.screen_title)
            textSize = 28f
            isAccessibilityHeading = true
        })
        addDeviceControls(content)
        content.addView(button(R.string.open_demo, R.id.open_demo) { showDemo(false) })
        content.addView(demoVariantButton)
        content.addView(closeButton)
        content.addView(reportView)
        return ScrollView(this).apply {
            // The report and temporary selection stay outside Android view state.
            isSaveEnabled = false
            isSaveFromParentEnabled = false
            isFillViewport = true
            addView(content)
            setOnApplyWindowInsetsListener { view, insets ->
                val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
                insets
            }
        }
    }

    private fun addDeviceControls(content: LinearLayout) {
        accessStatus = TextView(this).apply {
            id = R.id.access_status
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        readButton = button(R.string.read_usage, R.id.read_usage, ::readSelectedApps).apply { isEnabled = false }
        selectionSummary = TextView(this).apply {
            id = R.id.selection_summary
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            setText(R.string.no_apps_selected)
        }
        selectionError = TextView(this).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            setText(R.string.selection_save_failed)
            visibility = View.GONE
        }
        selectionEditor = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        candidateList = LinearLayout(this).apply {
            id = R.id.app_candidates
            orientation = LinearLayout.VERTICAL
        }
        selectionEditor.addView(candidateList)
        selectionEditor.addView(button(R.string.clear_app_selection, R.id.clear_app_selection) {
            for (index in 0 until candidateList.childCount) {
                (candidateList.getChildAt(index) as CheckBox).isChecked = false
            }
        })
        selectionEditor.addView(button(R.string.apply_app_selection, R.id.apply_app_selection, ::applySelection))
        selectionEditor.addView(button(R.string.cancel_app_selection, R.id.cancel_app_selection, ::closeEditor))
        content.addView(TextView(this).apply { setText(R.string.screen_intro) })
        content.addView(selectionSummary)
        content.addView(button(R.string.choose_apps, R.id.app_picker, ::openEditor))
        content.addView(selectionEditor)
        content.addView(selectionError)
        content.addView(TextView(this).apply { setText(R.string.selection_storage_explanation) })
        content.addView(TextView(this).apply {
            id = R.id.access_explanation
            setText(
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                    R.string.access_explanation_legacy
                } else {
                    R.string.access_explanation
                },
            )
        })
        content.addView(accessStatus)
        content.addView(button(R.string.access_settings) { openSettings() })
        content.addView(readButton)
    }

    private fun launchableApps(): List<ObservedApp> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .map { ObservedApp(it.packageName, it.loadLabel(packageManager).toString()) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { app: ObservedApp -> app.label }.thenBy { it.packageName })
    }

    private fun openEditor() {
        if (selectionEditor.visibility == View.VISIBLE) return
        val allowed = syncAccess()
        val available = launchableApps()
        reconcileSelection(available, persist = allowed)
        val selectedNames = packageNames(selected)
        for (app in available) {
            candidateList.addView(CheckBox(this).apply {
                tag = app.packageName
                text = getString(R.string.app_choice_format, app.label, app.packageName)
                isChecked = app.packageName in selectedNames
                minimumHeight = (48 * resources.displayMetrics.density).toInt()
            })
        }
        selectionEditor.visibility = View.VISIBLE
        updateReadButton()
    }

    private fun applySelection() {
        val allowed = syncAccess()
        if (selectionEditor.visibility != View.VISIBLE || pendingRevocationCleanup) return
        val checked = buildSet {
            for (index in 0 until candidateList.childCount) {
                val candidate = candidateList.getChildAt(index) as CheckBox
                if (candidate.isChecked) add(candidate.tag as String)
            }
        }
        val apps = launchableApps().filter { it.packageName in checked }
        if (allowed && !saveSelection(packageNames(apps))) {
            clearReport()
            updateReadButton()
            return
        }
        updateSelection(apps)
        closeEditor()
    }

    private fun closeEditor() {
        selectionEditor.visibility = View.GONE
        candidateList.removeAllViews()
        updateReadButton()
    }

    private fun restoreSelection() {
        val saved = selectionStore.read()
        val available = launchableApps().filter { it.packageName in saved.orEmpty() }
        if (saved != packageNames(available) && !saveSelection(packageNames(available))) return
        updateSelection(available)
    }

    private fun reconcileSelection(apps: List<ObservedApp> = launchableApps(), persist: Boolean = true) {
        if (selected.isEmpty()) return
        val selectedNames = packageNames(selected)
        val available = apps.filter { it.packageName in selectedNames }
        val names = packageNames(available)
        if (persist && names != selectedNames && selectionStore.containsSelection()) saveSelection(names)
        updateSelection(available)
    }

    private fun saveSelection(names: Set<String>): Boolean {
        val saved = selectionStore.write(names)
        selectionWriteFailed = !saved
        selectionError.visibility = if (saved) View.GONE else View.VISIBLE
        updateReadButton()
        return saved
    }

    private fun packageNames(apps: List<ObservedApp>): Set<String> =
        apps.mapTo(mutableSetOf(), ObservedApp::packageName)

    private fun updateSelection(apps: List<ObservedApp>) {
        if (selected == apps) return
        selected = apps
        updateSelectionSummary()
        clearReport()
    }

    private fun updateSelectionSummary() {
        selectionSummary.text = if (selected.isEmpty()) {
            getString(R.string.no_apps_selected)
        } else {
            getString(R.string.selected_apps_summary, selected.size, selected.joinToString { it.label })
        }
        updateReadButton()
    }

    private fun updateReadButton() {
        readButton.isEnabled = selected.isNotEmpty() && !selectionWriteFailed && selectionEditor.visibility != View.VISIBLE
    }

    private fun button(label: Int, viewId: Int = View.NO_ID, click: () -> Unit) = Button(this).apply {
        id = viewId
        setText(label)
        setOnClickListener { click() }
    }
}
