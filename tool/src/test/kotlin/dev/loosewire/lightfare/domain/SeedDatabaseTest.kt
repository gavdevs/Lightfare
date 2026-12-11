package dev.loosewire.lightfare.domain

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * Reads the committed asset back with the converter's own SQLite reader. Room cannot run on a
 * JVM test, so this exercises the shipped catalogue itself: the parts are joined byte for byte,
 * then schema lookup, nutrient rows and the FTS4 index are checked against USDA values for a
 * known food.
 */
class SeedDatabaseTest {
    @Test
    fun knownFoodReturnsUsdaKcalAndMacrosPerHundredGrams() {
        val database = findDatabase()
        assertTrue(database.length() > 1_000_000, "foods.db looks truncated: ${database.length()} bytes")

        val output = run(callVerifier(database, "Egg, whole, raw, fresh"))
        val values = parse(output)

        assertEquals("171287", values["id"], output)
        assertEquals("243.0", values["serving_grams"], output)
        assertEquals(143.0, values["energy_kcal"]?.toDouble(), output)
        assertEquals(12.6, values["protein_g"]?.toDouble(), output)
        assertEquals(9.51, values["fat_g"]?.toDouble(), output)
        assertEquals(0.72, values["carbohydrate_g"]?.toDouble(), output)
        assertEquals(0.0, values["fibre_g"]?.toDouble(), output)
        assertEquals(142.0, values["sodium_mg"]?.toDouble(), output)

        val hits = values["fts_hits"].orEmpty().split('|')
        assertTrue(
            "Egg, whole, raw, fresh" in hits,
            "FTS4 search did not return the known food: $output",
        )
    }

    @Test
    fun converterKeepsEveryUsdaPortionForAFood() {
        val database = findDatabase()
        val output = run(callVerifier(database, "Egg, whole, raw, fresh"))
        val values = parse(output)

        assertEquals("6", values["portions"], output)
        // The first portion stays the food's serving for every caller that predates portions.
        assertEquals(
            "${values["serving_label"]}|${values["serving_grams"]}",
            values["portion.0"],
            output,
        )
        assertEquals("1 medium|44.0", values["portion.1"], output)
        assertEquals("1 large|50.0", values["portion.5"], output)
        assertEquals(6, values.keys.count { it.startsWith("portion.") }, output)
    }

    private fun findDatabase(): File {
        val candidates = listOf(
            File("src/main/assets/foods"),
            File("tool/src/main/assets/foods"),
            File("../tool/src/main/assets/foods"),
        )
        val root = candidates.firstOrNull { File(it, "parts.json").isFile }
            ?: error("foods/parts.json not found; looked in ${candidates.joinToString { it.path }}")
        return assemble(root)
    }

    /** Joins the allowlisted parts in manifest order into a temporary database for the verifier. */
    private fun assemble(root: File): File {
        val manifest = Json.parseToJsonElement(File(root, "parts.json").readText()).jsonObject
        val database = File.createTempFile("lightfare-foods", ".db")
        database.deleteOnExit()
        database.outputStream().use { output ->
            manifest.getValue("parts").jsonArray.forEach { entry ->
                val part = entry.jsonObject
                val name = part.getValue("name").jsonPrimitive.content
                val bytes = File(root, name).readBytes()
                assertEquals(part.getValue("bytes").jsonPrimitive.long, bytes.size.toLong(), "$name length")
                output.write(bytes)
            }
        }
        return database
    }

    private fun callVerifier(database: File, food: String): List<String> {
        val script = listOf(
            File("../tools/build-foods-db/verify_seed.py"),
            File("tools/build-foods-db/verify_seed.py"),
        ).firstOrNull { it.isFile } ?: error("verify_seed.py not found")
        return listOf("python3", script.path, database.path, food)
    }

    private fun run(command: List<String>): String {
        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val exit = process.waitFor()
        assertTrue(exit == 0, "verifier failed ($exit): $output")
        return output
    }

    private fun parse(output: String): Map<String, String> =
        output.lineSequence()
            .mapNotNull { line ->
                val separator = line.indexOf('=')
                if (separator <= 0) null else line.substring(0, separator) to line.substring(separator + 1)
            }
            .toMap()
}
