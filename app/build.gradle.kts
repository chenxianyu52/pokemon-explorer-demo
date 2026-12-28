import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.apollo)
    jacoco
}

android {
    namespace = "com.xianyu.pokemonexplorer"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.xianyu.pokemonexplorer"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.jvmArgs("-Xmx2g", "-XX:+EnableDynamicAgentLoading")
            }
        }
    }
}

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

tasks.withType<Test>().configureEach {
    extensions.configure<JacocoTaskExtension> {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.internal.*")
    }
}

val jacocoClassExcludes = listOf(
    "**/R.class",
    "**/R$*.class",
    "**/BuildConfig.*",
    "**/Manifest*.*",
    "**/*ComposableSingletons*",
    // Apollo Kotlin generated operation/adapter/type classes
    "**/graphql/**",
)

fun kotlinClasses() = layout.buildDirectory.dir("tmp/kotlin-classes/debug")

tasks.register<JacocoReport>("jacocoTestReport") {
    dependsOn("testDebugUnitTest")
    group = "verification"
    description = "Generates the unit-test (incl. Robolectric) JaCoCo coverage report."

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    classDirectories.setFrom(
        files(
            fileTree(kotlinClasses()) { exclude(jacocoClassExcludes) },
            fileTree(layout.buildDirectory.dir("intermediates/javac/debug")) {
                exclude(jacocoClassExcludes)
            },
        ),
    )
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(
        fileTree(layout.buildDirectory.dir("jacoco")) {
            include("testDebugUnitTest.exec")
        },
    )
}

/**
 * 100% line + branch coverage gate for hand-written, testable logic:
 * data layer, ViewModel, color mapping and shared-preferences flag store.
 * Compose UI functions are excluded from the gate because the Compose compiler
 * inserts synthetic restart/`$changed` branches, but they are still exercised by
 * Robolectric + Compose UI tests and included in `jacocoTestReport`.
 */
tasks.register<JacocoCoverageVerification>("jacocoLogicCoverageVerification") {
    dependsOn("testDebugUnitTest")
    group = "verification"
    description = "Verifies 100% line and branch coverage for the logic layer."

    classDirectories.setFrom(
        files(
            fileTree(kotlinClasses()) {
                include(
                    "com/xianyu/pokemonexplorer/data/**",
                    "com/xianyu/pokemonexplorer/ui/PokemonSearchViewModel*.class",
                    "com/xianyu/pokemonexplorer/ui/PokemonColors.class",
                )
                exclude(jacocoClassExcludes)
            },
        ),
    )
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(
        fileTree(layout.buildDirectory.dir("jacoco")) {
            include("testDebugUnitTest.exec")
        },
    )
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = "1.0".toBigDecimal()
            }
            limit {
                counter = "BRANCH"
                value = "COVEREDRATIO"
                minimum = "1.0".toBigDecimal()
            }
        }
    }
}

apollo {
    service("pokeapi") {
        packageName.set("com.xianyu.pokemonexplorer.graphql")
        srcDir("src/main/graphql")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.material3)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.apollo.runtime)

    debugImplementation(libs.androidx.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation(libs.mockwebserver)
    testImplementation(libs.gson)
}
