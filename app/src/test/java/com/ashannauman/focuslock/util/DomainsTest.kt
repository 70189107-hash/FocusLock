package com.ashannauman.focuslock.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DomainsTest {
    @Test
    fun `strips everything around the domain`() {
        listOf(
            "facebook.com", " Facebook.com ", "www.facebook.com", "https://facebook.com/",
            "https://www.facebook.com/groups/1?x=2", "http://facebook.com?x=2", "facebook.com#top"
        ).forEach { assertEquals(it, "facebook.com", domainOf(it)) }
    }

    @Test
    fun `keeps other subdomains apart`() {
        assertEquals("m.youtube.com", domainOf("https://m.youtube.com/watch"))
    }

    @Test
    fun `only removes www at the start`() {
        assertEquals("awww.com", domainOf("awww.com"))
    }
}
