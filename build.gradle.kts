import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    id("com.android.application") version "9.0.1" apply false
    kotlin("jvm") version "2.2.10" apply false
}

val requiredUnitTests = listOf(":domain:test", ":app:testDebugUnitTest")
val requiredChecks = requiredUnitTests + listOf(":app:assembleDebug", ":app:lintDebug", ":app:verifyDebugApkPolicy")

tasks.register("verify") {
    group = "verification"
    description = "Builds the debug APK and checks unit tests, Android lint, and packaged APK policy."
    dependsOn(requiredChecks)

    doLast {
        for (path in requiredChecks) {
            val state = rootProject.tasks.getByPath(path).state
            check(state.executed && !state.noSource && (!state.skipped || state.upToDate)) {
                "$path did not run. Run verify with all required tasks enabled."
            }
        }

        val xml = DocumentBuilderFactory.newInstance().apply {
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }.newDocumentBuilder()

        for (path in requiredUnitTests) {
            val test = rootProject.tasks.getByPath(path) as Test
            check(test.reports.junitXml.required.get()) { "$path JUnit XML reporting is required by verify." }
            val reports = test.reports.junitXml.outputLocation.get().asFile
                .listFiles { file -> file.isFile && file.name.startsWith("TEST-") && file.extension == "xml" }
                .orEmpty()
            val executed = reports.sumOf { report ->
                val suite = xml.parse(report).documentElement
                check(suite.tagName == "testsuite") { "$path produced an unexpected JUnit XML report." }
                check(suite.getAttribute("failures").toInt() == 0 && suite.getAttribute("errors").toInt() == 0) {
                    "$path JUnit XML reports a failure."
                }
                suite.getAttribute("tests").toInt() - suite.getAttribute("skipped").toInt()
            }
            check(executed > 0) { "$path produced no executed unit tests." }
            logger.lifecycle("$path verified $executed unit test(s).")
        }
    }
}
