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

class ShelfClosedGeometryPolicyTest {
    @Test
    fun edgeDockedShelfKeepsNarrowGripDimensions() {
        assertEquals(
            38f to 82f,
            ShelfClosedGeometryPolicy.size(false, false, true, 78f, 38f, 82f)
        )
    }

    @Test
    fun freePositionClosedShelfBecomesSquareWithoutChangingPosition() {
        assertEquals(
            78f to 78f,
            ShelfClosedGeometryPolicy.size(false, true, true, 78f, 38f, 82f)
        )
    }

    @Test
    fun disabledSquareOptionKeepsLegacyGripDimensions() {
        assertEquals(
            38f to 82f,
            ShelfClosedGeometryPolicy.size(false, true, false, 78f, 38f, 82f)
        )
    }

    @Test
    fun hiddenShelfRetainsNarrowTouchSliver() {
        assertEquals(
            12f to 82f,
            ShelfClosedGeometryPolicy.size(true, true, true, 78f, 38f, 82f)
        )
    }
}

    @Test
    fun movingAnActionPersistsDeterministicOrderAndClampsAtBounds() {
        val initial = ShelfMenuOrderPolicy.defaultOrder
        assertEquals(
            listOf("cleanup", "groups", "history", "private", "pair"),
            ShelfMenuOrderPolicy.move(initial, "groups", 1)
        )
        assertEquals(
            listOf("groups", "cleanup", "history", "private", "pair"),
            ShelfMenuOrderPolicy.move(initial, "groups", -1)
        )
        assertEquals(
            initial,
            ShelfMenuOrderPolicy.move(initial, "groups", -5)
        )
        assertEquals(
            initial,
            ShelfMenuOrderPolicy.move(initial, "missing", 2)
        )
    }

    @Test
    fun movingOneActionKeepsOtherActionsIncludingHiddenOnes() {
        val custom = listOf("pair", "groups", "cleanup", "history", "private")
        assertEquals(
            listOf("pair", "cleanup", "groups", "history", "private"),
            ShelfMenuOrderPolicy.move(custom, "groups", 1)
        )
    }
