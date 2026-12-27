plugins {
    id("com.android.application")
}

val crashReportUrlProp = (project.findProperty("CRASH_REPORT_URL") as String?)?.trim() ?: ""
val escapedCrashReportUrl = crashReportUrlProp
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

android {
    namespace = "uk.localresearch.oneuimodule2"
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "uk.localresearch.oneuimodule2"
        minSdk = 30
        targetSdk = 34
        versionCode = 81
        versionName = "5.0.2"

        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildFeatures {
        aidl = true
        buildConfig = true
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("full") {
            // The unit-test manifest merger reads the flavour map separately.
            // Only the optional network manifest references this placeholder.
            manifestPlaceholders["supportAdsAppId"] = ""
            dimension = "distribution"
            applicationId = "uk.localresearch.oneuimodule2"
            targetSdk = 34
            buildConfigField("boolean", "IS_PLAY_FLAVOR", "false")
            buildConfigField("boolean", "ENABLE_GITHUB_OTA", "true")
            buildConfigField("String", "CRASH_REPORT_URL", "\"$escapedCrashReportUrl\"")
        }
        create("play") {
            dimension = "distribution"
            applicationId = "com.frankonedigital.featuresunlocker"
            targetSdk = 36
            buildConfigField("boolean", "IS_PLAY_FLAVOR", "true")
            buildConfigField("boolean", "ENABLE_GITHUB_OTA", "false")
            buildConfigField("String", "CRASH_REPORT_URL", "\"$escapedCrashReportUrl\"")
        }
    }

    sourceSets {
        getByName("main") {
            manifest.srcFile("AndroidManifest.xml")
            java.directories.apply {
                clear()
                add("src/main/java")
            }
            res.directories.apply {
                clear()
                add("res")
            }
            assets.directories.apply {
                clear()
                add("assets")
            }
        }
        getByName("full") {
            manifest.srcFile("src/full/AndroidManifest.xml")
            java.directories.apply {
                clear()
                add("src/full/java")
            }
            res.directories.apply {
                clear()
                add("src/full/res")
            }
            assets.directories.apply {
                clear()
                add("src/full/assets")
            }
        }
        getByName("play") {
            manifest.srcFile("src/play/AndroidManifest.xml")
            java.directories.apply {
                clear()
                add("src/play/java")
            }
            res.directories.apply {
                clear()
                add("src/play/res")
            }
            assets.directories.apply {
                clear()
                add("src/play/assets")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // A non-debuggable Full build for testing alongside the signed public APK.
        create("preview") {
            initWith(getByName("release"))
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview"
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1"
            )
        }
    }
}

androidComponents {
    beforeVariants(selector().withFlavor("distribution" to "play").withBuildType("preview")) {
        it.enable = false
    }
    beforeVariants(
        selector()
            .withFlavor("distribution" to "play")
            .withBuildType("release")
    ) { variantBuilder ->
        variantBuilder.isMinifyEnabled = true
        variantBuilder.shrinkResources = true
    }
}

configurations.configureEach {
    exclude(group = "androidx.core", module = "core")
    exclude(group = "androidx.core", module = "core-ktx")
    exclude(group = "androidx.appcompat", module = "appcompat")
    exclude(group = "androidx.fragment", module = "fragment")
    exclude(group = "androidx.fragment", module = "fragment-ktx")
    exclude(group = "androidx.preference", module = "preference")
    exclude(group = "androidx.preference", module = "preference-ktx")
    exclude(group = "androidx.recyclerview", module = "recyclerview")
    exclude(group = "androidx.coordinatorlayout", module = "coordinatorlayout")
    exclude(group = "androidx.drawerlayout", module = "drawerlayout")
    exclude(group = "androidx.swiperefreshlayout", module = "swiperefreshlayout")
    exclude(group = "androidx.viewpager2", module = "viewpager2")
    exclude(group = "androidx.customview", module = "customview")
    exclude(group = "androidx.slidingpanelayout", module = "slidingpanelayout")
    exclude(group = "com.google.android.material", module = "material")
}

dependencies {
    // Xposed API strictly scoped to the full (GitHub/LSPosed) flavor only
    "fullCompileOnly"(files("../libs/api-82.jar"))
    "fullImplementation"("dev.rikka.shizuku:api:13.1.5")
    "fullImplementation"("dev.rikka.shizuku:provider:13.1.5")

    // SESL9 (Samsung One UI 9 AndroidX & Material Components)
    implementation("sesl.androidx.core:core:1.19.0+1.0.29-sesl9+rev6")
    implementation("sesl.androidx.appcompat:appcompat:1.8.0+1.0.38-sesl9+rev8")
    implementation("sesl.androidx.fragment:fragment:1.9.0+1.0.6-sesl9+rev1")
    implementation("sesl.androidx.preference:preference:1.2.1+1.0.5-sesl9+rev1")
    implementation("sesl.androidx.recyclerview:recyclerview:1.4.0+1.0.25-sesl9+rev7")
    implementation("sesl.androidx.coordinatorlayout:coordinatorlayout:1.3.0+1.0.6-sesl9+rev0")
    implementation("sesl.androidx.drawerlayout:drawerlayout:1.2.0+1.0.5-sesl9+rev1")
    implementation("sesl.androidx.swiperefreshlayout:swiperefreshlayout:1.2.0-alpha01+1.0.2-sesl9+rev1")
    implementation("sesl.androidx.viewpager2:viewpager2:1.1.0+1.0.5-sesl9+rev1")
    implementation("sesl.androidx.customview:customview:1.2.0-rc01+1.0.1-sesl9+rev0")
    implementation("sesl.com.google.android.material:material:1.14.0+1.0.47-sesl9+rev14")

    // Official Samsung One UI vector icons (@drawable/ic_oui_*)
    implementation("io.github.oneuiproject:icons:1.1.0")
    implementation("androidx.window:window-java:1.5.1")

    // On-device Gemma 4 via LiteRT-LM: non-transitive AARs supply only the exact 3 arm64-v8a
    // native libs (libLiteRt.so, libLiteRtClGlAccelerator.so, liblitertlm_jni.so) and Java API
    // without pulling Play Asset Delivery / WorkManager permissions into the manifest.
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.20.0") { isTransitive = false }
    implementation("com.google.ai.edge.litert:litert:2.4.0") { isTransitive = false }
    implementation("com.google.ai.edge.litert:litert-gpu:2.4.0") { isTransitive = false }
    implementation("com.google.code.gson:gson:2.14.0")
    implementation("org.jetbrains.kotlin:kotlin-stdlib:2.4.0")
    implementation("org.jetbrains.kotlin:kotlin-reflect:2.4.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
}

android.testOptions.unitTests.isIncludeAndroidResources = true
dependencies {
    "testFullImplementation"("junit:junit:4.13.2")
    "testFullImplementation"("org.robolectric:robolectric:4.18.1")
    "testFullImplementation"(files("../libs/api-82.jar"))
}
tasks.withType<Test>().configureEach {
    maxHeapSize = "2800m"
    System.getenv("ROBOLECTRIC_REPO")?.let { systemProperty("robolectric.dependency.repo.url", it) }
    jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED","--enable-native-access=ALL-UNNAMED")
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}

// Default to the local, tap-only reviews link. Play never includes promotions or ads.
fun supportSetting(key: String) = providers.gradleProperty(key)
    .orElse(providers.environmentVariable(key)).orNull.orEmpty().trim()

val adsAppId = supportSetting("ONEUI_ADMOB_APP_ID")
val bannerId = supportSetting("ONEUI_ADMOB_BANNER_ID")
val supportOrigin = supportSetting("ONEUI_SUPPORT_ORIGIN")
require(supportOrigin.isEmpty() || supportOrigin.matches(Regex("https://[A-Za-z0-9.-]+"))) {
    "ONEUI_SUPPORT_ORIGIN must be an HTTPS origin without a trailing slash."
}
val promotion = supportSetting("ONEUI_AD_MODE").ifEmpty { "reviews" }
require(promotion in setOf("reviews", "test", "paid")) {
    "Select reviews, test or paid for ONEUI_AD_MODE."
}
val productionAds = promotion == "paid"
if (productionAds) {
    require(adsAppId.matches(Regex("ca-app-pub-[0-9]{16}~[0-9]{10}")) &&
        bannerId.matches(Regex("ca-app-pub-[0-9]{16}/[0-9]{10}")) &&
        adsAppId.substringBefore("~") == bannerId.substringBefore("/") &&
        !adsAppId.startsWith("ca-app-pub-3940256099942544") && supportOrigin.isNotEmpty()) {
        "Live banners require matching, non-demo ONEUI AdMob IDs and the coffee verification service."
    }
}

androidComponents {
    onVariants { variant ->
        val development = variant.buildType in setOf("debug", "preview")
        val direct = variant.flavorName == "full"
        val demo = direct && development && promotion == "test"
        val enabled = demo || (direct && variant.buildType == "release" && productionAds)
        val src = when {
            !direct -> "offline"
            enabled -> "network"
            else -> "reviews"
        }
        variant.sources.java?.addStaticSourceDirectory("src/$src/java")
        if (direct) {
            variant.sources.res?.addStaticSourceDirectory("src/$src/res")
        }
        variant.buildConfigFields!!.put("LOCAL_SUPPORT_PREVIEW", com.android.build.api.variant.BuildConfigField(
            "boolean", (direct && development && !enabled).toString(), null))
        if (enabled) {
            variant.sources.manifests.addStaticManifestFile("src/network/AndroidManifest.xml")
            variant.manifestPlaceholders.put("supportAdsAppId",
                if (demo) "ca-app-pub-3940256099942544~3347511713" else adsAppId)
            dependencies.add("${variant.name}Implementation", "com.google.android.gms:play-services-ads:25.6.0")
            dependencies.add("${variant.name}Implementation", "com.google.android.ump:user-messaging-platform:4.0.0")
            val unit = if (demo) "ca-app-pub-3940256099942544/6300978111" else bannerId
            variant.buildConfigFields!!.put("BANNER_UNIT", com.android.build.api.variant.BuildConfigField(
                "String", "\"$unit\"", null))
            variant.buildConfigFields!!.put("SUPPORT_ORIGIN", com.android.build.api.variant.BuildConfigField(
                "String", "\"" + (if (demo) "" else supportOrigin) + "\"", null))
        }
    }
}
