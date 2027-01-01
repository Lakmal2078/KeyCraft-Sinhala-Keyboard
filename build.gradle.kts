import buildlogic.InitDebugKeystore
import buildlogic.ValidateReleaseSigning
import java.io.FileOutputStream
import java.util.Date
import java.util.Locale
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
  id("com.android.application") version "9.5.3"
  jacoco
}

jacoco {
  toolVersion = "0.8.12"
}

dependencies {
  // Following versions of androidx.window require sdk version 23
  implementation("androidx.window:window-java:1.5.1")
  implementation("androidx.core:core:1.18.0")
  implementation("androidx.customview:customview:1.2.0") // Virtual accessibility nodes for the custom keyboard
  testImplementation("junit:junit:4.13.2")
  testImplementation("org.mockito:mockito-core:5.25.0")
  androidTestImplementation("androidx.test:core:1.7.0")
  androidTestImplementation("androidx.test.ext:junit:1.3.0")
  androidTestImplementation("androidx.test:runner:1.7.0")
  androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
}




val releaseKeystoreEnv = System.getenv("RELEASE_KEYSTORE")?.trim().orEmpty()
val releaseKeystoreBase64 = System.getenv("RELEASE_KEYSTORE_BASE64").orEmpty()
val releaseSigningRequested = listOf(
  releaseKeystoreEnv,
  releaseKeystoreBase64,
  System.getenv("RELEASE_KEYSTORE_PASSWORD").orEmpty(),
  System.getenv("RELEASE_KEY_ALIAS").orEmpty(),
  System.getenv("RELEASE_KEY_PASSWORD").orEmpty(),
).any(String::isNotBlank)
// Signing material is prepared outside the checkout by build_release.sh or CI.
val releaseKeystoreFile = rootProject.file(releaseKeystoreEnv.ifBlank { "release.keystore" })

