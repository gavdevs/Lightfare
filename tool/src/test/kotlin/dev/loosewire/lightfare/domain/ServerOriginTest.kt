package dev.loosewire.lightfare.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ServerOriginTest {
    @Test
    fun aBareHttpOriginIsAccepted() {
        assertEquals("http://isengard:8091", ServerOrigin.normalize("http://isengard:8091"))
        assertEquals("http://isengard:8091", ServerOrigin.normalize("  http://isengard:8091  "))
    }

    @Test
    fun aTrailingSlashIsTrimmed() {
        assertEquals("https://example.dev", ServerOrigin.normalize("https://example.dev/"))
    }

    @Test
    fun aMissingSchemeIsRefused() {
        assertEquals(
            "Enter an http:// or https:// server origin.",
            assertFailsWith<IllegalArgumentException> {
                ServerOrigin.normalize("isengard:8091")
            }.message,
        )
    }

    @Test
    fun aNonHttpSchemeIsRefused() {
        assertEquals(
            "Enter an http:// or https:// server origin.",
            assertFailsWith<IllegalArgumentException> {
                ServerOrigin.normalize("ftp://example.dev")
            }.message,
        )
        assertEquals(
            "Enter an http:// or https:// server origin.",
            assertFailsWith<IllegalArgumentException> {
                ServerOrigin.normalize("http://")
            }.message,
        )
    }

    @Test
    fun aPathIsRefusedWithItsOwnLine() {
        assertEquals(
            "Enter the server origin, without /trpc or another path.",
            assertFailsWith<IllegalArgumentException> {
                ServerOrigin.normalize("https://example.dev/trpc")
            }.message,
        )
    }

    @Test
    fun credentialsAQueryAndAFragmentAreRefused() {
        val expected = "Server URL must not contain credentials, a query or a fragment."
        listOf(
            "https://user:pass@example.dev",
            "https://example.dev/?x=1",
            "https://example.dev/#frag",
        ).forEach { value ->
            assertEquals(
                expected,
                assertFailsWith<IllegalArgumentException> { ServerOrigin.normalize(value) }.message,
            )
        }
    }
}
