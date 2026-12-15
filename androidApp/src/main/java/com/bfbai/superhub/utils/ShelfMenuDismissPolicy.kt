package com.bfbai.superhub.utils

/** Pure touch policy for the floating shelf overflow menu. */
internal object ShelfMenuDismissPolicy {
    fun shouldDismissMenu(menuVisible: Boolean, touchInsideMenu: Boolean): Boolean =
        menuVisible && !touchInsideMenu
}
