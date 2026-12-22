import mihon.buildlogic.Config
import mihon.buildlogic.GenerateShortcutsTask
import mihon.buildlogic.generatedBuildDir
import mihon.buildlogic.getBuildTime
import mihon.buildlogic.getCommitCount
import mihon.buildlogic.getGitSha
import mihon.buildlogic.tasks.getLocalesConfigTask

plugins {
    id("mihon.android.application")
    id("mihon.android.application.compose")
    kotlin("plugin.serialization")
    alias(libs.plugins.aboutLibrariesAndroid)
}
val hasPrivateGeminiBridge = findProject(":private-gemini-bridge") != null

android {
    namespace = "com.tadami.aurora"

    defaultConfig {
        applicationId = "com.tadami.aurora"
        versionCode = 223

        versionName = "0.72-Christmas"

        buildConfigField("String", "COMMIT_COUNT", "\"${getCommitCount()}\"")
        buildConfigField("String", "COMMIT_SHA", "\"${getGitSha()}\"")
        buildConfigField("String", "BUILD_TIME", "\"${getBuildTime(useLastCommitTime = false)}\"")
        buildConfigField("boolean", "UPDATER_ENABLED", "${Config.enableUpdater}")
        buildConfigField("boolean", "PRIVATE_GEMINI_BRIDGE_ENABLED", "$hasPrivateGeminiBridge")
        buildConfigField("boolean", "WINTER_LAB_ENABLED", "false")

        // Put these fields in acra.properties
        // val acraProperties = Properties()
        // rootProject.file("acra.properties")
        //     .takeIf { it.exists() }
        //     ?.let { acraProperties.load(FileInputStream(it)) }
        // val acraUri = acraProperties.getProperty("ACRA_URI", "")
        // val acraLogin = acraProperties.getProperty("ACRA_LOGIN", "")
        // val acraPassword = acraProperties.getProperty("ACRA_PASSWORD", "")
        // buildConfigField("String", "ACRA_URI", "\"$acraUri\"")
        // buildConfigField("String", "ACRA_LOGIN", "\"$acraLogin\"")
        // buildConfigField("String", "ACRA_PASSWORD", "\"$acraPassword\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".localdev"
            versionNameSuffix = "-${getCommitCount()}"
            isPseudoLocalesEnabled = true
            buildConfigField("boolean", "WINTER_LAB_ENABLED", "true")
        }
        getByName("release") {
            isMinifyEnabled = Config.enableCodeShrink
            isShrinkResources = Config.enableCodeShrink

            proguardFiles("proguard-android-optimize.txt", "proguard-rules.pro")

            buildConfigField("String", "BUILD_TIME", "\"${getBuildTime(useLastCommitTime = true)}\"")
            buildConfigField("boolean", "WINTER_LAB_ENABLED", "false")
        }

        val commonMatchingFallbacks = listOf(named("release").get().name)

        create("preview") {
            initWith(named("release").get())

            applicationIdSuffix = ".debug"

            versionNameSuffix = named("debug").get().versionNameSuffix
            signingConfig = named("debug").get().signingConfig

            matchingFallbacks.addAll(commonMatchingFallbacks)

            buildConfigField("String", "BUILD_TIME", "\"${getBuildTime(useLastCommitTime = false)}\"")
            buildConfigField("boolean", "WINTER_LAB_ENABLED", "true")
        }
        create("benchmark") {
            initWith(named("release").get())

            isDebuggable = false
            isProfileable = true
            versionNameSuffix = "-benchmark"
            applicationIdSuffix = ".benchmark"

            signingConfig = named("debug").get().signingConfig

            matchingFallbacks.addAll(commonMatchingFallbacks)
            buildConfigField("boolean", "WINTER_LAB_ENABLED", "false")
        }
    }

    sourceSets {
        getByName("debug").res.directories += generatedBuildDir.resolve("android/res").path
        getByName("release").res.directories += generatedBuildDir.resolve("android/res").path
        getByName("preview").res.directories += "src/debug/res"
        getByName("preview").res.directories += generatedBuildDir.resolve("android/res").path
        getByName("benchmark").res.directories += "src/debug/res"
        // Generated locales_config.xml lives here (see localesConfigTask); debug/release already
        // include it. Without this the benchmark variant fails with "Unresolved reference
        // 'locales_config'" the first time it is actually compiled.
        getByName("benchmark").res.directories += generatedBuildDir.resolve("android/res").path
    }

    splits {
        abi {
            isEnable = true
            isUniversalApk = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
        }
    }

    packaging {
        jniLibs {
            keepDebugSymbols += listOf(
                "libandroidx.graphics.path",
                "libarchive-jni",
                "libavcodec",
                "libavdevice",
                "libavfilter",
                "libavformat",
                "libavutil",
                "libconscrypt_jni",
                "libc++_shared",
                "libffmpegkit_abidetect",
                "libffmpegkit",
                "libimagedecoder",
                "liblibrary",
                "libmpv",
                "libplayer",
                "libpostproc",
                "libquickjs",
                "libsqlite3x",
                "libswresample",
                "libswscale",
                "libtorrserver",
                "libxml2",
            )
                .map { "**/$it.so" }
        }
        resources {
            excludes += setOf(
                "**/*.dylib",
                "**/*.dll",
                "kotlin-tooling-metadata.json",
                "LICENSE.txt",
                "META-INF/**/*.properties",
                "META-INF/**/LICENSE.txt",
                "META-INF/*.properties",
                "META-INF/*.version",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/NOTICE",
                "META-INF/README.md",
            )
        }
    }

    dependenciesInfo {
        includeInApk = Config.includeDependencyInfo
        includeInBundle = Config.includeDependencyInfo
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true

        // Disable some unused things
        aidl = false
        shaders = false
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

androidComponents {
    onVariants { variant ->
        val variantName = variant.name.replaceFirstChar { it.uppercaseChar() }
        val generateShortcutsTask = tasks.register<GenerateShortcutsTask>(
            "generate${variantName}Shortcuts",
        ) {
            templateFile.set(layout.projectDirectory.file("shortcuts.xml"))
            applicationId.set(variant.applicationId)
        }
        variant.sources.res?.addGeneratedSourceDirectory(
            generateShortcutsTask,
            GenerateShortcutsTask::outputDir,
        )
    }
}

val localesConfigTask = getLocalesConfigTask(
    generatedBuildDir.resolve("android/res"),
    listOf(
        rootDir.resolve("i18n/src/commonMain/moko-resources"),
        rootDir.resolve("i18n-aniyomi/src/commonMain/moko-resources"),
    ),
)

tasks.matching {
    it.name == "preBuild" ||
        it.name == "preDebugBuild" ||
        it.name == "preReleaseBuild" ||
        it.name == "prePreviewBuild" ||
        it.name == "preBenchmarkBuild"
}.configureEach {
    dependsOn(localesConfigTask)
}

tasks.matching {
    it.name == "reportReleaseComposeMappingErrors"
}.configureEach {
    enabled = false
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.animation.ExperimentalAnimationApi",
            "-opt-in=androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.ui.ExperimentalComposeUiApi",
            "-opt-in=coil3.annotation.ExperimentalCoilApi",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=kotlinx.coroutines.FlowPreview",
            "-opt-in=kotlinx.coroutines.DelicateCoroutinesApi",
            "-opt-in=kotlinx.coroutines.InternalCoroutinesApi",
            "-opt-in=kotlinx.serialization.ExperimentalSerializationApi",
        )
    }
}

