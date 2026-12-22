import java.io.File
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipFile

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val winlatorSourceCommit = "d8a1a25084afa1530e76cf2739b8aa730624b7f3"
val winlatorRoot = layout.buildDirectory.dir("upstream/winlator-app")
val winlatorMain = winlatorRoot.map { it.dir("app/src/main") }
val fetchWinlatorEngine = tasks.register("fetchWinlatorEngine") {
    outputs.dir(winlatorRoot)
    doLast {
        val mainDir = winlatorMain.get().asFile
        if (!File(mainDir, "java").isDirectory || !File(mainDir, "cpp/CMakeLists.txt").isFile) {
            val archive = layout.buildDirectory.file("upstream/winlator-app-" + winlatorSourceCommit + ".zip").get().asFile
            archive.parentFile.mkdirs()
            URL("https://codeload.github.com/brunodev85/winlator-app/zip/" + winlatorSourceCommit)
                .openStream().use { input -> archive.outputStream().use { output -> input.copyTo(output) } }
            val marker = "/app/src/main/"
            ZipFile(archive).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val markerAt = entry.name.indexOf(marker)
                    if (markerAt < 0) continue
                    val relative = entry.name.substring(markerAt + marker.length)
                    if (relative.isBlank() || relative.split('/').any { it == ".." }) continue
                    val destination = File(mainDir, relative)
                    require(destination.canonicalPath.startsWith(mainDir.canonicalPath + File.separator)) {
                        "Unsafe path in pinned upstream source archive."
                    }
                    if (entry.isDirectory) destination.mkdirs()
                    else {
                        destination.parentFile?.mkdirs()
                        zip.getInputStream(entry).use { input ->
                            destination.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                }
                val licenseEntry = zip.entries().asSequence().firstOrNull {
                    it.name.endsWith("/LICENSE") && it.name.contains("winlator-app-")
                } ?: throw GradleException("Pinned Winlator source archive has no LGPL licence file.")
                val notices = File(mainDir, "assets/third-party")
                notices.mkdirs()
                zip.getInputStream(licenseEntry).use { input ->
                    File(notices, "WINLATOR-LICENSE.txt").outputStream().use { output -> input.copyTo(output) }
                }
            }
            // MIDI's optional native dependency requires an additional OpenMP package.
            // Keep the initial ARM64 runtime focused on the X server/render/input path.
            val nativeCmake = File(mainDir, "cpp/CMakeLists.txt")
            if (nativeCmake.isFile) {
                nativeCmake.writeText(nativeCmake.readText().replace("add_subdirectory(midihandler)", ""))
            }

            // Upstream starts its display stack on an ExecutorService. An exception in that
            // worker is otherwise swallowed by the executor and leaves the fullscreen
            // "Starting up…" preloader visible forever. Persist the complete failure and
            // return control to UQBA instead of silently hanging.
            val displayActivity = File(mainDir, "java/com/winlator/XServerDisplayActivity.java")
            require(displayActivity.isFile) { "Pinned upstream XServerDisplayActivity.java is missing." }
            val displaySource = displayActivity.readText()
            val originalStartup = """        Executors.newSingleThreadExecutor().execute(() -> {
            if (!isGenerateWineprefix()) {
                setupWineSystemFiles();
                extractGraphicsDriverFiles();
                changeWineAudioDriver();
            }
            setupXEnvironment();
        });"""
            val guardedStartup = """        Executors.newSingleThreadExecutor().execute(() -> {
            java.io.File uqbaLogFile = new File(getFilesDir(), "uqba-runtime-startup.log");
            java.util.function.Consumer<String> uqbaStage = (stage) -> {
                try (java.io.FileOutputStream output = new java.io.FileOutputStream(uqbaLogFile, true)) {
                    String line = java.time.Instant.now().toString() + " | " + stage + "\n";
                    output.write(line.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    output.flush();
                }
                catch (Exception logError) {
                    android.util.Log.e("UQBAStartup", "Could not write startup stage", logError);
                }
            };
            try {
                uqbaLogFile.delete();
                uqbaStage.accept("STARTED: display startup worker");
                if (!isGenerateWineprefix()) {
                    uqbaStage.accept("BEGIN: setupWineSystemFiles");
                    setupWineSystemFiles();
                    uqbaStage.accept("DONE: setupWineSystemFiles");
                    uqbaStage.accept("BEGIN: extractGraphicsDriverFiles");
                    extractGraphicsDriverFiles();
                    uqbaStage.accept("DONE: extractGraphicsDriverFiles");
                    uqbaStage.accept("BEGIN: changeWineAudioDriver");
                    changeWineAudioDriver();
                    uqbaStage.accept("DONE: changeWineAudioDriver");
                }
                else {
                    uqbaStage.accept("SKIP: Wine prefix generation mode");
                }
                uqbaStage.accept("BEGIN: setupXEnvironment");
                setupXEnvironment();
                uqbaStage.accept("DONE: setupXEnvironment");
                uqbaStage.accept("WAITING: first guest X11 window to become renderable");
            }
            catch (Throwable error) {
                String detail = android.util.Log.getStackTraceString(error);
                uqbaStage.accept("FAILED: " + detail);
                android.util.Log.e("UQBAStartup", "Wine/X server startup failed", error);
                runOnUiThread(() -> {
                    preloaderDialog.closeOnUiThread();
                    new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("UQBA runtime startup failed")
                        .setMessage(detail.length() > 5000 ? detail.substring(0, 5000) : detail)
                        .setPositiveButton("Close", (dialog, which) -> finish())
                        .setCancelable(false)
                        .show();
                });
            }
        });"""
            require(displaySource.contains(originalStartup)) {
                "Pinned upstream startup block changed; refusing to apply an unsafe diagnostic patch."
            }
            displayActivity.writeText(displaySource.replace(originalStartup, guardedStartup))

            val assetDir = File(mainDir, "assets")
            val requiredAssets = listOf(
                "rootfs.tzst",
                "box64/box64-0.4.4.tzst",
                "box64/default.box64rc",
                "container_pattern.tzst",
                "common_dlls.json"
            )
            val checksumManifest = StringBuilder("{\n")
            requiredAssets.forEachIndexed { index, relative ->
                val asset = File(assetDir, relative)
                require(asset.isFile) { "Pinned Winlator runtime asset is missing: " + relative }
                val digest = MessageDigest.getInstance("SHA-256")
                asset.inputStream().buffered().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        digest.update(buffer, 0, count)
                    }
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                checksumManifest.append("  \"").append(relative).append("\": \"").append(hash).append("\"")
                if (index != requiredAssets.lastIndex) checksumManifest.append(",")
                checksumManifest.append("\n")
            }
            checksumManifest.append("}\n")
            File(assetDir, "uqba-runtime-checksums.json").writeText(checksumManifest.toString())
        }
    }
}

