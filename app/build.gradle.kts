import java.io.File
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.Properties
import java.util.concurrent.TimeUnit
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.services)        // processes google-services.json
}

@DisableCachingByDefault(because = "Detects current host Wi-Fi IPv4 dynamically on each build")
abstract class GenerateServerConfigTask : DefaultTask() {
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val detectedIp = detectLanIpv4()
        val baseUrl = "http://$detectedIp:5000/"
        val targetFile = outputDir.file("com/example/foodvison/network/ServerConfig.java").get().asFile
        targetFile.parentFile.mkdirs()

        val content = """
            package com.example.foodvison.network;

            /** Auto-generated on build by Gradle with this machine's active LAN IP. */
            public final class ServerConfig {
                public static final String BASE_URL = "$baseUrl";

                private ServerConfig() {}
            }
        """.trimIndent() + "\n"

        if (!targetFile.exists() || targetFile.readText(Charsets.UTF_8) != content) {
            targetFile.writeText(content, Charsets.UTF_8)
        }
        logger.lifecycle("[FoodVision] ServerConfig.BASE_URL = $baseUrl")
    }

    private fun detectLanIpv4(): String {
        var bestIp: String? = null
        var bestScore = Int.MIN_VALUE

        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull()
            ?: return "127.0.0.1"

        while (interfaces.hasMoreElements()) {
            val iface = interfaces.nextElement()
            val up = runCatching { iface.isUp && !iface.isLoopback }.getOrDefault(false)
            if (!up) continue

            val label = "${iface.name} ${iface.displayName}".lowercase()
            val isVirtual = listOf(
                "vmware", "vbox", "virtualbox", "hyper-v", "vethernet",
                "wsl", "docker", "bluetooth", "loopback", "npcap",
                "tailscale", "zerotier", "teredo"
            ).any { it in label }

            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr !is Inet4Address || addr.isLoopbackAddress || addr.isLinkLocalAddress) continue
                val host = addr.hostAddress ?: continue

                var score = 0
                if (isVirtual) score -= 100
                if (listOf("wi-fi", "wifi", "wlan", "wireless").any { it in label }) score += 50
                if (addr.isSiteLocalAddress) score += 20
                if (host.startsWith("192.168.") || host.startsWith("10.")) score += 10

                if (score > bestScore) {
                    bestScore = score
                    bestIp = host
                }
            }
        }
        return if (bestIp != null && bestScore > -50) bestIp else "127.0.0.1"
    }
}

@DisableCachingByDefault(because = "Starts local Flask server and sets up ADB reverse if needed")
abstract class EnsureBackendRunningTask : DefaultTask() {
    @get:Internal
    abstract val backendDir: DirectoryProperty

    @get:Internal
    abstract val localPropertiesFile: RegularFileProperty

    @get:Input
    abstract val skipAutoStart: Property<Boolean>

    @TaskAction
    fun ensureRunning() {
        setupAdbReverseBestEffort()

        if (skipAutoStart.getOrElse(false)) {
            logger.lifecycle("[FoodVision] Skipping Flask server auto-start (skipBackendAutoStart=true).")
            return
        }

        if (!System.getProperty("os.name").lowercase().contains("win")) {
            return
        }

        if (isPortOpen("127.0.0.1", 5000) || isBackendProcessRunning()) {
            logger.lifecycle("[FoodVision] Flask server already running on port 5000.")
            return
        }

        val dir = backendDir.get().asFile
        val batFile = File(dir, "start_server.bat")
        if (!batFile.exists()) {
            logger.warn("[FoodVision] Missing ${batFile.absolutePath}; skipping backend auto-start.")
            return
        }

        runCatching {
            val psCommand = "Start-Process -FilePath '${batFile.absolutePath.replace("'", "''")}' -WorkingDirectory '${dir.absolutePath.replace("'", "''")}' -WindowStyle Minimized"
            val launcher = ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", psCommand)
                .directory(dir)
                .start()
            launcher.waitFor(5000, TimeUnit.MILLISECONDS)
            logger.lifecycle("[FoodVision] Started FoodVision Flask Server in a minimized window.")
        }.onFailure { err ->
            logger.warn("[FoodVision] Could not auto-start Flask server: ${err.message}")
        }
    }

    private fun isPortOpen(host: String, port: Int): Boolean =
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), 200)
                true
            }
        }.getOrDefault(false)

    private fun isBackendProcessRunning(): Boolean =
        runCatching {
            ProcessHandle.allProcesses().anyMatch { ph ->
                val cmd = ph.info().commandLine().orElse("").lowercase()
                cmd.contains("start_server.bat") || (cmd.contains("python") && cmd.contains("app.py"))
            }
        }.getOrDefault(false)

    private fun setupAdbReverseBestEffort() {
        val adbExe = findAdbExecutable() ?: return
        runCatching {
            val proc = ProcessBuilder(adbExe.absolutePath, "reverse", "tcp:5000", "tcp:5000")
                .redirectErrorStream(true)
                .start()
            proc.waitFor(1500, TimeUnit.MILLISECONDS)
        }
    }

    private fun findAdbExecutable(): File? {
        val propsFile = localPropertiesFile.orNull?.asFile
        if (propsFile != null && propsFile.exists()) {
            val props = Properties()
            runCatching { propsFile.inputStream().use { props.load(it) } }
            val sdkDir = props.getProperty("sdk.dir")
            if (!sdkDir.isNullOrBlank()) {
                val candidate = File(sdkDir, "platform-tools/adb.exe")
                if (candidate.exists()) return candidate
            }
        }
        val localAppData = System.getenv("LOCALAPPDATA") ?: return null
        val fallback = File(localAppData, "Android/Sdk/platform-tools/adb.exe")
        return if (fallback.exists()) fallback else null
    }
}

val generateServerConfig = tasks.register<GenerateServerConfigTask>("generateServerConfig") {
    outputDir.set(layout.buildDirectory.dir("generated/source/serverConfig"))
    outputs.upToDateWhen { false }
}

val ensureBackendRunning = tasks.register<EnsureBackendRunningTask>("ensureBackendRunning") {
    backendDir.set(rootProject.layout.projectDirectory.dir("backend"))
    localPropertiesFile.set(rootProject.layout.projectDirectory.file("local.properties"))
    skipAutoStart.set(providers.gradleProperty("skipBackendAutoStart").map { it.toBoolean() }.orElse(false))
    outputs.upToDateWhen { false }
}

androidComponents {
    onVariants { variant ->
        variant.sources.java?.addGeneratedSourceDirectory(
            generateServerConfig,
            GenerateServerConfigTask::outputDir
        )
    }
}

tasks.matching { it.name == "assembleDebug" }.configureEach {
    dependsOn(ensureBackendRunning)
}

android {
    namespace = "com.example.foodvison"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.foodvison"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)

    // Firebase (versions managed by the BoM)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)

    // Retrofit for Flask API calls
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)

    // CameraX for live viewfinder preview
    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)

    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
