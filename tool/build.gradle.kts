import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLParameters
import javax.net.ssl.X509TrustManager
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.light.sdk)
}

/**
 * Fat Secret access is configured outside the repository. The distributed build asks the proxy in
 * `api/` at `LIGHTFARE_API_URL`, which comes from `-PlightfareApiUrl=`, then
 * `~/.config/lightfare/api.env`, then the deployed Worker; that build embeds no credentials.
 * `-PfatSecretDirect=true` is the owner's own build: it reads `~/.config/lightfare/fatsecret.env`
 * with `FATSECRET_CLIENT_ID` and `FATSECRET_CLIENT_SECRET`, and only that build fails when they
 * are missing. `-PallowNoFatSecret=true` is the explicit offline/CI opt-out that skips that
 * failure; with no credentials a direct build has no provider and reads bundled foods only.
 */
fun envValues(file: File): Map<String, String> =
    if (!file.isFile) {
        emptyMap()
    } else {
        file.readLines().mapNotNull { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@mapNotNull null
            val split = trimmed.indexOf('=')
            if (split <= 0) return@mapNotNull null
            trimmed.substring(0, split).trim() to
                trimmed.substring(split + 1).trim().trim('"').trim('\'')
        }.toMap()
    }

fun buildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val fatSecretFile = providers.gradleProperty("fatSecretEnv").orNull
    ?.let { File(it) }
    ?: File(System.getProperty("user.home"), ".config/lightfare/fatsecret.env")
val fatSecret = envValues(fatSecretFile)
val allowNoFatSecret = providers.gradleProperty("allowNoFatSecret").orNull.toBoolean()
val fatSecretDirect = providers.gradleProperty("fatSecretDirect").orNull.toBoolean()
val missingFatSecret = listOf("FATSECRET_CLIENT_ID", "FATSECRET_CLIENT_SECRET")
    .filter { fatSecret[it].isNullOrBlank() }
if (fatSecretDirect && !allowNoFatSecret && (!fatSecretFile.isFile || missingFatSecret.isNotEmpty())) {
    throw GradleException(
        "Fat Secret credentials are missing: ${fatSecretFile.absolutePath}" +
            (if (missingFatSecret.isEmpty()) "" else " (missing ${missingFatSecret.joinToString()})") +
            ". Create the file with both keys (mode 600), omit -PfatSecretDirect=true for the " +
            "proxy build, or build with -PallowNoFatSecret=true for the bundled-only binary.",
    )
}

/** The proxy build's base URL; the phone mints no token and holds no credential. */
val lightfareApiUrl = providers.gradleProperty("lightfareApiUrl").orNull?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: envValues(File(System.getProperty("user.home"), ".config/lightfare/api.env"))["LIGHTFARE_API_URL"]
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
    ?: "https://lightfare-api.wise-joy6279.workers.dev"

android {
    compileSdk = rootProject.ext["compileSdk"] as Int

    signingConfigs {
        create("lightsdkDev") {
            storeFile = file("../sdk/keys/lightsdk-dev.jks")
            storePassword = "android"
            keyAlias = "lightsdk-dev"
            keyPassword = "android"
            enableV3Signing = true
            enableV4Signing = true
        }
    }

    defaultConfig {
        minSdk = rootProject.ext["minSdk"] as Int
        targetSdk = rootProject.ext["targetSdk"] as Int

        manifestPlaceholders["sdkVersion"] = property("sdkVersion") as String

        buildConfigField("String", "LIGHTFARE_API_URL", buildConfigString(lightfareApiUrl))
        buildConfigField("boolean", "FATSECRET_DIRECT", fatSecretDirect.toString())
        // Only a direct-mode build embeds the pair; a proxy build carries no credential value.
        buildConfigField(
            "String",
            "FATSECRET_CLIENT_ID",
            buildConfigString(if (fatSecretDirect) fatSecret["FATSECRET_CLIENT_ID"] ?: "" else ""),
        )
        buildConfigField(
            "String",
            "FATSECRET_CLIENT_SECRET",
            buildConfigString(if (fatSecretDirect) fatSecret["FATSECRET_CLIENT_SECRET"] ?: "" else ""),
        )
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug { signingConfig = signingConfigs.getByName("lightsdkDev") }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("lightsdkDev")
        }
    }

    lint {
        warningsAsErrors = false
        error += "RestrictedApi"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(rootProject.ext["jvmTarget"] as String)
        targetCompatibility = JavaVersion.toVersion(rootProject.ext["jvmTarget"] as String)
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(
            org.jetbrains.kotlin.gradle.dsl.JvmTarget.fromTarget(
                rootProject.ext["jvmTarget"] as String
            )
        )
    }
}

