package com.example

import com.example.data.model.AUTHORIZED_OWNER_EMAIL
import com.example.util.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthAndMemberRulesTest {

    @Test
    fun passwordHasher_verifiesCorrectPasswordAndRejectsWrongPassword() {
        val hashed = PasswordHasher.hashPassword("IronForge#2026")
        assertTrue(PasswordHasher.verifyPassword("IronForge#2026", hashed.hashBase64, hashed.saltBase64))
        assertFalse(PasswordHasher.verifyPassword("WrongPassword", hashed.hashBase64, hashed.saltBase64))
    }

    @Test
    fun passwordHasher_generatesUniqueSaltsPerHash() {
        val first = PasswordHasher.hashPassword("SamePass123")
        val second = PasswordHasher.hashPassword("SamePass123")
        assertNotEquals(first.saltBase64, second.saltBase64)
        assertNotEquals(first.hashBase64, second.hashBase64)
    }

    @Test
    fun authorizedOwnerEmail_matchesExpectedEmail() {
        assertEquals("creatoradda1164@gmail.com", AUTHORIZED_OWNER_EMAIL)
        assertTrue("CREATORADDA1164@GMAIL.COM".equals(AUTHORIZED_OWNER_EMAIL, ignoreCase = true))
        assertFalse("member@example.com".equals(AUTHORIZED_OWNER_EMAIL, ignoreCase = true))
    }
}