android {
    // Upstream Java sources use com.winlator.R; the installed application ID stays UQBA.
    namespace = "com.winlator"
    compileSdk = 35
    ndkVersion = "27.2.12479018"

    sourceSets.getByName("main").apply {
        java.srcDir(winlatorMain.map { it.dir("java") })
        res.srcDir(winlatorMain.map { it.dir("res") })
        assets.srcDir(winlatorMain.map { it.dir("assets") })
        jniLibs.srcDir(winlatorMain.map { it.dir("jniLibs") })
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    defaultConfig {
        applicationId = "com.uqbah.gameengine"
        minSdk = 26
        targetSdk = 35
        versionCode = 15
        versionName = "0.15.0"
        ndk { abiFilters += listOf("arm64-v8a") }
        externalNativeBuild {
            cmake {
                cppFlags += listOf("-std=c++17")
                arguments += listOf("-DUQBA_WINLATOR_CPP_DIR=" + winlatorMain.get().dir("cpp").asFile.absolutePath)
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    buildFeatures { compose = true }
}

tasks.named("preBuild").configure { dependsOn(fetchWinlatorEngine) }
tasks.configureEach {
    if (name.startsWith("configureCMake") || name.startsWith("buildCMake")) {
        dependsOn(fetchWinlatorEngine)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.documentfile:documentfile:1.0.1")

    // Dependencies used by the pinned LGPL-2.1 Winlator engine source.
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.preference:preference:1.2.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.github.luben:zstd-jni:1.5.6-10@aar")
    implementation("org.tukaani:xz:1.10")
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    implementation("androidx.drawerlayout:drawerlayout:1.2.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
