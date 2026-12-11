package dev.loosewire.lightfare.data

import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/**
 * Exercises assembly without Android or Room: once a verified file exists it is reused, and any
 * existing file that does not match the manifest is rebuilt before it can be opened.
 */
class CatalogueAssetsTest {
    @Test
    fun assemblyHappensOnceThenTheVerifiedFileIsReused() {
        withCatalogue { root, manifest, first, second ->
            var reads = 0
            val installed = CatalogueAssets.ensureInstalled(root, manifest, reader(first, second) { reads += 1 })
            assertEquals(2, reads)
            assertContentEquals(first + second, installed.readBytes())

            val reused = CatalogueAssets.ensureInstalled(root, manifest, reader(first, second) { reads += 1 })
            assertEquals(2, reads, "a verified file must not be re-read on the next launch")
            assertEquals(installed, reused)
        }
    }

    @Test
    fun anExistingFileThatDoesNotMatchTheManifestIsRebuilt() {
        withCatalogue { root, manifest, first, second ->
            File(root, manifest.name).writeBytes(ByteArray(first.size + second.size) { 0x5a })
            var reads = 0

            val installed = CatalogueAssets.ensureInstalled(root, manifest, reader(first, second) { reads += 1 })

            assertEquals(2, reads, "a mismatched file must be rebuilt from the parts")
            assertContentEquals(first + second, installed.readBytes())
        }
    }

    @Test
    fun aMismatchedPartIsRejectedWithoutPublishingAFile() {
        withCatalogue { root, manifest, first, second ->
            val readAsset: (String) -> ByteArray = { path ->
                if (path.endsWith("part01.dat")) first else second.copyOf(second.size - 1)
            }

            assertFailsWith<IllegalStateException> {
                CatalogueAssets.ensureInstalled(root, manifest, readAsset)
            }
            assertFalse(File(root, manifest.name).exists())
            assertFalse(File(root, "${manifest.name}.partial").exists())
        }
    }

    private fun reader(first: ByteArray, second: ByteArray, onRead: () -> Unit): (String) -> ByteArray =
        { path ->
            onRead()
            when {
                path.endsWith("part01.dat") -> first
                path.endsWith("part02.dat") -> second
                else -> error("unexpected asset: $path")
            }
        }

    private fun withCatalogue(block: (File, CatalogueManifest, ByteArray, ByteArray) -> Unit) {
        val directory = File.createTempFile("lightfare-catalogue", "").apply {
            delete()
            mkdirs()
        }
        try {
            val first = ByteArray(1024) { (it % 251).toByte() }
            val second = "the second part".encodeToByteArray()
            val whole = first + second
            val manifest = CatalogueManifest(
                schema = 1,
                name = "foods.db",
                bytes = whole.size.toLong(),
                sha256 = hex(MessageDigest.getInstance("SHA-256").digest(whole)),
                parts = listOf(
                    CataloguePart(name = "foods.part01.dat", bytes = first.size.toLong()),
                    CataloguePart(name = "foods.part02.dat", bytes = second.size.toLong()),
                ),
            )
            block(directory, manifest, first, second)
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") {
        val value = it.toInt() and 0xff
        "0123456789abcdef"[value ushr 4].toString() + "0123456789abcdef"[value and 0x0f]
    }
}
