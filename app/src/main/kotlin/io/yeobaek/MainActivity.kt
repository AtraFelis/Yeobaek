package io.yeobaek

import android.app.Activity
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import io.yeobaek.domain.Measurement
import io.yeobaek.domain.MeasurementReason
import io.yeobaek.domain.ObservedApp
import io.yeobaek.domain.Source
import io.yeobaek.domain.UsageReport
import io.yeobaek.domain.UsageWindow
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.Future

class MainActivity : Activity() {
    private lateinit var device: AndroidUsageEvents
    private lateinit var reader: DeviceReportReader
    private lateinit var picker: Spinner
    private lateinit var accessStatus: TextView
    private lateinit var readButton: Button
    private lateinit var demoVariantButton: Button
    private lateinit var closeButton: Button
    private lateinit var reportView: UsageReportView
    private var selected: ObservedApp? = null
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
        setContentView(buildScreen())
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        device.startWatching(accessListener)
        syncAccess()
    }

    override fun onPause() {
        resumed = false
        device.stopWatching(accessListener)
        clearReport()
        super.onPause()
    }

    override fun onDestroy() {
        worker.shutdownNow()
        selected = null
        super.onDestroy()
    }

    private fun syncAccess(): Boolean {
        val allowed = device.hasAccess()
        val revoked = hasUsageAccess && !allowed
        hasUsageAccess = allowed
        if (revoked) {
            discardForRevocation()
        } else if (allowed) {
            revocationNotice = false
            accessStatus.setText(R.string.access_granted)
        } else if (!revocationNotice) {
            accessStatus.setText(R.string.access_required)
        }
        return allowed
    }

    private fun discardForRevocation() {
        selected = null
        readButton.isEnabled = false
        picker.setSelection(0)
        clearReport()
        revocationNotice = true
        accessStatus.setText(R.string.access_revoked)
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

    private fun readSelectedApp() {
        syncAccess()
        val app = selected ?: return
        clearReport()
        val queryWindow = UsageWindow.last24Hours(System.currentTimeMillis(), ZoneId.systemDefault())
        val requestGeneration = generation
        closeButton.visibility = View.VISIBLE
        reportView.showLoading()
        pending = worker.submit {
            val period = reader.read(app, queryWindow)
            if (!Thread.currentThread().isInterrupted) {
                runOnUiThread {
                    if (!resumed || requestGeneration != generation) return@runOnUiThread
                    val allowed = syncAccess()
                    if (requestGeneration != generation) return@runOnUiThread
                    pending = null
                    val deniedBeforeRead = period.days.all {
                        it.measurement == Measurement.Unmeasured(MeasurementReason.ACCESS_REQUIRED)
                    }
                    val revokedDuringRead = period.days.any {
                        it.measurement == Measurement.Partial(null, MeasurementReason.ACCESS_REVOKED)
                    }
                    if (revokedDuringRead || !allowed && !deniedBeforeRead) {
                        discardForRevocation()
                    } else {
                        showReport(UsageReport(period))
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
            // The report and chosen package must never enter the saved view hierarchy.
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
        picker = buildPicker()
        accessStatus = TextView(this).apply {
            id = R.id.access_status
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        readButton = button(R.string.read_usage, R.id.read_usage) { readSelectedApp() }.apply { isEnabled = false }
        content.addView(TextView(this).apply { setText(R.string.screen_intro) })
        content.addView(TextView(this).apply {
            labelFor = picker.id
            setText(R.string.app_picker_label)
        })
        content.addView(picker)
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

    private fun buildPicker(): Spinner {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .map { ObservedApp(it.packageName, it.loadLabel(packageManager).toString()) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { app: ObservedApp -> app.label }.thenBy { it.packageName })
        val labels = listOf(getString(R.string.choose_app)) + apps.map {
            getString(R.string.app_choice_format, it.label, it.packageName)
        }
        return Spinner(this, Spinner.MODE_DROPDOWN).apply {
            id = R.id.app_picker
            isSaveEnabled = false
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = (48 * resources.displayMetrics.density).toInt()
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item, labels).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                    updateSelection(apps.getOrNull(position - 1))
                }

                override fun onNothingSelected(parent: AdapterView<*>) {
                    updateSelection(null)
                }
            }
        }
    }

    private fun updateSelection(app: ObservedApp?) {
        if (selected == app) return
        selected = app
        readButton.isEnabled = app != null
        clearReport()
    }

    private fun button(label: Int, viewId: Int = View.NO_ID, click: () -> Unit) = Button(this).apply {
        id = viewId
        setText(label)
        setOnClickListener { click() }
    }
}
