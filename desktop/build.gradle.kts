import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.ksp)
}

val windowsVersion = "1.0.1"

// Platform-neutral code is compiled straight from the Android app, so a fix there reaches both.
val androidSources = "../app/src/main/java"
val sharedFiles = listOf(
    "com/retrohub/tv/data/Entities.kt",
    "com/retrohub/tv/data/Daos.kt",
    "com/retrohub/tv/data/CoreCatalog.kt",
    "com/retrohub/tv/data/ExtraSystems.kt",
    "com/retrohub/tv/data/SystemPresets.kt",
    "com/retrohub/tv/detect/Discovery.kt",
    "com/retrohub/tv/i18n/**",
    "com/retrohub/tv/metadata/MetadataMatcher.kt",
    "com/retrohub/tv/metadata/RdbReader.kt",
    "com/retrohub/tv/saves/ProfileSaves.kt",
    "com/retrohub/tv/saves/Netplay.kt",
    "com/retrohub/tv/storage/StoragePaths.kt",
    "com/retrohub/tv/ui/Navigation.kt",
)

// Only the listed files are copied (not the whole Android tree), so KSP and the compiler see nothing else.
val sharedSources = tasks.register<Sync>("syncSharedSources") {
    from(androidSources) { include(sharedFiles) }
    into(layout.buildDirectory.dir("shared-src"))
}

sourceSets {
    main {
        kotlin.srcDir(sharedSources)
        // The controller logo is drawn from the same vector the Android app uses.
        resources.srcDir("../app/src/main/res/drawable")
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.room.runtime.jvm)
    implementation(libs.sqlite.bundled)
    implementation(libs.coroutines.swing)
    implementation(libs.coil3.compose)
    implementation(libs.jna)
    implementation(libs.org.json)
    ksp(libs.room.compiler)
    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "com.retrohub.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "RetroHub"
            packageVersion = windowsVersion
            description = "Console-style game launcher for RetroArch"
            vendor = "Hassan Khallaf"
            licenseFile.set(rootProject.file("LICENSE"))
            modules("java.sql", "java.naming", "java.instrument", "jdk.unsupported", "jdk.crypto.ec")
            windows {
                iconFile.set(project.file("src/main/resources/retrohub.ico"))
                menuGroup = "RetroHub"
                perUserInstall = true
                shortcut = true
                upgradeUuid = "6b0a7d1e-4a53-4c39-9b0e-2f1c7a9d5e31"
            }
        }
    }
}
