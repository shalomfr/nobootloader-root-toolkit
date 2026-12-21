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

android {
    namespace = "org.nobootloader.roottoolkit"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.nobootloader.roottoolkit"
        minSdk = 17
        targetSdk = 35
        versionCode = 5
        versionName = "0.5.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    if (bundleMtkSu) {
        sourceSets.getByName("main").assets.srcDir(mtkSuAssets)
    }
}

if (bundleMtkSu) {
    tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(fetchMtkSu) }
}
