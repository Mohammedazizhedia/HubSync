package com.bfbai.superhub.utils

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PersonalNotesPolicyTest {
    @Test fun searchMatchesTitleAndBodyIgnoringCaseAndWhitespace() {
        val notes = listOf(
            PersonalNote(id = "a", title = "Project Plan", body = "Roadmap", modifiedAt = 1),
            PersonalNote(id = "b", title = "Shopping", body = "HubSync tasks", modifiedAt = 2)
        )
        assertEquals(listOf("a"), PersonalNotesPolicy.filterAndSort(notes, "  PROJECT ").map { it.id })
        assertEquals(listOf("b"), PersonalNotesPolicy.filterAndSort(notes, " hubsYNC ").map { it.id })
        assertEquals(2, PersonalNotesPolicy.filterAndSort(notes, " ").size)
    }

    @Test fun orderingUsesModifiedTimeThenStableId() {
        val notes = listOf(
            PersonalNote(id = "z", modifiedAt = 20),
            PersonalNote(id = "b", modifiedAt = 20),
            PersonalNote(id = "a", modifiedAt = 30)
        )
        assertEquals(listOf("a", "b", "z"), PersonalNotesPolicy.filterAndSort(notes, "").map { it.id })
    }

    @Test fun gsonRoundTripPreservesNoteIdentityAndTimestamps() {
        val note = PersonalNote(id = "stable-id", title = "Title", body = "Body", createdAt = 10, modifiedAt = 25)
        val type = object : TypeToken<List<PersonalNote>>() {}.type
        val decoded = Gson().fromJson<List<PersonalNote>>(Gson().toJson(listOf(note)), type).single()
        assertEquals(note, decoded)
    }

    @Test fun editedNoteKeepsCreationTimestampButChangesModificationTimestamp() {
        val old = PersonalNote(id = "id", createdAt = 10, modifiedAt = 20)
        val edited = old.copy(body = "updated", modifiedAt = 21)
        assertEquals(old.createdAt, edited.createdAt)
        assertNotEquals(old.modifiedAt, edited.modifiedAt)
    }
}
