package dev.loosewire.lightfare.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The source guard for the one food screen: exactly one composable draws a food, both routes call
 * it once, and the amount band is the only stepper in the app.
 */
class FoodPanelGuardTest {

    @Test
    fun exactlyOneFileDeclaresTheFoodPanel() {
        val declaring = files().filter { "fun FoodPanel(" in it.readText() }.map(::relative)

        assertEquals(listOf("ui/FoodPanel.kt"), declaring)
    }

    @Test
    fun eachRouteCallsThePanelExactlyOnce() {
        listOf("ui/AddScreen.kt", "ui/EntryEditScreen.kt").forEach { path ->
            val text = textOf(path)
            assertEquals(1, text.split("FoodPanel(").size - 1, "$path must call FoodPanel( once")
            assertFalse(
                "NUTRITION · PER 100 G" in text,
                "$path draws its own nutrition table instead of the panel's",
            )
        }
    }

    @Test
    fun onlyThePanelDrawsTheNutrientTable() {
        val owners = files().filter { "NUTRITION · PER 100 G" in it.readText() }.map(::relative)

        assertEquals(listOf("ui/FoodPanel.kt"), owners)
    }

    @Test
    fun onlyThePanelAndTheWeightScreenUseTheBand() {
        val callers = files()
            .filter { relative(it) != "ui/AmountEdit.kt" && "AmountBand(" in it.readText() }
            .map(::relative)
            .sorted()

        assertEquals(listOf("ui/FoodPanel.kt", "ui/WeightEntryScreen.kt"), callers)
        assertTrue(
            "fun AmountBand(" in textOf("ui/AmountEdit.kt"),
            "ui/AmountEdit.kt must declare the band",
        )
    }

    @Test
    fun theWeightScreenHasNoTextStepper() {
        val weight = textOf("ui/WeightEntryScreen.kt")

        assertTrue("AmountBand(" in weight, "WeightEntryScreen.kt must use the band")
        assertFalse("text = \"-\"" in weight, "WeightEntryScreen.kt still draws a text minus")
        assertFalse("text = \"+\"" in weight, "WeightEntryScreen.kt still draws a text plus")
    }

    @Test
    fun theQuantityMethodsExistOnlyInTheDraft() {
        listOf("fun changeQuantity", "fun setQuantity").forEach { declaration ->
            val owners = files().filter { declaration in it.readText() }.map(::relative)

            assertEquals(
                listOf("domain/QuantityDraft.kt"),
                owners,
                "$declaration must exist once, in the draft",
            )
        }
    }

    @Test
    fun noSecondFoodPanelSurvives() {
        files().forEach { file ->
            val text = file.readText()
            assertFalse("ServingPanel(" in text, "${relative(file)} still mentions ServingPanel(")
            assertFalse("DetailPanel(" in text, "${relative(file)} still mentions DetailPanel(")
        }
    }

    private fun files(): List<File> =
        sourceRoot().walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    private fun textOf(path: String): String =
        files().single { relative(it) == path }.readText()

    private fun relative(file: File): String =
        file.relativeTo(sourceRoot()).invariantSeparatorsPath
            .substringAfter("dev/loosewire/lightfare/")

    /** The Gradle test worker's working directory differs between the IDE and the CLI. */
    private fun sourceRoot(): File =
        listOf(File("src/main/kotlin"), File("tool/src/main/kotlin"))
            .firstOrNull { it.isDirectory }
            ?: fail("cannot find src/main/kotlin from ${File(".").absolutePath}")
}