dependencies {
    implementation(project(":sdk:client"))
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlin.test)
    ksp(libs.androidx.room.compiler)
}

/**
 * Uploads the debug APK to a device/emulator running the Light SDK server, via the "developer" tool
 * manager branch (see DeveloperModeDataTree.kt in sdk/server), and waits for the device to report
 * that the tool was (re)installed.
 *
 * Usage: ./gradlew :tool:uploadTool -Pdevice.ip=192.168.1.42 -Pdevice.token=<hex signing key> \
 * [-Pdevice.port=54449] [-Pdevice.timeoutSeconds=60]
 *
 * device.token must be one of the device's HMAC signing keys, hex-encoded - either its primaryKey
 * (shown in the Tool Manager URL, e.g. "...#abc123") or a key minted/persisted under the
 * "Authentication" branch. Every request is signed with it (see authedRequest/sign below); it is
 * not sent as a bearer token.
 */
abstract class UploadToolTask : DefaultTask() {

    @get:Internal abstract val apkDir: DirectoryProperty

    @get:Internal abstract val packageName: Property<String>

    @get:Internal abstract val ipAddress: Property<String>

    @get:Internal abstract val port: Property<Int>

    @get:Internal abstract val token: Property<String>

    @get:Internal abstract val timeoutSeconds: Property<Long>

    @get:Internal abstract val pollIntervalSeconds: Property<Long>

