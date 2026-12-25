import java.util.Properties
import org.gradle.api.GradleException
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val localProperties = Properties().apply {
    val localFile = rootProject.file("local.properties")
    if (localFile.exists()) localFile.inputStream().use { load(it) }
}
val githubToken = localProperties.getProperty("github.token", "")
val ksKeystorePath = rootProject.file("keystore/keuangan-kantor.jks")
val ksStorePassword = localProperties.getProperty("keystore.password", "")
val ksAlias = localProperties.getProperty("keystore.alias", "")
val ksKeyPassword = localProperties.getProperty("keystore.alias.password", "").ifBlank { ksStorePassword }

android {
    namespace = "id.zoldy.kantorkeuangan"
    compileSdk = 36

    defaultConfig {
        applicationId = "id.zoldy.kantorkeuangan"
        minSdk = 26
        targetSdk = 35
        versionCode = 10301
        versionName = "1.3.1"
        buildConfigField("String", "GITHUB_TOKEN", "\"$githubToken\"")
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            storeFile = ksKeystorePath
            storePassword = ksStorePassword
            keyAlias = ksAlias
            keyPassword = ksKeyPassword
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

// Unit-test compile classpath is the Android stub jar, which hides JDK desktop
// classes. Expose java.desktop to tests so fixtures can be generated with ImageIO.
// Resolve the jmod from the declared Java 17 toolchain instead of the Gradle
// daemon's java.home, and fail loudly if the module is genuinely missing.
val javaDesktopJmod = extensions.getByType<JavaToolchainService>()
    .launcherFor { languageVersion.set(JavaLanguageVersion.of(17)) }
    .map { launcher ->
        val jmod = launcher.metadata.installationPath.file("jmods/java.desktop.jmod").asFile
        if (!jmod.isFile) {
            throw GradleException(
                "Java 17 toolchain is missing java.desktop module: ${jmod.absolutePath}. " +
                    "Install a full JDK 17 (including jmods/java.desktop.jmod) to run unit tests."
            )
        }
        jmod
    }

val javaDesktopClasses by tasks.registering(Jar::class) {
    archiveFileName.set("java-desktop-classes.jar")
    destinationDirectory.set(layout.buildDirectory.dir("jdk-desktop"))
    from(zipTree(javaDesktopJmod)) {
        include("classes/**")
        exclude("classes/module-info.class")
        eachFile { path = path.removePrefix("classes/") }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    ksp("androidx.room:room-compiler:2.7.1")

    implementation("org.apache.poi:poi:5.2.5")
    implementation("org.apache.poi:poi-ooxml:5.2.5")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.2")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation(files(javaDesktopClasses))
}