android {
  namespace = "com.lakmal.keycraftsinhala"
  compileSdk = 36
  buildFeatures { resValues = true }

  defaultConfig {
    applicationId = "com.lakmal.keycraftsinhala"
    minSdk = 29
    targetSdk { version = release(36) }
    versionCode = 15
    versionName = "1.4.10"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  sourceSets {
    named("main") {
      manifest.srcFile("AndroidManifest.xml")
      java.srcDirs("srcs/java")
      resources.srcDirs("srcs/resources")
      res.srcDirs("res", "build/generated-resources")
      assets.srcDirs("assets")
    }

    named("test") {
      java.srcDirs("test")
      resources.srcDirs("test/resources")
    }
  }

  signingConfigs {
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }

    create("release") {
      storeFile = releaseKeystoreFile
      storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD").orEmpty()
      keyAlias = System.getenv("RELEASE_KEY_ALIAS")?.trim().orEmpty()
      keyPassword = System.getenv("RELEASE_KEY_PASSWORD").orEmpty()
    }
  }

  buildTypes {
    named("release") {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro")
      isDebuggable = false
      resValue("string", "app_name", "@string/app_name_release")
      // F-Droid builds and other source-based distributors must be able to
      // produce an unsigned APK; the repository signs it after verification.
      if (releaseSigningRequested) {
        signingConfig = signingConfigs["release"]
      }
    }

    named("debug") {
      isMinifyEnabled = false
      isShrinkResources = false
      isDebuggable = true
      enableUnitTestCoverage = true
      applicationIdSuffix = ".debug"
      resValue("string", "app_name", "@string/app_name_debug")
      resValue("bool", "debug_logs", "true")
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
  }

  packaging {
    jniLibs {
      keepDebugSymbols.add("**/*.so")
    }
  }

  testOptions {
    unitTests {
      isReturnDefaultValues = true
    }
  }

  lint {
    baseline = file("lint-baseline.xml")
  }
}


val validateReleaseSigning by tasks.registering(ValidateReleaseSigning::class) {
  keystoreFile.set(releaseKeystoreFile)
  keystoreReferenceProvided.set(
    releaseKeystoreEnv.isNotBlank()
  )
}

tasks.configureEach {
  if (releaseSigningRequested && name in setOf(
      "validateSigningRelease", "packageRelease", "assembleRelease", "bundleRelease", "signReleaseBundle"
    )) {
    dependsOn(validateReleaseSigning)
  }
}


val buildKeyboardFont by tasks.registering(Exec::class) {
  val `in` = projectDir.resolve("srcs/special_font")
  val out = layout.projectDirectory.file("assets/special_font.ttf")
  inputs.dir(`in`)
  outputs.file(out)
  doFirst { println("\nBuilding assets/special_font.ttf") }
  workingDir = `in`
  val svgFiles = `in`.listFiles()!!.filter {
    it.isFile && it.name.endsWith(".svg")
  }.toTypedArray()
  commandLine("fontforge", "-lang=ff", "-script", "build.pe", out.asFile.absolutePath, *svgFiles)
}

val genEmojis by tasks.registering(Exec::class) {
  doFirst { println("\nGenerating res/raw/emojis.txt") }
  workingDir = projectDir
  commandLine("python3", "gen_emoji.py")
}

val genLayoutsList by tasks.registering(Exec::class) {
  inputs.dir(projectDir.resolve("srcs/layouts"))
  outputs.file(projectDir.resolve("res/values/layouts.xml"))
  doFirst { println("\nGenerating res/values/layouts.xml") }
  workingDir = projectDir
  commandLine("python3", "gen_layouts.py")
}

val genSinhalaDict by tasks.registering(Exec::class) {
  inputs.file(projectDir.resolve("gen_sinhala_dict.py"))
  inputs.files("srcs/dictionaries/si_LK.dic", "srcs/dictionaries/si_reviewed.tsv",
      "srcs/dictionaries/si_existing_priorities.tsv", "srcs/dictionaries/si_legacy_keycraft.txt")
  outputs.files("assets/dict/si_aliases.tsv",
      "srcs/java/com/lakmal/keycraftsinhala/dict/SinhalaDictionaryDigest.java")
  outputs.file(projectDir.resolve("assets/dict/si.dict"))
  doFirst { println("\nGenerating Sinhala dictionary (assets/dict/si.dict)") }
  workingDir = projectDir
  commandLine("python3", "gen_sinhala_dict.py")
}

val genMethodXml by tasks.registering(Exec::class) {
  val out = projectDir.resolve("res/xml/method.xml")
  inputs.file(projectDir.resolve("gen_method_xml.py"))
  inputs.file(projectDir.resolve("res/values/dictionaries.xml"))
  outputs.file(out)
  doFirst { println("\nGenerating res/xml/method.xml") }
  doFirst { standardOutput = FileOutputStream(out) }
  workingDir = projectDir
  commandLine("python3", "gen_method_xml.py")
}

val checkKeyboardLayouts by tasks.registering(Exec::class) {
  inputs.dir(projectDir.resolve("srcs/layouts"))
  inputs.file(projectDir.resolve("srcs/java/com/lakmal/keycraftsinhala/KeyValue.java"))
  outputs.file(projectDir.resolve("check_layout.output"))
  doFirst { println("\nChecking layouts") }
  workingDir = projectDir
  commandLine("python3", "check_layout.py")
}

val compileComposeSequences by tasks.registering(Exec::class) {
  val `in` = projectDir.resolve("srcs/compose")
  val out = projectDir.resolve("srcs/java/com/lakmal/keycraftsinhala/ComposeKeyData.java")
  inputs.dir(`in`)
  outputs.file(out)
  doFirst { println("\nGenerating $out") }
  val sequences = `in`.listFiles {
    it: File -> !it.name.endsWith(".py") && !it.name.endsWith(".md")
  }!!.map { it.absolutePath }.toTypedArray()
  workingDir = projectDir
  commandLine("python3", `in`.resolve("compile.py").absolutePath, *sequences)
  doFirst { standardOutput = FileOutputStream(out) }
}

tasks.withType(Test::class).configureEach {
  dependsOn(genLayoutsList, checkKeyboardLayouts, compileComposeSequences, genMethodXml)
}

val initDebugKeystore by tasks.registering(InitDebugKeystore::class) {
  keystoreFile.set(layout.projectDirectory.file("debug.keystore"))
}

// latn_qwerty_us is used as a raw resource by the custom layout option.
val copyRawQwertyUS by tasks.registering(Copy::class) {
  from("srcs/layouts/latn_qwerty_us.xml")
  into("build/generated-resources/raw")
}

val copyLayoutDefinitions by tasks.registering(Copy::class) {
  from("srcs/layouts")
  include("*.xml")
  into("build/generated-resources/xml")
}

tasks.named("preBuild") {
  dependsOn(genSinhalaDict, initDebugKeystore, copyRawQwertyUS, copyLayoutDefinitions)
  // 'mustRunAfter' defines ordering between tasks (which is required by
  // Gradle) but doesn't create a dependency. These rules update files that
  // are checked in the repository that don't need to be updated during regular
  // builds.
  mustRunAfter(genEmojis, genLayoutsList, compileComposeSequences, genMethodXml)
}

val generateReleaseApkReport by tasks.registering {
  group = "reporting"
  description = "Generates a size and file count report for the release APK output."

  val releaseOutputDir = layout.buildDirectory.dir("outputs/apk/release")
  val reportOutputFile = layout.buildDirectory.file("reports/apk-release-report.txt")

  outputs.upToDateWhen { false }

  doLast {
    val dir = releaseOutputDir.get().asFile
    if (!dir.exists() || !dir.isDirectory) {
      logger.warn("Release output directory does not exist: ${dir.absolutePath}")
      return@doLast
    }

    val allFiles = dir.walkTopDown().filter { it.isFile }.toList()
    val apkFiles = allFiles.filter { it.extension == "apk" }

    val reportFile = reportOutputFile.get().asFile
    reportFile.parentFile?.mkdirs()

    val reportContent = buildString {
      appendLine("=========================================")
      appendLine("        Release APK Build Report         ")
      appendLine("=========================================")
      appendLine("Generated At: ${Date()}")
      appendLine("Output Directory: ${dir.absolutePath}")
      appendLine("Total Files in Output: ${allFiles.size}")
      appendLine()
      appendLine("--- APK Files ---")
      if (apkFiles.isEmpty()) {
        appendLine("No APK file found in output directory.")
      } else {
        apkFiles.forEach { apk ->
          val sizeBytes = apk.length()
          val sizeKb = String.format(Locale.US, "%.2f KB", sizeBytes / 1024.0)
          val sizeMb = String.format(Locale.US, "%.2f MB", sizeBytes / (1024.0 * 1024.0))
          appendLine("File: ${apk.name}")
          appendLine("Size: $sizeBytes bytes ($sizeKb / $sizeMb)")
        }
      }
      appendLine()
      appendLine("--- All Output Files ---")
      allFiles.forEach { file ->
        val relPath = file.relativeTo(dir).path
        appendLine("- $relPath (${file.length()} bytes)")
      }
      appendLine("=========================================")
    }

    reportFile.writeText(reportContent)
    println("\n$reportContent\nReport saved to: ${reportFile.absolutePath}")
  }
}

tasks.matching { it.name == "assembleRelease" }.configureEach {
  finalizedBy(generateReleaseApkReport)
}

val jacocoTestReport by tasks.registering(JacocoReport::class) {
  group = "verification"
  description = "Generates XML and HTML JaCoCo coverage reports for JVM debug unit tests."
  dependsOn("testDebugUnitTest")

  reports {
    xml.required.set(true)
    html.required.set(true)
    csv.required.set(false)
  }

  val excludes = listOf(
    "**/R.class",
    "**/R$*.class",
    "**/BuildConfig.*",
    "**/Manifest*.*",
    "**/*Test*.*",
    "**/ComposeKeyData.*",
    "**/SinhalaDictionaryDigest.*"
  )

  sourceDirectories.setFrom(files("srcs/java"))
  classDirectories.setFrom(
    fileTree(layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes")) {
      exclude(excludes)
    }
  )
  executionData.setFrom(
    fileTree(layout.buildDirectory) {
      include(
        "jacoco/testDebugUnitTest.exec",
        "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec"
      )
    }
  )
}


