package com.blog01.greenhouse.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.util.List;

public class ProfileFieldsTest {
    private static final LocalDate AUG_11 = LocalDate.of(1999, 8, 11);

    @Test
    public void readsHandTypedDates() {
        assertEquals(AUG_11, ProfileFields.parseDob("11th August 1999"));
        assertEquals(AUG_11, ProfileFields.parseDob("11 august 1999"));
        assertEquals(AUG_11, ProfileFields.parseDob("August 11, 1999"));
        assertEquals(AUG_11, ProfileFields.parseDob("11 Aug 1999"));
        assertEquals(AUG_11, ProfileFields.parseDob("11-August-1999"));
        assertEquals(AUG_11, ProfileFields.parseDob("1999-08-11"));
        assertEquals(AUG_11, ProfileFields.parseDob("11/8/1999"));
        assertEquals(LocalDate.of(2001, 3, 1), ProfileFields.parseDob("1st March 2001"));
    }

    @Test
    public void leavesUnreadableTextAlone() {
        assertNull(ProfileFields.parseDob("none"));
        assertNull(ProfileFields.parseDob(""));
        assertNull(ProfileFields.parseDob(null));
        assertNull(ProfileFields.parseDob("31 February 1999"));
        assertEquals("sometime in 1999", ProfileFields.displayDob(" sometime in 1999 "));
        assertEquals("11 August 1999", ProfileFields.displayDob("11th August 1999"));
    }

    @Test
    public void countriesMatchIgnoringCase() {
        List<String> all = ProfileFields.countries();
        assertTrue(all.contains("India"));
        assertEquals("India", ProfileFields.matchCountry(" india ", all));
        assertNull(ProfileFields.matchCountry("Atlantis", all));
        assertNull(ProfileFields.matchCountry("", all));
    }
}
