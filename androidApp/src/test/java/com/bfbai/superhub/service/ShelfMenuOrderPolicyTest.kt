package com.bfbai.superhub.service

import org.junit.Assert.assertEquals
import org.junit.Test

class ShelfMenuOrderPolicyTest {
    @Test
    fun defaultOrderMatchesApprovedMenu() {
        assertEquals(
            listOf("groups", "cleanup", "history", "private", "pair"),
            ShelfMenuOrderPolicy.normalize(emptyList())
        )
    }

    @Test
    fun customOrderKeepsHiddenActionsInTheirSavedPositions() {
        assertEquals(
            listOf("pair", "groups", "cleanup", "history", "private"),
            ShelfMenuOrderPolicy.normalize(listOf("pair", "groups"))
        )
    }

    @Test
    fun unknownAndDuplicateIdsAreDiscarded() {
        assertEquals(
            listOf("history", "groups", "cleanup", "private", "pair"),
            ShelfMenuOrderPolicy.normalize(listOf("history", "unknown", "history", "groups"))
        )
    }
}
