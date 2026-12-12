package com.blog01.greenhouse.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;
import java.util.Set;

public class HashtagsTest {
    @Test
    public void findsTagsInAnyScript() {
        Set<String> tags = Hashtags.tags("Good old days #Throwback #نجلاء_قباني and #throwback again");
        assertEquals(Set.of("throwback", "نجلاء_قباني"), tags);
    }

    @Test
    public void skipsNumbersAndMidWordHashes() {
        assertTrue(Hashtags.tags("ranked #1 today, issue a#b, &#39;").isEmpty());
    }

    @Test
    public void capsTagsPerPost() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 15; i++) {
            s.append(" #tag").append((char) ('a' + i));
        }
        assertEquals(Hashtags.MAX_TAGS_PER_POST, Hashtags.tags(s).size());
    }

    @Test
    public void findsMentionsButNotEmails() {
        List<Hashtags.Token> t = Hashtags.tokens("hey @Steve_99, mail me@example.com or @xunwu.");
        assertEquals(2, t.size());
        assertEquals("steve_99", t.get(0).name);
        assertTrue(t.get(0).mention);
        assertEquals("xunwu", t.get(1).name);
        // The sentence's full stop isn't part of the link.
        assertEquals("hey @Steve_99, mail me@example.com or @xunwu.".length() - 1, t.get(1).end);
    }

    @Test
    public void tokensAreInTextOrder() {
        List<Hashtags.Token> t = Hashtags.tokens("@ann likes #sun");
        assertTrue(t.get(0).mention);
        assertFalse(t.get(1).mention);
        assertEquals(0, t.get(0).start);
    }
}
