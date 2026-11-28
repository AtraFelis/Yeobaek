import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.BuiltArtifactsLoader
import java.io.ByteArrayOutputStream

plugins {
    id("com.android.application")
}

android {
    namespace = "io.yeobaek"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "io.yeobaek"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":domain"))
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
}

abstract class VerifyPackagedPolicy : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val apkDirectory: DirectoryProperty

    @get:Internal
    abstract val artifactsLoader: Property<BuiltArtifactsLoader>

    @get:Internal
    abstract val sdkDirectory: DirectoryProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun verify() {
        val artifacts = checkNotNull(artifactsLoader.get().load(apkDirectory.get())) {
            "Debug APK metadata is missing or unreadable."
        }
        val artifact = checkNotNull(artifacts.elements.singleOrNull()) {
            "Expected exactly one debug APK."
        }
        val apk = File(artifact.outputFile)
        check(apk.isFile) { "Debug APK is missing." }

        val windows = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
        val aapt2Name = if (windows) "aapt2.exe" else "aapt2"
        val aapt2 = sdkDirectory.file("build-tools/36.0.0/$aapt2Name").get().asFile
        check(aapt2.isFile) { "Install Android SDK Build-Tools 36.0.0 to inspect the debug APK." }

        val manifest = readPackagedXml(aapt2, apk, "AndroidManifest.xml", "manifest")
        verifyPermissions(manifest)
        verifyBackupPolicy(aapt2, apk, manifest)
        verifyLauncherQuery(manifest)
        logger.lifecycle("Packaged debug APK policy passed (usage permission, backup, launcher visibility).")
    }

    private fun verifyPermissions(manifest: XmlElement) {
        val allowed = "\"android.permission.PACKAGE_USAGE_STATS\""
        val name = androidAttribute("name")
        val permissions = manifest.children.filter { it.name.startsWith("uses-permission") }
        val unexpected = permissions.filter { it.attributes[name] != allowed }
        check(unexpected.isEmpty()) {
            "Packaged manifest requests disallowed permissions: ${unexpected.map { it.attributes[name] ?: "<missing name>" }}."
        }
        val usagePermission = permissions.singleOrNull()
        check(usagePermission?.name == "uses-permission" && usagePermission.attributes == mapOf(name to allowed)) {
            "Packaged manifest must declare exactly one unrestricted PACKAGE_USAGE_STATS permission."
        }
    }

    private fun verifyBackupPolicy(aapt2: File, apk: File, manifest: XmlElement) {
        val application = checkNotNull(manifest.children.singleOrNull { it.name == "application" }) {
            "Packaged manifest must have exactly one application element."
        }
        check(application.attributes[androidAttribute("allowBackup")] == "false") {
            "Packaged manifest must set android:allowBackup to false."
        }
        check(androidAttribute("backupAgent") !in application.attributes) {
            "Packaged manifest must not declare a custom backup agent."
        }
        val rulesReference = application.attributes[androidAttribute("dataExtractionRules")].orEmpty()
        check(Regex("""@0x[0-9a-fA-F]{8}""").matches(rulesReference)) {
            "Packaged manifest must reference an XML resource for android:dataExtractionRules."
        }

        val rulesId = rulesReference.removePrefix("@")
        val packagedFiles = findPackagedXmlFiles(aapt2, apk, rulesId)
        val transferModes = setOf("cloud-backup", "device-transfer")
        val excludedDomains = setOf(
            "\"root\"", "\"file\"", "\"database\"", "\"sharedpref\"", "\"external\"",
            "\"device_root\"", "\"device_file\"", "\"device_database\"", "\"device_sharedpref\"",
        )
        for (file in packagedFiles) {
            val rules = readPackagedXml(aapt2, apk, file, "data-extraction-rules")
            check(
                rules.attributes.isEmpty() &&
                    rules.children.size == transferModes.size &&
                    rules.children.map { it.name }.toSet() == transferModes
            ) { "Packaged data extraction rules must declare cloud-backup and device-transfer." }
            for (mode in rules.children) {
                val exclusions = mode.children
                check(
                    mode.attributes.isEmpty() &&
                        exclusions.size == excludedDomains.size &&
                        exclusions.map { it.attributes["domain"] }.toSet() == excludedDomains &&
                        exclusions.all {
                            it.name == "exclude" &&
                                it.children.isEmpty() &&
                                it.attributes.keys == setOf("domain", "path") &&
                                it.attributes["path"] == "\".\""
                        }
                ) { "Packaged ${mode.name} rules must exclude the root path of all nine backup domains." }
            }
        }
    }

    private fun findPackagedXmlFiles(aapt2: File, apk: File, resourceId: String): Set<String> {
        val idRecord = Regex("""    resource ${Regex.escape(resourceId)} xml/\S+""")
        val fileRecord = Regex("""      \([^)]*\) \(file\) (res/\S+) type=XML""")
        val records = dump(aapt2, "resources", apk).lines()
        val index = records.indexOfFirst { idRecord.matches(it) }
        check(index >= 0) { "APK resource table has no XML entry for android:dataExtractionRules." }
        val values = records.drop(index + 1).takeWhile { it.startsWith("      ") }
        check(values.any { it.startsWith("      () ") }) {
            "APK resource table has no default XML for android:dataExtractionRules."
        }
        return values.map { record ->
            checkNotNull(fileRecord.matchEntire(record)) {
                "APK data extraction rule resource must point to packaged XML for every configuration."
            }.groupValues[1]
        }.toSet()
    }

    private fun verifyLauncherQuery(manifest: XmlElement) {
        val queries = manifest.children.singleOrNull { it.name == "queries" }
        val intent = queries?.children?.singleOrNull()
        val launcherEntries = mapOf(
            "action" to "\"android.intent.action.MAIN\"",
            "category" to "\"android.intent.category.LAUNCHER\"",
        )
        check(
            queries?.attributes?.isEmpty() == true &&
                intent?.name == "intent" &&
                intent.attributes.isEmpty() &&
                intent.children.map { it.name }.toSet() == launcherEntries.keys &&
                intent.children.size == launcherEntries.size &&
                intent.children.all {
                    it.attributes == mapOf(androidAttribute("name") to launcherEntries[it.name]) &&
                        it.children.isEmpty()
                }
        ) { "Packaged manifest queries must contain only the MAIN/LAUNCHER intent." }
    }

    // AAPT2 prints the binary XML as indented namespace, element, and attribute records.
    // Reject unrecognized records so a parser or SDK format change cannot pass silently.
    private fun readPackagedXml(aapt2: File, apk: File, file: String, rootName: String): XmlElement {
        val roots = mutableListOf<XmlElement>()
        val parents = mutableListOf<XmlElement>()
        val elementRecord = Regex("""E: (\S+) \(line=\d+\)""")
        val attributeRecord = Regex("""A: ([^=(]+)(?:\(0x[0-9a-fA-F]+\))?=(.+)""")
        for (line in dump(aapt2, "xmltree", apk, "--file", file).lineSequence()) {
            val record = line.trimStart()
            val indent = line.length - record.length
            when {
                record.isBlank() || record.startsWith("N: ") -> Unit
                record.startsWith("E: ") -> {
                    val match = checkNotNull(elementRecord.matchEntire(record)) {
                        "Unrecognized AAPT2 XML element."
                    }
                    val element = XmlElement(match.groupValues[1], indent)
                    while (parents.isNotEmpty() && parents.last().indent >= indent) {
                        parents.removeAt(parents.lastIndex)
                    }
                    (parents.lastOrNull()?.children ?: roots).add(element)
                    parents.add(element)
                }
                record.startsWith("A: ") -> {
                    val match = checkNotNull(attributeRecord.matchEntire(record)) {
                        "Unrecognized AAPT2 XML attribute."
                    }
                    val parent = parents.lastOrNull()
                    check(parent != null && indent > parent.indent) { "Unattached AAPT2 XML attribute." }
                    val value = match.groupValues[2].substringBefore(" (Raw: ")
                    check(parent.attributes.put(match.groupValues[1], value) == null) {
                        "Duplicate AAPT2 XML attribute."
                    }
                }
                else -> error("Unrecognized AAPT2 XML record.")
            }
        }
        return checkNotNull(roots.singleOrNull()?.takeIf { it.name == rootName }) {
            "Could not read the expected $rootName root in packaged $file."
        }
    }

    private fun dump(aapt2: File, subcommand: String, apk: File, vararg arguments: String): String {
        val output = ByteArrayOutputStream()
        execOperations.exec {
            commandLine(aapt2, "dump", subcommand, apk, *arguments)
            standardOutput = output
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private fun androidAttribute(name: String) = "http://schemas.android.com/apk/res/android:$name"

    private class XmlElement(val name: String, val indent: Int) {
        val attributes = mutableMapOf<String, String>()
        val children = mutableListOf<XmlElement>()
    }
}

androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        tasks.register<VerifyPackagedPolicy>("verifyDebugApkPolicy") {
            group = "verification"
            description = "Checks permissions, backup, and launcher visibility in the packaged debug APK."
            apkDirectory.set(variant.artifacts.get(SingleArtifact.APK))
            artifactsLoader.set(variant.artifacts.getBuiltArtifactsLoader())
            sdkDirectory.set(sdkComponents.sdkDirectory)
        }
    }
}
