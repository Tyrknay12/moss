plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}

// The host /tmp is a small shared tmpfs; keep test scratch files inside the project.
subprojects {
    tasks.withType<Test>().configureEach {
        val tmpDir = layout.buildDirectory.dir("test-tmp").get().asFile
        doFirst { tmpDir.mkdirs() }
        systemProperty("java.io.tmpdir", tmpDir.absolutePath)
        System.getProperty("moss.recordScreenshots")?.let { systemProperty("moss.recordScreenshots", it) }
    }
}