dependencies {
    implementation(projects.i18n)
    implementation(projects.i18nAniyomi)
    implementation(projects.core.archive)
    implementation(projects.core.common)
    implementation(projects.core.subscaleview)
    implementation(projects.coreMetadata)
    implementation(projects.sourceApi)
    implementation(projects.sourceLocal)
    implementation(projects.data)
    implementation(projects.domain)
    implementation(projects.presentationCore)
    implementation(projects.presentationWidget)
    if (hasPrivateGeminiBridge) {
        implementation(project(":private-gemini-bridge"))
    }

    // Compose
    implementation(compose.activity)
    implementation(compose.foundation)
    implementation(compose.material3.core)
    implementation(compose.material.icons)
    implementation(compose.animation)
    implementation(compose.animation.graphics)
    debugImplementation(compose.ui.tooling)
    implementation(compose.ui.tooling.preview)
    implementation(compose.ui.util)
    implementation(compose.haze.core)
    implementation(compose.haze.blur)

    implementation(androidx.interpolator)

    implementation(androidx.paging.runtime)
    implementation(androidx.paging.compose)

    implementation(libs.bundles.sqlite)

    // SqlDelight driver for creating database instances
    implementation(libs.sqldelight.android.driver)

    implementation(kotlinx.reflect)
    implementation(kotlinx.immutables)

    implementation(platform(kotlinx.coroutines.bom))
    implementation(kotlinx.bundles.coroutines)

    // AndroidX libraries
    implementation(androidx.annotation)
    implementation(androidx.appcompat)
    implementation(androidx.biometricktx)
    implementation(androidx.constraintlayout)
    implementation(aniyomilibs.compose.constraintlayout)
    implementation(androidx.corektx)
    implementation(androidx.splashscreen)
    implementation(androidx.recyclerview)
    implementation(androidx.viewpager)
    implementation(androidx.localbroadcastmanager)
    implementation(androidx.documentfile)
    implementation(androidx.profileinstaller)
    implementation(androidx.webkit)
    implementation(aniyomilibs.mediasession)

    implementation(androidx.bundles.lifecycle)

    // Job scheduling
    implementation(androidx.workmanager)

    // RxJava
    implementation(libs.rxjava)

    // Networking
    implementation(libs.bundles.okhttp)
    implementation(libs.okio)
    implementation(libs.conscrypt.android) // TLS 1.3 support for Android < 10
    implementation(libs.bundles.js.engine)

    // Data serialization (JSON, protobuf, xml)
    implementation(kotlinx.bundles.serialization)

    // HTML parser
    implementation(libs.jsoup)
    compileOnly(libs.jspecify)

    // Disk
    implementation(libs.disklrucache)
    implementation(libs.unifile)

    // Preferences
    implementation(libs.preferencektx)

    // Dependency injection
    implementation(libs.injekt)

    // Image loading
    implementation(platform(libs.coil.bom))
    implementation(libs.bundles.coil)
    implementation(libs.image.decoder)

    // UI libraries
    implementation(libs.material)
    implementation(libs.flexible.adapter.core)
    implementation(libs.photoview)
    implementation(libs.directionalviewpager) {
        exclude(group = "androidx.viewpager", module = "viewpager")
    }
    implementation(libs.insetter)
    implementation(libs.bundles.richtext)
    implementation(libs.markdown.core)
    implementation(libs.aboutLibraries.compose)
    implementation(libs.bundles.voyager)
    implementation(libs.compose.materialmotion)
    implementation(libs.compose.pagecurl)
    implementation(libs.swipe)
    implementation(libs.compose.webview)
    implementation(libs.compose.grid)
    implementation(libs.reorderable)

    // Logging
    implementation(libs.logcat)

    // Shizuku
    implementation(libs.bundles.shizuku)

    // Dhizuku
    implementation(libs.dhizuku.api)

    // Google Drive API
    implementation(libs.google.api.services.drive)
    implementation(libs.google.api.client)
    implementation(libs.google.http.client.android)
    implementation(libs.google.oauth.client.java6)
    implementation("com.google.http-client:google-http-client-jackson2:1.43.3")

    // Tests
    testImplementation(libs.bundles.test)
    testRuntimeOnly(libs.junitVintageEngine)
    testRuntimeOnly(libs.conscrypt.openjdk.uber)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.epubcheck)

    // For detecting memory leaks; see https://square.github.io/leakcanary/
    // debugImplementation(libs.leakcanary.android)

    implementation(libs.leakcanary.plumber)

    testImplementation(kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.sqldelight.sqlite.driver)
    testImplementation(androidx.test.core)
    testImplementation(androidx.test.junit)

    androidTestImplementation(platform(compose.bom))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation(androidx.test.core)
    androidTestImplementation(androidx.test.junit)

    // mpv-android
    implementation(aniyomilibs.aniyomi.mpv)
    // ExoPlayer for the short-video (Reels) feed player
    implementation(libs.media3.exoplayer)
    // HLS support (Bunny-CDN playlist.m3u8 feeds), resolved by DefaultMediaSourceFactory
    implementation(libs.media3.exoplayer.hls)
    // OkHttp-backed media data source so reels use the app network stack (cookies/DoH/proxy)
    implementation(libs.media3.datasource.okhttp)
    // FFmpeg-kit
    implementation(aniyomilibs.ffmpeg.kit)
    implementation(aniyomilibs.arthenica.smartexceptions)
    // TorrServer
    implementation(aniyomilibs.torrserver)
    // seeker seek bar
    implementation(aniyomilibs.seeker)
    // true type parser
    implementation(aniyomilibs.truetypeparser)

    // Lottie animations
    implementation(libs.lottie.compose)
}

configurations.configureEach {
    if (name.endsWith("UnitTestRuntimeClasspath")) {
        exclude(group = "org.conscrypt", module = "conscrypt-android")
    }
}

androidComponents {
    // Upstream guard removed: it enabled the benchmark variant only for a "default/dev" product
    // flavor combination, but this app declares no flavors at all - the variant was permanently
    // disabled and :macrobenchmark silently fell back to installing the UNSIGNED release APK
    // (INSTALL_PARSE_FAILED_NO_CERTIFICATES). The benchmark build type is self-contained.
    onVariants(selector().withFlavor("default" to "standard")) {
        // Only excluding in standard flavor because this breaks
        // Layout Inspector's Compose tree
        it.packaging.resources.excludes.add("META-INF/*.version")
    }
}

buildscript {
    dependencies {
        classpath(kotlinx.gradle)
    }
}
