package com.gymapp.core.data.auth

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthHelpersTest {

    @Test
    fun validatesEmailAndPasswordBeforeCallingTheServer() {
        assertTrue(AuthValidation.check("no-es-correo", "12345678") is AuthOutcome.Error)
        assertTrue(AuthValidation.check("ana@example.com", "corta") is AuthOutcome.Error)
        assertNull(AuthValidation.check("  ana@example.com ", "12345678"))
    }

    @Test
    fun translatesCommonSupabaseErrors() {
        assertEquals("Correo o contraseña incorrectos.", AuthErrors.messageFor(RuntimeException("Invalid login credentials")))
        assertEquals("Sin conexión. Inténtalo cuando tengas internet.", AuthErrors.messageFor(IOException("Unable to resolve host \"x.supabase.co\"")))
        assertEquals("No se pudo completar. Inténtalo de nuevo.", AuthErrors.messageFor(RuntimeException()))
    }

    @Test
    fun nonceIsRandomAndHashedAsHex() {
        val a = Nonce.generate()
        assertEquals(64, a.length)
        assertNotEquals(a, Nonce.generate())
        // Vector conocido de SHA-256
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Nonce.sha256Hex("abc"))
    }
}
