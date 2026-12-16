package com.bfbai.superhub.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class ShelfMenuDismissPolicyTest {
    @Test
    fun outsideTapDismissesVisibleMenu() {
        assertEquals(true, ShelfMenuDismissPolicy.shouldDismissMenu(menuVisible = true, touchInsideMenu = false))
    }

    @Test
    fun tapInsideMenuKeepsItOpen() {
        assertEquals(false, ShelfMenuDismissPolicy.shouldDismissMenu(menuVisible = true, touchInsideMenu = true))
    }

    @Test
    fun outsideTapDoesNothingWhenMenuIsNotVisible() {
        assertEquals(false, ShelfMenuDismissPolicy.shouldDismissMenu(menuVisible = false, touchInsideMenu = false))
    }
}
