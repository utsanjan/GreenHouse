package com.blog01.greenhouse.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UserSearchTest {
    @Test
    public void emptyQueryMatchesEveryone() {
        assertTrue(UserSearch.matches("", "Steve Nojobs", "xunwu"));
        assertTrue(UserSearch.matches(null, null, null));
    }

    @Test
    public void matchesAnyPartOfTheName() {
        assertTrue(UserSearch.matches("nojobs", "Steve Nojobs", "xunwu"));
        assertTrue(UserSearch.matches("STEVE", "Steve Nojobs", "xunwu"));
        assertFalse(UserSearch.matches("tate", "Steve Nojobs", "xunwu"));
    }

    @Test
    public void matchesUsernameWithOrWithoutAt() {
        assertTrue(UserSearch.matches("@cobra", "Andrew Tate", "cobratate"));
        assertTrue(UserSearch.matches("cobra", "Andrew Tate", "cobratate"));
    }

    @Test
    public void ignoresAccents() {
        assertTrue(UserSearch.matches("jose", "José Álvarez", null));
        assertTrue(UserSearch.matches("álvarez", "Jose Alvarez", null));
    }
}
