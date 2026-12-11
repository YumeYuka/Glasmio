import org.gradle.process.ExecOperations
import javax.inject.Inject

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}
android { namespace = "io.github.neoruaa.glasmio.icons" }

val sfComposeVersion = "0.1.2"
val symbolData = configurations.create("symbolData") {
    isCanBeConsumed = false
    isTransitive = false
}
dependencies {
    api(platform("androidx.compose:compose-bom:2026.09.00"))
    api("androidx.compose.ui:ui")
    api("androidx.compose.foundation:foundation:1.12.1")
    api("androidx.compose.material3:material3:1.4.0")
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.github.nevodev:sfcompose") {
        // The packed schema and ink measurements use this renderer's versioned format.
        version { strictly("[$sfComposeVersion]") }
        // Keep the Compose versions selected by Glasmio and its host.
        exclude(group = "androidx.compose", module = "compose-bom")
    }
    add(symbolData.name, "io.github.nevodev:sfcompose-catalog:$sfComposeVersion:build-data@zip")
}

@CacheableTask
abstract class PackageSfComposeAssets @Inject constructor(
    private val execOperations: ExecOperations,
) : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE)
    abstract val packager: RegularFileProperty
    @get:InputFiles @get:PathSensitive(PathSensitivity.NONE)
    abstract val catalog: ConfigurableFileCollection
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE)
    abstract val fontCatalog: RegularFileProperty
    @get:Internal abstract val sourceRoots: ConfigurableFileCollection
    @get:Input val selected: Boolean get() = !sourceRoots.isEmpty
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    val sources get() = sourceRoots.asFileTree.matching { include("**/*.kt", "**/*.java", "**/*.xml") }
    @get:Input abstract val keep: ListProperty<String>
    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val args = listOf(
            "python3", packager.get().asFile.absolutePath,
            "--catalog", catalog.singleFile.absolutePath,
            "--font-catalog", fontCatalog.get().asFile.absolutePath,
            "--output", outputDirectory.get().asFile.absolutePath,
        ) + sourceRoots.files.flatMap { listOf("--source", it.absolutePath) } +
            keep.get().flatMap { listOf("--keep", it) }
        execOperations.exec { commandLine(args) }
    }
}

// YumeBox host: no SF Symbols catalog is packaged. `SfIcon` falls back to the Material resolver when the
// host installs no symbol typeface, so the packed catalog (~76 MB of sfcompose assets) is dead weight here.
