package com.bfbai.superhub.utils

import com.bfbai.superhub.service.ShelfItem

/**
 * Pure retention rules shared by startup hydration and JVM tests.
 * A file remains owned while any retained history row references its path.
 */
internal object HistoryRetentionPolicy {
    data class Partition(
        val retained: List<ShelfItem>,
        val deleted: List<ShelfItem>
    )

    fun partition(items: List<ShelfItem>, tombstones: Set<String>): Partition {
        val deleted = items.filter { HistoryTombstoneKey.of(it) in tombstones }
        val retained = items.filterNot { HistoryTombstoneKey.of(it) in tombstones }
        return Partition(retained = retained, deleted = deleted)
    }

    fun imagePathsToDelete(
        removed: List<ShelfItem>,
        retained: List<ShelfItem>
    ): Set<String> {
        val stillReferenced = retained.mapNotNull { it.imagePath }.toSet()
        return removed.mapNotNull { it.imagePath }.toSet() - stillReferenced
    }
}
