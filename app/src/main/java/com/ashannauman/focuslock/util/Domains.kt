package com.ashannauman.focuslock.util

/**
 * The part of an address that website rules are matched on: "https://www.Example.com/page"
 * becomes "example.com". Used both for what is typed in and for what the browser shows, so the
 * two always agree.
 */
fun domainOf(address: String): String =
    address.trim()
        .lowercase()
        .removePrefix("https://")
        .removePrefix("http://")
        .removePrefix("www.")
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore('#')
