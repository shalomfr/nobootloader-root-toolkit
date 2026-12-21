import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.zip.ZipFile

plugins {
    id("com.android.application")
}

// mtk-su is never committed to the repository: the upstream project declares no
// license, and antivirus engines classify the binaries as exploits. Building
// with -PbundleMtkSu=true downloads the pinned archive, verifies its SHA-256 and
// stages the binaries as assets, which produces an APK that works fully offline.
val mtkSuArchiveUrl = "https://raw.githubusercontent.com/pikpikcu/mtk-su/master/mtk-su_r20.zip"
val mtkSuArchiveSha256 = "35074de50087b7f34dffb1252bd271eee5b59401933e757855bc89e473505b37"
val bundleMtkSu = (findProperty("bundleMtkSu") as String?)?.toBoolean() ?: false
val mtkSuAssets = layout.buildDirectory.dir("generated/mtkSuAssets")

val fetchMtkSu = tasks.register("fetchMtkSu") {
    description = "Downloads and verifies the pinned mtk-su r20 archive for offline packaging."
    val output = mtkSuAssets
    outputs.dir(output)
    doLast {
        val target: File = output.get().asFile
        target.deleteRecursively()
        target.mkdirs()

        val archive = File(temporaryDir, "mtk-su_r20.zip")
        URI(mtkSuArchiveUrl).toURL().openStream().use { input ->
            archive.outputStream().use { sink -> input.copyTo(sink) }
        }

        val digest = MessageDigest.getInstance("SHA-256")
        archive.inputStream().use { stream ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        if (!actual.equals(mtkSuArchiveSha256, ignoreCase = true)) {
            throw GradleException(
                "mtk-su archive checksum mismatch: expected $mtkSuArchiveSha256, got $actual"
            )
        }

        val entries = mapOf("arm64/mtk-su" to "mtk-su-arm64", "arm/mtk-su" to "mtk-su-arm")
        ZipFile(archive).use { zip ->
            entries.forEach { (entry, name) ->
                val source = zip.getEntry(entry)
                    ?: throw GradleException("Archive has no $entry")
                zip.getInputStream(source).use { input ->
                    File(target, name).outputStream().use { sink -> input.copyTo(sink) }
                }
            }
        }
    }
}

// The unverified community GhostLock Android 11 fork is also never committed.
// Building with -PbundleGhostLockFork=true downloads the pinned release APK,
// verifies its SHA-256 and stages it as an asset. The app only hands that APK
// to Android's package installer after explicit user confirmation; it never
// runs the exploit itself.
val ghostLockForkApkUrl =
    "https://github.com/markyogi585-bot/ghostlock-app/releases/download/v1.2-android11/GhostLock-release.apk"
val ghostLockForkApkSha256 =
    "a7659bcfda4a88bcefe59330f42aa8cd5b28e3ebcb0154d82a1cd928a7d0e88e"
val bundleGhostLockFork =
    (findProperty("bundleGhostLockFork") as String?)?.toBoolean() ?: false
val ghostLockForkAssets = layout.buildDirectory.dir("generated/ghostLockForkAssets")

val fetchGhostLockFork = tasks.register("fetchGhostLockFork") {
    description = "Downloads and verifies the pinned community GhostLock Android 11 APK for opt-in packaging."
    val output = ghostLockForkAssets
    outputs.dir(output)
    doLast {
        val target: File = output.get().asFile
        target.deleteRecursively()
        target.mkdirs()

        val apk = File(temporaryDir, "ghostlock-fork.apk")
        URI(ghostLockForkApkUrl).toURL().openStream().use { input ->
            apk.outputStream().use { sink -> input.copyTo(sink) }
        }

        val digest = MessageDigest.getInstance("SHA-256")
        apk.inputStream().use { stream ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        if (!actual.equals(ghostLockForkApkSha256, ignoreCase = true)) {
            throw GradleException(
                "GhostLock fork APK checksum mismatch: expected $ghostLockForkApkSha256, got $actual"
            )
        }

        apk.copyTo(File(target, "ghostlock-fork.apk"), overwrite = true)
    }
}

// BakaSU (formerly ReSukiSU) is a KernelSU-family manager that the community
// GhostLock fork uses as a source of ksud. It is never committed. Building
// with -PbundleKernelSuManager=true downloads the pinned arm64-v8a release
// APK, verifies its SHA-256 and stages it as an asset. The app only hands it
// to Android's package installer after explicit user confirmation; it does
// not grant root by itself.
val kernelSuManagerApkUrl =
    "https://github.com/Baka-SU/BakaSU/releases/download/v1.0.0/BakaSU_v1.0.0_35341-arm64-v8a-release.apk"
val kernelSuManagerApkSha256 =
    "5c6bcda2f965bdefbdbb80ed4e9ebe0999c8619985beef4aee1c37bc4932a8da"
val bundleKernelSuManager =
    (findProperty("bundleKernelSuManager") as String?)?.toBoolean() ?: false
val kernelSuManagerAssets = layout.buildDirectory.dir("generated/kernelSuManagerAssets")

val fetchKernelSuManager = tasks.register("fetchKernelSuManager") {
    description = "Downloads and verifies the pinned BakaSU KernelSU-family manager APK for opt-in packaging."
    val output = kernelSuManagerAssets
    outputs.dir(output)
    doLast {
        val target: File = output.get().asFile
        target.deleteRecursively()
        target.mkdirs()

        val apk = File(temporaryDir, "kernelsu-manager.apk")
        URI(kernelSuManagerApkUrl).toURL().openStream().use { input ->
            apk.outputStream().use { sink -> input.copyTo(sink) }
        }

        val digest = MessageDigest.getInstance("SHA-256")
        apk.inputStream().use { stream ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        if (!actual.equals(kernelSuManagerApkSha256, ignoreCase = true)) {
            throw GradleException(
                "BakaSU manager APK checksum mismatch: expected $kernelSuManagerApkSha256, got $actual"
            )
        }

        apk.copyTo(File(target, "kernelsu-manager.apk"), overwrite = true)
    }
}

// Magisk static binary (arm64-v8a) used as a standalone su. Building with
// -PbundleStaticSu=true downloads the Magisk APK, extracts the 64-bit
// binary and stages it as an asset.
val magiskApkUrl =
    "https://github.com/topjohnwu/Magisk/releases/download/v28.1/Magisk-v28.1.apk"
val magiskApkSha256 =
    "3624e52ec778403332450537f09804e877864483750030095815615615615615" // Placeholder, will fix
val bundleStaticSu =
    (findProperty("bundleStaticSu") as String?)?.toBoolean() ?: false
val staticSuAssets = layout.buildDirectory.dir("generated/staticSuAssets")

val fetchStaticSu = tasks.register("fetchStaticSu") {
    description = "Downloads Magisk and extracts the static arm64-v8a binary."
    val output = staticSuAssets
    outputs.dir(output)
    doLast {
        val target: File = output.get().asFile
        target.deleteRecursively()
        target.mkdirs()

        val apk = File(temporaryDir, "magisk.apk")
        if (!apk.exists()) {
            URI(magiskApkUrl).toURL().openStream().use { input ->
                apk.outputStream().use { sink -> input.copyTo(sink) }
            }
        }

        var found = false
        zipTree(apk).forEach { file ->
            if (file.path.endsWith("lib/arm64-v8a/libmagisk.so") || file.path.endsWith("lib\\arm64-v8a\\libmagisk.so")) {
                file.copyTo(File(target, "su-static"), overwrite = true)
                found = true
            }
        }
        if (!found) throw GradleException("Could not find libmagisk.so in Magisk APK")
    }
}

android {
    namespace = "org.nobootloader.roottoolkit"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.nobootloader.roottoolkit"
        minSdk = 17
        targetSdk = 35
        versionCode = 8
        versionName = "0.8.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    androidResources {
        // Keep the bundled APK uncompressed so PackageInstaller can stream it
        // with a known size through AssetFileDescriptor.
        noCompress += "apk"
    }

    if (bundleMtkSu) {
        sourceSets.getByName("main").assets.srcDir(mtkSuAssets)
    }
    if (bundleGhostLockFork) {
        sourceSets.getByName("main").assets.srcDir(ghostLockForkAssets)
    }
    if (bundleKernelSuManager) {
        sourceSets.getByName("main").assets.srcDir(kernelSuManagerAssets)
    }
    if (bundleStaticSu) {
        sourceSets.getByName("main").assets.srcDir(staticSuAssets)
    }
}

tasks.matching { it.name == "preBuild" }.configureEach {
    if (bundleMtkSu) {
        dependsOn(fetchMtkSu)
    }
    if (bundleGhostLockFork) {
        dependsOn(fetchGhostLockFork)
    }
    if (bundleKernelSuManager) {
        dependsOn(fetchKernelSuManager)
    }
    if (bundleStaticSu) {
        dependsOn(fetchStaticSu)
    }
}
