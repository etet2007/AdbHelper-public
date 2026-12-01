import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeHotReload)
    kotlin("plugin.serialization") version "1.9.0"
}

group = "com.stephen.lau"
version = "1.0-SNAPSHOT"

repositories {
    google()
    mavenCentral()
    maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
}

kotlin {
    jvm {
        @Suppress("OPT_IN_USAGE")
        mainRun {
            mainClass = "MainKt"
        }
    }

    sourceSets {
        val jvmMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.ui)
                implementation(compose.components.resources)
                implementation(compose.components.uiToolingPreview)
                implementation(compose.materialIconsExtended)
                implementation("com.google.zxing:core:3.5.3")

                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0-RC")

                // SLF4J + Logback (更新到最新稳定版本)
                implementation("org.slf4j:slf4j-api:2.0.9")
                implementation("ch.qos.logback:logback-classic:1.4.11")



                //可以尝试的一个adb库
                implementation ("com.malinskiy.adam:adam:0.5.7")

                //https://square.github.io/leakcanary/shark/
                val shark_version = "2.13"
                implementation ("com.squareup.leakcanary:shark:$shark_version")
                implementation ("com.squareup.leakcanary:shark-graph:$shark_version")
            }
        }

        val jvmTest by getting {
            dependencies {
                implementation(libs.kotlin.testJunit)
            }
        }
    }
}


compose.desktop {
    application {
        mainClass = "MainKt"
        nativeDistributions {
            modules("java.naming")
//            includeAllModules = true

            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "AdbHelper"
            packageVersion = "1.0.0"
            description = "A helper application base on Adb."
            copyright = "© 2023 Qitianliu. All rights reserved."
            appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))
            macOS {
                iconFile.set(project.file("icon.icns"))
            }
        }
    }
}
