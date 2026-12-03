package org.plentysoftware.talk

import org.fossify.messages.databases.MessagesDatabase
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The texts' own database (archive, recycle bin, drafts) must never be wiped by an update: each version from 1 up has a
 * migration to the next, in order, ending at the current one.
 */
class MessagesDatabaseTest {
    @Test
    fun everyVersionHasAMigration() {
        val steps = MessagesDatabase.MIGRATIONS.map { it.startVersion to it.endVersion }
        assertEquals((1 until MessagesDatabase.VERSION).map { it to it + 1 }, steps)
    }
}
