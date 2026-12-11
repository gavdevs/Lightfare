package dev.loosewire.lightfare.ui

import com.thelightphone.sdk.ui.LightTextVariant
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The type map is a contract, not a preference: six roles, each one SDK variant, and nothing
 * outside [Typography.kt] may name a variant or a size again.
 */
class TypographyTest {

    private val expected = mapOf(
        Role.HERO to LightTextVariant.Subtitle,
        Role.TITLE to LightTextVariant.Heading,
        Role.ITEM to LightTextVariant.Copy,
        Role.BODY to LightTextVariant.Fine,
        Role.KICKER to LightTextVariant.Detail,
        Role.CAPTION to LightTextVariant.Superfine,
    )

    private val forbidden = setOf("Title", "Paragraph", "ParagraphWide", "Subheading", "Micro", "Button")

    private val SP_UNIT = Regex("""\.sp\b""")

    @Test
    fun theMapIsExactlyTheSixAgreedPairs() {
        assertEquals(expected, Role.entries.associate { it to it.variant })
    }

    @Test
    fun noRoleUsesARetiredVariant() {
        Role.entries.forEach { role ->
            val name = role.variant.name
            assertTrue(name !in forbidden, "role $role maps to retired variant $name")
        }
    }

    @Test
    fun variantsAndSizeLiteralsStayInsideTheMap() {
        val root = sourceRoot()
        val files = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(files.isNotEmpty(), "no Kotlin sources under ${root.path}")

        files.forEach { file ->
            val relative = file.relativeTo(root).invariantSeparatorsPath
            file.readLines().forEachIndexed { index, line ->
                val where = "$relative:${index + 1}"
                if (!relative.endsWith("ui/Typography.kt")) {
                    assertTrue(
                        "LightTextVariant" !in line,
                        "$where names LightTextVariant outside ui/Typography.kt: $line",
                    )
                }
                if ("/ui/" in relative) {
                    // A size literal is a unit suffix, not the "sp" inside `spacedBy` or `split`.
                    assertTrue(SP_UNIT.find(line) == null, "$where sets type by hand (.sp): $line")
                    listOf("fontSize", "TextStyle(", "letterSpacing").forEach { needle ->
                        assertTrue(needle !in line, "$where sets type by hand ($needle): $line")
                    }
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
