package dev.loosewire.lightfare.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The tool handles no hardware keys: LightOS owns the wheel and the buttons, so no screen may
 * import `KeyEvent`, override the key callbacks or name a wheel scancode label again.
 */
class KeyActionsTest {

    private val forbidden = listOf("KeyEvent", "onKeyDown", "onKeyUp", "WheelKey", "WHEEL_")

    @Test
    fun noKeyHandlingSurvivesInTheTool() {
        val root = sourceRoot()
        val files = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(files.isNotEmpty(), "no Kotlin sources under ${root.path}")

        files.forEach { file ->
            val relative = file.relativeTo(root).invariantSeparatorsPath
            file.readLines().forEachIndexed { index, line ->
                val where = "$relative:${index + 1}"
                forbidden.forEach { needle ->
                    assertTrue(needle !in line, "$where mentions key handling ($needle): $line")
                }
            }
        }
    }

    /** The Gradle test worker's working directory differs between the IDE and the CLI. */
    private fun sourceRoot(): File =
        listOf(File("src/main/kotlin"), File("tool/src/main/kotlin"))
            .firstOrNull { it.isDirectory }
            ?: fail("cannot find src/main/kotlin from ${File(".").absolutePath}")
}
