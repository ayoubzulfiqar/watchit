package com.ayoubzulfiqar.watchit.domain.shield

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShieldFilterListTest {

    @AfterTest
    fun reset() {
        ShieldFilterList.installDynamicList(HostBlocklist.EMPTY)
        ShieldFilterList.setUserRules(emptyList(), emptyList())
    }

    @Test
    fun curatedListBlocksSuffixes() {
        assertTrue(ShieldFilterList.isBlockedHost("popads.net"))
        assertTrue(ShieldFilterList.isBlockedHost("cdn.popads.net"))
        assertEquals("Built-in list", ShieldFilterList.blockSource("www.doubleclick.net"))
        assertFalse(ShieldFilterList.isBlockedHost("notpopads.net"))
        assertNull(ShieldFilterList.blockSource("animex.one"))
    }

    @Test
    fun dynamicListExtendsCuratedList() {
        assertFalse(ShieldFilterList.isBlockedHost("ads.dynamic-example.com"))
        ShieldFilterList.installDynamicList(HostBlocklist.fromDomains(listOf("dynamic-example.com")))
        assertTrue(ShieldFilterList.isBlockedHost("ads.dynamic-example.com"))
        assertEquals("Filter list", ShieldFilterList.blockSource("ads.dynamic-example.com"))
        assertEquals(1, ShieldFilterList.dynamicEntryCount)
    }

    @Test
    fun userAllowlistOverridesEveryLayer() {
        ShieldFilterList.installDynamicList(HostBlocklist.fromDomains(listOf("dynamic-example.com")))
        ShieldFilterList.setUserRules(allow = listOf("popads.net", "dynamic-example.com"), block = emptyList())
        assertFalse(ShieldFilterList.isBlockedHost("cdn.popads.net"))
        assertFalse(ShieldFilterList.isBlockedHost("ads.dynamic-example.com"))
        assertTrue(ShieldFilterList.isAllowlisted("www.popads.net"))
        assertTrue(ShieldFilterList.isBlockedHost("adsterra.com"))
    }

    @Test
    fun userBlocklistAddsHosts() {
        ShieldFilterList.setUserRules(allow = emptyList(), block = listOf("annoying.example.net"))
        assertTrue(ShieldFilterList.isBlockedHost("static.annoying.example.net"))
        assertEquals("Custom rule", ShieldFilterList.blockSource("annoying.example.net"))
        assertEquals(1, ShieldFilterList.userBlockCount)
    }
}