    // The server presents a cert for its own *.my.local-ip.co hostname (see
    // ToolManagerServiceAndroid), which will never match when we connect straight to a LAN
    // IP/port. Trusting everything here is fine: this is a local dev-upload tool talking
    // to a device the caller already picked by IP, not a general-purpose HTTP client.
    private fun insecureHttpClient(): HttpClient {
        val trustAll =
            object : X509TrustManager {
                override fun checkClientTrusted(
                    chain: Array<out X509Certificate>?,
                    authType: String?,
                ) = Unit

                override fun checkServerTrusted(
                    chain: Array<out X509Certificate>?,
                    authType: String?,
                ) = Unit

                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            }
        val sslContext =
            SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustAll), SecureRandom()) }
        val sslParameters = SSLParameters().apply { endpointIdentificationAlgorithm = "" }
        return HttpClient.newBuilder().sslContext(sslContext).sslParameters(sslParameters).build()
    }

    private fun localIpHost(ip: String) = "${ip.replace(".", "-")}.my.local-ip.co"

    private fun baseUrl() = "https://${localIpHost(ipAddress.get())}:${port.get()}"

    // The server has no idea what an "Authorization: Bearer" header is - every /api/ request
    // must instead be signed with HMAC-SHA256 over "method\npath\ntimestampMillis", keyed by the
    // hex-decoded device.token (see RequestSigning.kt/ToolManagerAuth.kt in the toolmanager lib).
    // device.token must therefore be a hex string - i.e. one of the keys the device itself
    // generated (its primaryKey, shown in the Tool Manager URL) or minted (persisted, encrypted,
    // under the "Authentication" branch) - not an arbitrary human-chosen password.
    private fun String.hexToBytes(): ByteArray {
        require(length % 2 == 0) { "device.token must be a hex-encoded key (odd length: $length)" }
        return ByteArray(length / 2) { i ->
            ((this[2 * i].digitToInt(16) shl 4) or this[2 * i + 1].digitToInt(16)).toByte()
        }
    }

    private fun sign(method: String, path: String, timestampMillis: Long): String {
        val canonical = "$method\n$path\n$timestampMillis"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(token.get().hexToBytes(), "HmacSHA256"))
        return mac.doFinal(canonical.toByteArray(Charsets.UTF_8)).toHexString()
    }

    private fun authedRequest(uri: URI, method: String): HttpRequest.Builder {
        val timestampMillis = System.currentTimeMillis()
        return HttpRequest.newBuilder(uri)
            .header("X-Tm-Timestamp", timestampMillis.toString())
            .header("X-Tm-Signature", sign(method, uri.rawPath, timestampMillis))
    }

    // Server serializes the tools list as
    // {"tools":[{"packageName":"...","lastUpdateMillis":n},...]}
    // in declaration order (ApkInboxDataTree.ToolMeta).
    private fun extractLastUpdateMillis(json: String, packageName: String): Long? {
        val pattern =
            Regex(
                "\\{\"packageName\":\"${Regex.escape(packageName)}\",\"lastUpdateMillis\":(\\d+)\\}"
            )
        return pattern.find(json)?.groupValues?.get(1)?.toLong()
    }

    @TaskAction
    fun upload() {
        val missing =
            listOfNotNull(
                "device.ip".takeUnless { ipAddress.isPresent },
                "device.token".takeUnless { token.isPresent },
            )
        if (missing.isNotEmpty()) {
            throw GradleException(
                "Missing required propert${if (missing.size == 1) "y" else "ies"}: " +
                    missing.joinToString(", ") { "-P$it=..." }
            )
        }

        val apk =
            apkDir
                .get()
                .asFileTree
                .files
                .filter { it.extension == "apk" }
                .let { apks ->
                    apks.singleOrNull()
                        ?: throw GradleException(
                            "Expected exactly one .apk in ${apkDir.get()}, found: $apks"
                        )
                }
        val pkg = packageName.get()
        val client = insecureHttpClient()
        val toolMetaUri = URI("${baseUrl()}/api/data/developer/toolMeta")

        fun fetchLastUpdateMillis(): Long? {
            val response =
                client.send(
                    authedRequest(toolMetaUri, "GET").GET().build(),
                    HttpResponse.BodyHandlers.ofString(),
                )
            check(response.statusCode() == 200) {
                "Failed to query toolMeta: HTTP ${response.statusCode()} - ${response.body()}"
            }
            return extractLastUpdateMillis(response.body(), pkg)
        }

        logger.lifecycle(
            "Checking current install state of $pkg on ${ipAddress.get()}:${port.get()}..."
        )
        val before = fetchLastUpdateMillis()
        logger.lifecycle(
            if (before == null) "$pkg is not currently installed on the device."
            else "$pkg is currently installed, last updated at $before."
        )

        val uploadFileName = "$pkg.apk"
        logger.lifecycle("Uploading ${apk.name} (${apk.length()} bytes) as $uploadFileName...")
        val uploadResponse =
            client.send(
                authedRequest(
                        URI("${baseUrl()}/api/upload/developer/apkInbox/$uploadFileName"),
                        "POST",
                    )
                    .POST(HttpRequest.BodyPublishers.ofFile(apk.toPath()))
                    .build(),
                HttpResponse.BodyHandlers.ofString(),
            )
        check(uploadResponse.statusCode() == 200) {
            "Upload failed: HTTP ${uploadResponse.statusCode()} - ${uploadResponse.body()}"
        }

        val notifyResponse =
            client.send(
                authedRequest(
                        URI("${baseUrl()}/api/notify/developer/apkInbox/$uploadFileName"),
                        "POST",
                    )
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build(),
                HttpResponse.BodyHandlers.ofString(),
            )
        check(notifyResponse.statusCode() == 200) {
            "Notify failed: HTTP ${notifyResponse.statusCode()} - ${notifyResponse.body()}"
        }

        logger.lifecycle("Uploaded. Waiting for the device to install/update $pkg...")
        val deadlineMs = System.currentTimeMillis() + timeoutSeconds.get() * 1000
        val pollIntervalMs = pollIntervalSeconds.get() * 1000
        while (true) {
            Thread.sleep(pollIntervalMs)
            val after = fetchLastUpdateMillis()
            if (after != null && after != before) {
                logger.lifecycle("$pkg installed/updated (lastUpdateMillis=$after).")
                return
            }
            if (System.currentTimeMillis() >= deadlineMs) {
                throw GradleException(
                    "Timed out after ${timeoutSeconds.get()}s waiting for $pkg to install/update on the device."
                )
            }
        }
    }
}

tasks.register<UploadToolTask>("uploadTool") {
    group = "light sdk"
    description = "Uploads the debug APK to a Light SDK server and waits for it to install/update."
    dependsOn("assembleDebug")

    apkDir.set(layout.buildDirectory.dir("outputs/apk/debug"))
    packageName.set(
        requireNotNull(android.defaultConfig.applicationId) { "applicationId is not set" }
    )
    ipAddress.set(providers.gradleProperty("device.ip").orElse("127.0.0.1"))
    port.set(providers.gradleProperty("device.port").map { it.toInt() }.orElse(54449))
    token.set(providers.gradleProperty("device.token"))
    timeoutSeconds.set(
        providers.gradleProperty("device.timeoutSeconds").map { it.toLong() }.orElse(60L)
    )
    pollIntervalSeconds.set(2L)
}
