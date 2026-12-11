package dev.loosewire.lightfare.data

import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * Proves what the Tool Library build server receives: no `.db` asset, no asset over 5 MiB, and
 * parts that reproduce the database named by `parts.json` byte for byte.
 */
class AssetPartsTest {
    @Test
    fun shippedPartsReproduceTheManifestDatabase() {
        val assets = findAssets()
        val databaseFiles = assets.walkTopDown()
            .filter { it.isFile && it.extension.equals("db", ignoreCase = true) }
            .toList()
        assertTrue(databaseFiles.isEmpty(), "no .db may ship under assets/: $databaseFiles")

        val oversize = assets.walkTopDown()
            .filter { it.isFile && it.length() > MAX_ASSET_BYTES }
            .toList()
        assertTrue(oversize.isEmpty(), "assets over $MAX_ASSET_BYTES bytes: $oversize")

        val root = File(assets, "foods")
        val manifest = Json.parseToJsonElement(File(root, "parts.json").readText()).jsonObject
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        for (entry in manifest.getValue("parts").jsonArray) {
            val part = entry.jsonObject
            val name = part.getValue("name").jsonPrimitive.content
            val bytes = File(root, name).readBytes()
            assertEquals(part.getValue("bytes").jsonPrimitive.long, bytes.size.toLong(), "$name length")
            assertTrue(bytes.size <= MAX_ASSET_BYTES, "$name exceeds the build server's file limit")
            digest.update(bytes)
            total += bytes.size
        }
        assertEquals(manifest.getValue("bytes").jsonPrimitive.long, total, "manifest total bytes")
        assertEquals(
            manifest.getValue("sha256").jsonPrimitive.content.lowercase(),
            hex(digest.digest()),
            "manifest sha256",
        )
    }

    private fun findAssets(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("tool/src/main/assets"),
            File("../tool/src/main/assets"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("assets not found; looked in ${candidates.joinToString { it.path }}")
    }

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") {
        val value = it.toInt() and 0xff
        "0123456789abcdef"[value ushr 4].toString() + "0123456789abcdef"[value and 0x0f]
    }

    private companion object {
        const val MAX_ASSET_BYTES = 5L * 1024 * 1024
    }
}
