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
            24f to 150f,
            ShelfClosedGeometryPolicy.size(false, false, true, 78f, 24f, 150f)
        )
    }

    @Test
    fun freePositionClosedShelfBecomesSquareWithoutChangingPosition() {
        assertEquals(
            78f to 78f,
            ShelfClosedGeometryPolicy.size(false, true, true, 78f, 24f, 150f)
        )
    }

    @Test
    fun disabledSquareOptionKeepsLegacyGripDimensions() {
        assertEquals(
            24f to 150f,
            ShelfClosedGeometryPolicy.size(false, true, false, 78f, 24f, 150f)
        )
    }

    @Test
    fun hiddenShelfRetainsNarrowTouchSliver() {
        assertEquals(
            12f to 150f,
            ShelfClosedGeometryPolicy.size(true, true, true, 78f, 24f, 150f)
        )
    }
}
