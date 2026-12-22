plugins { id("com.android.library"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "app.notate.render"; compileSdk = 36
    defaultConfig { minSdk = 26 }
    kotlin { jvmToolchain(21) }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true; isReturnDefaultValues = true
            // The render benchmarks (TilePatchTest) print their timings; show them in the build log.
            all { it.testLogging.showStandardStreams = true }
        }
    }
}
dependencies {
    implementation("app.notate.core:geometry")
    implementation("app.notate.core:model")
    implementation("app.notate.core:ink")
    implementation("app.notate.core:doc")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    // Formula typesetting for handout pages (prototype engine behind FormulaEngine; GPL v2 with JLaTeXMath's linking exception).
    implementation("ru.noties:jlatexmath-android:0.2.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.google.truth:truth:1.4.5")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
