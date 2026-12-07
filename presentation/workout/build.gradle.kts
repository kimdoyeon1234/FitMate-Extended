import java.net.URI
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)

    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
}

val poseExperimentEnabled = providers.gradleProperty("poseExperiment").orNull == "true"

abstract class DownloadPoseModel : DefaultTask() {
    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun download() {
        val source = "https://storage.googleapis.com/mediapipe-models/pose_landmarker/" +
            "pose_landmarker_lite/float16/1/pose_landmarker_lite.task"
        val sha256 = "59929e1d1ee95287735ddd833b19cf4ac46d29bc7afddbbf6753c459690d574a"
        val directory = outputDirectory.get().asFile
        val asset = directory.resolve("pose_landmarker_lite.task")
        val temp = temporaryDir.resolve("pose_landmarker_lite.task")
        try {
            val connection = URI(source).toURL().openConnection().apply {
                connectTimeout = 15_000
                readTimeout = 30_000
            }
            connection.getInputStream().use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(temp.readBytes()).joinToString("") { "%02x".format(it) }
            check(digest == sha256) { "MediaPipe Lite 모델의 SHA-256이 일치하지 않습니다." }
            directory.mkdirs()
            temp.copyTo(asset, overwrite = true)
        } finally {
            temp.delete()
        }
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("debug")) { variant ->
        if (poseExperimentEnabled) variant.minSdk = 28
    }
    onVariants(selector().withBuildType("debug")) { variant ->
        if (poseExperimentEnabled) {
            val model = tasks.register<DownloadPoseModel>("downloadPoseExperimentModel") {
                outputDirectory.set(layout.buildDirectory.dir("generated/poseExperiment/assets"))
            }
            variant.sources.assets?.addGeneratedSourceDirectory(model, DownloadPoseModel::outputDirectory)
        }
    }
}

android {
    sourceSets.named("debug") {
        java.srcDir(if (poseExperimentEnabled) "src/poseExperiment/java" else "src/cameraOnly/java")
        if (poseExperimentEnabled) manifest.srcFile("src/poseExperiment/AndroidManifest.xml")
    }
    if (poseExperimentEnabled) {
        sourceSets.maybeCreate("testDebug").java.srcDir("src/testPoseExperiment/java")
    }

    namespace = "com.fitmate.presentation.workout"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        minSdk = 25

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    // Clean Architecture - Domain
    implementation(project(":domain"))

    // 공통 디자인 시스템
    implementation(project(":presentation:designsystem"))

    // Hilt
    implementation(libs.hilt.android)
    add("ksp", libs.hilt.compiler)

    // Android
    implementation(libs.androidx.core.ktx)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")

    debugImplementation(libs.androidx.activity.compose)
    debugImplementation(libs.androidx.lifecycle.runtime.compose)
    debugImplementation(libs.androidx.camera.camera2)
    debugImplementation(libs.androidx.camera.core)
    debugImplementation(libs.androidx.camera.lifecycle)
    debugImplementation(libs.androidx.camera.view)
    debugImplementation(libs.androidx.compose.ui.tooling)
    if (poseExperimentEnabled) {
        debugImplementation(libs.androidx.lifecycle.viewmodel.compose)
        debugImplementation(libs.mediapipe.tasks.vision)
        debugImplementation(libs.mlkit.pose.detection)
    }
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")


    // Test
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}