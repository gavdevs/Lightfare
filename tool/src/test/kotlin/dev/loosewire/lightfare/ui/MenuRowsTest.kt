package dev.loosewire.lightfare.ui

import com.thelightphone.sdk.ui.LightIcons
import dev.loosewire.lightfare.domain.DayKey
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The menu's fixed contract: six destinations in the owner's order, one marked row, one inert row
 * while fasting is off, and the floating plus only on the panels that log. Pure, so no screen is
 * composed.
 */
class MenuRowsTest {
    private val expectedLabels = listOf(
        "TODAY",
        "DIARY",
        "LOG FOOD",
        "FASTING",
        "SEARCH FOODS",
        "SETTINGS",
    )

    private val expectedPanels = listOf(
        Panel.HOME,
        Panel.DIARY,
        Panel.ADD,
        Panel.FAST,
        Panel.LIBRARY,
        Panel.SETTINGS,
    )

    @Test
    fun theSixRowsAreTheOwnerOrder() {
        assertEquals(
            expectedLabels,
            menuRows(Panel.HOME, fastingFeatureOn = true).map { it.label },
        )
    }

    @Test
    fun theSixTargetsAreTheDestinations() {
        val panels = menuRows(Panel.HOME, fastingFeatureOn = true).map { it.panel }

        assertEquals(expectedPanels, panels)
        assertTrue(panels.none { it == Panel.MENU }, "no menu row may target the menu itself")
    }

    @Test
    fun exactlyTheOpeningDestinationIsCurrent() {
        expectedPanels.forEach { opening ->
            val rows = menuRows(opening, fastingFeatureOn = true)

            assertEquals(1, rows.count { it.current }, "exactly one current row for $opening")
            assertEquals(opening, rows.single { it.current }.panel, "wrong current row for $opening")
        }

        listOf(Panel.WATER, Panel.ENTRY_EDIT).forEach { opening ->
            assertEquals(
                0,
                menuRows(opening, fastingFeatureOn = true).count { it.current },
                "$opening is not a destination, so no row may be current",
            )
        }
    }

    @Test
    fun everyRowCarriesItsMark() {
        val marks = menuRows(Panel.HOME, fastingFeatureOn = true).map { it.mark }

        assertSame(LightIcons.ACCEPT, (marks[0] as MenuMark.Sdk).icon)
        assertSame(LightIcons.LIST, (marks[1] as MenuMark.Sdk).icon)
        assertEquals(MenuMark.Local(Glyph.PLUS_IN_CIRCLE), marks[2])
        assertSame(LightIcons.ALARM, (marks[3] as MenuMark.Sdk).icon)
        assertSame(LightIcons.SEARCH, (marks[4] as MenuMark.Sdk).icon)
        assertSame(LightIcons.SETTINGS, (marks[5] as MenuMark.Sdk).icon)
    }

    @Test
    fun fastingOffLeavesOnlyItsRowInert() {
        val off = menuRows(Panel.HOME, fastingFeatureOn = false)

        assertEquals(
            listOf(false, false, false, true, false, false),
            off.map { !it.enabled },
            "only FASTING may be disabled while the feature is off",
        )
        assertTrue(
            menuRows(Panel.HOME, fastingFeatureOn = true).all { it.enabled },
            "every row is enabled while fasting is on",
        )
    }

    @Test
    fun thePlusIsOnlyOnThePanelsThatLog() {
        val carried = setOf(
            Panel.HOME,
            Panel.DIARY,
            Panel.SETTINGS,
            Panel.FAST,
            Panel.LIBRARY,
            Panel.WATER,
            Panel.WEIGHT,
        )
        val notCarried = setOf(
            Panel.MENU,
            Panel.ADD,
            Panel.ENTRY_EDIT,
            Panel.COPY,
            Panel.HEIGHT,
        )

        Panel.entries.forEach { panel ->
            assertEquals(panel in carried, carriesQuickAdd(panel), "wrong plus for $panel")
        }
        assertEquals(carried, Panel.entries.filter { carriesQuickAdd(it) }.toSet())
        assertEquals(notCarried, Panel.entries.filterNot { carriesQuickAdd(it) }.toSet())
    }

    @Test
    fun aMenuRowHandsItsDestinationTheMenuUnderneath() {
        expectedPanels.filter { it != Panel.HOME }.forEach { target ->
            val history = menuDoor(target)
            assertEquals(listOf(Panel.MENU, target), history.panels, "wrong stack for $target")
            assertEquals(listOf(Panel.MENU), history.panels.dropLast(1), "one back step is the menu")
            assertEquals(2, history.panels.size, "$target must know two screens above home")
        }
    }

    @Test
    fun theMenuOpensRowsThroughTheMenuDoor() {
        val root = sourceRoot()
        val menu = root.walkTopDown()
            .firstOrNull { it.isFile && it.name == "MenuScreen.kt" }
            ?: fail("cannot find MenuScreen.kt under ${root.path}")
        val lines = menu.readLines()

        assertTrue(
            lines.any { "menuDoor(" in it },
            "MenuScreen.kt must open rows through menuDoor(",
        )
        lines.forEachIndexed { index, line ->
            assertFalse(
                "PanelHistory.ROOT" in line,
                "MenuScreen.kt:${index + 1} still mentions PanelHistory.ROOT: $line",
            )
        }
    }

    @Test
    fun theDiaryDoorIsTodayRooted() {
        val door = diaryDoor()

        assertEquals(DayKey.today(), door.date)
        assertEquals(listOf(Panel.DIARY), door.history.panels)
    }

    @Test
    fun theLibraryDoorIsTheLibraryRootedOnToday() {
        val door = libraryDoor()

        assertEquals(DayKey.today(), door.date)
        assertEquals(listOf(Panel.LIBRARY), door.history.panels)
    }

    @Test
    fun noNavigationFooterSurvives() {
        val root = sourceRoot()
        val files = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(files.isNotEmpty(), "no Kotlin sources under ${root.path}")

        val forbidden = listOf(
            "Footer" + "(",
            "footer" + "Slots(",
            "footer" + "Target(",
            "footer" + "Icon(",
            "footer" + "Description(",
            "Footer" + "Slot",
            "NAVIGATION" + "_SLOTS",
        )
        files.forEach { file ->
            val relative = file.relativeTo(root).invariantSeparatorsPath
            file.readLines().forEachIndexed { index, line ->
                forbidden.forEach { needle ->
                    assertFalse(
                        needle in line,
                        "$relative:${index + 1} still mentions $needle: $line",
                    )
                }
            }
        }
    }

    @Test
    fun theItemActionRowIsTheSurvivingEntryActions() {
        val root = sourceRoot()
        val files = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

        assertTrue(
            files.any { file -> file.readLines().any { "EntryActions(" in it } },
            "EntryActions( must still exist under ${root.path}",
        )
    }

    /** The Gradle test worker's working directory differs between the IDE and the CLI. */
    private fun sourceRoot(): File =
        listOf(File("src/main/kotlin"), File("tool/src/main/kotlin"))
            .firstOrNull { it.isDirectory }
            ?: fail("cannot find src/main/kotlin from ${File(".").absolutePath}")
}
