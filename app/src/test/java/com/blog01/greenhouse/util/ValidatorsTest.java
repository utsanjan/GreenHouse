package com.blog01.greenhouse.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ValidatorsTest {
    @Test
    public void usernames() {
        assertTrue(Validators.isValidUsername("utsanjan"));
        assertTrue(Validators.isValidUsername("@Steve_99"));
        assertTrue(Validators.isValidUsername("a.b_c"));
        assertFalse(Validators.isValidUsername("ab"));
        assertFalse(Validators.isValidUsername("A sri harsha"));
        assertFalse(Validators.isValidUsername(".dot"));
        assertFalse(Validators.isValidUsername("dot."));
        assertFalse(Validators.isValidUsername("this_name_is_far_too_long"));
        assertFalse(Validators.isValidUsername(null));
    }

    @Test
    public void normalizesUsernames() {
        assertEquals("steve", Validators.normalizeUsername("  @Steve "));
        assertEquals("", Validators.normalizeUsername(null));
    }

    @Test
    public void emails() {
        assertTrue(Validators.isValidEmail("me@example.com"));
        assertTrue(Validators.isValidEmail(" me@example.co.in "));
        assertFalse(Validators.isValidEmail("me@example"));
        assertFalse(Validators.isValidEmail("me example.com"));
        assertFalse(Validators.isValidEmail(null));
    }

    @Test
    public void passwords() {
        assertTrue(Validators.isValidPassword("123456"));
        assertFalse(Validators.isValidPassword("12345"));
        assertFalse(Validators.isValidPassword(null));
    }

    @Test
    public void usernameKeysAvoidDots() {
        assertEquals("a,b_c", Validators.usernameKey("A.b_c"));
        assertEquals("steve", Validators.usernameKey("@Steve"));
        assertFalse(Validators.usernameKey("x.y.z").contains("."));
    }
}
