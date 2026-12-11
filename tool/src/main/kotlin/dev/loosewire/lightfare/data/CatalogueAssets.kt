package dev.loosewire.lightfare.data

import com.thelightphone.sdk.SealedLightContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Serializable
internal data class CatalogueManifest(
    val schema: Int,
    val name: String,
    val bytes: Long,
    val sha256: String,
    val parts: List<CataloguePart>,
)

@Serializable
internal data class CataloguePart(
    val name: String,
    val bytes: Long,
)

/**
 * The shipped catalogue arrives as numbered `.dat` parts under `assets/foods/`, because the Tool
 * Library build server rejects `.db` assets and any asset over 5 MiB. Assembly into a database file
 * happens once per install: a later launch reuses the file only after its whole-file SHA-256 matches
 * the manifest, and a partial or mismatched file is rebuilt before Room ever opens it.
 */
internal object CatalogueAssets {
    const val DATABASE_NAME = "foods.db"

    private const val ROOT = "foods"
    private const val MANIFEST = "$ROOT/parts.json"
    private const val SCHEMA = 1
    private const val BUFFER = 64 * 1024

    private val JSON = Json { ignoreUnknownKeys = true }

    fun ensureInstalled(context: SealedLightContext): File =
        ensureInstalled(File(context.filesDir, ROOT), loadManifest(context), context::readAsset)

    internal fun ensureInstalled(
        directory: File,
        manifest: CatalogueManifest,
        readAsset: (String) -> ByteArray,
    ): File {
        val target = File(directory, manifest.name)
        if (isIntact(target, manifest)) return target
        assemble(readAsset, manifest, target)
        return target
    }

    internal fun isIntact(file: File, manifest: CatalogueManifest): Boolean =
        file.isFile &&
            file.length() == manifest.bytes &&
            hex(sha256(file)) == manifest.sha256.lowercase()

    /**
     * Writes to a sibling partial file and renames it into place only after every part has been read
     * and the whole-file hash matches, so a half-written or corrupt database never reaches Room.
     */
    internal fun assemble(readAsset: (String) -> ByteArray, manifest: CatalogueManifest, target: File) {
        val directory = checkNotNull(target.parentFile) { "catalogue has no directory: $target" }
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw IllegalStateException("could not create ${directory.path}")
        }
        val partial = File(directory, "${target.name}.partial")
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        try {
            FileOutputStream(partial).use { output ->
                for (part in manifest.parts) {
                    val bytes = readAsset("$ROOT/${part.name}")
                    check(bytes.size.toLong() == part.bytes) {
                        "catalogue part ${part.name} is ${bytes.size} bytes, expected ${part.bytes}"
                    }
                    output.write(bytes)
                    digest.update(bytes)
                    total += bytes.size
                }
            }
            check(total == manifest.bytes) {
                "catalogue is $total bytes, expected ${manifest.bytes}"
            }
            check(hex(digest.digest()) == manifest.sha256.lowercase()) {
                "catalogue does not match its manifest hash"
            }
            if (!partial.renameTo(target)) {
                throw IllegalStateException("could not move ${partial.path} to ${target.path}")
            }
        } catch (error: Throwable) {
            partial.delete()
            throw error
        }
    }

    private fun loadManifest(context: SealedLightContext): CatalogueManifest {
        val manifest = try {
            JSON.decodeFromString<CatalogueManifest>(context.readAsset(MANIFEST).decodeToString())
        } catch (error: SerializationException) {
            throw IllegalStateException("the shipped food catalogue manifest is unreadable", error)
        }
        check(manifest.schema == SCHEMA) {
            "unsupported food catalogue schema ${manifest.schema}"
        }
        check(manifest.name.isNotEmpty() && '/' !in manifest.name && '\\' !in manifest.name) {
            "invalid catalogue file name: ${manifest.name}"
        }
        check(manifest.bytes > 0 && manifest.parts.isNotEmpty()) {
            "food catalogue manifest describes no data"
        }
        return manifest
    }

    private fun sha256(file: File): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest()
    }

    private val HEX = "0123456789abcdef".toCharArray()

    private fun hex(bytes: ByteArray): String {
        val chars = CharArray(bytes.size * 2)
        bytes.forEachIndexed { index, byte ->
            val value = byte.toInt() and 0xff
            chars[index * 2] = HEX[value ushr 4]
            chars[index * 2 + 1] = HEX[value and 0x0f]
        }
        return String(chars)
    }
}
